package me.lenjoy.thebestlauncher.mod.forge

import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import me.lenjoy.thebestlauncher.LIBRARIES_DIR
import me.lenjoy.thebestlauncher.SESSION
import me.lenjoy.thebestlauncher.downloadLibrary
import me.lenjoy.thebestlauncher.model.JarLibrary
import me.lenjoy.thebestlauncher.model.ModLoader

data class ForgeVersionData(
	@SerializedName("+tweakers")
	val tweakers: List<String>?,
	val libraries: List<Library>,
	val mavenFiles: List<Library>?,
	val mainClass: String,
	val minecraftArguments: String?
) {

	companion object {
		private const val DEFAULT_URL = "https://libraries.minecraft.net/"
	}

	data class Library(
		val downloads: Download?,
		val name: String,
		val url: String?
	) {
		fun getDownloadUrl(jarLibrary: JarLibrary) = when {
			// Modern
			downloads != null -> downloads.artifact.url
			// Legacy
			url != null -> url + jarLibrary.toPath()
			else -> DEFAULT_URL + jarLibrary.toPath()
		}

		data class Download(
			val artifact: Artifact
		) {
			data class Artifact(
				val path: String?,
				val url: String
			)
		}
	}
}
