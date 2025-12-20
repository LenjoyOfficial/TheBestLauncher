package me.lenjoy.thebestlauncher.model.forge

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
import me.lenjoy.thebestlauncher.model.ModLoaderData

data class ForgeVersionData(
	@SerializedName("+tweakers")
	val tweakers: List<String>?,
	val libraries: List<Library>,
	val mavenFiles: List<Library>?,
	val mainClass: String,
	val minecraftArguments: String?
): ModLoaderData {

	override suspend fun downloadLibraries(downloader: Semaphore) {
		var installerPath: String? = null

		withContext(Dispatchers.IO) {
			val downloadJobs = getAllLibraries().map libraries@{ library ->
				async {
					downloader.withPermit {
						val isInstaller = library.pkg == "net.minecraftforge" && library.name == "forge" && library.classifier == "installer"
						downloadLibrary(library)

						if (!isInstaller && !SESSION.isLibraryOnClasspath(library)) {
							println("Adding ${library.name} to classpath...")

							SESSION.LIBRARIES.add(library)
						}

						if (isInstaller)
							installerPath = library.getFile(LIBRARIES_DIR).absolutePath
					}
				}
			}

			downloadJobs.awaitAll()
		}
	}

	override fun getAllLibraries(): List<JarLibrary> =
		libraries.toMutableList().apply { if (mavenFiles != null) addAll(mavenFiles) }.map {
			val jarLibrary = JarLibrary.fromMavenFormat(it.name, it.downloads?.artifact?.path)
			jarLibrary.url = it.getDownloadUrl(jarLibrary)

			jarLibrary
		}

	override fun getJVMArguments(): List<String> = mutableListOf<String>().apply {
		if (minecraftArguments != null)
			addAll(minecraftArguments.split(' '))

		tweakers?.forEach {
			add("--tweakClass")
			add(it)
		}
	}

	override fun getLaunchArguments(): List<String> = mutableListOf<String>().apply {
		add($$"-Dforgewrapper.librariesDir=${libraries_root}")
		add($$"-Dforgewrapper.installer=${forge_installer_jar}")
		add($$"-Dforgewrapper.minecraft=${client_jar}")
	}

	override fun getMainClass(): String = mainClass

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
