package me.lenjoy.thebestlauncher.data

import com.google.gson.JsonObject

data class MinecraftVersionData(
	val arguments: Arguments?,
	val assetIndex: AssetIndex,
	val downloads: Downloads,
	val javaVersion: JavaVersion,
	val libraries: List<Library>,
	val logging: Logging,
	val mainClass: String,
	val type: String,
	val minecraftArguments: String?
) {
	fun hasNatives(): Boolean = libraries.any { it.isNative() }

	fun getNativeLibraries(): List<Library> = libraries.filter { it.isNative() }

	data class Arguments(
		val game: List<*>,
		val jvm: List<*>
	)

	data class AssetIndex(
		val id: String,
		val url: String
	)

	data class Downloads(
		val client: Client
	) {
		data class Client(
			val url: String
		)
	}

	data class JavaVersion(
		val component: String,
		val majorVersion: Int
	) {
		init {
		    println("halo")
		}
	}

	data class Library(
		val downloads: Downloads,
		val name: String,
		val natives: JsonObject?,
		val rules: List<Rule>?,
	) {
		fun isNative(): Boolean = natives != null || rules != null

		data class Downloads(
			val artifact: Artifact?,
			val classifiers: JsonObject?
		) {
			data class Artifact(
				val path: String,
				val url: String,
			)
		}

		data class Rule(
			val action: String,
			val os: OS?
		) {
			data class OS(
				val name: String,
				val version: String?
			)
		}
	}

	data class Logging(
		val client: Client
	) {
		data class Client(
			val argument: String,
			val file: File
		) {
			data class File(
				val id: String,
				val url: String
			)
		}
	}
}
