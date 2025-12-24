package me.lenjoy.thebestlauncher.util

import com.google.gson.JsonArray
import me.lenjoy.thebestlauncher.GSON
import me.lenjoy.thebestlauncher.data.MinecraftVersions
import me.lenjoy.thebestlauncher.model.JavaRuntime
import me.lenjoy.thebestlauncher.model.OS
import java.io.File

object JavaRuntimeManager {

    private val RUNTIMES_CONFIG = File("launcher/java_runtimes.json")
    private val runtimes: MutableList<JavaRuntime> = mutableListOf()

    init {
        if (RUNTIMES_CONFIG.exists()) {
            try {
                GSON.fromJson(RUNTIMES_CONFIG.bufferedReader(), JsonArray::class.java).forEach {
                    var i = 1
                    try {
                        val runtime = GSON.fromJson(it, JavaRuntime::class.java)
                        runtimes.add(runtime)
                        i++

                    } catch (e: Exception) {
                        println("Failed to load Java runtime #$i: ${e.message}")
                        throw e
                    }
                }

            } catch (e: Exception) {
                println("Failed to load Java runtimes configuration: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    fun getExecutableName(): String =
        if (OS.os == "windows")
            "bin/javaw.exe"
        else
            "bin/java"

    fun getBestRuntimeForVersion(version: MinecraftVersions.Version) {

    }

    fun getRuntimes(): List<JavaRuntime> = runtimes.toList()

    fun getRuntimeByVersion(name: String): JavaRuntime? = runtimes.find { it.version == name }
}