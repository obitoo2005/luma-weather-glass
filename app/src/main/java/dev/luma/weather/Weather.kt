package dev.luma.weather

import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import kotlin.math.roundToInt

data class City(val name: String, val region: String, val lat: Double, val lon: Double) {
    val key get() = "$lat,$lon"
    fun encode() = JSONObject().put("name", name).put("region", region).put("lat", lat).put("lon", lon)
    companion object {
        fun decode(j: JSONObject) = City(j.getString("name"), j.getString("region"), j.getDouble("lat"), j.getDouble("lon"))
    }
}

val favorites = listOf(
    City("Karachi", "Pakistan", 24.86, 67.01), City("Tokyo", "Japan", 35.68, 139.69),
    City("London", "United Kingdom", 51.51, -0.13), City("New York", "United States", 40.71, -74.01),
    City("Zermatt", "Switzerland", 46.02, 7.75), City("Sydney", "Australia", -33.87, 151.21)
)
data class Hour(val time: LocalDateTime, val temp: Int, val rain: Int, val code: Int, val day: Boolean)
data class Day(val date: LocalDate, val high: Int, val low: Int, val code: Int, val rain: Int,
               val rise: String, val set: String, val uv: Int, val wind: Int)
data class Weather(val now: LocalDateTime, val temp: Int, val feels: Int, val humidity: Int,
                   val wind: Int, val pressure: Int, val code: Int, val light: Boolean,
                   val hours: List<Hour>, val days: List<Day>)

fun degree(value: Int, imperial: Boolean) = if (imperial) (value * 1.8 + 32).roundToInt() else value
fun label(code: Int, day: Boolean = true) = when (code) {
    0 -> if (day) "Sunny" else "Clear"
    1 -> "Mostly clear"
    2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Foggy"
    in 51..57 -> "Drizzle"
    in 61..67 -> "Rain"
    in 71..77, 85, 86 -> "Snow"
    in 80..82 -> "Showers"
    in 95..99 -> "Thunderstorms"
    else -> "Unavailable"
}
fun LocalDateTime.formatAs(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))

object Forecast {
    private fun request(url: String): String {
        val c = URL(url).openConnection() as HttpsURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 9000
        c.setRequestProperty("User-Agent", "LumaWeather/1.0 Android")
        return try {
            check(c.responseCode == 200)
            c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    fun cities(query: String): List<City> {
        val name = URLEncoder.encode(query, "UTF-8")
        val rows = JSONObject(request("https://geocoding-api.open-meteo.com/v1/search?name=$name&count=12&language=en"))
            .optJSONArray("results") ?: return emptyList()
        return List(rows.length()) {
            val r = rows.getJSONObject(it)
            val region = listOf(r.optString("admin1"), r.optString("country")).filter { s ->
                s.isNotBlank() && s != r.getString("name")
            }.distinct().joinToString(", ")
            City(r.getString("name"), region, r.getDouble("latitude"), r.getDouble("longitude"))
        }.distinctBy { it.key }
    }

    fun load(city: City) = request("https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
        "&timezone=auto&forecast_days=7&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m,pressure_msl" +
        "&hourly=temperature_2m,precipitation_probability,weather_code,is_day" +
        "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,uv_index_max,wind_speed_10m_max")

    fun parse(raw: String): Weather {
        val j = JSONObject(raw)
        val c = j.getJSONObject("current")
        val h = j.getJSONObject("hourly")
        val d = j.getJSONObject("daily")
        val now = LocalDateTime.parse(c.getString("time"))
        fun JSONObject.int(key: String, i: Int) = getJSONArray(key).optDouble(i, 0.0).roundToInt()
        fun JSONObject.str(key: String, i: Int) = getJSONArray(key).getString(i)
        val start = (0 until h.getJSONArray("time").length()).first {
            LocalDateTime.parse(h.str("time", it)) >= now.withMinute(0).withSecond(0)
        }
        val hours = List(24) { n ->
            val i = start + n
            Hour(LocalDateTime.parse(h.str("time", i)), h.int("temperature_2m", i),
                h.int("precipitation_probability", i), h.int("weather_code", i), h.int("is_day", i) == 1)
        }
        val days = List(7) { i ->
            Day(LocalDate.parse(d.str("time", i)), d.int("temperature_2m_max", i), d.int("temperature_2m_min", i),
                d.int("weather_code", i), d.int("precipitation_probability_max", i),
                d.str("sunrise", i).takeLast(5), d.str("sunset", i).takeLast(5),
                d.int("uv_index_max", i), d.int("wind_speed_10m_max", i))
        }
        return Weather(now, c.getDouble("temperature_2m").roundToInt(), c.getDouble("apparent_temperature").roundToInt(),
            c.getInt("relative_humidity_2m"), c.getDouble("wind_speed_10m").roundToInt(),
            c.getDouble("pressure_msl").roundToInt(), c.getInt("weather_code"), c.getInt("is_day") == 1, hours, days)
    }
}
