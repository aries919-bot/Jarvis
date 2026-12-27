package com.cem.jarvis.tools

import org.json.JSONObject

data class WeatherNow(val temp: Double, val feels: Double, val humidity: Int, val wind: Double, val code: Int)
data class WeatherDay(val dateIso: String, val code: Int, val max: Double, val min: Double, val rain: Int)
data class Forecast(val now: WeatherNow, val days: List<WeatherDay>)

/** Veri: Open-Meteo (anahtarsız, ticari olmayan kullanım ücretsiz, CC BY 4.0 atfı gerekir). */
object WeatherData {
    const val CACHE_MS = 30 * 60 * 1000L
    const val ATTRIBUTION = "Veri: Open-Meteo.com (CC BY 4.0)"

    fun url(p: Province): String =
        "https://api.open-meteo.com/v1/forecast?latitude=${p.lat}&longitude=${p.lon}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=Europe%2FIstanbul&forecast_days=7"

    fun describe(code: Int): String = when (code) {
        0 -> "Açık"
        1 -> "Çoğunlukla açık"
        2 -> "Parçalı bulutlu"
        3 -> "Kapalı"
        45, 48 -> "Sisli"
        51, 53, 55, 56, 57 -> "Çisenti"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Yağmurlu"
        71, 73, 75, 77, 85, 86 -> "Karlı"
        95, 96, 99 -> "Gök gürültülü sağanak"
        else -> "Bulutlu"
    }

    /** Eksik ölçüm 0 derece diye gösterilmez; veri eksikse null döner. */
    fun parse(json: String): Forecast? = runCatching {
        val root = JSONObject(json)
        val c = root.getJSONObject("current")
        val now = WeatherNow(
            c.getDouble("temperature_2m"),
            c.getDouble("apparent_temperature"),
            c.getInt("relative_humidity_2m"),
            c.getDouble("wind_speed_10m"),
            c.getInt("weather_code")
        )
        val d = root.getJSONObject("daily")
        val times = d.getJSONArray("time")
        val days = (0 until times.length()).mapNotNull { i ->
            val max = d.getJSONArray("temperature_2m_max").optDouble(i)
            val min = d.getJSONArray("temperature_2m_min").optDouble(i)
            if (max.isNaN() || min.isNaN()) null
            else WeatherDay(
                times.getString(i),
                d.getJSONArray("weather_code").optInt(i),
                max,
                min,
                d.getJSONArray("precipitation_probability_max").optInt(i)
            )
        }
        Forecast(now, days)
    }.getOrNull()
}
