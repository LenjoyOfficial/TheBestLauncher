package me.lenjoy.thebestlauncher.model.forge

data class ForgeVersionData(
	val libraries: List<Library>,
	val mavenFiles: List<Library>,
	val mainClass: String,
	val minecraftArguments: String
) {
	data class Library(
		val downloads: Download,
		val name: String
	) {
		data class Download(
			val artifact: Artifact
		) {
			data class Artifact(
				val path: String?,
				val url: String
			)
		}
	}
}
