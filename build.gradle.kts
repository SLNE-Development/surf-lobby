import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import dev.slne.surf.api.gradle.util.slneReleases

buildscript {
    repositories {
        gradlePluginPortal()
        maven("https://reposilite.slne.dev/public")
    }
    dependencies {
        classpath("dev.slne.surf.api:surf-api-gradle-plugin:+")
        classpath("dev.slne.surf.microservice:surf-microservice-gradle-plugin:2.+")
    }
}

allprojects {
    group = "dev.slne.surf.lobby"
    version = findProperty("version") as String
}

/** Only the public API is published to reposilite; the plugin and the microservice ship as jars/images. */
val publishedProjects = setOf(":surf-lobby-api")

subprojects {
    // surf-event's server state and event data are shaded into the plugin; relocated so another
    // plugin shipping a different version of them cannot clash with ours. Only the plugin shades
    // them (relocating in the microservice jar trips over classes ASM cannot rewrite).
    if (path == ":surf-lobby-minestom") {
        tasks.withType<ShadowJar>().configureEach {
            relocate("dev.slne.surf.event.data", "dev.slne.surf.lobby.libs.event.data")
            relocate("dev.slne.surf.event.state", "dev.slne.surf.lobby.libs.event.state")
        }
    }

    afterEvaluate {
        plugins.withType<PublishingPlugin> {
            configure<PublishingExtension> {
                repositories {
                    slneReleases()
                }
            }
        }

        if (path !in publishedProjects) {
            tasks.withType<PublishToMavenRepository>().configureEach {
                enabled = false
            }
        }
    }
}
