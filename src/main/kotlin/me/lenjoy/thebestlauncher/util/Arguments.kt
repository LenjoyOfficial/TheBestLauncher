package me.lenjoy.thebestlauncher.util

object Arguments {

    @JvmField
    val LEGACY_JVM_ARGUMENTS = listOf(
        $$"-Djava.library.path=${natives_directory}",
        $$"-Djna.tmpdir=${natives_directory}",
        $$"-Dio.netty.native.workdir=${natives_directory}",
        $$"-Dorg.lwjgl.system.SharedLibraryExtractPath=${natives_directory}",
        $$"-Dminecraft.launcher.brand=${launcher_name}",
        $$"-Dminecraft.launcher.version=${launcher_version}",
        $$"-Dminecraft.client.jar=${client_jar}",
        //"-Dos.name=Windows 10",
        //"-Dos.version=10.0",
        "-cp",
        $$"${classpath}"
    )
}