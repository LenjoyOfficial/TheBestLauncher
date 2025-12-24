package me.lenjoy.thebestlauncher.model

import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import me.lenjoy.thebestlauncher.*
import me.lenjoy.thebestlauncher.data.MinecraftVersionData
import me.lenjoy.thebestlauncher.instance.Instance
import me.lenjoy.thebestlauncher.util.Arguments
import me.lenjoy.thebestlauncher.util.Requests
import net.lenni0451.commons.httpclient.HttpClient
import net.raphimc.minecraftauth.MinecraftAuth
import net.raphimc.minecraftauth.step.java.session.StepFullJavaSession
import net.raphimc.minecraftauth.step.msa.StepMsaDeviceCode.MsaDeviceCode
import net.raphimc.minecraftauth.step.msa.StepMsaDeviceCode.MsaDeviceCodeCallback
import java.io.File
import java.net.URI
import java.util.*
import java.util.jar.JarFile

class CurrentSession(val instance: Instance) {

	private val mcVersionData: MinecraftVersionData
	private val downloadSemaphore = Semaphore(10) // Allow up to 10 concurrent downloads

    val libraries: MutableList<JarLibrary> = mutableListOf()
    val jvmArguments: MutableList<String> = mutableListOf()
    val launchArguments: MutableList<String> = mutableListOf()

	var clientJar: File? = null
	var mcProfile: StepFullJavaSession.FullJavaSession? = null
	var mcMainClass: String? = null
	var classpath: String = ""

	var process: Process? = null

	init {
		println("Getting version data for ${instance.minecraftVersion.id}...")
		mcVersionData = Requests.httpRequestJson(instance.minecraftVersion.url, MinecraftVersionData::class.java)
	}

	// -----------------------------------------------------------------------------------
	// Lifecycle
	// -----------------------------------------------------------------------------------

	suspend fun setupMinecraftLibraries() {
		withContext(Dispatchers.IO) {
			mcVersionData.libraries.map libraries@{ library ->
				async {
					downloadSemaphore.withPermit {
						val librariesCopy = libraries.toList()
						val toDownload = collectLibrariesToDownload(library)

						if (toDownload.isNotEmpty()) {
							toDownload.forEach {
								downloadLibrary(it, if (it.isNative) OS.os else "")

								if (!isLibraryOnClasspath(it, librariesCopy)) {
									println("Adding ${library.name} to classpath...")

									libraries.add(it)
								}
							}

						} else
							println("Skipping ${library.name}...")
					}
				}
			}.awaitAll()
		}
	}

	fun collectLibrariesToDownload(library: MinecraftVersionData.Library): List<JarLibrary> {
		val list: MutableList<JarLibrary> = mutableListOf()

		// Main artifact
		if (library.downloads.artifact != null && library.rules == null)
			list.add(JarLibrary.fromMavenFormat(library.name, library.downloads.artifact.path, library.downloads.artifact.url))

		// Natives on new versions
		if (library.rules != null) {
			var allowed = false

			library.rules.forEach {
				if (it.os != null) {
					if (it.os.name == OS.os && (it.os.version == null || Regex(it.os.version).matches(OS.osVersion))) {
						allowed = it.action == "allow"

						if (allowed && library.natives == null)
							list.add(JarLibrary.fromMavenFormat(library.name, library.downloads.artifact!!.path, library.downloads.artifact.url, true))
					}

				} else
					allowed = !allowed && it.action == "allow" // Don't change to false when it is already true
			}

			if (!allowed)
				return emptyList()
		}

		// Natives on old versions
		if (library.natives != null) {
			if (!library.natives.keySet().contains(OS.os))
				return emptyList()

			val classifier = library.natives.get(OS.os).asString.replace($$"${arch}", OS.osArchLegacy)
			val nativeJson = library.downloads.classifiers!!.getAsJsonObject(classifier)
			val path = nativeJson.get("path").asString

			list.add(JarLibrary.nativeFromMavenFormat(library.name, classifier, path, nativeJson.get("url").asString))
		}

		return list
	}

	suspend fun setupModLoader() {
		if (instance.modLoader == null)
			return

		instance.modLoader.downloadData(this)
		val modLibraries = instance.modLoader.getAllLibraries()

		withContext(Dispatchers.IO) {
			modLibraries.map libraries@{ library ->
				async {
					downloadSemaphore.withPermit {
						val librariesCopy = libraries.toList()
						downloadLibrary(library)

						if (instance.modLoader.shouldAddLibrary(library) && !isLibraryOnClasspath(library, librariesCopy)) {
							println("Adding ${library.toMavenFormat()} to classpath...")

							libraries.add(library)
						}
					}
				}
			}.awaitAll()
		}

		jvmArguments.addAll(instance.modLoader.getJVMArguments())
		launchArguments.addAll(instance.modLoader.getLaunchArguments())
		mcMainClass = instance.modLoader.getMainClass()
	}

