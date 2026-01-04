package me.lenjoy.thebestlauncher.action

import me.lenjoy.thebestlauncher.Registry
import me.lenjoy.thebestlauncher.SESSION
import me.lenjoy.thebestlauncher.VERSIONS
import me.lenjoy.thebestlauncher.data.MinecraftVersionData
import me.lenjoy.thebestlauncher.instance.Instance
import me.lenjoy.thebestlauncher.instance.InstanceMananger
import me.lenjoy.thebestlauncher.model.CurrentSession
import me.lenjoy.thebestlauncher.util.JavaRuntimeManager
import me.lenjoy.thebestlauncher.util.Requests

class RunInstanceAction: Action("run") {

    override suspend fun run(arguments: List<String>) {
        val instances = InstanceMananger.getInstances()
        var instance: Instance?
        var argument: String

        if (instances.isEmpty()) {
            println("\nNo instances found, let's create your first!")
            createNewInstance().also {
                if (it == null) {
                    println("Failed to create instance, exiting...")
                    return
                } else
                    instance = it
            }

        } else {
            println("\nFound ${instances.size} instance(s)!")
            argument = arguments[0]

            if (argument.lowercase() == "new") {
                createNewInstance().also {
                    if (it == null) {
                        println("Failed to create instance, exiting...")
                        return

                    } else
                        instance = it
                }

            } else {
                InstanceMananger.getInstanceByName(argument).also {
                    if (it == null) {
                        println("Enter the name of an instance, or 'new' to create a new one! Exiting...")
                        return

                    } else
                        instance = it
                }
            }
        }

        if (instance == null) {
            println("Instance is null, exiting...")
            return
        }

        // ----------------------------------------------------------
        // Setup session
        // ----------------------------------------------------------

        SESSION = CurrentSession(instance)

        println("\nDownloading libraries...")
        SESSION!!.setupMinecraftLibraries()

        if (instance.modLoader != null) {
            println("\nSetting up ${instance.modLoader!!.identifier} mod loader...")
            SESSION!!.setupModLoader()
        }

        println("\nDownloading client...")
        if (!SESSION!!.downloadClient()) {
            println("Couldn't download the client jar, exiting...")
            return
        }

        println("\nDownloading assets...")
        SESSION!!.downloadAssets()

        println("\nSetting up logging...")
        SESSION!!.setupLogging()

        println("\nAuthenticating the user...")
        if (!SESSION!!.authenticateProfile()) {
            println("Couldn't authenticate the user, exiting...")
            return
        }

        println("\nExtracting natives...")
        SESSION!!.extractNatives()

        println("\nCollecting launch arguments...")
        SESSION!!.setupArguments()

        // ----------------------------------------------------------
        // Launch the game
        // ----------------------------------------------------------

        println("Launching Minecraft...")
        SESSION!!.runInstance()
    }

    fun createNewInstance(): Instance? {
        print("Enter a name: ")
        var input: String = readln()
        val name = input

        Requests.fetchVersions()

        print("Select a version: ")
        input = readln()
        val mcVersion = VERSIONS.firstOrNull { it.id == input }

        if (mcVersion == null) {
            println("Not a valid version!")
            return null
        }

        println("Fetching version data...")
        val versionData = Requests.httpRequestJson(mcVersion.url, MinecraftVersionData::class.java)
        if (versionData == null) {
            println("Couldn't fetch version data!")
            return null
        }

        println("Finding a compatible runtime...")
        val runtime = JavaRuntimeManager.getBestRuntimeForVersion(versionData)
        if (runtime == null) {
            println("There is no compatible runtime added to the launcher!")
            return null
        }

        print("Select a mod loader (fabric, forge, Enter for none): ")
        input = readln().lowercase()
        val loader = Registry.getModLoaderByName(input)

        val mcModLoader = if (loader.second == 0)
            loader.first
        else {
            println("Not a valid mod loader!")
            return null
        }

        return InstanceMananger.createNewInstance(name, mcVersion, runtime, mcModLoader)
    }
}