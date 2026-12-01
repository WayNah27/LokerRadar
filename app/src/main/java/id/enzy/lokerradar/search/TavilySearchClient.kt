package id.enzy.lokerradar.search

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

 data class WebResult(
    val title: String,
    val url: String,
    val content: String,
    val publishedDate: String? = null,
    val score: Double = 0.0
)

class TavilySearchClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    suspend fun search(apiKey: String, query: String, maxResults: Int = 6): List<WebResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw IllegalStateException("API key Tavily belum diatur.")
        val payload = JSONObject().apply {
            put("query", query)
            put("topic", "general")
            put("search_depth", "basic")
            put("max_results", maxResults.coerceIn(1, 10))
            put("include_answer", false)
            put("include_raw_content", false)
            put("include_images", false)
            put("include_usage", true)
        }
        val request = Request.Builder()
            .url("https://api.tavily.com/search")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("detail") }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}"
                throw IOException("Tavily: $message")
            }
            val root = JSONObject(body)
            val array = root.optJSONArray("results") ?: org.json.JSONArray()
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val url = item.optString("url").trim()
                    if (!url.startsWith("https://") && !url.startsWith("http://")) continue
                    val title = item.optString("title").ifBlank { url }
                    val content = item.optString("content")
                    add(
                        WebResult(
                            title = title,
                            url = url,
                            content = content,
                            publishedDate = item.optString("published_date").takeIf { it.isNotBlank() && it != "null" },
                            score = item.optDouble("score", 0.0)
                        )
                    )
                }
            }
        }
    }
}