	fun isLibraryOnClasspath(jarLibrary: JarLibrary, list: List<JarLibrary>) = list.any { it.isSame(jarLibrary) }

	fun downloadLibrary(library: JarLibrary, native: String = "") {
		val libraryFile = library.getFile(LIBRARIES_DIR)
		val suffix = if (native.isEmpty()) "" else "-$native"

		if (library.url != null && !libraryFile.exists()) {
			println("Downloading ${library.toMavenFormat()}$suffix...")

			libraryFile.parentFile.mkdirs()
			URI.create(library.url).toURL().openStream().use { libraryFile.writeBytes(it.readBytes()) }
		}
	}

	fun downloadClient(): Boolean {
		val clientUrl = URI.create(mcVersionData.downloads.client.url).toURL()
		clientJar = File(VERSIONS_DIR, "${instance.minecraftVersion.id}.jar")

		if (!clientJar!!.exists()) {
			clientJar!!.parentFile.mkdirs()

            try {
                clientUrl.openStream().use { clientJar!!.writeBytes(it.readBytes()) }
            } catch (e: Exception) {
				println("Error while downloading client jar: ${e.message}")
				e.printStackTrace()
				return false
            }

            println("Downloaded ${clientJar!!.name}!")

		} else
			println("Found ${clientJar!!.name}!")

		return true
	}

	suspend fun downloadAssets() {
		val assetsResponse = Requests.httpRequestJson(URI.create(mcVersionData.assetIndex.url).toURL(), JsonObject::class.java)

		File(ASSETS_DIR, "indexes/${mcVersionData.assetIndex.id}.json").let {
			it.parentFile.mkdirs()
			it.writeText(GSON.toJson(assetsResponse))
		}

		withContext(Dispatchers.IO) {
			assetsResponse.getAsJsonObject("objects").entrySet().map { (path, json) ->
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
			}.awaitAll()
		}
	}

	fun setupLogging() {
		val logFile = File(LOG_FILES_DIR, mcVersionData.logging.client.file.id)
		val logArgument = mcVersionData.logging.client.argument

		if (!logFile.exists()) {
			logFile.parentFile.mkdirs()
			logFile.writeBytes(URI.create(mcVersionData.logging.client.file.url).toURL().openStream().use { it.readBytes() })
		}
	}

	fun authenticateProfile(): Boolean {
		val profileFile = File(ROOT_DIR, "profile.json")
		val httpClient: HttpClient? = MinecraftAuth.createHttpClient()

		if (profileFile.exists()) {
			mcProfile = MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.fromJson(GSON.fromJson(profileFile.bufferedReader(), JsonObject::class.java))

			if (mcProfile!!.isExpiredOrOutdated) {
				println("Session expired, refreshing account token...")

                try {
                    mcProfile = MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.refresh(httpClient, mcProfile)
                } catch (e: Exception) {
					println("Error while refreshing account token: ${e.message}")
					e.printStackTrace()
					return false
                }

                profileFile.writeText(GSON.toJson(MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.toJson(mcProfile)))
			}

		} else {
			mcProfile = MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.getFromInput(httpClient, MsaDeviceCodeCallback { msaDeviceCode: MsaDeviceCode? ->
				// There is also a method to generate a direct URL without needing the user to enter a code
				println("Go to " + msaDeviceCode!!.directVerificationUri)
			})

			profileFile.writeText(GSON.toJson(MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.toJson(mcProfile)))
		}

		println("Authenticated with username ${mcProfile!!.mcProfile.name}!")
		return true
	}

	fun extractNatives() {
		instance.nativesDir.mkdirs()

		libraries.filter { it.isNative }.map { JarFile(it.getFile(LIBRARIES_DIR)) }.forEach {
			it.use { jar ->
				val entries = jar.entries()

				while (entries.hasMoreElements()) {
					val entry = entries.nextElement()
					val name = entry.name

					if (entry.isDirectory || name.startsWith("META-INF/", ignoreCase = true))
						continue

					val destFile = File(instance.nativesDir, entry.name.split("/").last())

					if (!destFile.exists())
						jar.getInputStream(entry).use { input -> destFile.writeBytes(input.readBytes()) }
				}
			}
		}
	}

	fun setupArguments() {
		classpath = clientJar!!.absolutePath +
				File.pathSeparator + libraries.joinToString(File.pathSeparator) { it.getFile(LIBRARIES_DIR).absolutePath }

		for (i in 0 until jvmArguments.size)
			jvmArguments[i] = replaceVariables(jvmArguments[i])

		jvmArguments.addAll(processArguments(mcVersionData.arguments?.jvm ?: Arguments.LEGACY_JVM_ARGUMENTS))
		jvmArguments.addAll(processArguments(instance.jvmArguments))

		if (launchArguments.isEmpty())
			launchArguments.addAll(processArguments(mcVersionData.arguments?.game ?: mcVersionData.minecraftArguments!!.split(' ')))
		else
			for (i in 0 until launchArguments.size)
				launchArguments[i] = replaceVariables(launchArguments[i])

		launchArguments.addAll(processArguments(instance.launchArguments))
	}

