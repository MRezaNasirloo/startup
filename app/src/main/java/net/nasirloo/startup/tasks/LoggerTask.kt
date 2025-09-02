package net.nasirloo.startup.tasks

import kotlinx.coroutines.delay
import net.nasirloo.startup.StartupTask
import kotlin.random.Random
import kotlin.reflect.KClass

class LoggerTask: StartupTask {
    override suspend fun execute() {
        println("${this::class.simpleName} started on ${Thread.currentThread().name}")
        delay(Random.nextLong(0, 1000))
        println("${this::class.simpleName} finished")
    }

    override val dependencies: List<KClass<out StartupTask>>
        get() = listOf(
            CircularTask::class
        )
}