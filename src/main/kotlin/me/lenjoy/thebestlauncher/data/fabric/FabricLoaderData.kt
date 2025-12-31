package me.lenjoy.thebestlauncher.data.fabric

data class FabricLoaderData(
    val libraries: List<Library>,
    val mainClass: String,

) {
    data class Library(
        val name: String,
        val url: String,
    )
}


