package me.lenjoy.thebestlauncher.model

import me.lenjoy.thebestlauncher.util.JavaRuntimeManager
import java.io.File

data class JavaRuntime(
    val name: String,
    val majorVersion: Int,
    val path: String
) {
    fun getDirectory() = File(path)

    fun getExecutable(): File = getDirectory().resolve(JavaRuntimeManager.EXECUTABLE_NAME)
}