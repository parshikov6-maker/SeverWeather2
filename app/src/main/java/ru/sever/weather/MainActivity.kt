package ru.sever.weather

import android.app.Activity
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.addJavascriptInterface(CityBridge(this), "AndroidBridge")
        web.webViewClient = WebViewClient()
        web.loadUrl("file:///android_asset/index.html")
        setContentView(web)
    }

    override fun onResume() {
        super.onResume()
        WeatherWidgetProvider.refresh(this)
    }

    class CityBridge(private val activity: Activity) {
        @JavascriptInterface
        fun setCity(city: String) {
            WeatherWidgetProvider.saveCity(activity.applicationContext, city)
        }
    }
}
