package me.lenjoy.thebestlauncher.model.fabric

import com.google.gson.JsonObject
import me.lenjoy.thebestlauncher.PRISMLAUNCHER_META_URL
import me.lenjoy.thebestlauncher.data.fabric.FabricIntermediaryData
import me.lenjoy.thebestlauncher.data.fabric.FabricLoaderData
import me.lenjoy.thebestlauncher.model.CurrentSession
import me.lenjoy.thebestlauncher.model.JarLibrary
import me.lenjoy.thebestlauncher.model.ModLoader
import me.lenjoy.thebestlauncher.util.Requests
import java.net.HttpURLConnection
import java.net.URI

class FabricModLoader: ModLoader("fabric") {

	companion object {
		private const val FABRIC_LOADER_URL_BASE: String = "https://meta.fabricmc.net/v2/versions/loader"
		private const val FABRIC_MAVEN_URL_BASE: String = "https://maven.fabricmc.net"
	}

	lateinit var loaderData: FabricLoaderData
	lateinit var intermediaryData: FabricIntermediaryData

	override fun downloadData(session: CurrentSession) {
		with(URI.create("${PRISMLAUNCHER_META_URL}/net.fabricmc.intermediary/${session.instance.minecraftVersion.id}.json").toURL().openConnection() as HttpURLConnection) {
			if (this.responseCode == HttpURLConnection.HTTP_NOT_FOUND)
				throw IllegalArgumentException("This Minecraft version is not supported by Fabric!")

			intermediaryData = Requests.httpRequestJson(this, FabricIntermediaryData::class.java)
		}

		val loaderVersions = Requests.httpRequestJson(URI.create("${PRISMLAUNCHER_META_URL}/net.fabricmc.fabric-loader/").toURL(), JsonObject::class.java)
			?: throw IllegalStateException("No Fabric Loader versions found!")
		val latest = loaderVersions["versions"].asJsonArray[0].asJsonObject["version"].asString

		loaderData = Requests.httpRequestJson(URI.create("${PRISMLAUNCHER_META_URL}/net.fabricmc.fabric-loader/$latest.json").toURL(), FabricLoaderData::class.java)
			?: throw IllegalStateException("Failed to fetch Fabric Loader data!")
	}

	override fun getAllLibraries(): List<JarLibrary> = mutableListOf<JarLibrary>().apply {
		loaderData.libraries.forEach { add(JarLibrary.fromMavenFormat(it.name).apply { url = "${it.url}/${toPath()}" }) }
		intermediaryData.libraries.forEach { add(JarLibrary.fromMavenFormat(it.name).apply { url = "${it.url}/${toPath()}" }) }
	}

	override fun shouldAddLibrary(jarLibrary: JarLibrary): Boolean = true

	override fun getJVMArguments(): List<String> = emptyList()

	override fun getLaunchArguments(): List<String> = emptyList()

	override fun getMainClass(): String = loaderData.mainClass
}