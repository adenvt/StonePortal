plugins {
    java
    id("com.diffplug.spotless") version "8.12.0"
    id("xyz.jpenilla.run-paper") version "3.2.0"
}

group = "dev.adenvt"
version = "1.0.0"

val pluginVersion = version.toString()
val paperVersion = "26.4.1.build.94-beta"
val minecraftVersion = "26.4.1"
val junitVersion = "5.10.2"
val palantirVersion = "2.103.0"

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
    mavenCentral()
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperVersion")
    // Maven's `provided` scope put paper-api on the test classpath; compileOnly does not.
    testImplementation("io.papermc.paper:paper-api:$paperVersion")
    testImplementation(platform("org.junit:junit-bom:$junitVersion"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    // Gradle 9 no longer adds the JUnit Platform launcher implicitly.
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-Xlint:deprecation")
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    filteringCharset = "UTF-8"
    val versionForResources = pluginVersion
    filesMatching("plugin.yml") {
        expand("version" to versionForResources)
    }
}

tasks.jar {
    archiveBaseName = "StonePortal"
    archiveVersion = pluginVersion
}

spotless {
    java {
        palantirJavaFormat(palantirVersion)
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

tasks.runServer {
    minecraftVersion(minecraftVersion)
    minHeapSize = "512M"
    maxHeapSize = "2G"
    doFirst {
        val dir = runDirectory.get().asFile
        // The old scripts copied the jar into run/plugins; run-task loads it via -add-plugin,
        // so a leftover copy would register the plugin a second time.
        dir.resolve("plugins").listFiles()
            ?.filter { it.isFile && it.name.startsWith("StonePortal-") && it.name.endsWith(".jar") }
            ?.forEach { it.delete() }
        val eula = dir.resolve("eula.txt")
        if (!eula.exists()) eula.writeText("eula=true\n")
        val props = dir.resolve("server.properties")
        if (!props.exists()) {
            props.writeText(
                """
                online-mode=false
                spawn-protection=0
                view-distance=6
                simulation-distance=6
                level-name=world
                motd=StonePortal dev server
                """.trimIndent() + "\n",
            )
        }
    }
}
