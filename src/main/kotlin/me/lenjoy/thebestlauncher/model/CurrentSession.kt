package me.lenjoy.thebestlauncher.model

class CurrentSession {
    val OS: String
    val OS_VERSION: String
    val OS_ARCH: String
    val OS_ARCH_LEGACY: String

    val LIBRARIES: MutableList<JarLibrary> = mutableListOf()
    val JVM_ARGUMENTS: MutableList<String> = mutableListOf()
    val LAUNCH_ARGUMENTS: MutableList<String> = mutableListOf()

    init {
        OS = System.getProperty("os.name").let {
            when {
                it.contains("Windows", ignoreCase = true) -> "windows"
                it.contains("Mac", ignoreCase = true) -> "osx"
                it.contains("nix") || it.contains("nux") || it.contains("aix") -> "linux"
                else -> "unknown" // Handle other operating systems or provide a default
            }
        }

        OS_VERSION = System.getProperty("os.version")
        OS_ARCH = getOSArchitecture()
        OS_ARCH_LEGACY = getOSArchitecture(true)
    }

    private fun getOSArchitecture(legacy: Boolean = false): String = System.getProperty("os.arch").let {
        when {
            listOf("amd64", "x86_64").contains(it) -> if (legacy) "64" else "x64"
            it == "aarch64" -> if (legacy) "64" else "arm64"
            else -> if (legacy) "32" else "x86"
        }
    }

    fun isLibraryOnClasspath(jarLibrary: JarLibrary) = LIBRARIES.any { it.isSame(jarLibrary) }
}