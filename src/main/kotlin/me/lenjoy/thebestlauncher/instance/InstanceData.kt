package me.lenjoy.thebestlauncher.instance

import me.lenjoy.thebestlauncher.model.Features

data class InstanceData(
    val minecraftVersion: String,
    val modLoader: String,
    val features: Features,

    val javaRuntime: String,
    val jvmArguments: String,
    val launchArguments: String
)
