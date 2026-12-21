import java.io.File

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

val allVersions = stonecutter.versions.map { it.version }
val semverRegex = Regex("""^\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?$""")

fun stripLeadingV(raw: String): String =
	if (raw.startsWith("v", ignoreCase = true)) raw.substring(1) else raw

fun resolveTargets(raw: String): List<String> {
	val trimmed = raw.trim()
	if (trimmed.isEmpty() || trimmed.equals("all", ignoreCase = true)) {
		return allVersions
	}
	val requested = trimmed.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
	if (requested.isEmpty()) {
		throw GradleException("target_versions cannot be empty")
	}
	val unknown = requested - allVersions.toSet()
	if (unknown.isNotEmpty()) {
		throw GradleException(
			"Unknown target_versions: ${unknown.joinToString(", ")}. Valid versions: ${allVersions.joinToString(", ")}"
		)
	}
	return allVersions.filter { it in requested }
}

fun extractChangelog(version: String, singleTarget: String?): Pair<String, Boolean> {
	val changelogFile = file("CHANGELOG.md")
	if (!changelogFile.isFile) {
		return "" to false
	}
	val candidates = if (singleTarget != null) listOf("$version+$singleTarget", version) else listOf(version)
	val headingRegex = Regex("""^##\s+\[([^\]]+)]""")
	val lines = changelogFile.readLines()

	for (candidate in candidates) {
		val section = mutableListOf<String>()
		var collecting = false
		for (line in lines) {
			val trimmed = line.trim()
			if (collecting && trimmed.startsWith("## ")) {
				break
			}
			val match = headingRegex.find(trimmed)
			if (match != null) {
				if (stripLeadingV(match.groupValues[1]) == candidate) {
					collecting = true
				}
			} else if (collecting) {
				section.add(line)
			}
		}
		val text = section.joinToString("\n").trim()
		if (text.isNotEmpty()) {
			return text to true
		}
	}
	return "" to false
}

val releaseTagInput = providers.gradleProperty("release_tag").orElse("").get().trim()
val versionOverrideInput = providers.gradleProperty("release_version").orElse("").get().trim()
val targetVersionsInput = providers.gradleProperty("target_versions").orElse("all").get()

val (releaseVersion, targetVersions, releaseTag) = if (releaseTagInput.isNotEmpty()) {
	if (!releaseTagInput.startsWith("v", ignoreCase = true)) {
		throw GradleException("Invalid release_tag '$releaseTagInput'. Expected tag starting with 'v'.")
	}
	val stripped = stripLeadingV(releaseTagInput)
	val parts = stripped.split("+")
	if (parts.size > 2) {
		throw GradleException("Invalid release_tag '$releaseTagInput'")
	}
	val version = parts[0]
	val targets = if (parts.size == 2) {
		val mc = parts[1]
		if (mc !in allVersions) {
			throw GradleException("Unknown Minecraft version '$mc' in release_tag '$releaseTagInput'. Valid: ${allVersions.joinToString(", ")}")
		}
		listOf(mc)
	} else {
		allVersions
	}
	Triple(version, targets, releaseTagInput)
} else {
	val raw = versionOverrideInput.ifEmpty { providers.gradleProperty("mod_version").get().trim() }
	val version = stripLeadingV(raw)
	val targets = resolveTargets(targetVersionsInput)
	val tag = if (targets.size == 1) "v$version+${targets.single()}" else "v$version"
	Triple(version, targets, tag)
}

if (!semverRegex.matches(releaseVersion)) {
	throw GradleException("Invalid version '$releaseVersion'. Expected semver like 1.6.0 or 1.6.0-beta.1.")
}

val rawReleaseType = providers.gradleProperty("release_type")
	.orElse(providers.environmentVariable("RELEASE_TYPE"))
	.orElse("auto")
	.get()
	.trim()
	.uppercase()

val releaseChannel = when (rawReleaseType) {
	"", "AUTO" -> when {
		releaseVersion.contains("alpha", ignoreCase = true) -> "ALPHA"
		releaseVersion.contains("beta", ignoreCase = true) || releaseVersion.contains("-") -> "BETA"
		else -> "STABLE"
	}
	"STABLE", "BETA", "ALPHA" -> rawReleaseType
	else -> throw GradleException("Invalid release_type '$rawReleaseType'. Expected auto, STABLE, BETA, or ALPHA.")
}

val singleTarget = targetVersions.singleOrNull()
val (extractedNotes, changelogFound) = extractChangelog(releaseVersion, singleTarget)
val releaseChangelog = if (changelogFound) {
	extractedNotes
} else {
	"Release v$releaseVersion for Minecraft ${targetVersions.joinToString(", ")}."
}

extra["releaseVersion"] = releaseVersion
extra["releaseChannel"] = releaseChannel
extra["releaseChangelog"] = releaseChangelog

tasks.register<Sync>("chiseledBuild") {
	group = "project"
	description = "Builds target Minecraft versions and collects jars in build/libs."
	dependsOn(targetVersions.map { ":$it:build" })
	from(targetVersions.map { project(":$it").tasks.named("jar") })
	into(layout.buildDirectory.dir("libs"))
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

tasks.register("writeReleaseMetadata") {
	group = "publishing"
	description = "Writes release notes and GitHub Actions outputs for the resolved release."
	doLast {
		val notesFile = layout.buildDirectory.file("release/notes.md").get().asFile
		notesFile.parentFile.mkdirs()
		notesFile.writeText("$releaseChangelog\n")

		val githubOutput = System.getenv("GITHUB_OUTPUT")
		if (!githubOutput.isNullOrBlank()) {
			File(githubOutput).appendText(
				buildString {
					appendLine("tag_name=$releaseTag")
					appendLine("prerelease=${releaseChannel != "STABLE"}")
					appendLine("changelog_found=$changelogFound")
				}
			)
		}
	}
}

gradle.projectsEvaluated {
	targetVersions.zipWithNext().forEach { (prev, next) ->
		val prevPublish = project(":$prev").tasks.named("publishMods")
		project(":$next").tasks.matching {
			it.name == "publishMods" || it.name.startsWith("publishModrinth") || it.name.startsWith("publishCurseforge")
		}.configureEach {
			mustRunAfter(prevPublish)
		}
	}
}
