import me.modmuss50.mpp.ReleaseType

plugins {
	id("net.fabricmc.fabric-loom")
	id("checkstyle")
	id("me.modmuss50.mod-publish-plugin")
}

val rawModVersion = rootProject.extra["releaseVersion"].toString()
val releaseChannel = rootProject.extra["releaseChannel"].toString()
val releaseChangelog = rootProject.extra["releaseChangelog"].toString()
val mcVersion = property("minecraft_version").toString()
val loaderVersion = property("loader_version").toString()
val minecraftRange = property("minecraft_range").toString()
val fabricApiVersion = property("fabric_api_version").toString()
val fantasyVersion = property("fantasy_version").toString()
val publishMcVersions = property("publish_mc_versions").toString()
	.split(",")
	.map { it.trim() }
	.filter { it.isNotEmpty() }

version = "$rawModVersion+$mcVersion"
group = property("maven_group").toString()

base {
	archivesName.set(property("archives_base_name").toString())
}

repositories {
	maven {
		name = "Nucleoid"
		url = uri("https://maven.nucleoid.xyz/")
	}
}

dependencies {
	minecraft("com.mojang:minecraft:$mcVersion")
	implementation("net.fabricmc:fabric-loader:$loaderVersion")
	implementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")
	implementation(include("xyz.nucleoid:fantasy:$fantasyVersion")!!)
}

tasks.processResources {
	val resourceProps = mapOf(
		"version" to project.version.toString(),
		"loader_version" to loaderVersion,
		"minecraft_range" to minecraftRange,
		"fabric_api_version" to fabricApiVersion
	)
	inputs.properties(resourceProps)

	filesMatching("fabric.mod.json") {
		expand(resourceProps)
	}
}

tasks.withType<JavaCompile>().configureEach {
	options.release.set(25)
}

java {
	sourceCompatibility = JavaVersion.VERSION_25
	targetCompatibility = JavaVersion.VERSION_25
}

tasks.named<Jar>("jar") {
	val archivesBaseName = base.archivesName.get()
	inputs.property("archivesName", archivesBaseName)

	from(rootProject.file("LICENSE")) {
		rename { "${it}_$archivesBaseName" }
	}
}

checkstyle {
	toolVersion = property("checkstyle_version").toString()
	configFile = rootProject.file("checkstyle.xml")
	maxWarnings = 0
}

tasks.named<Checkstyle>("checkstyleMain") {
	source = sourceSets.main.get().allJava
}

publishMods {
	file.set(tasks.named<Jar>("jar").flatMap { it.archiveFile })
	displayName.set("Soul Link Speedrun v$rawModVersion+$mcVersion")
	version.set("$rawModVersion+$mcVersion")
	changelog.set(releaseChangelog)
	type.set(ReleaseType.valueOf(releaseChannel))
	modLoaders.add("fabric")
	dryRun.set(providers.gradleProperty("publishDryRun").map { it.toBoolean() }.orElse(false))

	modrinth {
		projectId.set(property("modrinth_id").toString())
		accessToken.set(providers.environmentVariable("MODRINTH_TOKEN"))
		minecraftVersions.addAll(publishMcVersions)
		requires("fabric-api")
	}

	curseforge {
		projectId.set(property("curseforge_id").toString())
		projectSlug.set("soul-link-speedrun")
		accessToken.set(providers.environmentVariable("CURSEFORGE_TOKEN"))
		minecraftVersions.addAll(publishMcVersions)
		javaVersions.add(JavaVersion.VERSION_25)
		client.set(true)
		server.set(true)
		requires("fabric-api")
	}
}
