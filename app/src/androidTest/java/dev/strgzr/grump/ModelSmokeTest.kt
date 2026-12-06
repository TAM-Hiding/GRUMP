package dev.strgzr.grump

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class ModelSmokeTest {
    @Test fun runInstalledModelAndReleaseSession() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("grumpModelSmoke")=="true")
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val sample=Story("","An observatory repairs its telescope","A replacement gear allows the telescope to track stars again.","Fixture","","","")
        assertNotNull(LocalModel.installed(ctx))
        val start=android.os.SystemClock.elapsedRealtime()
        LocalModel.session(ctx) { handle ->
            val loaded=android.os.SystemClock.elapsedRealtime()
            val prompt="<|im_start|>system\nRespond in one short sentence.<|im_end|>\n<|im_start|>user\n${sample.title}<|im_end|>\n<|im_start|>assistant\n"
            val stop=AtomicBoolean(false)
            val text=LocalModel.decode(handle,prompt,stop)
            assertFalse("Expected decoded model tokens",text.isNullOrBlank())
            android.util.Log.i("GrumpModelTest","loadMs=${loaded-start} generateMs=${android.os.SystemClock.elapsedRealtime()-loaded} sample=$text")
            stop.set(true)
            assertNull(LocalModel.decode(handle,prompt,stop))
        }
    }
}
