package me.lenjoy.thebestlauncher.data

import java.net.URL

data class MinecraftVersions(
	val versions: List<Version>
) {
	data class Version(
		val id: String,
		val type: String,
		val url: URL,
		val sha1: String,
	)
}