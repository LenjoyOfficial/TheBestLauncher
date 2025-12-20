package me.lenjoy.thebestlauncher.model

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import me.lenjoy.thebestlauncher.downloadLibrary

abstract class ModLoader(
	val identifier: String
) {
	protected val libraries: MutableList<JarLibrary> = mutableListOf()

	abstract fun downloadData(session: CurrentSession)

    abstract fun getAllLibraries(): List<JarLibrary>

    abstract fun getJVMArguments(): List<String>

    abstract fun getLaunchArguments(): List<String>

    abstract fun getMainClass(): String

	suspend fun downloadLibraries(downloader: Semaphore) {
		withContext(Dispatchers.IO) {
			val downloadJobs = libraries.map libraries@{ library ->
				async {
					downloadLibrary(library)
				}
			}

			downloadJobs.awaitAll()
		}
	}
}