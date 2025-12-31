package me.lenjoy.thebestlauncher.util

import com.google.gson.JsonArray
import me.lenjoy.thebestlauncher.GSON
import me.lenjoy.thebestlauncher.data.MinecraftVersionData
import me.lenjoy.thebestlauncher.model.JavaRuntime
import me.lenjoy.thebestlauncher.model.OS
import java.io.File
import kotlin.jvm.optionals.getOrNull

object JavaRuntimeManager {

    val EXECUTABLE_NAME =
        if (OS.os == "windows")
            "bin/javaw.exe"
        else
            "bin/java"

    private val RUNTIMES_CONFIG = File("launcher/java_runtimes.json")
    private val VERSION_PATTERN = Regex("^(.*) version \"(.*)\"")
    private val MAJOR_VERSION_PATTERN = Regex("^(\\d+)\\..+")
    private val MAJOR_VERSION_LEGACY_PATTERN = Regex("^1\\.(\\d+)\\..+")
    private val WORKING_DIRECTORY = File(System.getProperty("user.dir"))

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

    private var registeredCurrentRuntime: Boolean = false

    suspend fun registerCurrentRuntime(): Boolean {
        if (registeredCurrentRuntime)
            return false

        val command = ProcessHandle.current().info().command().getOrNull() ?: return false
        val runtimePath = command.dropLast(EXECUTABLE_NAME.length)

        val runtime = detectRuntimeAtPath(runtimePath) ?: return false
        val name = runtime.name

        if (!runtimes.any { it.name == name }) {
            registerRuntime(runtime)
            println("Registered Java runtime $name")
            registeredCurrentRuntime = true
        }
        return true
    }

    fun registerRuntime(runtime: JavaRuntime) {
        if (runtimes.any { it.name == runtime.name }) {
            println("A runtime ${runtime.name} already exists!")
            return
        }

        runtimes.add(runtime)
        RUNTIMES_CONFIG.writeText(GSON.toJson(runtimes))
    }

    suspend fun detectRuntimeAtPath(path: String): JavaRuntime? {
        val output = mutableListOf<String>()
        val command = File(path, EXECUTABLE_NAME).absolutePath

        ProcessManager.launch(listOf(command, "-version"), WORKING_DIRECTORY, true) { output.add(it) }
        if (output.isEmpty())
            return null

        val match = VERSION_PATTERN.find(output[0]) ?: return null

        val brand = match.groupValues[1]
        val version = match.groupValues[2]
        val name = "$brand-$version"

        val majorVersion = if (version.startsWith("1."))
            MAJOR_VERSION_LEGACY_PATTERN.find(version)?.groupValues[1]?.toInt() ?: return null
        else
            MAJOR_VERSION_PATTERN.find(version)?.groupValues[1]?.toInt() ?: return null

        return JavaRuntime(name, majorVersion, path)
    }

    fun getBestRuntimeForVersion(version: MinecraftVersionData): JavaRuntime? {
        val versionNeeded = version.javaVersion.majorVersion

        for (runtime in runtimes) {
            if (versionNeeded == runtime.majorVersion)
                return runtime
        }

        return null
    }

    fun getRuntimes(): List<JavaRuntime> = runtimes.toList()

    fun getRuntimeByName(name: String): JavaRuntime? = runtimes.find { it.name == name }

    fun unregisterRuntime(name: String) {
        val runtime = getRuntimeByName(name) ?: throw IllegalArgumentException("Runtime $name not found!")

        runtimes.remove(runtime)
        RUNTIMES_CONFIG.writeText(GSON.toJson(runtimes))
    }
}