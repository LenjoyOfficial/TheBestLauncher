package me.lenjoy.thebestlauncher.model

abstract class ModLoader(
	val identifier: String
) {
	protected val libraries: MutableList<JarLibrary> = mutableListOf()

	abstract fun downloadData(session: CurrentSession)

    abstract fun getAllLibraries(): List<JarLibrary>

	abstract fun shouldAddLibrary(jarLibrary: JarLibrary): Boolean

    abstract fun getJVMArguments(): List<String>

    abstract fun getLaunchArguments(): List<String>

    abstract fun getMainClass(): String
}