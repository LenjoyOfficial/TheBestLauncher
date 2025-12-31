package me.lenjoy.thebestlauncher.instance

import me.lenjoy.thebestlauncher.GSON
import me.lenjoy.thebestlauncher.ROOT_DIR
import me.lenjoy.thebestlauncher.data.MinecraftVersions
import me.lenjoy.thebestlauncher.model.JavaRuntime
import me.lenjoy.thebestlauncher.model.ModLoader
import me.lenjoy.thebestlauncher.util.Requests
import java.io.File

object InstanceMananger {

    val INSTANCES_DIRECTORY = File(ROOT_DIR, "instances")

    private val instances: MutableList<Instance> = mutableListOf()

    init {
        if (!INSTANCES_DIRECTORY.exists())
            INSTANCES_DIRECTORY.mkdirs()

        Requests.fetchVersions()

        INSTANCES_DIRECTORY.listFiles().forEach {
            if (!it.isDirectory)
                return@forEach

            val instanceName = it.name
            val instanceFile = File(it, "instance.json")
            if (!instanceFile.exists())
                return@forEach

            try {
                val data = GSON.fromJson(instanceFile.bufferedReader(), InstanceData::class.java)
                instances.add(Instance(instanceName, data))

            } catch (e: Exception) {
                println("Failed to load instance from ${it.name}: ${e.message}")
                e.printStackTrace()
                return@forEach
            }
        }
    }

    fun createNewInstance(name: String, version: MinecraftVersions.Version, runtime: JavaRuntime, modLoader: ModLoader?): Instance {
        val instanceDir = File(INSTANCES_DIRECTORY, name).apply { if (!exists()) mkdirs() }
        val instanceFile = File(instanceDir, "instance.json")
        val instance = Instance(name, version, modLoader, javaRuntime = runtime)

        instanceFile.writeText(GSON.toJson(instance.serialize()))
        instances.add(instance)

        return instance
    }

    fun getInstanceByName(name: String): Instance? = instances.find { it.name == name }

    fun getInstances(): List<Instance> = instances.toList()
}