	suspend fun runInstance() {
		println("\nJVM arguments: $jvmArguments")
		println("\nGame arguments: $launchArguments\n")

		if (mcMainClass == null)
			mcMainClass = mcVersionData.mainClass

		// -- Windows:
		// C:\Program Files\Eclipse Adoptium\jre-8.0.472.8-hotspot\bin\javaw.exe
		// C:\Program Files\Eclipse Adoptium\jdk-21.0.9.10-hotspot\bin\javaw.exe
		// java
		// -- MacOS:
		// java
		// /Users/dkleonard/Library/Java/JavaVirtualMachines/azul-1.8.0_472/Contents/Home/bin/java
		// /opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home/bin/java
		// -- Linux:
		// /usr/lib/jvm/java-8-openjdk/jre/bin/java
		val executable = "/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home/bin/java"
		val commandLine: List<String> = mutableListOf(executable).also {
			it.addAll(listOf(
				"-Xms4G",
				"-Xmx4G",

				// java 8
//				"-XX:+UseG1GC",

				// java 21
				/*"-XX:+UseZGC",
                "-XX:+ZGenerational",*/
			))
			it.addAll(jvmArguments)
			//it.add(replaceArguments(logArgument)) // output will look weird
			it.add(mcMainClass!!)
			it.addAll(launchArguments)
		}

		withContext(Dispatchers.IO) {
			process = ProcessBuilder(commandLine).directory(instance.directory).redirectErrorStream(true).start()
			val outputThread = Thread { process!!.inputStream.bufferedReader().forEachLine(::println) }.apply { start() }

			process!!.waitFor()
			println("Process finished with exit code: ${process!!.exitValue()}")

			outputThread.join()
			process!!.destroy()
		}

		instance.nativesDir.listFiles().forEach { it.delete() }
	}

	// -----------------------------------------------------------------------------------
	// Arguments
	// -----------------------------------------------------------------------------------

	@Suppress("UNCHECKED_CAST")
	fun processArguments(arguments: List<*>): MutableList<String> =
		mutableListOf<String>().also { list ->
			arguments.forEach {
				if (it is String)
					list.add(replaceVariables(it))

				else if (it is Map<*, *>)
					list.addAll(checkArgumentRule(it as Map<String, *>).map { e -> replaceVariables(e) })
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

				if (os["name"] == OS.os
						&& (version == null || Regex(version).matches(OS.osVersion))
						&& (arch == null || arch == OS.osArch))
					return if (action == "allow") arguments else listOf()

			} else
				features?.entries?.forEach { (key, value) ->
					if (value == instance.features.getFeatureList()[key])
						return if (action == "allow") arguments else listOf()
				}
		}

		return listOf()
	}

	fun replaceVariables(argument: String): String {
		var finalArgument = argument
			.replace($$"${version_name}", instance.minecraftVersion.id)
			.replace($$"${assets_index_name}", mcVersionData.assetIndex.id)
			.replace($$"${version_type}", mcVersionData.type)
			.replace($$"${classpath}", classpath)

			.replace($$"${client_jar}", File(VERSIONS_DIR, "${instance.minecraftVersion.id}.jar").absolutePath)
			.replace($$"${game_directory}", instance.directory.absolutePath)
			.replace($$"${libraries_root}", LIBRARIES_DIR.absolutePath)
			.replace($$"${assets_root}", ASSETS_DIR.absolutePath)
			.replace($$"${natives_directory}", instance.nativesDir.absolutePath)
			.replace($$"${path}", File(LOG_FILES_DIR, mcVersionData.logging.client.file.id).absolutePath)

			.replace($$"${resolution_width}", instance.features.resolutionWidth.toString())
			.replace($$"${resolution_height}", instance.features.resolutionHeight.toString())
			.replace($$"${quickPlayPath}", instance.features.quickPlayPath ?: "")
			.replace($$"${quickPlaySingleplayer}", instance.features.quickPlayWorld ?: "")
			.replace($$"${quickPlayMultiplayer}", instance.features.quickPlayServer ?: "")
			.replace($$"${quickPlayRealms}", instance.features.quickPlayRealm ?: "")

			.replace($$"${clientid}", UUID.randomUUID().toString())
			.replace($$"${auth_xuid}", "00000")
			.replace($$"${launcher_name}", "BestLauncher")
			.replace($$"${launcher_version}", "0.1")
			.replace($$"${user_type}", "msa")
			.replace($$"${user_properties}", "{}")

		if (mcProfile != null)
			finalArgument = finalArgument
				.replace($$"${auth_player_name}", mcProfile!!.mcProfile.name)
				.replace($$"${auth_uuid}", mcProfile!!.mcProfile.id.toString())
				.replace($$"${auth_access_token}", mcProfile!!.mcProfile.mcToken.accessToken)

        return finalArgument
    }
}