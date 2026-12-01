package id.enzy.lokerradar.search

import id.enzy.lokerradar.data.JobEntity
import java.net.URI
import java.security.MessageDigest

class JobAnalyzer {
    private val jobSignals = listOf(
        "lowongan", "loker", "rekrutmen", "recruitment", "open recruitment", "dibutuhkan",
        "hiring", "career opportunity", "karir", "tenaga kerja", "staff", "pegawai"
    )
    private val salaryPattern = Regex(
        "(?i)(?:Rp\\.?\\s*)[0-9][0-9.,]*(?:\\s*(?:-|s/d|hingga)\\s*(?:Rp\\.?\\s*)?[0-9][0-9.,]*)?(?:\\s*(?:juta|jt|ribu|rb))?"
    )
    private val deadlinePattern = Regex(
        "(?i)(?:deadline|batas(?: akhir)?(?: pendaftaran)?|ditutup(?: pada)?|paling lambat|hingga tanggal)\\s*[:\\-]?\\s*([^\\n.;]{3,45})"
    )

    fun fromWebResult(result: WebResult): JobEntity? {
        val fullText = "${result.title}\n${result.content}".trim()
        if (!looksLikeJob(fullText)) return null
        return buildJob(result.title, fullText, result.url, "Tavily / web publik")
    }

    fun fromSharedText(rawText: String): JobEntity? {
        val text = rawText.trim()
        if (text.isBlank() || !looksLikeJob(text)) return null
        val url = Regex("""https?://[^\s<>"\]]+""", RegexOption.IGNORE_CASE)
            .find(text)?.value?.trimEnd('.', ',', ')', ']')
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val title = lines.firstOrNull { it.length in 5..120 } ?: "Lowongan dari konten yang dibagikan"
        return buildJob(title, text, url ?: "", "Impor Share / OCR")
    }

    private fun looksLikeJob(text: String): Boolean {
        val lower = text.lowercase()
        return jobSignals.any { lower.contains(it) }
    }

    private fun buildJob(titleRaw: String, text: String, url: String, sourceName: String): JobEntity {
        val title = titleRaw.trim().take(180).ifBlank { "Lowongan ditemukan" }
        val lower = text.lowercase()
        val category = when {
            listOf("admin", "administrasi", "data entry", "sekretaris").any(lower::contains) -> "Administrasi"
            listOf("office", "perkantoran", "staff kantor").any(lower::contains) -> "Perkantoran"
            listOf("bumn", "rekrutmen bersama").any(lower::contains) -> "BUMN"
            listOf("programmer", "software", "it support", "teknisi komputer", "komputer").any(lower::contains) -> "IT / Komputer"
            listOf("finance", "akuntansi", "accounting", "keuangan", "kasir").any(lower::contains) -> "Keuangan"
            listOf("customer service", "call center", "cs ").any(lower::contains) -> "Customer Service"
            else -> "Lainnya"
        }
        val location = listOf(
            "Jeneponto", "Bantaeng", "Takalar", "Gowa", "Makassar", "Sulawesi Selatan"
        ).firstOrNull { lower.contains(it.lowercase()) } ?: "Tidak dicantumkan"
        val salary = salaryPattern.find(text)?.value ?: "Tidak dicantumkan"
        val deadline = deadlinePattern.find(text)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.isNotBlank() } ?: "Tidak dicantumkan"
        val requirementLines = text.lines().map { it.trim() }.filter { line ->
            val lineLower = line.lowercase()
            listOf("minimal", "lulusan", "pendidikan", "pengalaman", "persyaratan", "kualifikasi", "mampu", "menguasai")
                .any(lineLower::contains)
        }.distinct().take(8)
        val requirements = requirementLines.takeIf { it.isNotEmpty() }?.joinToString("\n")
            ?: "Tidak dicantumkan"
        val suspicious = listOf("biaya pendaftaran", "transfer biaya", "bayar administrasi", "deposit", "top up")
            .any(lower::contains)
        val trust = if (suspicious) "Mencurigakan" else "Belum terverifikasi"
        val points = when (category) {
            "Administrasi" -> 100
            "Perkantoran" -> 98
            "BUMN" -> 97
            "IT / Komputer" -> 92
            "Keuangan" -> 90
            "Customer Service" -> 88
            else -> 75
        } + if (location == "Jeneponto") 10 else if (location == "Tidak dicantumkan") 0 else 3
        val normalizedTitle = normalize(title)
        val fingerprintInput = "$normalizedTitle|${normalize(location)}"
        val fingerprint = sha256(fingerprintInput)
        val id = if (url.isNotBlank()) sha256(normalizeUrl(url)) else fingerprint
        val sources = if (url.isNotBlank()) url else ""
        return JobEntity(
            id = id,
            fingerprint = fingerprint,
            title = title,
            category = category,
            description = text.take(8000),
            location = location,
            salary = salary,
            requirements = requirements,
            deadline = deadline,
            sourceUrl = url,
            sourceUrls = sources,
            sourceName = sourceName,
            trustLevel = trust,
            status = "Aktif belum dikonfirmasi",
            score = points.coerceAtMost(110)
        )
    }

    private fun normalize(value: String): String = value.lowercase()
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun normalizeUrl(value: String): String = runCatching {
        val uri = URI(value)
        "${uri.scheme?.lowercase()}://${uri.host?.lowercase()}${uri.path.orEmpty().trimEnd('/')}"
    }.getOrDefault(value.substringBefore('#').substringBefore('?'))

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }
}
