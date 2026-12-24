import me.modmuss50.mpp.PublishModTask
import me.modmuss50.mpp.ReleaseType
import me.modmuss50.mpp.platforms.modrinth.ModrinthEnvironment

plugins {
  id("net.fabricmc.fabric-loom")
  id("me.modmuss50.mod-publish-plugin")
}

fun prop(name: String): String = sc.properties[name]

group = prop("mod.group")
version = "${prop("mod.version")}+${findProperty("mod.mc_label") ?: sc.current.version}"
base.archivesName = prop("mod.id")

val requiredJava = prop("deps.java").toInt()
java {
  withSourcesJar()
  toolchain.languageVersion = JavaLanguageVersion.of(requiredJava)
}
tasks.withType<JavaCompile>().configureEach {
  options.release = requiredJava
}

repositories {
  maven("https://maven.khazoda.com/releases") {
    content { includeGroup("com.khazoda") }
  }
}

dependencies {
  minecraft("com.mojang:minecraft:${sc.current.version}")
  implementation("net.fabricmc:fabric-loader:${prop("deps.fabric_loader")}")
  compileOnly("com.khazoda:khazodacore-common:${prop("deps.khazodacore")}+${sc.current.version}")
  runtimeOnly("com.khazoda:khazodacore-fabric:${prop("deps.khazodacore")}+${sc.current.version}")
  for (module in listOf("fabric-api-base", "fabric-resource-loader-v1")) {
    runtimeOnly(fabricApi.module(module, prop("deps.fabric_api")))
  }
}

loom {
  fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")
  runs.configureEach {
    displayName.set("Fabric ${name.replaceFirstChar(Char::uppercase)} - ${sc.current.version}")
    appendProjectPathToDisplayName.set(false)
    generateRunConfig = true
    preferGradleTask = true
    runDirectory = rootProject.file("run/fabric/${sc.current.version}")
  }
}

tasks.processResources {
  val icon = prop("mod.icon")
  val banner = prop("mod.banner")
  val props = mapOf(
    "id" to prop("mod.id"),
    "name" to prop("mod.name"),
    "version" to prop("mod.version"),
    "description" to prop("mod.description"),
    "authors" to prop("mod.authors"),
    "license" to prop("mod.license"),
    "homepage" to prop("mod.homepage"),
    "sources" to prop("mod.sources"),
    "issues" to prop("mod.issues"),
    "discord" to prop("mod.discord"),
    "icon" to icon,
    "banner" to banner,
    "background" to prop("mod.background"),
    "mixins" to prop("mod.mixins"),
    "environment" to prop("mod.environment"),
    "neoforge_side" to prop("mod.environment").uppercase(),
    "fabric_minecraft" to prop("mod.fabric_compat"),
    "neoforge_minecraft" to prop("mod.neo_minecraft_compat"),
    "neoforge" to prop("mod.neo_compat"),
    "fabric_loader" to prop("deps.fabric_loader"),
    "khazodacore" to prop("deps.khazodacore"),
    "java" to requiredJava,
    "neoforge_branding" to if (sc.current.parsed >= "26.2") "iconFile = \"$icon\"\nbannerFile = \"$banner\"\niconBlur = false"
    else ""
  )
  inputs.properties(props)
  filesMatching(listOf("fabric.mod.json", "META-INF/neoforge.mods.toml")) { expand(props) }
  val mixinProps = mapOf("java" to "JAVA_$requiredJava")
  filesMatching("*.mixins.json") { expand(mixinProps) }
}

val selectedPublishVersions = rootProject.extra["selectedPublishVersions"] as Set<*>
if (sc.current.version in selectedPublishVersions) {
  val mcReleases = sc.properties.raw("mod", "mc_releases").asList().map { it.toString() }

  publishMods {
    file.set(tasks.named<Jar>("jar").flatMap { it.archiveFile })
    displayName.set(version)
    changelog.set(rootProject.file("PUBLISH_CHANGELOG.md").readText())
    type.set(ReleaseType.valueOf(providers.gradleProperty("releaseType").getOrElse("STABLE").uppercase()))
    dryRun.set(providers.gradleProperty("publishDryRun").getOrElse("false").toBooleanStrict())
    modLoaders.addAll("fabric", "neoforge")

    if (rootProject.extra["modrinthEnabled"] == true) {
      modrinth {
        projectId.set(prop("mod.modrinth_id"))
        accessToken.set(providers.environmentVariable("MODRINTH_TOKEN"))
        minecraftVersions.addAll(mcReleases)
        environment.set(ModrinthEnvironment.CLIENT_ONLY)
        requires("khazodacore")
      }
    }
    if (rootProject.extra["curseForgeEnabled"] == true) {
      curseforge {
        projectId.set(prop("mod.curseforge_id"))
        accessToken.set(providers.environmentVariable("CURSEFORGE_API_KEY"))
        minecraftVersions.addAll(mcReleases)
        javaVersions.add(JavaVersion.toVersion(requiredJava))
        client.set(true)
        requires("khazodacore")
      }
    }
  }
}

tasks.withType<PublishModTask>().configureEach {
  mustRunAfter(rootProject.tasks.named("buildSelected"))
}
