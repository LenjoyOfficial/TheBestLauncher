package me.lenjoy.thebestlauncher

import me.lenjoy.thebestlauncher.mod.fabric.FabricModLoader
import me.lenjoy.thebestlauncher.mod.forge.ForgeModLoader
import me.lenjoy.thebestlauncher.model.ModLoader

object Registry {
	private val modLoaders: MutableMap<String, ModLoader> = mutableMapOf()

	init {
		modLoaders["fabric"] = FabricModLoader()
		modLoaders["forge"] = ForgeModLoader()
	}

	fun getModLoaders(): Map<String, ModLoader> = modLoaders

	fun getModLoaderByName(name: String): ModLoader? = modLoaders[name]
}