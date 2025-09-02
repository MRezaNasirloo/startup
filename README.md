# Android Startup Library

A simple, lightweight Kotlin library for managing and executing ordered startup tasks in an Android application using coroutines.

## Features

*   **Dependency Management**: Define tasks that must run before others.
*   **Parallel Execution**: Tasks with no inter-dependencies are run in parallel to speed up the startup process.
*   **Coroutine-Based**: Built on Kotlin Coroutines for efficient, asynchronous execution.
*   **Cycle Detection**: Automatically detects and reports circular dependencies before any tasks are run.
*   **Dependency Injection Friendly**: Tasks can be classes with injected constructor dependencies.

## How to Use

### 1. Add the Library Files

Copy `StartupTask.kt`, `StartupManager.kt`, and `StartupException.kt` into your project's source directory.

### 2. Define Your Startup Tasks

Create a class for each startup task and implement the `StartupTask` interface. This allows you to use constructor injection for your dependencies (e.g., with Hilt or Koin).

```kotlin
import com.example.startuplib.StartupTask
import kotlinx.coroutines.delay
import kotlin.reflect.KClass

// --- Define some dummy services for injection ---
class SessionRepository
class AnalyticsService(private val sessionRepository: SessionRepository) {
    suspend fun initialize() {
        println("...AnalyticsService using SessionRepository...")
        delay(500)
    }
}

// --- Task Implementations ---

// A task for initializing the user session (no dependencies)
class SessionTask(private val sessionRepository: SessionRepository) : StartupTask {
    override suspend fun execute() {
        println("Work: Initializing Session...")
        delay(800) // Simulate network work
        println("Work: Session Initialized.")
    }
}

// A task for setting up analytics, which depends on the user session
class AnalyticsTask(private val analyticsService: AnalyticsService) : StartupTask {
    // Define the dependency using ::class syntax
    override val dependencies: List<KClass<out StartupTask>> = listOf(SessionTask::class)

    override suspend fun execute() {
        println("Work: Initializing Analytics...")
        analyticsService.initialize() // Use the injected service
        println("Work: Analytics Initialized.")
    }
}

// You can still use a Kotlin `object` for tasks without dependencies
object DatabaseTask : StartupTask {
    override suspend fun execute() {
        println("Work: Initializing Database...")
        delay(1000) // Simulate I/O work
        println("Work: Database Initialized.")
    }
}
```

### 3. Initialize the StartupManager

In your `Application` class's `onCreate` method (or using your DI framework's initialization module), create instances of your tasks and pass them to the `StartupManager`.

```kotlin
import android.app.Application
import com.example.startuplib.StartupManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MyApplication : Application() {

    // Create an application-level CoroutineScope
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()

        // --- Normally you would get these from your DI framework (Hilt, Koin, etc.) ---
        val sessionRepository = SessionRepository()
        val analyticsService = AnalyticsService(sessionRepository)
        // ---

        // Create instances of all your startup tasks
        val tasks = listOf(
            DatabaseTask,
            AnalyticsTask(analyticsService),
            SessionTask(sessionRepository)
        )

        // Initialize and run the tasks
        val startupJob = StartupManager.init(tasks, applicationScope)

        startupJob.invokeOnCompletion { throwable ->
            if (throwable != null) {
                // Handle any uncaught exceptions from the startup process,
                // including the StartupException for circular dependencies.
                println("Startup process failed: ${throwable.message}")
            } else {
                println("Startup process completed successfully.")
            }
        }
    }
}
```

## Expected Logcat Output

The library will first check for cycles. Finding none, it will launch all tasks. `SessionTask` and `DatabaseTask` will start in parallel. `AnalyticsTask` will wait for `SessionTask` to finish before it starts its own work.

```
D/StartupManager: No circular dependencies found.
D/StartupManager: All tasks launched. Opening execution gate.
D/StartupManager: Executing task: DatabaseTask
D/StartupManager: Executing task: SessionTask
D/StartupManager: Finished task: SessionTask in 815ms
D/StartupManager: Executing task: AnalyticsTask
D/StartupManager: ...AnalyticsService using SessionRepository...
D/StartupManager: Finished task: DatabaseTask in 1012ms
D/StartupManager: Finished task: AnalyticsTask in 508ms
D/StartupManager: All startup tasks completed.
```
