package me.lenjoy.thebestlauncher

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import me.lenjoy.thebestlauncher.data.MinecraftVersions
import me.lenjoy.thebestlauncher.instance.Instance
import me.lenjoy.thebestlauncher.instance.InstanceMananger
import me.lenjoy.thebestlauncher.model.CurrentSession
import me.lenjoy.thebestlauncher.model.OS
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

var VERSIONS: MinecraftVersions? = null

val GSON: Gson = GsonBuilder().setPrettyPrinting().create()
val ROOT_DIR = File("launcher")
val CACHE_DIR = File(ROOT_DIR, "cache")
val ASSETS_DIR = File(ROOT_DIR, "assets")
val LOG_FILES_DIR = File(ASSETS_DIR, "log_files")
val LIBRARIES_DIR = File(ROOT_DIR, "libraries")
val VERSIONS_DIR = File(ROOT_DIR, "versions")

var SESSION: CurrentSession? = null

val VERSIONS_URL: URL = URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json").toURL()
val ASSETS_URL_BASE: URL = URI.create("https://resources.download.minecraft.net/").toURL()

suspend fun main(args: Array<String>) {
	//Application.launch(App::class.java)

	println("Running ${OS.os} ${OS.osVersion} ${OS.osArch} (${System.getProperty("os.name")} ${System.getProperty("os.version")} ${System.getProperty("os.arch")})")
	println("Launch arguments: ${args.joinToString(" ")}")
	println("\nGetting Minecraft version list...")

	VERSIONS = httpRequestJson(VERSIONS_URL, MinecraftVersions::class.java)
	if (VERSIONS == null) {
		println("Couldn't get version list, exiting...")
		return
	}

	println("Found ${VERSIONS!!.versions.size} version(s)!")

	val instances = InstanceMananger.getInstances()
	var input: String
	var instance: Instance?

	if (instances.isEmpty()) {
		println("\nNo instances found, let's create your first!")
		createNewInstance().also {
			if (it == null) {
				println("Failed to create instance, exiting...")
				return
			} else
				instance = it
		}

	} else {
		println("\nFound ${instances.size} instance(s)!")
		print("Enter the name of an instance, or 'new' to create a new one: ")
		input = readln()

		if (input.lowercase() == "new") {
			createNewInstance().also {
				if (it == null) {
					println("Failed to create instance, exiting...")
					return
				} else
					instance = it
			}

		} else {
			InstanceMananger.getInstanceByName(input).also {
				if (it == null) {
					println("Enter a valid name! Exiting...")
					return
				} else
					instance = it
			}
		}
	}

	if (instance == null) {
		println("Instance is null, exiting...")
		return
	}

	// ----------------------------------------------------------
	// Setup session
	// ----------------------------------------------------------

	SESSION = CurrentSession(instance)

	println("\nDownloading libraries...")
	SESSION!!.setupMinecraftLibraries()

	if (instance.modLoader != null) {
		println("\nSetting up ${instance.modLoader.identifier} mod loader...")
		SESSION!!.setupModLoader()
	}

	println("\nDownloading client...")
	if (!SESSION!!.downloadClient()) {
		println("Couldn't download the client jar, exiting...")
		return
	}

	println("\nDownloading assets...")
	SESSION!!.downloadAssets()

	println("\nSetting up logging...")
	SESSION!!.setupLogging()

	println("\nAuthenticating the user...")
    if (!SESSION!!.authenticateProfile()) {
        println("Couldn't authenticate the user, exiting...")
		return
    }

	println("\nExtracting natives...")
	SESSION!!.extractNatives()

	println("\nCollecting launch arguments...")
	SESSION!!.setupArguments()

	// ----------------------------------------------------------
	// Launch the game
	// ----------------------------------------------------------

	println("Launching Minecraft...")
	SESSION!!.runInstance()
}

fun createNewInstance(): Instance? {
	print("Enter a name: ")
	var input: String = readln()
	val name = input

	print("Select a version: ")
	input = readln()
	val mcVersion = VERSIONS!!.versions.firstOrNull { it.id == input }

	if (mcVersion == null) {
		println("Not a valid version!")
		return null
	}

	print("Select a mod loader (fabric, forge, Enter for none): ")
	input = readln().lowercase()
	val loader = Registry.getModLoaderByName(input)

	val mcModLoader = if (loader.second == 0)
		loader.first
	else {
		println("Not a valid mod loader!")
		return null
	}

	return InstanceMananger.createNewInstance(name, mcVersion, mcModLoader)
}

fun <T> httpRequestJson(url: URL, clazz: Class<T>): T {
	val connection = url.openConnection() as HttpURLConnection
	val response = connection.inputStream.use { GSON.fromJson(it.bufferedReader(), clazz) }

	connection.disconnect()
	return response
}
