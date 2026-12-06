package dev.strgzr.grump

import android.text.Html
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory

object Feeds {
    fun address(raw: String): URI = URI(raw.trim()).normalize().also {
        require(raw.length<=8192 && it.scheme.equals("https",true) && !it.host.isNullOrBlank() && it.userInfo == null) { "Enter an HTTPS website or feed address." }
    }
    private fun fetch(start: URI): Pair<URI, String> {
        var uri = start
        repeat(5) {
            val conn = uri.toURL().openConnection() as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 9000
                conn.readTimeout = 12000
                conn.setRequestProperty("User-Agent", "GRUMP/0.4 feed reader")
                val status = conn.responseCode
                if(status in 300..399) uri = address(uri.resolve(requireNotNull(conn.getHeaderField("Location"))).toString())
                else {
                    require(status in 200..299) { "Publisher returned HTTP $status" }
                    val bytes = ByteArrayOutputStream()
                    conn.inputStream.use { input ->
                        val buffer = ByteArray(8192)
                        while(true) {
                            val count = input.read(buffer)
                            if(count < 0) break
                            require(bytes.size()+count <= 2_000_000) { "Feed exceeds 2 MB" }
                            bytes.write(buffer,0,count)
                        }
                    }
                    return uri to bytes.toString("UTF-8")
                }
            } finally { conn.disconnect() }
        }
        error("Too many feed redirects")
    }
    fun retrieve(source: Source): List<Story> {
        var (base,body) = fetch(address(source.url))
        if(Regex("<(?:!doctype\\s+html|html)\\b",RegexOption.IGNORE_CASE).containsMatchIn(body.take(8192))) {
            val href = Regex("<link\\b[^>]*>",RegexOption.IGNORE_CASE).findAll(body.take(200000)).map { link ->
                Regex("""([\w:-]+)\s*=\s*(["'])(.*?)\2""",RegexOption.IGNORE_CASE).findAll(link.value).associate { it.groupValues[1].lowercase() to it.groupValues[3] }
            }.firstOrNull { it["type"]?.lowercase() in setOf("application/rss+xml","application/atom+xml") }?.get("href") ?: error("No feed discovered. Enter a direct RSS or Atom URL.")
            val found = fetch(address(base.resolve(href.replace("&amp;","&")).toString()))
            base=found.first
            body=found.second
        }
        return parse(base,body,source.url)
    }
    internal fun parse(base:URI, body:String, sourceUrl:String):List<Story> {
        require(!Regex("<!(DOCTYPE|ENTITY)",RegexOption.IGNORE_CASE).containsMatchIn(body)) { "Unsupported feed declaration" }
        val builder = DocumentBuilderFactory.newInstance().apply { isNamespaceAware=true; isExpandEntityReferences=false }.newDocumentBuilder()
        builder.setEntityResolver { _,_ -> error("External XML references are disabled") }
        val doc=builder.parse(InputSource(StringReader(body)))
        val atom=doc.documentElement.localName=="feed"
        require(atom || doc.documentElement.localName in setOf("rss","RDF")) { "Expected RSS or Atom" }
        val items=doc.getElementsByTagNameNS("*",if(atom) "entry" else "item")
        return buildList {
            for(i in 0 until minOf(items.length,80)) {
                val entry=items.item(i) as Element
                val fields=(0 until entry.childNodes.length).mapNotNull { entry.childNodes.item(it) as? Element }
                fun value(tag:String)=fields.firstOrNull { it.localName==tag }?.textContent.orEmpty()
                val link=if(atom) fields.firstOrNull { it.localName=="link" && it.getAttribute("rel") in setOf("","alternate") }?.getAttribute("href").orEmpty() else value("link")
                if(link.isBlank()) continue
                val url=runCatching { address(base.resolve(link.trim()).toString()).toString() }.getOrNull() ?: continue
                fun clean(s:String)=Html.fromHtml(s.take(16000),Html.FROM_HTML_MODE_COMPACT).toString().replace(Regex("\\s+")," ").trim()
                val title=clean(value("title")).take(400)
                if(title.isNotEmpty()) add(Story(url,title,clean(value("summary").ifBlank { value("description") }.ifBlank { value("content") }).take(1600),sourceUrl,value("published").ifBlank { value("pubDate") }.ifBlank { value("updated") }.take(128),"","IDLE"))
            }
        }
    }
}
