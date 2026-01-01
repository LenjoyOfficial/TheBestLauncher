package me.lenjoy.thebestlauncher.util

import me.lenjoy.thebestlauncher.GSON
import me.lenjoy.thebestlauncher.VERSIONS
import me.lenjoy.thebestlauncher.VERSIONS_URL
import me.lenjoy.thebestlauncher.data.MinecraftVersions
import java.net.HttpURLConnection
import java.net.URL

object Requests {

    fun fetchVersions() {
        if (VERSIONS != null)
            return

        println("\nGetting Minecraft version list...")

        VERSIONS = httpRequestJson(VERSIONS_URL, MinecraftVersions::class.java)
        if (VERSIONS == null) {
            println("Couldn't get version list, exiting...")
            return
        }

        println("Found ${VERSIONS!!.versions.size} version(s)!")
    }

    fun <T> httpRequestJson(url: URL, clazz: Class<T>): T {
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