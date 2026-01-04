package me.lenjoy.thebestlauncher.util

import com.google.gson.JsonObject
import me.lenjoy.thebestlauncher.GSON
import me.lenjoy.thebestlauncher.VERSIONS
import me.lenjoy.thebestlauncher.VERSIONS_URL
import me.lenjoy.thebestlauncher.data.MinecraftVersion
import java.net.HttpURLConnection
import java.net.URL

object Requests {

    fun fetchVersions() {
        if (VERSIONS.isNotEmpty())
            return

        println("\nGetting Minecraft version list...")
        val versions = httpRequestJson(VERSIONS_URL, JsonObject::class.java)
        if (versions == null) {
            println("Couldn't get version list, exiting...")
            return
        }

        VERSIONS = versions["versions"].asJsonArray.map { GSON.fromJson(it, MinecraftVersion::class.java) }
        println("Found ${VERSIONS.size} version(s)!")
    }

    fun <T> httpRequestJson(url: URL, clazz: Class<T>): T? {
        val connection = url.openConnection() as HttpURLConnection
        val response = connection.inputStream.use { GSON.fromJson(it.bufferedReader(), clazz) }

        connection.disconnect()
        return response
    }

    fun <T> httpRequestJson(connection: HttpURLConnection, clazz: Class<T>): T {
        val response = connection.inputStream.use { GSON.fromJson(it.bufferedReader(), clazz) }

        connection.disconnect()
        return response
    }
}