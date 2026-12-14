package ru.sever.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.roundToInt

class WeatherWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
    }

    companion object {
        private const val PREFS = "sever_weather"
        private val cities = mapOf(
            "Мурманск" to Pair(68.9585, 33.0827),
            "Североморск" to Pair(69.0690, 33.4162),
            "Апатиты" to Pair(67.5671, 33.3930),
            "Кировск" to Pair(67.6148, 33.6716),
            "Мончегорск" to Pair(67.9397, 32.9156),
            "Оленегорск" to Pair(68.1422, 33.2622),
            "Кандалакша" to Pair(67.1569, 32.4142),
            "Кола" to Pair(68.8786, 33.0263),
            "Полярные Зори" to Pair(67.3661, 32.4981),
            "Заполярный" to Pair(69.4132, 30.7983),
            "Никель" to Pair(69.4129, 30.2219),
            "Умба" to Pair(66.6871, 34.3429),
            "Териберка" to Pair(69.1609, 35.1453),
            "Ревда" to Pair(67.9371, 34.5500)
        )

        fun saveCity(context: Context, city: String) {
            if (cities.containsKey(city)) {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("city", city).apply()
                refresh(context)
            }
        }

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WeatherWidgetProvider::class.java))
            if (ids.isEmpty()) return
            thread(name = "sever-weather-widget") {
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val city = prefs.getString("city", "Мурманск") ?: "Мурманск"
                val coordinates = cities[city] ?: cities.getValue("Мурманск")
                val cached = prefs.getString("last_widget_weather", null)
                val result = try {
                    val url = "https://api.open-meteo.com/v1/forecast?latitude=${coordinates.first}&longitude=${coordinates.second}&timezone=Europe%2FMoscow&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m,wind_gusts_10m,pressure_msl,relative_humidity_2m"
                    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10000
                        readTimeout = 10000
                        requestMethod = "GET"
                    }
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    connection.disconnect()
                    JSONObject(body).getJSONObject("current").also {
                        prefs.edit().putString("last_widget_weather", it.toString()).putLong("last_widget_update", System.currentTimeMillis()).apply()
                    }
                } catch (_: Exception) {
                    cached?.let { runCatching { JSONObject(it) }.getOrNull() }
                }
                ids.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_weather)
                    views.setTextViewText(R.id.widget_city, city)
                    if (result != null) {
                        val code = result.optInt("weather_code", -1)
                        val (icon, description) = weather(code)
                        views.setTextViewText(R.id.widget_temp, "${result.optDouble("temperature_2m").roundToInt()}°")
                        views.setTextViewText(R.id.widget_icon, icon)
                        views.setTextViewText(R.id.widget_desc, description)
                        views.setTextViewText(R.id.widget_details, "💨 ${result.optDouble(\"wind_speed_10m\").roundToInt()} км/ч · порывы ${result.optDouble(\"wind_gusts_10m\").roundToInt()} · ощущается ${result.optDouble(\"apparent_temperature\").roundToInt()}°")
                        val stamp = prefs.getLong("last_widget_update", 0L)
                        val time = if (stamp > 0) java.text.SimpleDateFormat("HH:mm", Locale("ru")).format(java.util.Date(stamp)) else "—"
                        views.setTextViewText(R.id.widget_updated, if (stamp > 0) "Обновлено в $time · нажми для подробностей" else "Нет подключения · нажми для повтора")
                    } else {
                        views.setTextViewText(R.id.widget_desc, "Нет подключения к интернету")
                        views.setTextViewText(R.id.widget_updated, "Открой приложение для повтора")
                    }
                    val intent = Intent(context, MainActivity::class.java)
                    val pending = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    views.setOnClickPendingIntent(R.id.widget_city, pending)
                    views.setOnClickPendingIntent(R.id.widget_temp, pending)
                    views.setOnClickPendingIntent(R.id.widget_desc, pending)
                    views.setOnClickPendingIntent(R.id.widget_details, pending)
                    views.setOnClickPendingIntent(R.id.widget_updated, pending)
                    manager.updateAppWidget(id, views)
                }
            }
        }

        private fun weather(code: Int): Pair<String, String> = when (code) {
            0 -> "☀️" to "Ясно"
            1 -> "🌤️" to "Преимущественно ясно"
            2 -> "⛅" to "Переменная облачность"
            3 -> "☁️" to "Пасмурно"
            45, 48 -> "🌫️" to "Туман"
            in 51..57 -> "🌦️" to "Морось"
            in 61..67 -> "🌧️" to "Дождь"
            in 71..77 -> "❄️" to "Снег"
            in 80..82 -> "🌧️" to "Ливень"
            in 95..99 -> "⛈️" to "Гроза"
            else -> "🌥️" to "Переменная облачность"
        }
    }
}