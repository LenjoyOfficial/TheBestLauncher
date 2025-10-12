package me.lenjoy.thebestlauncher

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import me.lenjoy.thebestlauncher.model.Features
import me.lenjoy.thebestlauncher.model.MinecraftVersion
import me.lenjoy.thebestlauncher.model.VersionData
import net.lenni0451.commons.httpclient.HttpClient
import net.raphimc.minecraftauth.MinecraftAuth
import net.raphimc.minecraftauth.step.java.session.StepFullJavaSession
import net.raphimc.minecraftauth.step.msa.StepMsaDeviceCode.MsaDeviceCode
import net.raphimc.minecraftauth.step.msa.StepMsaDeviceCode.MsaDeviceCodeCallback
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.UUID
import java.util.jar.JarFile
import kotlin.collections.forEach

val MC_OS: String = getOperatingSystem()
val MC_OS_VERSION: String = System.getProperty("os.version")
val MC_OS_ARCH: String = getOSArchitecture()
val MC_OS_ARCH_LEGACY: String = getOSArchitecture(true)

fun getOperatingSystem(): String = System.getProperty("os.name").let {
	when {
		it.contains("Windows", ignoreCase = true) -> "windows"
		it.contains("Mac", ignoreCase = true) -> "osx"
		it.contains("nix") || it.contains("nux") || it.contains("aix") -> "linux"
		else -> "unknown" // Handle other operating systems or provide a default
	}
}

fun getOSArchitecture(legacy: Boolean = false): String = System.getProperty("os.arch").let {
	when {
		listOf("amd64", "x86_64", "aarch64").contains(it) -> if (legacy) "64" else "x64"
		else -> if (legacy) "32" else "x86"
	}
}

val GSON: Gson = GsonBuilder().setPrettyPrinting().create()
val CACHE_DIR = File("cache")
val RUN_DIR = File("run")
val ASSETS_DIR = File(RUN_DIR, "assets")
val LOG_FILES_DIR = File(ASSETS_DIR, "log_files")
val LIBRARIES_DIR = File(RUN_DIR, "libraries")
val VERSIONS_DIR = File(RUN_DIR, "versions")
val NATIVES_DIR = File(RUN_DIR, "natives")

val FEATURES_FILE = File(RUN_DIR, "features.json")

val VERSIONS_URL: URL = URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json").toURL()
val ASSETS_URL_BASE: URL = URI.create("https://resources.download.minecraft.net/").toURL()

val LEGACY_JVM_ARGS = listOf(
	$$"-Djava.library.path=${natives_directory}",
	$$"-Djna.tmpdir=${natives_directory}",
	$$"-Dio.netty.native.workdir=${natives_directory}",
	$$"-Dorg.lwjgl.system.SharedLibraryExtractPath=${natives_directory}",
	$$"-Dminecraft.launcher.brand=${launcher_name}",
	$$"-Dminecraft.launcher.version=${launcher_version}",
	$$"-Dminecraft.client.jar=${client_jar}",
	"-Dos.name=Windows 10",
	"-Dos.version=10.0",
	"-cp",
	$$"${classpath}"
)

val DEFAULT_FEATURES = Features(
	isDemoUser = false,
	hasCustomResolution = false,
	resolutionWidth = 0,
	resolutionHeight = 0,
	hasQuickPlaySupport = false,
	quickPlayPath = null,
	isQuickPlaySingleplayer = false,
	quickPlayWorld = null,
	isQuickPlayMultiplayer = false,
	quickPlayServer = null,
	isQuickPlayRealm = false,
	quickPlayRealm = null
)

var MC_VERSION: MinecraftVersion? = null
var MC_VERSION_DATA: VersionData? = null
var MC_PROFILE: StepFullJavaSession.FullJavaSession? = null
var MC_FEATURES: Features? = null
var CLASSPATH: String = ""

var PROCESS: Process? = null

