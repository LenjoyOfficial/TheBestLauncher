package me.lenjoy.thebestlauncher.data.forge

data class ForgeVersion(
	val requires: List<Requirement>,
	val version: String
) {
	data class Requirement(
		val equals: String,
		val uid: String
	)
}
