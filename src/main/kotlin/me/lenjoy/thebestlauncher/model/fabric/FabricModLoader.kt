package me.lenjoy.thebestlauncher.model.fabric

import com.google.gson.JsonArray
import me.lenjoy.thebestlauncher.GSON
import me.lenjoy.thebestlauncher.data.fabric.FabricVersionData
import me.lenjoy.thebestlauncher.data.forge.ForgeVersionData
import me.lenjoy.thebestlauncher.httpRequestJson
import me.lenjoy.thebestlauncher.model.CurrentSession
import me.lenjoy.thebestlauncher.model.JarLibrary
import me.lenjoy.thebestlauncher.model.ModLoader
import java.net.URI

class FabricModLoader: ModLoader("fabric") {

	companion object {
		private const val FABRIC_LOADER_URL_BASE: String = "https://meta.fabricmc.net/v2/versions/loader"
		private const val FABRIC_MAVEN_URL_BASE: String = "https://maven.fabricmc.net"
	}

	lateinit var data: FabricVersionData

	override fun downloadData(session: CurrentSession) {
		val response = httpRequestJson(
            URI.create("${FABRIC_LOADER_URL_BASE}/${session.instance.minecraftVersion.id}/").toURL(),
            JsonArray::class.java
        )
		if (response.isEmpty)
			throw IllegalArgumentException("This Minecraft version is not supported by Fabric!")

		data = GSON.fromJson(response[0].asJsonObject, FabricVersionData::class.java)
	}

	override fun getAllLibraries(): List<JarLibrary> = mutableListOf<JarLibrary>().apply {
		add(JarLibrary.Companion.fromMavenFormat(data.loader.maven).apply { url = "$FABRIC_MAVEN_URL_BASE/${toPath()}" })
		add(JarLibrary.Companion.fromMavenFormat(data.intermediary.maven).apply { url = "$FABRIC_MAVEN_URL_BASE/${toPath()}" })

		data.launcherMeta.libraries.client.forEach { add(JarLibrary.Companion.fromMavenFormat(it.name).apply { url = "${it.url}/${toPath()}" }) }
		data.launcherMeta.libraries.common.forEach { add(JarLibrary.Companion.fromMavenFormat(it.name).apply { url = "${it.url}/${toPath()}" }) }
	}

	override fun shouldAddLibrary(jarLibrary: JarLibrary): Boolean = true

	override fun getJVMArguments(): List<String> = emptyList()

	override fun getLaunchArguments(): List<String> = emptyList()

	override fun getMainClass(): String = data.launcherMeta.mainClass.client
}