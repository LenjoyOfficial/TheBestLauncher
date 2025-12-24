package me.lenjoy.thebestlauncher.instance

import me.lenjoy.thebestlauncher.Registry
import me.lenjoy.thebestlauncher.VERSIONS
import me.lenjoy.thebestlauncher.data.MinecraftVersions
import me.lenjoy.thebestlauncher.model.Features
import me.lenjoy.thebestlauncher.model.JavaRuntime
import me.lenjoy.thebestlauncher.model.ModLoader
import me.lenjoy.thebestlauncher.util.JavaRuntimeManager
import java.io.File

class Instance(
    val name: String,
    val minecraftVersion: MinecraftVersions.Version,
    val modLoader: ModLoader?,
    val features: Features = Features.DEFAULT,

    val javaRuntime: JavaRuntime? = null,
    val jvmArguments: List<String> = listOf(),
    val launchArguments: List<String> = listOf(),
) {
    constructor(name: String, data: InstanceData) : this(
        name,
        VERSIONS!!.versions.first { it.id == data.minecraftVersion },
        Registry.getModLoaderByName(data.modLoader).first,
        data.features,

        JavaRuntimeManager.getRuntimeByVersion(data.javaVersion)!!,
        if (data.jvmArguments.isNotEmpty()) data.jvmArguments.split(' ') else listOf(),
        if (data.launchArguments.isNotEmpty()) data.launchArguments.split(' ') else listOf()
    )

    val directory = InstanceMananger.INSTANCES_DIRECTORY.resolve(name)
    val nativesDir = File(directory, "natives")

    fun serialize(): InstanceData {
        if (javaRuntime == null)
            throw IllegalStateException("Java runtime is not set for instance $name")

        return InstanceData(
            minecraftVersion.id,
            modLoader?.identifier ?: "",
            features,
            javaRuntime.version,
            jvmArguments.joinToString(" "),
            launchArguments.joinToString(" ")
        )
    }
}