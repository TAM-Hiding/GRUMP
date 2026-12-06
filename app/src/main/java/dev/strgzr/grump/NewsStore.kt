package dev.strgzr.grump

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Locale

data class Story(val url: String, val title: String, val summary: String, val source: String,
    val published: String, val comment: String, val pose: String, val viewed:Boolean = false)
data class Source(val url: String, val name: String, val enabled: Boolean, val last: Long, val status: String)

class NewsStore private constructor(context: Context) : SQLiteOpenHelper(context, "news.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE source(url TEXT PRIMARY KEY,name TEXT NOT NULL,enabled INTEGER DEFAULT 1,last INTEGER DEFAULT 0,status TEXT DEFAULT '')")
        db.execSQL("CREATE TABLE story(url TEXT PRIMARY KEY,title TEXT,summary TEXT,source TEXT,published TEXT,retrieved INTEGER,headline TEXT,attempt INTEGER DEFAULT 0,comment TEXT DEFAULT '',pose TEXT DEFAULT 'IDLE',seen INTEGER DEFAULT 0)")
        defaults(db)
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit
    private fun defaults(db: SQLiteDatabase) {
        mapOf("Hackaday" to "https://hackaday.com/blog/feed/", "Quanta Magazine" to "https://www.quantamagazine.org/feed/", "Ars Technica" to "https://feeds.arstechnica.com/arstechnica/index", "NASA" to "https://www.nasa.gov/feed/").forEach { (name,url) ->
            db.execSQL("INSERT OR IGNORE INTO source(url,name) VALUES(?,?)", arrayOf(url,name))
        }
    }
    fun restoreDefaults() {
        defaults(writableDatabase)
        writableDatabase.execSQL("UPDATE source SET enabled=1 WHERE url IN (?,?,?,?)",arrayOf("https://hackaday.com/blog/feed/","https://www.quantamagazine.org/feed/","https://feeds.arstechnica.com/arstechnica/index","https://www.nasa.gov/feed/"))
    }
    fun sources(): List<Source> = readableDatabase.rawQuery("SELECT url,name,enabled,last,status FROM source ORDER BY name", null).use { c ->
        buildList { while(c.moveToNext()) add(Source(c.getString(0),c.getString(1),c.getInt(2)!=0,c.getLong(3),c.getString(4))) }
    }
    fun saveSource(url: String, name: String, enabled: Boolean) {
        writableDatabase.execSQL("INSERT INTO source(url,name,enabled) VALUES(?,?,?) ON CONFLICT(url) DO UPDATE SET name=excluded.name,enabled=excluded.enabled",arrayOf<Any>(url,name.take(120),if(enabled) 1 else 0))
    }
    fun remove(url: String) {
        val db=writableDatabase
        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM story WHERE source=?",arrayOf(url))
            db.execSQL("DELETE FROM source WHERE url=?",arrayOf(url))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun status(url: String, message: String, success: Boolean) = writableDatabase.execSQL("UPDATE source SET status=?, last=CASE WHEN ?=1 THEN ? ELSE last END WHERE url=?", arrayOf<Any>(message,if(success) 1 else 0,System.currentTimeMillis(),url))
    fun insert(story: Story) {
        val key = story.title.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+")," ").trim()
        if (key.isBlank()) return
        writableDatabase.execSQL("INSERT OR IGNORE INTO story(url,title,summary,source,published,retrieved,headline) SELECT ?,?,?,?,?,?,? WHERE EXISTS(SELECT 1 FROM source WHERE url=? AND enabled=1)",
            arrayOf<Any>(story.url,story.title,story.summary,story.source,story.published,System.currentTimeMillis(),key,story.source))
    }
    fun stories(prepared: Boolean): List<Story> {
        val condition = if(prepared) "s.comment<>''" else "s.comment=''"
        val order=if(prepared) "seen,retrieved DESC,url" else "position,attempt,retrieved DESC,url"
        val query="""SELECT url,title,summary,name,published,comment,pose,seen FROM (
            SELECT s.*,f.name,ROW_NUMBER() OVER(PARTITION BY s.source ORDER BY s.attempt,s.retrieved DESC,s.url) AS position
            FROM story s JOIN source f ON f.url=s.source WHERE f.enabled=1 AND $condition
        ) ORDER BY $order LIMIT 120"""
        return readableDatabase.rawQuery(query,null).use { c ->
            buildList { while(c.moveToNext()) add(Story(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.getInt(7)!=0)) }
        }
    }
    fun prepare(url: String, comment: String, pose: Expression) = writableDatabase.execSQL("UPDATE story SET comment=?,pose=? WHERE url=?",arrayOf(comment,pose.name,url))
    fun attempted(url:String) = writableDatabase.execSQL("UPDATE story SET attempt=? WHERE url=?",arrayOf<Any>(System.currentTimeMillis(),url))
    fun viewed(url: String) = writableDatabase.execSQL("UPDATE story SET seen=1 WHERE url=?",arrayOf(url))
    fun regenerate() = writableDatabase.execSQL("UPDATE story SET comment='',seen=0")
    fun trim(limit: Int) = writableDatabase.execSQL("DELETE FROM story WHERE url NOT IN (SELECT url FROM story ORDER BY (url IN (SELECT url FROM story WHERE comment<>'' ORDER BY seen,retrieved DESC LIMIT 20)) DESC,retrieved DESC,url LIMIT ?)", arrayOf(limit))
    companion object {
        @Volatile private var instance: NewsStore? = null
        fun get(context: Context): NewsStore = instance ?: synchronized(this) {
            instance ?: NewsStore(context.applicationContext).also { instance = it }
        }
    }
}
