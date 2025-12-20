package me.lenjoy.thebestlauncher.model

import net.raphimc.minecraftauth.step.java.session.StepFullJavaSession

class CurrentSession(
	val mcVersion: MinecraftVersion,
	val mcVersionData: MinecraftVersionData,
	val mcModLoader: ModLoader
) {

    val libraries: MutableList<JarLibrary> = mutableListOf()
    val jvmArguments: MutableList<String> = mutableListOf()
    val launchArguments: MutableList<String> = mutableListOf()

	var MC_PROFILE: StepFullJavaSession.FullJavaSession? = null
	var MC_FEATURES: Features? = null
	var MC_MAIN_CLASS: String? = null
	var CLASSPATH: String = ""

	var PROCESS: Process? = null

    fun isLibraryOnClasspath(jarLibrary: JarLibrary) = libraries.any { it.isSame(jarLibrary) }
}