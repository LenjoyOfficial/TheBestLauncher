package me.lenjoy.thebestlauncher.model

data class Features(
	val isDemoUser: Boolean,

	val hasCustomResolution: Boolean,
	val resolutionWidth: Int,
	val resolutionHeight: Int,

	val hasQuickPlaySupport: Boolean,
	val quickPlayPath: String?,
	val isQuickPlaySingleplayer: Boolean,
	val quickPlayWorld: String?,
	val isQuickPlayMultiplayer: Boolean,
	val quickPlayServer: String?,
	val isQuickPlayRealm: Boolean,
	val quickPlayRealm: String?
) {
	companion object {
		val DEFAULT = Features(
			isDemoUser = false,
			hasCustomResolution = false,
			resolutionWidth = 0,
			resolutionHeight = 0,
			hasQuickPlaySupport = false,
			quickPlayPath = "",
			isQuickPlaySingleplayer = false,
			quickPlayWorld = "",
			isQuickPlayMultiplayer = false,
			quickPlayServer = "",
			isQuickPlayRealm = false,
			quickPlayRealm = ""
		)
	}

	fun getFeatureList() = mapOf(
		"is_demo_user" to isDemoUser,
		"has_custom_resolution" to hasCustomResolution,
		"has_quick_plays_support" to hasQuickPlaySupport,
		"is_quick_play_singleplayer" to isQuickPlaySingleplayer,
		"is_quick_play_multiplayer" to isQuickPlayMultiplayer,
		"is_quick_play_realm" to isQuickPlayRealm,
	)
}