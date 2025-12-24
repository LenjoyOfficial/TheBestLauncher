package me.lenjoy.thebestlauncher.action

abstract class Action(val argument: String) {

    abstract suspend fun run(arguments: List<String>)
}