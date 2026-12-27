package com.kalyx.app.data.local

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class LinkPreviewData(
    val url: String,
    val domain: String,
    val title: String?,
    val description: String?,
    val imageUrl: String?,
    val siteName: String?
)

object LinkPreviewFetcher {

    private val urlRegex = Regex(
        pattern = """https?://[^\s<>"{}|\\^`\[\]]+""",
        option = RegexOption.IGNORE_CASE
    )

    private val metaTagRegex = Regex(
        pattern = """<meta\s+[^>]*>""",
        option = RegexOption.IGNORE_CASE
    )

    private val titleTagRegex = Regex(
        pattern = """<title[^>]*>(.*?)</title>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val cache = ConcurrentHashMap<String, LinkPreviewData?>()

    fun extractFirstUrl(text: String): String? {
        val raw = urlRegex.find(text)?.value ?: return null
        return raw.trimEnd('.', ',', ';', '!', '?', ')', ']')
    }

    suspend fun fetch(url: String): LinkPreviewData? = withContext(Dispatchers.IO) {
        if (cache.containsKey(url)) return@withContext cache[url]

        val result = runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 4500
                readTimeout = 4500
                requestMethod = "GET"
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Kalyx/1.0"
                )
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }

            try {
                val code = connection.responseCode
                if (code !in 200..299) return@runCatching null

                val contentType = connection.contentType?.lowercase().orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("text/html") && !contentType.contains("xhtml")) {
                    return@runCatching null
                }

                val html = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                    val sb = StringBuilder()
                    val buffer = CharArray(4096)
                    var total = 0
                    while (total < 65_536) {
                        val read = reader.read(buffer)
                        if (read == -1) break
                        sb.append(buffer, 0, read)
                        total += read
                        if (sb.contains("</head>", ignoreCase = true)) break
                    }
                    sb.toString()
                }

                val finalUrl = connection.url?.toString() ?: url
                val domain = runCatching {
                    Uri.parse(finalUrl).host?.removePrefix("www.") ?: finalUrl
                }.getOrDefault(finalUrl)

                var ogTitle: String? = null
                var ogDesc: String? = null
                var ogImage: String? = null
                var ogSite: String? = null
                var metaDesc: String? = null

                for (match in metaTagRegex.findAll(html)) {
                    val tag = match.value
                    val key = extractAttr(tag, "property")?.lowercase()
                        ?: extractAttr(tag, "name")?.lowercase()
                        ?: continue
                    val content = extractAttr(tag, "content")?.let(::decodeEntities)?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?: continue

                    when (key) {
                        "og:title" -> if (ogTitle == null) ogTitle = content
                        "og:description" -> if (ogDesc == null) ogDesc = content
                        "og:image", "og:image:secure_url" -> if (ogImage == null) ogImage = content
                        "og:site_name" -> if (ogSite == null) ogSite = content
                        "twitter:title" -> if (ogTitle == null) ogTitle = content
                        "twitter:description" -> if (ogDesc == null) ogDesc = content
                        "twitter:image" -> if (ogImage == null) ogImage = content
                        "description" -> if (metaDesc == null) metaDesc = content
                    }
                }

                val title = ogTitle ?: titleTagRegex.find(html)?.groupValues?.getOrNull(1)
                    ?.let(::decodeEntities)
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }

                val description = ogDesc ?: metaDesc
                val resolvedImage = ogImage?.let { resolveAbsoluteUrl(finalUrl, it) }

                if (title == null && description == null && resolvedImage == null) {
                    null
                } else {
                    LinkPreviewData(
                        url = finalUrl,
                        domain = domain,
                        title = title,
                        description = description,
                        imageUrl = resolvedImage,
                        siteName = ogSite
                    )
                }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()

        cache[url] = result
        result
    }

    private fun extractAttr(tag: String, attr: String): String? {
        val pattern = Regex("""$attr\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""", RegexOption.IGNORE_CASE)
        val match = pattern.find(tag) ?: return null
        return match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }
    }

    private fun resolveAbsoluteUrl(baseUrl: String, candidate: String): String? = runCatching {
        when {
            candidate.startsWith("http://") || candidate.startsWith("https://") -> candidate
            candidate.startsWith("//") -> "https:$candidate"
            else -> URL(URL(baseUrl), candidate).toString()
        }
    }.getOrNull()

    private fun decodeEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
    }
}
