plugins {
  // https://plugins.gradle.org/plugin/net.neoforged.moddev
  id("net.neoforged.moddev") version "2.0.151"
}

val controller = rootProject.extensions.getByType<dev.kikugie.stonecutter.controller.StonecutterControllerExtension>()
val minecraft = providers.gradleProperty("neoforge").getOrElse((controller.current ?: controller.vcsVersion).version)
require(minecraft in controller.tree.nodes.map { it.metadata.version }) {
  "Unsupported NeoForge test version: $minecraft"
}
val target = evaluationDependsOn(":$minecraft")
val sc = target.extensions.getByType<dev.kikugie.stonecutter.build.StonecutterBuildExtension>()
fun prop(name: String): String = sc.properties[name]
val neoVersion = prop("deps.neo_loader")
val universalJar = target.tasks.named<Jar>("jar").flatMap { it.archiveFile }

java.toolchain.languageVersion = JavaLanguageVersion.of(prop("deps.java").toInt())

repositories {
  maven("https://maven.khazoda.com/releases") {
    content { includeGroup("com.khazoda") }
  }
}

dependencies {
  runtimeOnly("com.khazoda:khazodacore-neoforge:${prop("deps.khazodacore")}+$minecraft")
  runtimeOnly(files(universalJar))
}

neoForge {
  version = neoVersion
  runs {
    register("client") { client() }
    register("server") {
      server()
      programArgument("--nogui")
    }
    configureEach {
      gameDirectory = rootProject.file("run/neoforge/$minecraft")
      ideName = "NeoForge ${name.replaceFirstChar(Char::uppercase)} - $minecraft"
    }
  }
}

tasks.named<JavaExec>("runServer") { standardInput = System.`in` }
