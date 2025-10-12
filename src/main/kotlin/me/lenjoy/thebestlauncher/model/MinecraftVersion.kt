package me.lenjoy.thebestlauncher.model

import java.net.URL

data class MinecraftVersion(
	val id: String,
	val type: String,
	val url: URL,
	val sha1: String,
)
