package me.lenjoy.thebestlauncher.model.fabric

import com.google.gson.annotations.SerializedName

data class FabricVersionData(
	val loader: Loader,
	val intermediary: Intermediary,
	val launcherMeta: LauncherMeta
) {
	data class Loader(
		val maven: String,
		val version: String,
	)

	data class Intermediary(
		val maven: String,
	)

	data class LauncherMeta(
		@SerializedName("min_java_version")
		val minJavaVersion: Int,
		val mainClass: MainClass,
		val libraries: Libraries,
	) {
		data class Libraries(
			val client: List<Library>,
			val common: List<Library>
		) {
			data class Library(
				val name: String,
				val url: String,
			)
		}

		data class MainClass(
			val client: String
		)
	}
}