suspend fun main() {
	//Application.launch(App::class.java)

	println("Getting Minecraft version list...")

	val response = httpRequestJson(VERSIONS_URL, JsonObject::class.java)
	val versions = response.getAsJsonArray("versions").map { GSON.fromJson(it.toString(), MinecraftVersion::class.java) }

	println("Found ${versions.size} versions!")
	print("Select a version: ")
	val input = readln()
	MC_VERSION = versions.firstOrNull { it.id == input }

	if (MC_VERSION == null) {
		println("Not a valid version!")
		return
	}

	RUN_DIR.mkdir()
	CACHE_DIR.mkdir()

	println("Getting version data for ${MC_VERSION!!.id}...")

	val versionDataCache = File(CACHE_DIR, "${MC_VERSION!!.id}.json")

	if (versionDataCache.exists())
		MC_VERSION_DATA = GSON.fromJson(versionDataCache.bufferedReader(), VersionData::class.java)
	else {
		MC_VERSION_DATA = httpRequestJson(MC_VERSION!!.url, VersionData::class.java)
		versionDataCache.writeText(GSON.toJson(MC_VERSION_DATA))
	}

	// 1. Download the client

	println("\nDownloading client...")
	val clientUrl = URI.create(MC_VERSION_DATA!!.downloads.client.url).toURL()
	val clientFile = File(VERSIONS_DIR, "${MC_VERSION!!.id}.jar")

	if (!clientFile.exists()) {
		clientFile.parentFile.mkdirs()
		clientUrl.openStream().use { clientFile.writeBytes(it.readBytes()) }
	}

	val downloadSemaphore = Semaphore(10) // Allow up to 10 concurrent downloads

	// 2. Download libraries

	println("\nDownloading libraries...")
	val nativesList = mutableListOf<File>()

	withContext(Dispatchers.IO) {
		val downloadJobs = MC_VERSION_DATA!!.libraries.map libraries@{ library ->
			async {
				downloadSemaphore.withPermit {
					if (checkIfCanDownload(library, nativesList) && library.downloads.artifact != null)
						downloadLibrary(library, library.downloads.artifact.path, URI.create(library.downloads.artifact.url).toURL())
					else
						println("Skipping ${library.name}...")
				}
			}
		}

		downloadJobs.awaitAll()
	}

	// 3. Download assets

	println("\nDownloading assets...")
	val assetsResponse = httpRequestJson(URI.create(MC_VERSION_DATA!!.assetIndex.url).toURL(), JsonObject::class.java)

	File(ASSETS_DIR, "indexes/${MC_VERSION_DATA!!.assetIndex.id}.json").let {
		it.parentFile.mkdirs()
		it.writeText(GSON.toJson(assetsResponse))
	}

	withContext(Dispatchers.IO) {
		val downloadJobs = assetsResponse.getAsJsonObject("objects").entrySet().map { (path, json) ->
			async {
				downloadSemaphore.withPermit {
					val hash = json.asJsonObject.get("hash").asString
					val assetFile = File(ASSETS_DIR, "objects/${hash.take(2)}/$hash")

					if (!assetFile.exists()) {
						println("Downloading $path...")
						val assetUrl = URI.create("$ASSETS_URL_BASE/${hash.take(2)}/$hash").toURL()

						assetFile.parentFile.mkdirs()
						assetUrl.openStream().use { assetFile.writeBytes(it.readBytes()) }
						println("Downloaded $path")
					}
				}
			}
		}

		downloadJobs.awaitAll()
	}

	// 4. Download logging configuration file

	val logFile = File(LOG_FILES_DIR, MC_VERSION_DATA!!.logging.client.file.id)
	val logArgument = MC_VERSION_DATA!!.logging.client.argument

	if (!logFile.exists()) {
		logFile.parentFile.mkdirs()
		logFile.writeBytes(URI.create(MC_VERSION_DATA!!.logging.client.file.url).toURL().openStream().use { it.readBytes() })
	}

	// 5. Authenticate the user

	println("\nAuthenticating the user...")
	val profileFile = File("run/profile.json")
	val httpClient: HttpClient? = MinecraftAuth.createHttpClient()

	if (profileFile.exists()) {
		MC_PROFILE = MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.fromJson(GSON.fromJson(profileFile.bufferedReader(), JsonObject::class.java))

		if (MC_PROFILE!!.isExpiredOrOutdated) {
			println("Session expired, refreshing account token...")

			MC_PROFILE = MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.refresh(httpClient, MC_PROFILE)
			profileFile.writeText(GSON.toJson(MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.toJson(MC_PROFILE)))
		}

	} else {
		MC_PROFILE = MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.getFromInput(httpClient, MsaDeviceCodeCallback { msaDeviceCode: MsaDeviceCode? ->
			// There is also a method to generate a direct URL without needing the user to enter a code
			println("Go to " + msaDeviceCode!!.directVerificationUri)
		})

		profileFile.writeText(GSON.toJson(MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.toJson(MC_PROFILE)))
	}

	println("Authenticated with username ${MC_PROFILE!!.mcProfile.name}!")
	//println("Access token: " + session.mcProfile.mcToken.accessToken)

	// 6. Extract natives to natives folder

	println("\nExtracting natives...")
	NATIVES_DIR.mkdirs()
	nativesList.map { JarFile(it) }.forEach {
		it.use { jar ->
			val entries = jar.entries()

			while (entries.hasMoreElements()) {
				val entry = entries.nextElement()
				val name = entry.name

				if (entry.isDirectory || name.startsWith("META-INF/", ignoreCase = true))
					continue

				val destFile = File(NATIVES_DIR, entry.name.split("/").last())

				if (!destFile.exists())
					jar.getInputStream(entry).use { input -> destFile.writeBytes(input.readBytes()) }
			}
		}
	}

	// 7. Read settings

	println("\nFetching settings...")
	if (!FEATURES_FILE.exists())
		FEATURES_FILE.writeText(GSON.toJson(DEFAULT_FEATURES))

	MC_FEATURES = GSON.fromJson(FEATURES_FILE.bufferedReader(), Features::class.java)
	println("Settings: $MC_FEATURES")

	// 8. Launch the game

	CLASSPATH = clientFile.absolutePath +
			File.pathSeparator + MC_VERSION_DATA!!.libraries.filter { it.downloads.artifact != null }.joinToString(File.pathSeparator) { File(LIBRARIES_DIR, it.downloads.artifact!!.path).absolutePath } +
			File.pathSeparator + nativesList.joinToString(File.pathSeparator) { it.absolutePath }

	val jvmArguments = processArguments(MC_VERSION_DATA!!.arguments?.jvm ?: LEGACY_JVM_ARGS)
	val gameArguments = processArguments(MC_VERSION_DATA!!.arguments?.game ?: MC_VERSION_DATA!!.minecraftArguments!!.split(' '))

	//println("\nJVM arguments: $jvmArguments")
	//println("Game arguments: $gameArguments")
	println("Launching Minecraft...\n\n")

	val mainClass = MC_VERSION_DATA!!.mainClass

	// C:\Program Files\Java\jre-8.0-hotspot\bin\javaw.exe
	// C:\Program Files\Java\jdk-17.0-hotspot\bin\javaw.exe
	// java
	val arguments: List<String> = mutableListOf("java").also {
		it.addAll(jvmArguments)
		//it.add(replaceArguments(logArgument)) // output will look weird
		it.add(mainClass)
		it.addAll(gameArguments)
	}

	PROCESS = ProcessBuilder(arguments).directory(RUN_DIR).redirectErrorStream(true).start()
	val outputThread = Thread { PROCESS!!.inputStream.bufferedReader().forEachLine(::println) }.apply { start() }

	PROCESS!!.waitFor()
	println("Process finished with exit code: ${PROCESS!!.exitValue()}")

	outputThread.join()
	PROCESS!!.destroy()

	NATIVES_DIR.listFiles().forEach { it.delete() }
}

