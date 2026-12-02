plugins {
    id("dev.slne.surf.api.gradle.minestom")
}

surfMinestomApi {
    withSurfRedis()
}

minestomPluginFile {
    main = "dev.slne.surf.lobby.minestom.LobbyMinestomPlugin"
    authors = listOf("red")

    pluginDependencies {
        // surf-api 2.5 pre-registers "surf-core-minestom" disabled unless withCoreMinestom() is used
        // (which is going away, the surf-core API is declared below instead): replace that entry.
        findByName("surf-core-minestom")?.let(::remove)

        register("surf-rabbitmq-minestom")
        register("surf-redis-minestom")
        register("surf-core-minestom")
    }
}

dependencies {
    api(projects.surfLobbyCore.surfLobbyCoreClient)

    compileOnly(libs.surf.core.api.minestom)
}

sourceSets.test {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().compileClasspath
}
