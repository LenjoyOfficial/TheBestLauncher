package me.lenjoy.thebestlauncher.model

object OS {
	val os: String = System.getProperty("os.name").let {
		when {
			it.contains("Windows", ignoreCase = true) -> "windows"
			it.contains("Mac", ignoreCase = true) -> "osx"
			it.contains("nix") || it.contains("nux") || it.contains("aix") -> "linux"
			else -> "unknown" // Handle other operating systems or provide a default
		}
	}

	val osVersion: String = System.getProperty("os.version")
	val osArch: String = getOSArchitecture()
	val osArchLegacy: String = getOSArchitecture(true)

	private fun getOSArchitecture(legacy: Boolean = false): String = System.getProperty("os.arch").let {
		when {
			listOf("amd64", "x86_64").contains(it) -> if (legacy) "64" else "x64"
			it == "aarch64" -> if (legacy) "64" else "arm64"
			else -> if (legacy) "32" else "x86"
		}
	}

	enum class Arch {
		X86,
		X64,
		ARM64
	}
}