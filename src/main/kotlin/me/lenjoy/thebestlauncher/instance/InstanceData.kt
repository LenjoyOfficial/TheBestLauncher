package me.lenjoy.thebestlauncher.instance

import me.lenjoy.thebestlauncher.model.Features

data class InstanceData(
    val minecraftVersion: String,
    val modLoader: String,

    val features: Features,
    val jvmArguments: String,
    val launchArguments: String
)
