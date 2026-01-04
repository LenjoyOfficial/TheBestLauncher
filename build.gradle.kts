plugins {
	kotlin("jvm") version "2.3.0"
	application
	java
	id("com.gradleup.shadow") version "9.3.0"
	id("org.openjfx.javafxplugin") version "0.1.0"
}

group = "me.lenjoy.thebestlauncher"
version = "0.1"

repositories {
	mavenCentral()
}

dependencies {
	fun shadowIn(notation: Any): Dependency? = shadow(implementation(notation)!!)

	implementation("com.google.code.gson:gson:2.13.2")
	implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
	implementation("net.raphimc:MinecraftAuth:4.1.2")
}

kotlin {
	jvmToolchain(25)
}

javafx {
	version = "25"
	modules = listOf("javafx.controls", "javafx.fxml")
}

/*javafx {
	version = "23"
	modules = listOf("javafx.controls", "javafx.fxml")
}*/

application {
	mainClass.set("me.lenjoy.thebestlauncher.MainKt")
}

sourceSets {
	main {
		resources.srcDir("src/main/resources")
	}
}

tasks {
	/*jar {
		duplicatesStrategy = DuplicatesStrategy.EXCLUDE

		manifest {
			attributes["Main-Class"] = application.mainClass.get()
		}

		from(configurations.runtimeClasspath.get().map { if (it.isDirectory) it else zipTree(it) }) {
			// Exclude signature files from dependency JARs to prevent "Invalid signature file digest for Manifest main attributes" errors.
			exclude("META-INF/*.SF")
			exclude("META-INF/*.DSA")
			exclude("META-INF/*.RSA")
		}
	}*/*/*/*/

	/*shadowJar {
		configurations = listOf(project.configurations.shadow.get())
	}*/
}