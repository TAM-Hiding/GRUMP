package dev.strgzr.grump

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class ArticleActivity : Activity() {
    private var web:WebView?=null
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val uri=intent.data ?: return finish()
        if(runCatching { Feeds.address(uri.toString()) }.isFailure) return finish()
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(28,48,28,32) }
        for(key in listOf("headline","source","published","reaction","summary")) box.addView(TextView(this).apply {
            text=intent.getStringExtra(key)
            textSize=if(key=="headline") 24f else 17f
            setPadding(0,12,0,12)
        })
        box.addView(Button(this).apply { text="Read original"; setOnClickListener {
            val page=WebView(this@ArticleActivity)
            page.settings.allowFileAccess=false
            page.settings.allowContentAccess=false
            page.webViewClient=object:WebViewClient() {
                override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest)=runCatching { Feeds.address(request.url.toString()) }.isFailure
            }
            web=page
            setContentView(page)
            page.loadUrl(uri.toString())
        } })
        box.addView(Button(this).apply { text="Open in browser"; setOnClickListener {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW,uri)) }
        } })
        setContentView(ScrollView(this).apply { addView(box) })
    }
    override fun onDestroy() { web?.stopLoading(); web?.destroy(); super.onDestroy() }
}
