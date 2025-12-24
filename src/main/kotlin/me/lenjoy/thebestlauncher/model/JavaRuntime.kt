package me.lenjoy.thebestlauncher.model

import me.lenjoy.thebestlauncher.util.JavaRuntimeManager
import java.io.File

data class JavaRuntime(
    val version: String,
    val path: String
) {
    val directory: File = File(path)

    fun getExecutable(): File = directory.resolve(JavaRuntimeManager.getExecutableName())
}