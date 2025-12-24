package me.lenjoy.thebestlauncher.instance

import me.lenjoy.thebestlauncher.Registry
import me.lenjoy.thebestlauncher.VERSIONS
import me.lenjoy.thebestlauncher.data.MinecraftVersions
import me.lenjoy.thebestlauncher.model.Features
import me.lenjoy.thebestlauncher.model.ModLoader
import java.io.File

class Instance(
    val name: String,
    val minecraftVersion: MinecraftVersions.Version,
    val modLoader: ModLoader?,
    val features: Features = Features.DEFAULT,
    val jvmArguments: List<String> = listOf(),
    val launchArguments: List<String> = listOf(),
) {
    constructor(name: String, data: InstanceData) : this(
        name,
        VERSIONS!!.versions.first { it.id == data.minecraftVersion },
        Registry.getModLoaderByName(data.modLoader).first,
        data.features,
        if (data.jvmArguments.isNotEmpty()) data.jvmArguments.split(' ') else listOf(),
        if (data.launchArguments.isNotEmpty()) data.launchArguments.split(' ') else listOf()
    )

    val directory = InstanceMananger.INSTANCES_DIRECTORY.resolve(name)
    val nativesDir = File(directory, "natives")

    fun serialize(): InstanceData {
        return InstanceData(
            minecraftVersion.id,
            modLoader?.identifier ?: "",
            features,
            jvmArguments.joinToString(" "),
            launchArguments.joinToString(" ")
        )
    }
}