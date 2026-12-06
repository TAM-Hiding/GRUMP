package dev.strgzr.grump

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowInsets
import android.widget.*
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private val prefs by lazy { LocalModel.settings(this) }
    private val store by lazy { NewsStore.get(this) }
    private lateinit var box:LinearLayout
    private var page="Home"
    private val handler=Handler(Looper.getMainLooper())
    private lateinit var status:TextView
    private val update=object:Runnable {
        override fun run() {
            if(page=="Model") status.text=modelStatus()
            if(page=="Home") status.text=homeStatus()
            handler.postDelayed(this,1500)
        }
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        LocalModel.cleanInterruptedInstall(this)
        page=savedInstanceState?.getString("page") ?: "Home"
        NewsJob.schedule(this)
        show(page)
    }
    override fun onResume() { super.onResume(); handler.post(update) }
    override fun onPause() { handler.removeCallbacks(update); super.onPause() }
    override fun onSaveInstanceState(outState:Bundle) { outState.putString("page",page); super.onSaveInstanceState(outState) }
    private fun show(which:String) {
        page=which
        box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,20,24,24) }
        val scroller=ScrollView(this).apply { addView(box) }
        scroller.setOnApplyWindowInsetsListener { v,i ->
            val b=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(b.left,b.top,b.right,b.bottom); i
        }
        setContentView(scroller)
        val pages=listOf("Home","Sources","Personality","Model","Settings")
        button("GRUMP  ·  $page  ▾") { AlertDialog.Builder(this).setItems(pages.toTypedArray()) { _,i -> show(pages[i]) }.show() }
        when(which) {
            "Sources" -> sources()
            "Model" -> model()
            "Personality" -> personality()
            "Settings" -> settings()
            else -> {
                status=label(homeStatus())
                button("Refresh news") { NewsJob.schedule(this,true); message("Refresh queued") }
                label(getString(R.string.instructions))
            }
        }
    }
    private fun homeStatus():String {
        val ready=store.stories(true)
        val latest=store.sources().maxOfOrNull { it.last } ?: 0
        return buildString {
            append("${ready.size} prepared stories\n")
            append(if(latest==0L) "No successful refresh yet" else "Last retrieved ${java.util.Date(latest)}")
            ready.firstOrNull()?.let { append("\n\n${it.title}\n${it.source}\n\n“${it.comment}”") }
            if(ready.isEmpty()) append("\n\nThe widget is using GRUMP’s offline remarks.")
        }
    }
    private fun label(value:String)=TextView(this).apply { text=value; textSize=17f; setPadding(0,12,0,12); box.addView(this) }
    private fun button(value:String,action:()->Unit) { box.addView(Button(this).apply { text=value; setOnClickListener { action() } }) }
    private fun message(value:String) { Toast.makeText(this,value,Toast.LENGTH_LONG).show() }
    private fun entry(title:String,value:String,done:(String)->Unit) {
        val edit=EditText(this).apply { setText(value) }
        AlertDialog.Builder(this).setTitle(title).setView(edit).setNegativeButton("Cancel",null)
            .setPositiveButton("Save") { _,_ -> runCatching { done(edit.text.toString().trim()); show(page) }.onFailure { message(it.message.orEmpty()) } }.show()
    }
    private fun confirm(title:String,action:()->Unit) {
        AlertDialog.Builder(this).setMessage(title).setNegativeButton("Cancel",null).setPositiveButton("Continue") { _,_ -> action() }.show()
    }
    private fun sources() {
        button("Add website or feed") { entry("HTTPS address","") { raw ->
            val uri=Feeds.address(raw)
            store.saveSource(uri.toString(),uri.host,true)
            NewsJob.schedule(this,true,uri.toString())
        } }
        for(src in store.sources()) {
            label("${src.name} · ${if(src.enabled) "Enabled" else "Disabled"}\n${src.url}\n${src.status}\nLast success: ${if(src.last>0) java.util.Date(src.last).toString() else "Never"}")
            button("Manage ${src.name}") {
                AlertDialog.Builder(this).setItems(arrayOf("Refresh","Rename",if(src.enabled) "Disable" else "Enable","Remove")) { _,i ->
                    when(i) {
                        0 -> NewsJob.schedule(this,true,src.url)
                        1 -> entry("Source name",src.name) { require(it.isNotBlank() && it.length<=120) { "Use a name of up to 120 characters" }; store.saveSource(src.url,it,src.enabled); GrumpWidgetProvider.refreshAll(this) }
                        2 -> store.saveSource(src.url,src.name,!src.enabled)
                        3 -> store.remove(src.url)
                    }
                    GrumpWidgetProvider.refreshAll(this)
                    show(page)
                }.show()
            }
        }
        button("Restore default sources") { store.restoreDefaults(); GrumpWidgetProvider.refreshAll(this); show(page) }
    }
    private fun toggle(key:String,title:String,initial:Boolean) {
        box.addView(CheckBox(this).apply {
            text=title
            isChecked=prefs.getBoolean(key,initial)
            setOnCheckedChangeListener { _,on -> prefs.edit().putBoolean(key,on).apply(); NewsJob.schedule(this@MainActivity) }
        })
    }
    private fun number(key:String,title:String,default:Int,range:IntRange) {
        button("$title · ${prefs.getInt(key,default)}") {
            entry("$title (${range.first}–${range.last})",prefs.getInt(key,default).toString()) {
                val v=it.toIntOrNull(); require(v!=null && v in range) { "Enter a value in $range" }
                prefs.edit().putInt(key,v).apply()
                NewsJob.schedule(this)
            }
        }
    }
    private fun personality() {
        number("grump","Grumpiness",3,1..5)
        toggle("swear","Occasional profanity",true)
        number("words","Maximum reaction words",30,10..40)
        button("Edit personality prompt") { entry("GRUMP’s personality",prefs.getString("prompt",LocalModel.personality).orEmpty()) { require(it.isNotBlank() && it.length<=1800); prefs.edit().putString("prompt",it).apply() } }
        button("Restore default personality") {
            prefs.edit().remove("prompt").remove("grump").remove("swear").remove("words").apply(); show(page)
        }
        val sample=Story("","Engineers repair a bridge using recycled steel","The team reused beams from the old span.","Sample","","","")
        val items=(store.stories(false)+store.stories(true)).take(20)+sample
        button("Preview using a story") {
            AlertDialog.Builder(this).setItems(items.map { it.title }.toTypedArray()) { _,i ->
                if(!LocalModel.file(this).exists()) { message("Install the local model first"); return@setItems }
                message("Preparing preview")
                Thread {
                    val result=runCatching {
                        var answer:String?=null
                        LocalModel.session(this) { answer=LocalModel.reaction(this,it,items[i],AtomicBoolean(false)) }
                        answer ?: "Output failed validation"
                    }
                    runOnUiThread { if(!isDestroyed) AlertDialog.Builder(this).setMessage(result.getOrElse { it.message.orEmpty() }).setPositiveButton("Close",null).show() }
                }.start()
            }.show()
        }
        button("Regenerate cached commentary") { confirm("Clear prepared reactions and generate new ones?") { store.regenerate(); GrumpWidgetProvider.refreshAll(this); NewsJob.schedule(this,true) } }
    }
    private fun settings() {
        number("hours","Refresh interval in hours",4,1..168)
        toggle("wifi","Wi-Fi only",true)
        toggle("charge","Generate only while charging",false)
        number("battery","Minimum battery percent",30,0..100)
        number("batch","Stories per session",4,1..20)
        number("retain","Maximum cached articles",240,40..2000)
        label("Resize GRUMP using the launcher widget handles.")
    }
    private fun modelStatus():String {
        val file=LocalModel.file(this)
        return "${if(file.exists()) "Installed: ${LocalModel.installed(this)?.name ?: "Unknown"} · ${file.length()} bytes" else "No model installed"}\nAvailable: ${filesDir.usableSpace/1000000} MB\n${LocalModel.progress}"
    }
    private fun model() {
        status=label(modelStatus())
        val weights=LocalModel.selected(this)
        button("Choose weights · ${weights.name}") {
            AlertDialog.Builder(this).setItems(LocalModel.models.map { "${it.name} · ${it.size/1000000} MB" }.toTypedArray()) { _,i ->
                prefs.edit().putInt("weight",i).apply(); show(page)
            }.show()
        }
        label("${weights.name} · Apache 2.0 · ${weights.size/1000000} MB. The official GGUF is checked against its SHA-256 before activation.")
        button("Download model") { confirm("Download ${weights.size/1000000} MB from Hugging Face? Available: ${filesDir.usableSpace/1000000} MB.") { install(weights) { LocalModel.download(applicationContext,weights) } } }
        button("Import matching GGUF") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="*/*"; addCategory(Intent.CATEGORY_OPENABLE) },71) }
        button("Cancel installation") { LocalModel.cancelInstall.set(true) }
        button("Delete model") { confirm("Delete installed weights? Cached reactions will remain available.") {
            if(LocalModel.installing.get()) message("Cancel the active installation first")
            else { LocalModel.file(this).delete(); LocalModel.progress=""; show(page) }
        } }
    }
    private fun install(weights:LocalModel.Weights,stream:()->java.io.InputStream) {
        val ctx=applicationContext
        Thread {
            runCatching { LocalModel.install(ctx,weights,stream); NewsJob.schedule(ctx,true) }.onFailure { LocalModel.progress=it.message ?: "Installation failed" }
        }.start()
    }
    @Deprecated("Android activity result callback")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        val uri=data?.data ?: return
        if(requestCode==71 && resultCode==RESULT_OK) install(LocalModel.selected(this)) { requireNotNull(contentResolver.openInputStream(uri)) }
    }
}
