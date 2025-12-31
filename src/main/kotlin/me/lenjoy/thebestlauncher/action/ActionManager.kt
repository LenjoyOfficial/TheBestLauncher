package me.lenjoy.thebestlauncher.action

object ActionManager {

    private val actions: MutableList<Action> = mutableListOf()

    init {
        actions.add(RunInstanceAction())
        actions.add(ManageJavaAction())
    }

    suspend fun runCommand(commandLine: String) {
        val split = commandLine.split(' ')
        val command = split[0]
        val action = actions.find { it.argument == command }

        if (action == null) {
            println("Unknown command '$commandLine'")
            return
        }

        try {
            action.run(split.drop(1))

        } catch (e: Exception) {
            println("Error while executing command '$commandLine': ${e.message}")
            e.printStackTrace()
        }
    }
}