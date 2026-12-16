plugins {
	id("dev.kikugie.stonecutter")
	id("net.fabricmc.fabric-loom") version "1.19-SNAPSHOT" apply false
	id("me.modmuss50.mod-publish-plugin") version "2.2.1" apply false
	id("com.diffplug.spotless") version "8.12.0"
}

stonecutter active "26.4"

stonecutter.parameters {
	replacements.string(current.parsed >= "26.2") {
		replace("net.minecraft.advancements.CriteriaTriggers", "net.minecraft.advancements.triggers.CriteriaTriggers")
	}
}

repositories {
	mavenCentral()
}

spotless {
	java {
		target("src/**/*.java")
		toggleOffOn()
		palantirJavaFormat("2.80.0")
		removeUnusedImports()
		importOrder()
		trimTrailingWhitespace()
		endWithNewline()
		formatAnnotations()
	}
}

val allVersions = listOf("26.1", "26.2", "26.3", "26.4")
val rawTargetVersions = providers.gradleProperty("target_versions").orElse("all").get().trim()
val targetVersions = if (rawTargetVersions.isEmpty() || rawTargetVersions.equals("all", ignoreCase = true)) {
	allVersions
} else {
	val requested = rawTargetVersions.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
	val unknown = requested - allVersions.toSet()
	if (unknown.isNotEmpty()) {
		throw org.gradle.api.GradleException(
			"Unknown target_versions: ${unknown.joinToString(", ")}. Valid versions: ${allVersions.joinToString(", ")}"
		)
	}
	if (requested.isEmpty()) {
		throw org.gradle.api.GradleException("target_versions cannot be empty")
	}
	allVersions.filter { it in requested }
}

tasks.register("chiseledBuild") {
	group = "project"
	description = "Builds target Minecraft versions and collects jars in build/libs."
	dependsOn(targetVersions.map { ":$it:buildAndCollect" })
}

tasks.register("chiseledCheck") {
	group = "verification"
	description = "Runs Spotless formatting checks and Checkstyle across all versions."
	dependsOn(tasks.named("spotlessCheck"))
	dependsOn(allVersions.map { ":$it:check" })
}

tasks.register("chiseledPublishMods") {
	group = "publishing"
	description = "Publishes target Minecraft versions sequentially to Modrinth and CurseForge."
	dependsOn(targetVersions.map { ":$it:publishMods" })
}

gradle.projectsEvaluated {
	allVersions.zipWithNext().forEach { (prev, next) ->
		val prevPublish = project(":$prev").tasks.named("publishMods")
		project(":$next").tasks.matching {
			it.name == "publishMods" || it.name.startsWith("publishModrinth") || it.name.startsWith("publishCurseforge")
		}.configureEach {
			mustRunAfter(prevPublish)
		}
	}
}
