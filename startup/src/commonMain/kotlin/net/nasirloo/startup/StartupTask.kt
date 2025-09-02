package net.nasirloo.startup

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlin.reflect.KClass

/**
 * An interface for a task that needs to be run at application startup.
 *
 * Users of the library should implement this interface to define a custom startup task.
 * Each task can specify its dependencies, and the StartupManager will ensure they are
 * completed before this task is executed.
 */
interface StartupTask {
    /**
     * A list of other StartupTask classes that this task depends on.
     * This task will only run after all its dependencies have been successfully completed.
     *
     * @return A list of KClass objects representing the dependent tasks. Defaults to an empty list.
     */
    val dependencies: List<KClass<out StartupTask>>
        get() = emptyList()

    /**
     * The main logic of the task. This will be executed by the StartupManager.
     * This is a suspend function, allowing for long-running or asynchronous operations.
     */
    suspend fun execute()

    /**
     * The CoroutineDispatcher on which this task should be executed.
     * This allows tasks to be configured to run on different threads (e.g., IO, Main, Default).
     *
     * @return The CoroutineDispatcher for this task. Defaults to Dispatchers.IO for background work.
     */
    fun dispatcher(): CoroutineDispatcher = Dispatchers.IO
}

