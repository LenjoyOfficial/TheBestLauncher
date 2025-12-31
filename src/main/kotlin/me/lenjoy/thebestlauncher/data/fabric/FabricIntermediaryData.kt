package me.lenjoy.thebestlauncher.data.fabric

data class FabricIntermediaryData(
    val libraries: List<Library>
) {
    data class Library(
        val name: String,
        val url: String,
    )
}