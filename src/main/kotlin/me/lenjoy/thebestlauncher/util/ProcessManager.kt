package me.lenjoy.thebestlauncher.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ProcessManager {

    suspend fun launch(commandLine: List<String>, directory: File, silent: Boolean = false, outputFunction: (String) -> Unit): Process? {
        return withContext(Dispatchers.IO) {
            try {
                val process = ProcessBuilder(commandLine).directory(directory).redirectErrorStream(true).start()
                val outputThread = Thread { process.inputStream.bufferedReader().forEachLine(outputFunction) }.apply { start() }

                process.waitFor()
                if (!silent) println("Process finished with exit code: ${process.exitValue()}")

                outputThread.join()
                process.destroy()
                process

            } catch (e: Exception) {
                println("Process launch error: ${e.message}")
                null
            }
        }
    }
}