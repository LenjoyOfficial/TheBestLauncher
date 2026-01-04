package me.lenjoy.thebestlauncher.instance

import me.lenjoy.thebestlauncher.Registry
import me.lenjoy.thebestlauncher.VERSIONS
import me.lenjoy.thebestlauncher.data.MinecraftVersion
import me.lenjoy.thebestlauncher.model.Features
import me.lenjoy.thebestlauncher.model.JavaRuntime
import me.lenjoy.thebestlauncher.model.ModLoader
import me.lenjoy.thebestlauncher.util.JavaRuntimeManager
import java.io.File

class Instance(
    val name: String,
    var minecraftVersion: MinecraftVersion,
    var modLoader: ModLoader?,
    var features: Features = Features.DEFAULT,

    var javaRuntime: JavaRuntime,
    var jvmArguments: List<String> = listOf(),
    var launchArguments: List<String> = listOf(),
) {
    constructor(name: String, data: InstanceData) : this(
        name,
        VERSIONS.first { it.id == data.minecraftVersion },
        Registry.getModLoaderByName(data.modLoader).first,
        data.features,

        JavaRuntimeManager.getRuntimeByName(data.javaRuntime)!!,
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
            javaRuntime.name,
            jvmArguments.joinToString(" "),
            launchArguments.joinToString(" ")
        )
    }
}