plugins {
    id("com.gradleup.shadow") version "9.0.0-beta4"
}

dependencies {
    implementation(project(":api"))
    implementation(project(":core"))

    compileOnly("io.papermc.paper:paper-api:${property("paperApiVersion")}")

    // Runtime-resolved via Paper PluginLoader (MavenLibraryResolver) to keep JAR lean
    compileOnly("com.zaxxer:HikariCP:6.2.1")
    compileOnly("com.github.luben:zstd-jni:1.5.7-2")

    // Soft-depend compile-only APIs (optional hooks resolved dynamically)
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("org.geysermc.floodgate:api:2.2.3-SNAPSHOT")
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),
        "name" to project.property("pluginName").toString(),
        "author" to project.property("pluginAuthor").toString()
    )
    inputs.properties(props)
    filesMatching("paper-plugin.yml") {
        expand(props)
    }
}

tasks.shadowJar {
    archiveBaseName.set("NexusSkywars")
    archiveClassifier.set("")
    archiveVersion.set(project.version.toString())
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
