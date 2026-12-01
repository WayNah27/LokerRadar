package id.enzy.lokerradar.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object BackupService {
    suspend fun export(context: Context, uri: Uri, dao: JobDao): Int = withContext(Dispatchers.IO) {
        val records = dao.getAllOnce()
        val root = JSONObject().put("format", "lokerradar-backup-v1").put("exportedAt", System.currentTimeMillis())
        val array = JSONArray()
        records.forEach { job ->
            array.put(JSONObject().apply {
                put("id", job.id); put("fingerprint", job.fingerprint); put("title", job.title)
                put("company", job.company); put("category", job.category); put("description", job.description)
                put("location", job.location); put("salary", job.salary); put("requirements", job.requirements)
                put("deadline", job.deadline); put("sourceUrl", job.sourceUrl); put("sourceUrls", job.sourceUrls)
                put("sourceName", job.sourceName); put("trustLevel", job.trustLevel); put("status", job.status)
                put("score", job.score); put("isSaved", job.isSaved); put("applicationStatus", job.applicationStatus)
                put("notes", job.notes); put("foundAt", job.foundAt); put("lastCheckedAt", job.lastCheckedAt)
            })
        }
        root.put("jobs", array)
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(root.toString(2)) }
            ?: throw IllegalStateException("File backup tidak dapat dibuat")
        records.size
    }

    suspend fun restore(context: Context, uri: Uri, dao: JobDao): Int = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalStateException("File backup tidak dapat dibaca")
        val root = JSONObject(raw)
        require(root.optString("format") == "lokerradar-backup-v1") { "Format backup tidak dikenali" }
        val array = root.optJSONArray("jobs") ?: JSONArray()
        var restored = 0
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val job = JobEntity(
                id = obj.optString("id"), fingerprint = obj.optString("fingerprint"),
                title = obj.optString("title"), company = obj.optString("company", "Tidak dicantumkan"),
                category = obj.optString("category", "Lainnya"), description = obj.optString("description"),
                location = obj.optString("location", "Tidak dicantumkan"), salary = obj.optString("salary", "Tidak dicantumkan"),
                requirements = obj.optString("requirements", "Tidak dicantumkan"), deadline = obj.optString("deadline", "Tidak dicantumkan"),
                sourceUrl = obj.optString("sourceUrl"), sourceUrls = obj.optString("sourceUrls"),
                sourceName = obj.optString("sourceName", "Backup lokal"), trustLevel = obj.optString("trustLevel", "Belum terverifikasi"),
                status = obj.optString("status", "Aktif belum dikonfirmasi"), score = obj.optInt("score"),
                isSaved = obj.optBoolean("isSaved"), applicationStatus = obj.optString("applicationStatus", "Belum dilamar"),
                notes = obj.optString("notes"), foundAt = obj.optLong("foundAt", System.currentTimeMillis()),
                lastCheckedAt = obj.optLong("lastCheckedAt", System.currentTimeMillis())
            )
            if (job.id.isBlank() || job.fingerprint.isBlank() || job.title.isBlank()) continue
            val existing = dao.getByFingerprint(job.fingerprint)
            if (existing == null) dao.insertIfNew(job) else dao.update(existing.copy(
                isSaved = existing.isSaved || job.isSaved,
                applicationStatus = if (job.applicationStatus != "Belum dilamar") job.applicationStatus else existing.applicationStatus,
                notes = if (job.notes.isNotBlank()) job.notes else existing.notes,
                sourceUrls = (existing.sourceUrls.split('\n') + job.sourceUrls.split('\n')).filter { it.isNotBlank() }.distinct().joinToString("\n")
            ))
            restored++
        }
        restored
    }
}
