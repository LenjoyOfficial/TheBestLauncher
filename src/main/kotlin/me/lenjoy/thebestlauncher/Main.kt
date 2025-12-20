package me.lenjoy.thebestlauncher

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import me.lenjoy.thebestlauncher.model.CurrentSession
import me.lenjoy.thebestlauncher.model.Features
import me.lenjoy.thebestlauncher.model.JarLibrary
import me.lenjoy.thebestlauncher.model.MinecraftVersion
import me.lenjoy.thebestlauncher.model.MinecraftVersionData
import me.lenjoy.thebestlauncher.model.fabric.FabricVersionData
import me.lenjoy.thebestlauncher.model.forge.ForgeVersionData
import me.lenjoy.thebestlauncher.model.forge.ForgeVersion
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
		listOf("amd64", "x86_64").contains(it) -> if (legacy) "64" else "x64"
		it == "aarch64" -> if (legacy) "64" else "arm64"
		else -> if (legacy) "32" else "x86"
	}
}

var SESSION: CurrentSession = CurrentSession()

val GSON: Gson = GsonBuilder().setPrettyPrinting().create()
val RUN_DIR = File("run")
val CACHE_DIR = File("cache")
val ASSETS_DIR = File(RUN_DIR, "assets")
val LOG_FILES_DIR = File(ASSETS_DIR, "log_files")
val LIBRARIES_DIR = File(RUN_DIR, "libraries")
val VERSIONS_DIR = File(RUN_DIR, "versions")
val NATIVES_DIR = File(RUN_DIR, "natives")

val FEATURES_FILE = File(RUN_DIR, "features.json")

val VERSIONS_URL: URL = URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json").toURL()
val ASSETS_URL_BASE: URL = URI.create("https://resources.download.minecraft.net/").toURL()

const val FABRIC_LOADER_URL_BASE: String = "https://meta.fabricmc.net/v2/versions/loader"
const val FABRIC_MAVEN_URL_BASE: String = "https://maven.fabricmc.net"

const val FORGE_VERSIONS_URL: String = "https://meta.prismlauncher.org/v1/net.minecraftforge"

