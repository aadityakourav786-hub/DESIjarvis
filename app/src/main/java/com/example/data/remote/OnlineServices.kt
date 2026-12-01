package com.example.data.remote

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WeatherReport(
    val cityName: String,
    val country: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val conditionText: String,
    val maxTempC: Double,
    val minTempC: Double
)

data class NewsHeadline(
    val title: String,
    val source: String,
    val publishedAt: String,
    val link: String
)

data class WikiSummary(
    val title: String,
    val extract: String,
    val url: String
)

class OnlineServices {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeatherByCity(city: String): Result<WeatherReport> = withContext(Dispatchers.IO) {
        try {
            val cleanCity = city.trim().ifBlank { "New Delhi" }
            val encoded = URLEncoder.encode(cleanCity, "UTF-8")
            val geoUrl =
                "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
            val geoJson = executeGet(geoUrl)
            val results = JSONObject(geoJson).optJSONArray("results")
                ?: return@withContext Result.failure(IllegalStateException("City '$cleanCity' not found."))
            if (results.length() == 0) {
                return@withContext Result.failure(IllegalStateException("City '$cleanCity' not found."))
            }
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = first.optString("name", cleanCity)
            val country = first.optString("country", "")

            fetchWeatherByCoords(lat, lon, resolvedName, country)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchWeatherByCoords(
        lat: Double,
        lon: Double,
        locationName: String = "Current Location",
        country: String = ""
    ): Result<WeatherReport> = withContext(Dispatchers.IO) {
        try {
            val url =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                    "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1"
            val body = executeGet(url)
            val root = JSONObject(body)
            val current = root.getJSONObject("current")
            val daily = root.getJSONObject("daily")
            val maxArr = daily.getJSONArray("temperature_2m_max")
            val minArr = daily.getJSONArray("temperature_2m_min")
            val code = current.optInt("weather_code", 0)

            Result.success(
                WeatherReport(
                    cityName = locationName,
                    country = country,
                    temperatureC = current.optDouble("temperature_2m", 0.0),
                    feelsLikeC = current.optDouble("apparent_temperature", 0.0),
                    humidityPercent = current.optInt("relative_humidity_2m", 0),
                    windSpeedKmh = current.optDouble("wind_speed_10m", 0.0),
                    conditionText = weatherCodeToLabel(code),
                    maxTempC = if (maxArr.length() > 0) maxArr.getDouble(0) else 0.0,
                    minTempC = if (minArr.length() > 0) minArr.getDouble(0) else 0.0
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchNews(topic: String?, isHindi: Boolean): Result<List<NewsHeadline>> =
        withContext(Dispatchers.IO) {
            try {
                val url = if (!topic.isNullOrBlank()) {
                    val encoded = URLEncoder.encode(topic.trim(), "UTF-8")
                    if (isHindi) {
                        "https://news.google.com/rss/search?q=$encoded&hl=hi&gl=IN&ceid=IN:hi"
                    } else {
                        "https://news.google.com/rss/search?q=$encoded&hl=en-IN&gl=IN&ceid=IN:IN"
                    }
                } else {
                    if (isHindi) {
                        "https://news.google.com/rss?hl=hi&gl=IN&ceid=IN:hi"
                    } else {
                        "https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:IN"
                    }
                }
                val xml = executeGet(url)
                val items = parseGoogleNewsRss(xml).take(6)
                if (items.isEmpty()) {
                    Result.failure(IllegalStateException("No news headlines returned."))
                } else {
                    Result.success(items)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchWikipediaSummary(query: String, preferHindi: Boolean): Result<WikiSummary> =
        withContext(Dispatchers.IO) {
            try {
                val clean = query.trim().replace(" ", "_")
                val encoded = URLEncoder.encode(clean, "UTF-8").replace("+", "_")
                val primaryLang = if (preferHindi) "hi" else "en"
                val primaryResult = runCatching {
                    fetchWikiForLang(encoded, primaryLang)
                }
                if (primaryResult.isSuccess) {
                    return@withContext primaryResult
                }
                // Fallback to English Wikipedia if Hindi summary isn't available
                if (primaryLang != "en") {
                    return@withContext runCatching { fetchWikiForLang(encoded, "en") }
                }
                primaryResult
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun fetchWikiForLang(encodedTitle: String, lang: String): WikiSummary {
        val url = "https://$lang.wikipedia.org/api/rest_v1/page/summary/$encodedTitle"
        val json = JSONObject(executeGet(url))
        val title = json.optString("title", encodedTitle)
        val extract = json.optString("extract", "")
        if (extract.isBlank()) {
            throw IllegalStateException("No summary found on Wikipedia.")
        }
        val pageUrl = json.optJSONObject("content_urls")
            ?.optJSONObject("desktop")
            ?.optString("page")
            ?: "https://$lang.wikipedia.org/wiki/$encodedTitle"
        return WikiSummary(title = title, extract = extract, url = pageUrl)
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "DesiJarvisAndroid/1.0")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${response.message}")
            }
            return response.body?.string()
                ?: throw IllegalStateException("Empty response body.")
        }
    }

    private fun parseGoogleNewsRss(xml: String): List<NewsHeadline> {
        val list = mutableListOf<NewsHeadline>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideItem = false
        var title = ""
        var link = ""
        var pubDate = ""
        var source = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "item") {
                        insideItem = true
                        title = ""
                        link = ""
                        pubDate = ""
                        source = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideItem) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> title += text
                            "link" -> link += text
                            "pubDate" -> pubDate += text
                            "source" -> source += text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item" && insideItem) {
                        if (title.isNotBlank() && link.isNotBlank()) {
                            list.add(
                                NewsHeadline(
                                    title = title.trim(),
                                    source = source.trim().ifBlank { "Google News" },
                                    publishedAt = pubDate.trim().take(22),
                                    link = link.trim()
                                )
                            )
                        }
                        insideItem = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return list
    }

    private fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2, 3 -> "Partly Cloudy"
        45, 48 -> "Fog / Mist"
        51, 53, 55 -> "Light Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Variable Weather"
    }
}
