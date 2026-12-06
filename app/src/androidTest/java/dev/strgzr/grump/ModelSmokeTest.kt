package dev.strgzr.grump

import android.os.SystemClock
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class ModelSmokeTest {
    @Test fun importGenerateCacheAndRender() {
        val host=InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("grumpModelSmoke")=="true")
        val ctx=host.targetContext
        val input=File(ctx.cacheDir,"test-input.gguf")
        LocalModel.install(ctx,LocalModel.models.first()) { input.inputStream() }
        assertEquals(LocalModel.models.first(),LocalModel.installed(ctx))
        input.delete()
        val source="https://example.org/fixture"
        val db=NewsStore.get(ctx)
        val samples=listOf(
            "Airport charges passengers for luggage carts" to "A new fee applies to each borrowed trolley.",
            "Switch replaced by touchscreen" to "The new touch panel controls a single hallway light.",
            "Volunteers mend broken bicycles" to "A repair workshop provides spare parts and evening classes.",
            "Town restores a public clock" to "A machinist made the missing gear for the old clock."
        )
        db.saveSource(source,"Fixtures",true)
        try {
            val start=SystemClock.elapsedRealtime()
            var prepared:Story?=null
            LocalModel.session(ctx) { handle ->
                val loaded=SystemClock.elapsedRealtime()
                for((i,sample) in samples.withIndex()) {
                    val story=Story("$source/$i",sample.first,sample.second,source,"","","IDLE")
                    db.insert(story)
                    val answer=LocalModel.reaction(ctx,handle,story.copy(source="Fixtures"),AtomicBoolean(false)) ?: continue
                    db.prepare(story.url,answer,Expression.SUSPICIOUS)
                    prepared=db.stories(true).single { it.url==story.url }
                    android.util.Log.i("GrumpModelTest","loadMs=${loaded-start} reactionMs=${SystemClock.elapsedRealtime()-loaded} sample=$answer")
                    break
                }
                assertNull(LocalModel.decode(handle,"GRUMP",AtomicBoolean(true)))
            }
            val story=requireNotNull(prepared) { "No fixture produced a validated reaction" }
            GrumpPreferences(ctx).write(711,WidgetState(article=story.url))
            val tick=SystemClock.elapsedRealtime()
            host.runOnMainSync {
                val view=GrumpWidgetProvider.views(ctx,711).apply(ctx,FrameLayout(ctx))
                assertEquals(story.comment,view.findViewById<TextView>(R.id.comment).text.toString())
            }
            android.util.Log.i("GrumpModelTest","cachedRenderMs=${SystemClock.elapsedRealtime()-tick}")
        } finally {
            GrumpPreferences(ctx).delete(711)
            db.remove(source)
            LocalModel.file(ctx).delete()
        }
    }
}
