package id.enzy.lokerradar.search

import android.content.Context
import id.enzy.lokerradar.data.AppDatabase
import id.enzy.lokerradar.data.JobEntity
import id.enzy.lokerradar.data.ScanLogEntity
import id.enzy.lokerradar.data.SecurePreferences
import kotlinx.coroutines.delay

 data class ScanResult(
    val queriesExecuted: Int,
    val newJobs: Int,
    val mergedJobs: Int,
    val errors: List<String>
)

class SearchCoordinator(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.get(appContext)
    private val jobs = database.jobDao()
    private val logs = database.scanLogDao()
    private val preferences = SecurePreferences(appContext)
    private val client = TavilySearchClient()
    private val queries = QueryGenerator()
    private val analyzer = JobAnalyzer()
    private val publicPageReader = PublicPageReader()

    suspend fun runSearch(): ScanResult {
        val apiKey = preferences.getApiKey()
        if (apiKey.isBlank()) {
            logs.insert(
                ScanLogEntity(
                    source = "Tavily",
                    query = "Konfigurasi API",
                    status = "Belum dikonfigurasi",
                    message = "Masukkan API key Tavily di Pengaturan untuk mengaktifkan pencarian web."
                )
            )
            throw IllegalStateException("API key Tavily belum diatur. Buka Pengaturan terlebih dahulu.")
        }

        val cursor = preferences.getQueryCursor()
        val selectedLocation = preferences.getLocation().ifBlank { "Kabupaten Jeneponto, Sulawesi Selatan" }
        val radius = preferences.getRadius()
        val location = if (radius == 0) "$selectedLocation, seluruh Sulawesi Selatan" else "$selectedLocation, area sekitar radius $radius km"
        // Four basic queries every six hours keeps default traffic modest for the free API allowance.
        val batch = queries.nextBatch(cursor, 4, location)
        var newCount = 0
        var mergedCount = 0
        val errors = mutableListOf<String>()

        batch.forEach { query ->
            try {
                val results = client.search(apiKey, query, maxResults = 6)
                var relevant = 0
                for (result in results) {
                    val candidate = analyzer.fromWebResult(result) ?: continue
                    relevant++
                    val existing = jobs.getByFingerprint(candidate.fingerprint)
                    if (existing != null) {
                        val sourceSet = (existing.sourceUrls.split('\n') + candidate.sourceUrl)
                            .filter { it.isNotBlank() }
                            .distinct()
                        jobs.update(
                            existing.copy(
                                sourceUrls = sourceSet.joinToString("\n"),
                                lastCheckedAt = System.currentTimeMillis()
                            )
                        )
                        mergedCount++
                    } else {
                        val inserted = jobs.insertIfNew(candidate)
                        if (inserted != -1L) newCount++
                    }
                }
                logs.insert(
                    ScanLogEntity(
                        source = "Tavily Search API",
                        query = query,
                        status = "Berhasil",
                        resultCount = relevant,
                        message = "${results.size} hasil diterima, $relevant terindikasi lowongan."
                    )
                )
            } catch (exception: Exception) {
                val message = exception.message?.take(220) ?: exception.javaClass.simpleName
                errors += message
                logs.insert(
                    ScanLogEntity(
                        source = "Tavily Search API",
                        query = query,
                        status = "Gagal / terbatas",
                        message = message
                    )
                )
            }
            delay(250)
        }
        preferences.setQueryCursor(queries.nextCursor(cursor, batch.size))
        return ScanResult(batch.size, newCount, mergedCount, errors)
    }

    suspend fun importSharedText(text: String, label: String = "Impor Share / OCR"): JobEntity? {
        val direct = analyzer.fromSharedText(text)
        val sharedUrl = Regex("""https?://[^\s<>"\]]+""", RegexOption.IGNORE_CASE)
            .find(text)?.value?.trimEnd('.', ',', ')', ']')
        val pageCandidate = if (direct == null && sharedUrl != null) {
            publicPageReader.read(sharedUrl)?.let { analyzer.fromWebResult(it) }
        } else null
        val candidate = direct ?: pageCandidate ?: return null
        val existing = jobs.getByFingerprint(candidate.fingerprint)
        if (existing == null) {
            jobs.insertIfNew(candidate.copy(sourceName = label))
        } else {
            val allSources = (existing.sourceUrls.split('\n') + candidate.sourceUrl)
                .filter { it.isNotBlank() }.distinct()
            jobs.update(existing.copy(sourceUrls = allSources.joinToString("\n"), lastCheckedAt = System.currentTimeMillis()))
        }
        logs.insert(
            ScanLogEntity(
                source = label,
                query = candidate.title,
                status = "Diimpor",
                resultCount = 1,
                message = "Konten lokal berhasil diproses. Verifikasi sumber tetap diperlukan."
            )
        )
        return candidate
    }
}
