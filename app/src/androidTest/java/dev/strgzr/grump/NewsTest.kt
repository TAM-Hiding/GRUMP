package dev.strgzr.grump

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URI

@RunWith(AndroidJUnit4::class)
class NewsTest {
    private val base=URI("https://example.org/news/")
    @Test fun parsePublisherFormatsAndResolveRelativeLinks() {
        val rss="""<rss><channel><item><title>A &amp; B</title><description>&lt;b&gt;News&lt;/b&gt;</description><link>article</link><pubDate>Fri</pubDate></item></channel></rss>"""
        val atom="""<feed xmlns="http://www.w3.org/2005/Atom"><entry><title>A &amp; B</title><summary>News</summary><link rel="self" href="wrong"/><link href="article"/><published>Fri</published></entry></feed>"""
        for(feed in listOf(rss,atom)) {
            val story=Feeds.parse(base,feed,base.toString()).single()
            assertEquals("A & B",story.title)
            assertEquals("News",story.summary)
            assertEquals("https://example.org/news/article",story.url)
            assertEquals("Fri",story.published)
        }
    }
    @Test fun rejectUnsafeAddressesAndXml() {
        for(url in listOf("file:///test","http://example.org","https://user@example.org/")) assertTrue(runCatching { Feeds.address(url) }.isFailure)
        assertTrue(runCatching { Feeds.parse(base,"<!DOCTYPE rss><rss/>",base.toString()) }.isFailure)
    }
    @Test fun cachedReactionTracksSourceAvailability() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val db=NewsStore.get(ctx)
        val src="https://example.org/test-feed"
        val article="https://example.org/test-${System.nanoTime()}"
        try {
            db.saveSource(src,"Test",true)
            db.insert(Story(article,"News","","$src","","","IDLE"))
            db.prepare(article,"A locally cached reaction",Expression.IMPRESSED)
            assertEquals("A locally cached reaction",db.stories(true).single { it.url==article }.comment)
            db.saveSource(src,"Test",false)
            assertFalse(db.stories(true).any { it.url==article })
            db.saveSource(src,"Renamed",true)
            assertEquals("Renamed",db.stories(true).single { it.url==article }.source)
        } finally { db.remove(src) }
    }
}
