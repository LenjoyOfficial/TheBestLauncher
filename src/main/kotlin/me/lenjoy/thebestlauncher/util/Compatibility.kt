package me.lenjoy.thebestlauncher.util

import me.lenjoy.thebestlauncher.model.JarLibrary

object Compatibility {


}

fun JarLibrary.isForgeInstaller() = pkg == "net.minecraftforge" && name == "forge" && classifier == "installer"