fun <T> httpRequestJson(url: URL, clazz: Class<T>): T {
	val connection = url.openConnection() as HttpURLConnection
	val response = connection.inputStream.use { GSON.fromJson(it.bufferedReader(), clazz) }

	connection.disconnect()
	return response
}

fun checkIfCanDownload(library: VersionData.Library, nativesList: MutableList<File>): Boolean {
	if (!library.isNative())
		return true

	if (library.rules != null) {
		var allowed = false

		library.rules.forEach {
			if (it.os != null) {
				if (it.os.name == MC_OS && (it.os.version == null || Regex(it.os.version).matches(MC_OS_VERSION)) && it.action == "allow") {
					allowed = true

					if (library.natives == null)
						nativesList.add(File(LIBRARIES_DIR, library.downloads.artifact!!.path))
				}
			} else
				allowed = it.action == "allow"
		}
		if (!allowed)
			return false
	}

	if (library.natives != null) {
		if (!library.natives.keySet().contains(MC_OS))
			return false

		val classifier = library.downloads.classifiers!!.getAsJsonObject(library.natives.get(MC_OS).asString.replace($$"${arch}", MC_OS_ARCH_LEGACY))
		val path = classifier.get("path").asString

		downloadLibrary(library, path, URI.create(classifier.get("url").asString).toURL(), MC_OS)
		nativesList.add(File(LIBRARIES_DIR, path))
		return true
	}

	return true
}

