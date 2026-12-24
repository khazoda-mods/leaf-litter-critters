plugins {
  id("dev.kikugie.stonecutter")
  // https://fabricmc.net/develop/
  id("net.fabricmc.fabric-loom") version "1.20-SNAPSHOT" apply false
  id("me.modmuss50.mod-publish-plugin") version "2.2.1" apply false
}

stonecutter active "26.1"

stonecutter parameters { properties { tags(current.version) } }

val availableVersions = stonecutter.tree.nodes.map { it.metadata.version }.toSet()
val publishVersions = when (val requestedVersions = providers.gradleProperty("publishVersions").getOrElse("").trim()) {
  "" -> emptySet()
  "all" -> availableVersions
  else -> requestedVersions.split(',').map(String::trim).toSet()
}
require(availableVersions.containsAll(publishVersions)) {
  "Unknown Minecraft versions: ${publishVersions - availableVersions}. Available: $availableVersions"
}

val curseForgeEnabled = providers.gradleProperty("publishCurseForge").getOrElse("true").toBooleanStrict()
val modrinthEnabled = providers.gradleProperty("publishModrinth").getOrElse("true").toBooleanStrict()
extra.set("selectedPublishVersions", publishVersions)
extra.set("curseForgeEnabled", curseForgeEnabled)
extra.set("modrinthEnabled", modrinthEnabled)

// build release and source jars and put them in one directory
tasks.register<Sync>("buildAll") {
  group = "build"
  description = "Builds and collects jars for every minecraft version"
  dependsOn(availableVersions.map { ":$it:build" })
  val modVersion = project.property("mod.version")
  availableVersions.forEach { minecraft ->
    val label = stonecutter.properties.rawOrNull(minecraft, "mod", "mc_label") ?: minecraft
    val name = "${project.property("mod.id")}-$modVersion+$label"
    from("versions/$minecraft/build/libs") {
      include("$name.jar", "$name-sources.jar")
    }
  }
  into(layout.buildDirectory.dir("libs/$modVersion"))
}

// require explicit version selections
val buildSelected = tasks.register("buildSelected") {
  group = "build"
  description = "Builds the selected publishing versions"
  dependsOn(publishVersions.map { ":$it:build" })
  if (publishVersions.isEmpty()) doFirst {
    error("Select Minecraft versions or enter 'all'.")
  }
}

// make sure all builds completed successfully before doing any uploads
tasks.register("publishMods") {
  description = "Publishes the selected versions to the enabled platforms"
  group = "publishing"
  require(curseForgeEnabled || modrinthEnabled) {
    "Select CurseForge, Modrinth or both."
  }
  dependsOn(buildSelected)
  dependsOn(publishVersions.map { ":$it:publishMods" })
}
