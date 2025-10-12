import org.gradle.kotlin.dsl.application

plugins {
	kotlin("jvm") version "2.2.10"
	application
	id("com.gradleup.shadow") version "8.3.0"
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
	implementation("org.slf4j:slf4j-simple:2.0.17")
	implementation("net.raphimc:MinecraftAuth:4.1.2")
	implementation("net.java.dev.jna:jna-platform:5.18.1")
}

kotlin {
	jvmToolchain(21)
}

/*javafx {
	version = "23"
	modules = listOf("javafx.controls", "javafx.fxml")
}*/

application {
	mainClass.set("me.lenjoy.thebestlauncher.MainKt")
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