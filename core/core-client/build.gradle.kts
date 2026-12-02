import dev.slne.surf.microservice.gradle.plugin.rabbit.RabbitModule

plugins {
    id("dev.slne.surf.api.gradle.core")
    id("dev.slne.surf.microservice")
}

surfCoreApi {
    withSurfRedis()
}

surfMicroservice {
    withRabbitModule(RabbitModule.CLIENT_API)
}

dependencies {
    api(projects.surfLobbyCore.surfLobbyCoreCommon)

    // Shaded and relocated (see the root build), the event server publishes neither as a plugin.
    implementation("dev.slne.surf.event:surf-event-base-server-state:+")
    implementation("dev.slne.surf.event.data:surf-event-data-source:+")

    // surf-core (servers, profiles, settings, queue, playtime, transactions); provided at runtime
    // by the surf-core-minestom plugin.
    compileOnly(libs.surf.core.api.common)
}

sourceSets.test {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().compileClasspath
}
