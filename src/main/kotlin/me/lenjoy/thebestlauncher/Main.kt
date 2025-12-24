package me.lenjoy.thebestlauncher

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import me.lenjoy.thebestlauncher.action.ActionManager
import me.lenjoy.thebestlauncher.data.MinecraftVersions
import me.lenjoy.thebestlauncher.model.CurrentSession
import me.lenjoy.thebestlauncher.model.OS
import me.lenjoy.thebestlauncher.util.Requests
import java.io.File
import java.net.URI
import java.net.URL

val GSON: Gson = GsonBuilder().setPrettyPrinting().create()

val ROOT_DIR = File("launcher")
val CACHE_DIR = File(ROOT_DIR, "cache")
val ASSETS_DIR = File(ROOT_DIR, "assets")
val LOG_FILES_DIR = File(ASSETS_DIR, "log_files")
val LIBRARIES_DIR = File(ROOT_DIR, "libraries")
val VERSIONS_DIR = File(ROOT_DIR, "versions")

val VERSIONS_URL: URL = URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json").toURL()
val ASSETS_URL_BASE: URL = URI.create("https://resources.download.minecraft.net/").toURL()

var VERSIONS: MinecraftVersions? = null
var SESSION: CurrentSession? = null

suspend fun main(args: Array<String>) {
	//Application.launch(App::class.java)

	println("Running ${OS.os} ${OS.osVersion} ${OS.osArch} (${System.getProperty("os.name")} ${System.getProperty("os.version")} ${System.getProperty("os.arch")})")
	println("Launch arguments: ${args.joinToString(" ")}")

	var input = ""

	while (input != "exit") {
		print("Enter a command: ")
		input = readln().lowercase()

		ActionManager.runCommand(input)
	}
}

fun fetchVersions() {
	if (VERSIONS != null)
		return

	println("\nGetting Minecraft version list...")

	VERSIONS = Requests.httpRequestJson(VERSIONS_URL, MinecraftVersions::class.java)
	if (VERSIONS == null) {
		println("Couldn't get version list, exiting...")
		return
	}

	println("Found ${VERSIONS!!.versions.size} version(s)!")
}
