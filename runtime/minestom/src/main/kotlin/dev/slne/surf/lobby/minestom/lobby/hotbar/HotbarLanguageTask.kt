package dev.slne.surf.lobby.minestom.lobby.hotbar

import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.api.minestom.extension.SchedulerManager
import net.minestom.server.timer.Task
import net.minestom.server.timer.TaskSchedule

/**
 * Every second rebuilds the hotbar of every player whose language changed since it was rendered.
 * surf-core announces no language change, so the language is polled.
 */
object HotbarLanguageTask {
    @Volatile
    private var task: Task? = null

    fun start() {
        task = SchedulerManager.scheduleTask({
            for (player in ConnectionManager.onlinePlayers) {
                HotbarItems.refreshIfLanguageChanged(player)
            }
        }, TaskSchedule.tick(20), TaskSchedule.tick(20))
    }

    fun stop() {
        task?.cancel()
        task = null
    }
}
