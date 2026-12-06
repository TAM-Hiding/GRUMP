package dev.strgzr.grump

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.BatteryManager
import android.os.PersistableBundle
import android.os.PowerManager
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class NewsJob : JobService() {
    private val stops=mutableMapOf<Int,AtomicBoolean>()
    override fun onStartJob(params:JobParameters):Boolean {
        val stop=AtomicBoolean(false)
        stops[params.jobId]=stop
        executor.execute {
            val result=runCatching { process(params.extras.getString("source"),stop) }
            result.exceptionOrNull()?.let { LocalModel.settings(this).edit().putString("generationStatus",it.message ?: "Processing failed").apply() }
            mainExecutor.execute {
                if(stops[params.jobId]===stop) {
                    stops.remove(params.jobId)
                    jobFinished(params,result.isFailure)
                }
            }
        }
        return true
    }
    override fun onStopJob(params:JobParameters):Boolean { stops.remove(params.jobId)?.set(true); return true }
    private fun process(only:String?, stop:AtomicBoolean) {
        val store=NewsStore.get(this)
        val prefs=LocalModel.settings(this)
        val cm=getSystemService(android.net.ConnectivityManager::class.java)
        if(prefs.getBoolean("wifi",true) && cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)!=true) return
        for(source in store.sources().filter { it.enabled && (only==null || it.url==only) }) {
            if(stop.get()) return
            runCatching {
                val rows=Feeds.retrieve(source)
                rows.forEach { store.insert(it) }
                store.status(source.url,"Retrieved ${rows.size} articles",true)
            }.onFailure { store.status(source.url,it.message.orEmpty().take(180),false) }
        }
        store.trim(prefs.getInt("retain",240))
        val power=getSystemService(PowerManager::class.java)
        val battery=getSystemService(BatteryManager::class.java)
        fun allowed()=!stop.get() && power.currentThermalStatus<PowerManager.THERMAL_STATUS_MODERATE &&
            battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)>=prefs.getInt("battery",30) &&
            (!prefs.getBoolean("charge",false) || battery.isCharging)
        if(!LocalModel.file(this).exists() || !allowed()) return
        val ready=store.stories(true)
        val slots=(20-ready.count { !it.viewed }).coerceIn(0,prefs.getInt("batch",4))
        if(slots==0) return
        val groups=store.stories(false).groupBy { it.source }.values.map { it.iterator() }
        if(groups.isEmpty()) return
        val reactions=ready.map { it.comment.lowercase() }.toMutableSet()
        val used=ready.map { it.title }.toMutableList()
        var attempted=0
        LocalModel.session(this) { handle ->
            while(attempted<slots && groups.any { it.hasNext() }) for(group in groups) {
                if(!allowed() || attempted>=slots) return@session
                if(!group.hasNext()) continue
                val story=group.next()
                if(used.any { similar(it,story.title) }) continue
                store.attempted(story.url)
                attempted++
                val answer=LocalModel.reaction(this,handle,story,stop) ?: continue
                if(!reactions.add(answer.lowercase())) continue
                val pose=when {
                    Regex("impressive|clever|fixed|finally",RegexOption.IGNORE_CASE).containsMatchIn(answer) -> Expression.IMPRESSED
                    Regex("fee|subscription|profit",RegexOption.IGNORE_CASE).containsMatchIn(answer) -> Expression.ANNOYED
                    else -> listOf(Expression.EXASPERATED,Expression.SUSPICIOUS,Expression.UNIMPRESSED)[Math.floorMod(answer.hashCode(),3)]
                }
                store.prepare(story.url,answer,pose)
                used+=story.title
            }
        }
        prefs.edit().putString("generationStatus","Prepared ${reactions.size-ready.map { it.comment.lowercase() }.distinct().size} reactions in $attempted attempts").apply()
        val mgr=AppWidgetManager.getInstance(this)
        GrumpWidgetProvider().onUpdate(this,mgr,mgr.getAppWidgetIds(ComponentName(this,GrumpWidgetProvider::class.java)))
    }
    companion object {
        private val executor=Executors.newSingleThreadExecutor()
        private fun similar(a:String,b:String):Boolean {
            fun words(s:String)=s.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length>2 }.toSet()
            val x=words(a); val y=words(b)
            return x.isNotEmpty() && x.intersect(y).size.toDouble()/x.union(y).size>=0.72
        }
        fun schedule(ctx:Context, manual:Boolean=false, source:String?=null) {
            val p=LocalModel.settings(ctx)
            val network=android.net.NetworkRequest.Builder().addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
            if(p.getBoolean("wifi",true)) network.addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI)
            val job=JobInfo.Builder(if(manual && source!=null) 1000+(source.hashCode() and 0x3fffffff) else if(manual) 402 else 401,ComponentName(ctx,NewsJob::class.java))
                .setRequiredNetwork(network.build())
            if(manual) job.setExtras(PersistableBundle().apply { putString("source",source) })
            else job.setPersisted(true).setPeriodic(p.getInt("hours",4)*3600000L)
            val scheduler=ctx.getSystemService(JobScheduler::class.java)
            val requested=job.build()
            val active=scheduler.getPendingJob(requested.id)
            if(!manual && active?.intervalMillis==requested.intervalMillis && active.requiredNetwork==requested.requiredNetwork) return
            scheduler.schedule(requested)
        }
    }
}