fun downloadLibrary(library: VersionData.Library, path: String, url: URL, native: String = "") {
	val libraryFile = File(LIBRARIES_DIR, path)
	val suffix = if (native.isEmpty()) "" else "-$native"

	if (!libraryFile.exists()) {
		println("Downloading ${library.name}$suffix...")
		libraryFile.parentFile.mkdirs()
		url.openStream().use { libraryFile.writeBytes(it.readBytes()) }
	}
}

fun processArguments(arguments: List<*>): List<String> =
	mutableListOf<String>().also { list ->
		arguments.forEach {
			if (it is String)
				list.add(replaceArguments(it))

			else if (it is JsonObject)
				list.addAll(checkArgumentRule(it).map { e -> replaceArguments(e) })
		}
	}

fun checkArgumentRule(rule: JsonObject): List<String> {
	val arguments: List<String> = rule.get("value").let { if (it.isJsonArray) it.asJsonArray.asList().map { e -> e.asString } else listOf(it.asString) }

	rule.getAsJsonArray("rules")?.map { it as JsonObject }?.forEach {
		val action = it.get("action")?.asString

		if (it.has("os")) {
			val version = it.getAsJsonObject("os").get("version")
			val arch = it.getAsJsonObject("os").get("arch")

			if (it.getAsJsonObject("os").get("name").asString != MC_OS
					&& (version == null || Regex(version.asString).matches(MC_OS_VERSION))
					&& (arch == null || arch.asString == MC_OS_ARCH))
				return if (action == "allow") arguments else listOf()

		} else if (it.has("features")) {
			it.getAsJsonObject("features").entrySet().forEach { (key, value) ->
				if (value.asBoolean == MC_FEATURES!!.getFeatureList()[key])
					return if (action == "allow") arguments else listOf()
			}
		}
	}

	return listOf()
}

fun replaceArguments(argument: String): String = argument
	.replace($$"${auth_player_name}", MC_PROFILE!!.mcProfile.name)
	.replace($$"${version_name}", MC_VERSION!!.id)
	.replace($$"${client_jar}", File(VERSIONS_DIR, "${MC_VERSION!!.id}.jar").absolutePath)
	.replace($$"${game_directory}", RUN_DIR.absolutePath)
	.replace($$"${assets_root}", ASSETS_DIR.absolutePath)
	.replace($$"${assets_index_name}", MC_VERSION_DATA!!.assetIndex.id)
	.replace($$"${auth_uuid}", MC_PROFILE!!.mcProfile.id.toString())
	.replace($$"${auth_access_token}", MC_PROFILE!!.mcProfile.mcToken.accessToken)
	.replace($$"${clientid}", UUID.randomUUID().toString())
	.replace($$"${auth_xuid}", "00000")
	.replace($$"${version_type}", MC_VERSION_DATA!!.type)
	.replace($$"${natives_directory}", NATIVES_DIR.absolutePath)
	.replace($$"${launcher_name}", "BestLauncher")
	.replace($$"${launcher_version}", "0.1")
	.replace($$"${classpath}", CLASSPATH)
	.replace($$"${user_type}", "msa")
	.replace($$"${user_properties}", "{}")
	.replace($$"${path}", File(LOG_FILES_DIR, MC_VERSION_DATA!!.logging.client.file.id).absolutePath)
	.replace($$"${resolution_width}", MC_FEATURES!!.resolutionWidth.toString())
	.replace($$"${resolution_height}", MC_FEATURES!!.resolutionHeight.toString())
	.replace($$"${quickPlayPath}", MC_FEATURES!!.quickPlayPath ?: "")
	.replace($$"${quickPlaySingleplayer}", MC_FEATURES!!.quickPlayWorld ?: "")
	.replace($$"${quickPlayMultiplayer}", MC_FEATURES!!.quickPlayServer ?: "")
	.replace($$"${quickPlayRealms}", MC_FEATURES!!.quickPlayRealm ?: "")