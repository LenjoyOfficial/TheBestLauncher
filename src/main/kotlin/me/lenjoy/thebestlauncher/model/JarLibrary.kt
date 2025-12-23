package me.lenjoy.thebestlauncher.model

import java.io.File

data class JarLibrary(
	val pkg: String,
	val name: String,
	val version: String,
	var url: String?,
	val classifier: String? = null,
	private val path: String? = null,
	val isNative: Boolean = false
) {
	fun getFileName() = if (classifier != null) "$name-$version-$classifier.jar" else "$name-$version.jar"

	fun toMavenFormat() = if (classifier != null) "$pkg:$name:$version:$classifier" else "$pkg:$name:$version"

	fun toPath() = path ?: "${pkg.replace('.', '/')}/$name/$version/${getFileName()}"

	fun getFile(rootFolder: File) = File(rootFolder, toPath())

	fun isSame(other: JarLibrary) = pkg == other.pkg && name == other.name && classifier == other.classifier

	companion object {
		fun fromMavenFormat(maven: String, path: String? = null, url: String? = null, native: Boolean = false) =
			maven.split(':').let { JarLibrary(it[0], it[1], it[2], url, it.getOrNull(3), path, native) }

		fun nativeFromMavenFormat(maven: String, classifier: String, path: String, url: String? = null) =
			maven.split(':').let { JarLibrary(it[0], it[1], it[2], classifier, url, path, true) }
	}
}
