package me.lenjoy.thebestlauncher.model.forge

import com.google.gson.JsonObject
import me.lenjoy.thebestlauncher.GSON
import me.lenjoy.thebestlauncher.LIBRARIES_DIR
import me.lenjoy.thebestlauncher.data.forge.ForgeVersion
import me.lenjoy.thebestlauncher.data.forge.ForgeVersionData
import me.lenjoy.thebestlauncher.model.CurrentSession
import me.lenjoy.thebestlauncher.model.JarLibrary
import me.lenjoy.thebestlauncher.model.ModLoader
import me.lenjoy.thebestlauncher.util.Requests
import me.lenjoy.thebestlauncher.util.isForgeInstaller
import java.net.URI

class ForgeModLoader: ModLoader("forge") {

	companion object {
		private const val FORGE_VERSIONS_URL: String = "https://meta.prismlauncher.org/v1/net.minecraftforge"
	}

	lateinit var data: ForgeVersionData
	var installerPath: String? = null

	override fun downloadData(session: CurrentSession) {
		val response = Requests.httpRequestJson(URI.create(FORGE_VERSIONS_URL).toURL(), JsonObject::class.java)
			?: throw IllegalStateException("Failed to fetch Forge versions!")
		var data: ForgeVersionData? = null

		if (response.has("versions"))
			for (version in response["versions"].asJsonArray.map { GSON.fromJson(it.toString(), ForgeVersion::class.java) }) {
				if (!version.requires.isEmpty() && session.instance.minecraftVersion.id == version.requires[0].equals) {
					val forgeId = version.version

					data = Requests.httpRequestJson(
                        URI.create("$FORGE_VERSIONS_URL/$forgeId.json").toURL(),
                        ForgeVersionData::class.java
                    )
					break
				}
			}

		if (data == null)
			throw IllegalArgumentException("This Minecraft version is not supported by Forge!")

		this.data = data
	}

	override fun getAllLibraries(): List<JarLibrary> = mutableListOf<JarLibrary>().apply {
		if (!::data.isInitialized)
			throw IllegalStateException("Data is not initialized!")

		fun ForgeVersionData.Library.toJarLibrary() = JarLibrary.Companion.fromMavenFormat(name, downloads?.artifact?.path).also { it.url = getDownloadUrl(it) }
		data.libraries.forEach { add(it.toJarLibrary()) }
		data.mavenFiles?.forEach { add(it.toJarLibrary()) }
	}

	override fun shouldAddLibrary(jarLibrary: JarLibrary): Boolean {
		if (jarLibrary.isForgeInstaller()) {
			installerPath = jarLibrary.getFile(LIBRARIES_DIR).absolutePath
			return false
		}

        return true
    }

	override fun getJVMArguments(): List<String> = mutableListOf<String>().apply {
		add($$"-Dforgewrapper.librariesDir=${libraries_root}")
		add("-Dforgewrapper.installer=$installerPath")
		add($$"-Dforgewrapper.minecraft=${client_jar}")
	}

	override fun getLaunchArguments(): List<String> = mutableListOf<String>().apply {
		if (!::data.isInitialized)
			throw IllegalStateException("Data is not initialized!")

		if (data.minecraftArguments != null)
			addAll(data.minecraftArguments!!.split(' '))

		data.tweakers?.forEach {
			add("--tweakClass")
			add(it)
		}
	}

	override fun getMainClass(): String = data.mainClass
}