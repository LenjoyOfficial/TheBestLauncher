package me.lenjoy.thebestlauncher

import javafx.application.Application
import javafx.application.Platform
import javafx.geometry.Insets
import javafx.geometry.Pos
import javafx.scene.Scene
import javafx.scene.control.*
import javafx.scene.image.Image
import javafx.scene.input.MouseEvent
import javafx.scene.layout.BorderPane
import javafx.scene.layout.HBox
import javafx.scene.layout.StackPane
import javafx.scene.layout.VBox
import javafx.stage.Stage
import kotlinx.coroutines.runBlocking
import me.lenjoy.thebestlauncher.action.RunInstanceAction
import me.lenjoy.thebestlauncher.instance.Instance
import me.lenjoy.thebestlauncher.instance.InstanceMananger
import me.lenjoy.thebestlauncher.util.JavaRuntimeManager
import java.io.File

fun main(args: Array<String>) {
    Application.launch(MainGui::class.java, *args)
}

class MainGui : Application() {
    private lateinit var root: BorderPane
    private lateinit var scene: Scene

    override fun start(stage: Stage) {
        // Get instances
        val instances = InstanceMananger.getInstances()

        // Sidebar: VBox with spaced Labels (outlined)
        val sidebar = VBox(8.0)
        sidebar.padding = Insets(10.0)
        sidebar.prefWidth = 260.0

        for (inst in instances) {
            sidebar.children.add(createSidebarItem(inst))
        }

        val scroll = ScrollPane(sidebar)
        scroll.isFitToWidth = true
        scroll.prefWidth = 260.0

        // Main content area (placeholder)
        val mainContent = createMainPane()

        root = BorderPane()
        root.left = scroll
        root.center = mainContent

        scene = Scene(root, 1000.0, 700.0)
        stage.scene = scene
        stage.title = "TheBestLauncher"
        stage.icons.add(Image(javaClass.getResourceAsStream("/icon.png")))
        stage.show()
    }

    private fun createMainPane() = StackPane(Label("Select an instance from the left")).apply { padding = Insets(12.0) }

    private fun createSidebarItem(instance: Instance): Label {
        val item = Label(instance.name)

        item.maxWidth = Double.MAX_VALUE
        item.padding = Insets(8.0, 10.0, 8.0, 10.0)
        item.style = """
                -fx-border-color: #BBBBBB;
                -fx-border-radius: 6;
                -fx-background-radius: 6;
                -fx-background-color: white;
            """.trimIndent()

        item.addEventHandler(MouseEvent.MOUSE_PRESSED) { showSettingsForInstance(instance) }
        return item
    }

    private fun showSettingsForInstance(instance: Instance) {
        // Top bar with back button and title
        val backButton = Button("← Back")
        backButton.setOnAction {
            // Go back to default main content
            root.center = createMainPane()
        }

        val title = Label("Settings — ${instance.name}")
        title.style = "-fx-font-size: 16px; -fx-font-weight: bold;"

        val topBar = HBox(10.0, backButton, title)
        topBar.alignment = Pos.CENTER_LEFT
        topBar.padding = Insets(10.0)

        // Run button
        val runButton = Button("Run")
        runButton.prefWidth = 120.0
        runButton.setOnAction {
            runButton.isDisable = true
            // Run in background thread; RunInstanceAction.run is suspend so use runBlocking inside thread
            Thread {
                try {
                    runBlocking { RunInstanceAction().run(listOf(instance.name)) }
                } finally {
                    Platform.runLater { runButton.isDisable = false }
                }
            }.start()
        }

        // Runtime selector
        val runtimes = JavaRuntimeManager.getRuntimes().map { it.name }
        val runtimeCombo = ComboBox<String>()
        runtimeCombo.items.addAll(runtimes)
        runtimeCombo.promptText = "Select runtime"
        runtimeCombo.selectionModel.select(instance.javaRuntime.name)

        // Minecraft version selector
        val versionCombo = ComboBox<String>()
        val versionsList = VERSIONS.map { it.id }
        versionCombo.items.addAll(versionsList)
        versionCombo.selectionModel.select(instance.minecraftVersion.id)

        // Mod loader selector (allow empty for none)
        val modKeys = mutableListOf("")
        modKeys.addAll(Registry.getModLoaders().keys)
        val modCombo = ComboBox<String>()
        modCombo.items.addAll(modKeys)
        modCombo.promptText = "(none)"
        modCombo.selectionModel.select(instance.modLoader?.identifier ?: "")

        // JVM & Launch args
        val jvmField = TextField(instance.jvmArguments.joinToString(" "))
        jvmField.promptText = "JVM arguments"

        val launchField = TextField(instance.launchArguments.joinToString(" "))
        launchField.promptText = "Launch arguments"

        // Save button
        val saveButton = Button("Save")
        saveButton.setOnAction {
            // Build InstanceData from UI choices and write to file
            JavaRuntimeManager.getRuntimeByName(runtimeCombo.selectionModel.selectedItem.toString())?.let { instance.javaRuntime = it }
            VERSIONS.firstOrNull { it.id == versionCombo.selectionModel.selectedItem.toString() }?.let { instance.minecraftVersion = it }
            Registry.getModLoaderByName(modCombo.selectionModel.selectedItem).first?.let { instance.modLoader = it }
            instance.jvmArguments = jvmField.text.split(' ')
            instance.launchArguments = launchField.text.split(' ')

            val instanceFile = File(instance.directory, "instance.json")
            try {
                // Notify user briefly by disabling then enabling save
                saveButton.isDisable = true
                instanceFile.writeText(GSON.toJson(instance.serialize()))
                saveButton.isDisable = false

            } catch (e: Exception) {
                e.printStackTrace()
                // Could show an alert
                Platform.runLater {
                    val alert = Alert(Alert.AlertType.ERROR, "Failed to save instance: ${e.message}")
                    alert.showAndWait()
                }
            }
        }

        val controls = VBox(10.0).apply {
            padding = Insets(12.0)
            children.addAll(
                runButton,
                Label("Runtime:"), runtimeCombo,
                Label("Minecraft Version:"), versionCombo,
                Label("Mod Loader:"), modCombo,
                Label("JVM Arguments (space separated):"), jvmField,
                Label("Launch Arguments (space separated):"), launchField,
                saveButton
            )
        }

        val content = VBox(8.0, topBar, controls)
        content.padding = Insets(6.0)

        root.center = content
    }
}