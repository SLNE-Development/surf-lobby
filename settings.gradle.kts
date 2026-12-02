pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://reposilite.slne.dev/public")
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.slne.surf.api.gradle.settings") version "+"
}

rootProject.name = "surf-lobby"

/**
 * Projects keep their artifact names (`surf-lobby-*`) while living in short directories.
 */
fun module(name: String, directory: String) {
    include(name)
    project(name).projectDir = file(directory)
}

module(":surf-lobby-api", "api")
module(":surf-lobby-core", "core")
module(":surf-lobby-core:surf-lobby-core-common", "core/core-common")
module(":surf-lobby-core:surf-lobby-core-client", "core/core-client")
module(":surf-lobby-microservice", "runtime/microservice")
module(":surf-lobby-minestom", "runtime/minestom")
