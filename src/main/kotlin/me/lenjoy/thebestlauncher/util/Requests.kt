package me.lenjoy.thebestlauncher.util

import me.lenjoy.thebestlauncher.GSON
import java.net.HttpURLConnection
import java.net.URL

object Requests {

    fun <T> httpRequestJson(url: URL, clazz: Class<T>): T {
        val connection = url.openConnection() as HttpURLConnection
        val response = connection.inputStream.use { GSON.fromJson(it.bufferedReader(), clazz) }

        connection.disconnect()
        return response
    }
}