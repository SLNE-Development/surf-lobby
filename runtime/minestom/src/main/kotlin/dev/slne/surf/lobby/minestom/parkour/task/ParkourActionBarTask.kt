package dev.slne.surf.lobby.minestom.parkour.task

import dev.slne.surf.api.minestom.extension.SchedulerManager
import dev.slne.surf.lobby.core.client.parkour.service.ParkourActionBarService
import net.minestom.server.timer.ExecutionType
import net.minestom.server.timer.Task
import net.minestom.server.timer.TaskSchedule

/** Writes the action bar of running players every [ParkourActionBarService.UPDATE_INTERVAL_MILLIS]. */
object ParkourActionBarTask {
    private var updateTask: Task? = null

    fun start() {
        if (updateTask?.isAlive == true) {
            return
        }

        val schedule = TaskSchedule.millis(ParkourActionBarService.UPDATE_INTERVAL_MILLIS)

        updateTask = SchedulerManager.submitTask(
            {
                ParkourActionBarService.sendUpdates()
                schedule
            },
            ExecutionType.TICK_END
        )
    }

    fun stop() {
        updateTask?.cancel()
        updateTask = null
    }
}
