plugins {
    id("net.fabricmc.fabric-loom-remap") version "1.19-SNAPSHOT"
    id("ploceus") version "1.19.2"
}

ploceus {
    setIntermediaryGeneration(2)
}

configurations.configureEach {
    exclude(group = "org.lwjgl.lwjgl")
}

version = property("mod_version") as String
group = property("maven_group") as String
base.archivesName = property("mod_id") as String

repositories {
    mavenCentral()
    maven("https://maven.ornithemc.net/releases")
    exclusiveContent {
        forRepository { maven("https://maven.fabricmc.net/") }
        filter { includeGroup("net.fabricmc") }
    }
}

dependencies {
    val mc = property("minecraft_version") as String
    minecraft("com.mojang:minecraft:$mc")
    mappings(ploceus.layeredMappings {
        mappings("net.ornithemc:feather-gen2:$mc+build.${property("feather_build")}:v2") {
            containsUnpick()
        }
    })
    modImplementation("net.fabricmc:fabric-loader:${property("loader_version")}")

    testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 25
}

tasks.processResources {
    val props = mapOf(
        "id" to project.property("mod_id"),
        "name" to project.property("mod_name"),
        "version" to project.version,
    )
    inputs.properties(props)
    filesMatching("fabric.mod.json") { expand(props) }
}

tasks.test {
    useJUnitPlatform()
}
