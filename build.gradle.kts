import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import dev.slne.surf.api.gradle.util.slneReleases

buildscript {
    repositories {
        gradlePluginPortal()
        maven("https://reposilite.slne.dev/releases")
    }
    dependencies {
        classpath("dev.slne.surf.api:surf-api-gradle-plugin:+")
    }
}

allprojects {
    group = "dev.slne.surf.lobby"
    version = findProperty("version") as String

    // surf-api's withCore…() adds surf-core-api-* as "+"; pin the restructured 3.0 API.
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "dev.slne.surf.core" && requested.name.startsWith("surf-core-api-")) {
                useVersion("3.0.0")
                because("surf-core 3.0.0 restructured the API (dev.slne.surf.core.api.*)")
            }
        }
    }
}

subprojects {
    tasks.withType<ShadowJar>().configureEach {
        relocate("dev.slne.surf.event.data", "dev.slne.surf.lobby.libs.event.data")
        relocate("dev.slne.surf.event.state", "dev.slne.surf.lobby.libs.event.state")
    }

    afterEvaluate {
        plugins.withType<PublishingPlugin> {
            configure<PublishingExtension> {
                repositories {
                    slneReleases()
                }
            }
        }
    }
}
