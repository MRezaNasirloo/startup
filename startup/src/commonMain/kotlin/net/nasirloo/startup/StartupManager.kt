package net.nasirloo.startup

import kotlinx.coroutines.*
import kotlin.reflect.KClass
import kotlin.time.TimeSource

/**
 * Manages the initialization and execution of a list of StartupTasks.
 * It detects circular dependencies and then runs tasks concurrently,
 * respecting the defined dependency order using a two-phase latch system.
 * This manager is fully KMP compatible.
 */
object StartupManager {

    private const val TAG = "StartupManager"

    /**
     * A simple internal logger to avoid external dependencies.
     * Logging is only active when enabled via the `init` function.
     */
    private object Logger {
        private var isEnabled = false

        fun init(enabled: Boolean) {
            isEnabled = enabled
        }

        fun d(message: String, tag: String) {
            if (!isEnabled) return
            println("D/$tag: $message")
        }
        fun i(message: String, tag: String) {
            if (!isEnabled) return
            println("I/$tag: $message")
        }
        fun e(message: String, throwable: Throwable?, tag: String) {
            if (!isEnabled) return
            println("E/$tag: $message")
            throwable?.printStackTrace()
        }
    }

    /**
     * Initializes and runs the provided startup tasks within the given CoroutineScope.
     *
     * @param tasks The list of StartupTask instances to execute.
     * @param scope The CoroutineScope to launch the tasks in.
     * @param isDebug A boolean flag to enable or disable logging for the startup process. Defaults to false.
     * @return A Job representing the entire startup process. You can use this job
     * to wait for all tasks to complete or to cancel the startup process.
     */
    fun init(tasks: List<StartupTask>, scope: CoroutineScope, isDebug: Boolean = false): Job {
        Logger.init(isDebug)
        return scope.launch {
            try {
                // Phase 0: Safety Check - Fail fast if a cycle exists.
                checkForCircularDependencies(tasks)
                Logger.d("No circular dependencies found.", tag = TAG)

                val allJobs = mutableMapOf<KClass<out StartupTask>, Job>()
                val readyGate = CompletableDeferred<Unit>()

                // Phase 1: Launch all tasks. They will immediately suspend waiting for the gate.
                for (task in tasks) {
                    val taskName = task::class.simpleName ?: "AnonymousTask"
                    val job = launch(task.dispatcher() + CoroutineName(taskName)) {
                        // Wait for the 'go' signal before proceeding.
                        readyGate.await()

                        // Once the gate is open, all jobs are guaranteed to be in the map.
                        // We can now safely look up dependencies and wait for them.
                        val dependencyJobs = task.dependencies.mapNotNull { dependencyClass ->
                            allJobs[dependencyClass]
                        }

                        if (dependencyJobs.isNotEmpty()) {
                            dependencyJobs.joinAll()
                        }

                        Logger.d("Executing task: $taskName", tag = TAG)
                        val mark = TimeSource.Monotonic.markNow()
                        task.execute()
                        val duration = mark.elapsedNow()
                        Logger.d("Finished task: $taskName in $duration", tag = TAG)
                    }
                    // Immediately store the job handle in the map.
                    allJobs[task::class] = job
                }

                // Phase 2: Open the gate. This resumes all waiting tasks simultaneously.
                Logger.d("All tasks launched. Opening execution gate.", tag = TAG)
                readyGate.complete(Unit)

                // Wait for all initiated tasks to complete before marking the whole process as finished.
                allJobs.values.joinAll()
                Logger.i("All startup tasks completed.", tag = TAG)

            } catch (e: StartupException) {
                Logger.e("Error during startup initialization", throwable = e, tag = TAG)
                // Rethrow to allow the caller to handle critical startup failures.
                throw e
            }
        }
    }

    /**
     * Checks the list of startup tasks for any circular dependencies using a DFS traversal.
     *
     * @param tasks The complete list of StartupTask instances.
     * @throws StartupException if a circular dependency is detected.
     */
    @Throws(StartupException::class)
    private fun checkForCircularDependencies(tasks: List<StartupTask>) {
        val taskMap = tasks.associateBy { it::class }
        val visited = mutableSetOf<KClass<out StartupTask>>()
        val recursionStack = mutableSetOf<KClass<out StartupTask>>()

        for (task in tasks) {
            if (!visited.contains(task::class)) {
                if (detectCycleUtil(task::class, taskMap, visited, recursionStack)) {
                    val cyclePath = recursionStack.joinToString(" -> ") { it.simpleName ?: "Unknown" }
                    throw StartupException("Circular dependency detected! Cycle path: $cyclePath")
                }
            }
        }
    }

    /**
     * A recursive utility function to detect cycles using DFS.
     *
     * @return `true` if a cycle is detected, `false` otherwise.
     */
    private fun detectCycleUtil(
        taskClass: KClass<out StartupTask>,
        taskMap: Map<KClass<out StartupTask>, StartupTask>,
        visited: MutableSet<KClass<out StartupTask>>,
        recursionStack: MutableSet<KClass<out StartupTask>>
    ): Boolean {
        recursionStack.add(taskClass)

        taskMap[taskClass]?.dependencies?.forEach { dependencyClass ->
            if (recursionStack.contains(dependencyClass)) {
                return true // Cycle detected
            }
            if (!visited.contains(dependencyClass)) {
                if (detectCycleUtil(dependencyClass, taskMap, visited, recursionStack)) {
                    return true
                }
            }
        }

        recursionStack.remove(taskClass)
        visited.add(taskClass)
        return false
    }
}