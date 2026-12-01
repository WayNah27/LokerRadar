package id.enzy.lokerradar.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.net.InetAddress
import java.net.URI

/** Reads only directly reachable public pages. It does not authenticate or bypass access controls. */
class PublicPageReader {
    suspend fun read(rawUrl: String): WebResult? = withContext(Dispatchers.IO) {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return@withContext null
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        if (scheme !in listOf("http", "https") || host.isNullOrBlank()) return@withContext null
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return@withContext null
        val address = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return@withContext null
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress
        ) return@withContext null

        val document = runCatching {
            Jsoup.connect(rawUrl)
                .userAgent("Mozilla/5.0 (compatible; LokerRadar/1.0)")
                .timeout(12_000)
                .maxBodySize(1_500_000)
                .followRedirects(false)
                .ignoreHttpErrors(false)
                .get()
        }.getOrNull() ?: return@withContext null

        val title = document.selectFirst("meta[property=og:title]")?.attr("content")
            ?.takeIf { it.isNotBlank() } ?: document.title().ifBlank { host }
        val description = document.selectFirst("meta[name=description]")?.attr("content")
            ?: document.selectFirst("meta[property=og:description]")?.attr("content").orEmpty()
        val body = document.body()?.text().orEmpty().take(7000)
        WebResult(title, rawUrl, "$description\n$body")
    }
}
