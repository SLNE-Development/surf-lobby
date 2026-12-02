plugins {
    id("dev.slne.surf.api.gradle.minestom")
}

surfMinestomApi {
    withCoreMinestom()
    withSurfRedis()
}

minestomPluginFile {
    main = "dev.slne.surf.lobby.minestom.LobbyMinestomPlugin"
    authors = listOf("red")

    pluginDependencies {
        register("surf-rabbitmq-minestom")
        register("surf-redis-minestom")
        register("surf-player-minestom")
        register("surf-transaction-minestom")
    }
}

dependencies {
    api(projects.surfLobbyCore.surfLobbyCoreClient)

    compileOnly(libs.surf.player.api)
    compileOnly(libs.surf.transaction.api)
}

sourceSets.test {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().compileClasspath
}
