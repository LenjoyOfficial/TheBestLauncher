package me.lenjoy.thebestlauncher

import me.lenjoy.thebestlauncher.model.ModLoader
import me.lenjoy.thebestlauncher.model.fabric.FabricModLoader
import me.lenjoy.thebestlauncher.model.forge.ForgeModLoader

object Registry {
	private val modLoaders: MutableMap<String, ModLoader> = mutableMapOf()

	init {
		modLoaders["fabric"] = FabricModLoader()
		modLoaders["forge"] = ForgeModLoader()
	}

	fun getModLoaders(): Map<String, ModLoader> = modLoaders

	fun getModLoaderByName(name: String): Pair<ModLoader?, Int> = modLoaders[name].let { it to if (it == null && name.isNotEmpty()) 1 else 0 }
}