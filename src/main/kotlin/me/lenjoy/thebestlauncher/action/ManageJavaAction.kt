package me.lenjoy.thebestlauncher.action

import me.lenjoy.thebestlauncher.util.JavaRuntimeManager

class ManageJavaAction: Action("java") {

    override suspend fun run(arguments: List<String>) {
        val runtimes = JavaRuntimeManager.getRuntimes()

        if (arguments.isEmpty()) {
            println("There are ${runtimes.size} registered Java runtimes:")
            runtimes.forEach { println("- ${it.name}: Java version ${it.majorVersion}, Path: ${it.path}") }

        } else if (arguments[0] == "add") {
            print("Enter the path to the Java runtime: ")
            val input = readln()
            val runtime = JavaRuntimeManager.detectRuntimeAtPath(input)

            if (runtime == null) {
                println("Invalid runtime path!")
                return
            }

            JavaRuntimeManager.registerRuntime(runtime)
            println("Registered Java runtime ${runtime.name}!")

        } else if (arguments[0] == "remove") {
            if (arguments.size < 2) {
                println("Use format 'remove <name>'!")
                return
            }

            val name = arguments[1]

            try {
                JavaRuntimeManager.unregisterRuntime(name)

            } catch (e: Exception) {
                println("Error while unregistering runtime $name: ${e.message}")
                return
            }
        }
    }
}