val LEGACY_JVM_ARGS = listOf(
	$$"-Djava.library.path=${natives_directory}",
	$$"-Djna.tmpdir=${natives_directory}",
	$$"-Dio.netty.native.workdir=${natives_directory}",
	$$"-Dorg.lwjgl.system.SharedLibraryExtractPath=${natives_directory}",
	$$"-Dminecraft.launcher.brand=${launcher_name}",
	$$"-Dminecraft.launcher.version=${launcher_version}",
	$$"-Dminecraft.client.jar=${client_jar}",
	//"-Dos.name=Windows 10",
	//"-Dos.version=10.0",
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
var MC_MOD_LOADER: String? = null
var MC_VERSION_DATA: MinecraftVersionData? = null
var MC_PROFILE: StepFullJavaSession.FullJavaSession? = null
var MC_FEATURES: Features? = null
var MC_MAIN_CLASS: String? = null
var CLASSPATH: String = ""

var PROCESS: Process? = null

suspend fun main() {
	//Application.launch(App::class.java)

	println("Running $MC_OS $MC_OS_VERSION $MC_OS_ARCH (${System.getProperty("os.name")} ${System.getProperty("os.version")} ${System.getProperty("os.arch")})")
	println("Getting Minecraft version list...")

	val response1: JsonObject = httpRequestJson(VERSIONS_URL, JsonObject::class.java)
	val versions = if (response1.has("versions")) response1.getAsJsonArray("versions").map { GSON.fromJson(it.toString(), MinecraftVersion::class.java) } else return

	println("Found ${versions.size} versions!")

	// ----------------------------------------------------------
	// Select game version, mod loader
	// ----------------------------------------------------------

	print("Select a version: ")
	val input = readln()
	MC_VERSION = versions.firstOrNull { it.id == input }

	if (MC_VERSION == null) {
		println("Not a valid version!")
		return
	}

	RUN_DIR.mkdir()

	println("Getting version data for ${MC_VERSION!!.id}...")
	MC_VERSION_DATA = httpRequestJson(MC_VERSION!!.url, MinecraftVersionData::class.java)

	print("Select a mod loader (fabric, forge, Enter for none): ")
	MC_MOD_LOADER = readln().lowercase()

	if (!listOf("fabric", "forge", "").contains(MC_MOD_LOADER)) {
		println("Not a valid mod loader!")
		return
	}

	// ----------------------------------------------------------
	// 2. Download libraries
	// ----------------------------------------------------------

	val jvmArguments = mutableListOf<String>()
	var rawArgumentList = (MC_VERSION_DATA!!.arguments?.game ?: MC_VERSION_DATA!!.minecraftArguments!!.split(' ')).toMutableList()
	val libraries = mutableListOf<JarLibrary>()
	val downloadSemaphore = Semaphore(10) // Allow up to 10 concurrent downloads

	println("\nDownloading libraries...")
	val nativesList = mutableListOf<JarLibrary>()

	withContext(Dispatchers.IO) {
		val downloadJobs = MC_VERSION_DATA!!.libraries.map libraries@{ library ->
			async {
				downloadSemaphore.withPermit {
					if (checkIfCanDownload(library, nativesList) && library.downloads.artifact != null) {
						val librariesCopy = libraries.toList()

						val jarLibrary = JarLibrary.fromMavenFormat(library.name, library.downloads.artifact.path, library.downloads.artifact.url)
						downloadLibrary(jarLibrary)

						if (!librariesCopy.any { it.isSame(jarLibrary) }) {
							println("Adding ${library.name} to classpath...")

							libraries.add(jarLibrary)
						}
					} else
						println("Skipping ${library.name}...")
				}
			}
		}

		downloadJobs.awaitAll()
	}

	// ----------------------------------------------------------
	// Setup mod loader
	// ----------------------------------------------------------

	when (MC_MOD_LOADER) {
		"fabric" -> {
			val response2 = httpRequestJson(URI.create("$FABRIC_LOADER_URL_BASE/${MC_VERSION!!.id}/").toURL(), JsonArray::class.java)
			if (response2.isEmpty) {
				println("This Minecraft version is not supported by Fabric!")
				return
			}

			val fabricVersion = GSON.fromJson(response2[0].asJsonObject, FabricVersionData::class.java)
			println("Found Fabric Loader version ${fabricVersion.loader.version}!")

			libraries.add(downloadMavenDependency(fabricVersion.loader.maven, "$FABRIC_MAVEN_URL_BASE/", LIBRARIES_DIR, "Fabric Loader"))
			libraries.add(downloadMavenDependency(fabricVersion.intermediary.maven, "$FABRIC_MAVEN_URL_BASE/", LIBRARIES_DIR, "Intermediary"))

			// Download libraries
			fabricVersion.launcherMeta.libraries.let { it.client.toMutableSet().apply { addAll(it.common) } }.forEach { library ->
				val jarLibrary = downloadMavenDependency(library.name, library.url, LIBRARIES_DIR, library.name)

				if (!libraries.any { it.isSame(jarLibrary) }) // Minecraft already includes a different version so we shouldn't add it again
					libraries.add(jarLibrary)
			}

			MC_MAIN_CLASS = fabricVersion.launcherMeta.mainClass.client
		}
		"forge" -> {
			val response2 = httpRequestJson(URI.create(FORGE_VERSIONS_URL).toURL(), JsonObject::class.java)
			var forgeVersion: ForgeVersionData? = null

			if (response2.has("versions"))
				for (version in response2["versions"].asJsonArray.map { GSON.fromJson(it.toString(), ForgeVersion::class.java) }) {
					if (!version.requires.isEmpty() && MC_VERSION!!.id == version.requires[0].equals) {
						val forgeId = version.version

						forgeVersion = httpRequestJson(URI.create("$FORGE_VERSIONS_URL/$forgeId.json").toURL(), ForgeVersionData::class.java)
						break
					}
				}

			if (forgeVersion == null) {
				println("This Minecraft version is not supported by Forge!")
				return
			}

			var installerPath: String? = null

			withContext(Dispatchers.IO) {
				val forgeLibraries = forgeVersion.libraries.toMutableSet().apply { if (forgeVersion.mavenFiles != null) addAll(forgeVersion.mavenFiles) }

				val downloadJobs = forgeLibraries.map libraries@{ library ->
					async {
						downloadSemaphore.withPermit {
							val librariesCopy = libraries.toList()

							val jarLibrary = JarLibrary.fromMavenFormat(library.name)
							val url = library.getDownloadUrl(jarLibrary)
							val isInstaller = jarLibrary.pkg == "net.minecraftforge" && jarLibrary.name == "forge" && jarLibrary.classifier == "installer"

							jarLibrary.url = url
							downloadLibrary(jarLibrary)

							if (!isInstaller && !librariesCopy.any { it.isSame(jarLibrary) }) {
								println("Adding ${library.name} to classpath...")

								libraries.add(jarLibrary)
							}

							if (isInstaller)
								installerPath = jarLibrary.getFile(LIBRARIES_DIR).absolutePath
						}
					}
				}

				downloadJobs.awaitAll()
			}

			MC_MAIN_CLASS = forgeVersion.mainClass

			if (forgeVersion.minecraftArguments != null)
				rawArgumentList = forgeVersion.minecraftArguments.split(' ').toMutableList()

            forgeVersion.tweakers?.forEach {
                rawArgumentList.add("--tweakClass")
                rawArgumentList.add(it)
            }

			jvmArguments.add("-Dforgewrapper.librariesDir=${LIBRARIES_DIR.absolutePath}")
			jvmArguments.add("-Dforgewrapper.installer=$installerPath")
			jvmArguments.add("-Dforgewrapper.minecraft=${File(VERSIONS_DIR, "${MC_VERSION!!.id}.jar").absolutePath}")
		}
	}

	// ----------------------------------------------------------
	// 1. Download the client
	// ----------------------------------------------------------

	val clientUrl = URI.create(MC_VERSION_DATA!!.downloads.client.url).toURL()
	val clientFile = File(VERSIONS_DIR, "${MC_VERSION!!.id}.jar")

	if (!clientFile.exists()) {
		println("\nDownloading client...")

		clientFile.parentFile.mkdirs()
		clientUrl.openStream().use { clientFile.writeBytes(it.readBytes()) }

		println("\nDownloaded ${clientFile.name}")
	}

	// ----------------------------------------------------------
	// 3. Download assets
	// ----------------------------------------------------------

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

	// ----------------------------------------------------------
	// 4. Download logging configuration file
	// ----------------------------------------------------------

	val logFile = File(LOG_FILES_DIR, MC_VERSION_DATA!!.logging.client.file.id)
	val logArgument = MC_VERSION_DATA!!.logging.client.argument

	if (!logFile.exists()) {
		logFile.parentFile.mkdirs()
		logFile.writeBytes(URI.create(MC_VERSION_DATA!!.logging.client.file.url).toURL().openStream().use { it.readBytes() })
	}

	// ----------------------------------------------------------
	// 5. Authenticate the user
	// ----------------------------------------------------------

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

	// ----------------------------------------------------------
	// 6. Extract natives to natives folder
	// ----------------------------------------------------------

	println("\nExtracting natives...")
	NATIVES_DIR.mkdirs()
	nativesList.map { JarFile(it.getFile(LIBRARIES_DIR)) }.forEach {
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

	// ----------------------------------------------------------
	// 7. Read settings
	// ----------------------------------------------------------

	println("\nFetching settings...")
	if (!FEATURES_FILE.exists())
		FEATURES_FILE.writeText(GSON.toJson(DEFAULT_FEATURES))

	MC_FEATURES = GSON.fromJson(FEATURES_FILE.bufferedReader(), Features::class.java)
	println("Settings: $MC_FEATURES")

	// ----------------------------------------------------------
	// 8. Launch the game
	// ----------------------------------------------------------

	CLASSPATH = clientFile.absolutePath +
			File.pathSeparator + libraries.joinToString(File.pathSeparator) { it.getFile(LIBRARIES_DIR).absolutePath } +
			File.pathSeparator + nativesList.joinToString(File.pathSeparator) { it.getFile(LIBRARIES_DIR).absolutePath }

	jvmArguments.addAll(processArguments(MC_VERSION_DATA!!.arguments?.jvm ?: LEGACY_JVM_ARGS))
	val gameArguments = processArguments(rawArgumentList)

	println("\nJVM arguments: $jvmArguments")
	println("Game arguments: $gameArguments")
	println("Launching Minecraft...\n\n")

	if (MC_MAIN_CLASS == null)
		MC_MAIN_CLASS = MC_VERSION_DATA!!.mainClass

	// -- Windows:
	// C:\Program Files\Eclipse Adoptium\jre-8.0.472.8-hotspot\bin\javaw.exe
	// C:\Program Files\Eclipse Adoptium\jdk-21.0.9.10-hotspot\bin\javaw.exe
	// java
	// -- MacOS:
	// java
	// /Users/dkleonard/Library/Java/JavaVirtualMachines/azul-1.8.0_472/Contents/Home/bin/java
	// -- Linux:
	// /usr/lib/jvm/java-8-openjdk/jre/bin/java
	val arguments: List<String> = mutableListOf("/Users/dkleonard/Library/Java/JavaVirtualMachines/azul-1.8.0_472/Contents/Home/bin/java").also {
		it.addAll(listOf(
			"-Xms4G",
			"-Xmx4G",

			// java 8
			"-XX:+UseG1GC",

			// java 21
			/*"-XX:+UseZGC",
			"-XX:+ZGenerational",*/

			// java 25
			/*"-XX:+UseZGC",
			"-XX:+UseCompactObjectHeaders"*/
		))
		it.addAll(jvmArguments)
		//it.add(replaceArguments(logArgument)) // output will look weird
		it.add(MC_MAIN_CLASS!!)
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

fun downloadMavenDependency(maven: String, baseUrl: String, directory: File, name: String): JarLibrary {
	val split = maven.split(':')
	var path = "${split[0].replace('.', '/')}/${split.takeLast(split.size - 1).joinToString("/")}/"

	// check for classifier
	path += if (split.size > 3) "${split[1]}-${split[2]}-${split[3]}.jar" else "${split[1]}-${split[2]}.jar"

	val file = File(LIBRARIES_DIR, path).apply { parentFile.mkdirs() }

	if (!file.exists()) {
		val url = URI.create("${baseUrl}$path").toURL()

		println("Downloading $name...")
		url.openStream().use { file.writeBytes(it.readBytes()) }
	}

	return JarLibrary.fromMavenFormat(maven, path)
}

val archPattern = Regex(".*-\\w+-(.*)$")

fun checkIfCanDownload(library: MinecraftVersionData.Library, nativesList: MutableList<JarLibrary>): Boolean {
	if (!library.isNative())
		return true

	// New versions
	if (library.rules != null) {
		var allowed = false
		//val architecture = archPattern.find(library.name)?.groups[1]?.value ?: "x64"

		library.rules.forEach {
			if (it.os != null) {
				if (it.os.name == MC_OS /*&& architecture == MC_OS_ARCH*/ && (it.os.version == null || Regex(it.os.version).matches(MC_OS_VERSION))) {
					allowed = it.action == "allow"

					if (allowed && library.natives == null) {
						println("Adding ${library.name} to classpath...")
						nativesList.add(JarLibrary.fromMavenFormat(library.name, library.downloads.artifact!!.path))
					}
				}
			} else
				allowed = it.action == "allow"
		}
		if (!allowed)
			return false
	}

	// Old versions
	if (library.natives != null) {
		if (!library.natives.keySet().contains(MC_OS))
			return false

		val classifier = library.natives.get(MC_OS).asString.replace($$"${arch}", MC_OS_ARCH_LEGACY)
		val nativeJson = library.downloads.classifiers!!.getAsJsonObject(classifier)
		val path = nativeJson.get("path").asString
		val jarLibrary = JarLibrary.nativeFromMavenFormat(library.name, classifier, path, nativeJson.get("url").asString)

		downloadLibrary(jarLibrary, MC_OS)

		println("Adding ${library.name} to classpath...")
		nativesList.add(jarLibrary)
		return true
	}

	return true
}

fun downloadLibrary(library: JarLibrary, native: String = "") {
	val libraryFile = library.getFile(LIBRARIES_DIR)
	val suffix = if (native.isEmpty()) "" else "-$native"

	if (!libraryFile.exists()) {
		println("Downloading ${library.name}$suffix...")

		libraryFile.parentFile.mkdirs()
		URI.create(library.url).toURL().openStream().use { libraryFile.writeBytes(it.readBytes()) }
	}
}

@Suppress("UNCHECKED_CAST")
fun processArguments(arguments: List<*>): MutableList<String> =
	mutableListOf<String>().also { list ->
		arguments.forEach {
			if (it is String)
				list.add(replaceArguments(it))

			else if (it is Map<*, *>)
				list.addAll(checkArgumentRule(it as Map<String, *>).map { e -> replaceArguments(e) })
		}
	}

@Suppress("UNCHECKED_CAST")
fun checkArgumentRule(rule: Map<String, *>): List<String> {
	val arguments: List<String> = rule["value"].let { if (it is List<*>) it as List<String> else listOf(it as String) }

	(rule["rules"] as? List<Map<String, *>>)?.forEach {
		val action = it["action"] as String
        val os = it["os"] as? Map<String, String>
        val features = it["features"] as? Map<String, Boolean>

		if (os != null) {
			val version = os["version"]
			val arch = os["arch"]

			if (os["name"] == MC_OS
					&& (version == null || Regex(version).matches(MC_OS_VERSION))
					&& (arch == null || arch == MC_OS_ARCH))
				return if (action == "allow") arguments else listOf()

		} else features?.entries?.forEach { (key, value) ->
            if (value == MC_FEATURES!!.getFeatureList()[key])
                return if (action == "allow") arguments else listOf()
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