package dev.luma.weather

import org.junit.Test
import org.junit.Assert.*
import org.json.*

class ForecastTest {
    @Test fun scalesAndConditions() {
        assertEquals(32, degree(0, true))
        assertEquals(-40, degree(-40, true))
        assertEquals(25, degree(25, false))
        assertEquals("Clear", label(0, false))
        assertEquals("Snow", label(85))
        assertEquals("Thunderstorms", label(96))
    }
    @Test fun savedCitiesRoundTrip() {
        favorites.forEach { assertEquals(it, City.decode(JSONObject(it.encode().toString()))) }
    }
    @Test fun midnightRollover() {
        val data = JSONObject(javaClass.getResourceAsStream("/weather.json")!!.bufferedReader().readText())
        val date = data.getJSONObject("daily").getJSONArray("time").getString(0)
        data.getJSONObject("current").put("time", date + "T23:45")
        val f = Forecast.parse(data.toString())
        assertEquals(23, f.hours.first().time.hour)
        assertEquals(0, f.hours[1].time.hour)
        assertEquals(24, f.hours.size)
        assertEquals(7, f.days.size)
        assertEquals(f.days[1].date, f.hours[1].time.toLocalDate())
    }
    @Test(expected=JSONException::class) fun rejectsBrokenResponses() {
        Forecast.parse("{}")
    }
}
