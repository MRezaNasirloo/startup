package net.nasirloo.startup.tasks

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import net.nasirloo.startup.StartupTask
import kotlin.random.Random

class IndependentTask: StartupTask {
    override suspend fun execute() {
        println("${this::class.simpleName} started on ${Thread.currentThread().name}")
        println("${this::class.simpleName} finished")
    }

    override fun dispatcher(): CoroutineDispatcher {
        return Dispatchers.Main
    }
}