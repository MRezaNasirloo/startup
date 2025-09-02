package net.nasirloo.startup

import android.app.Application
import kotlinx.coroutines.GlobalScope
import net.nasirloo.startup.tasks.AnalyticsTask
import net.nasirloo.startup.tasks.CircularTask
import net.nasirloo.startup.tasks.IndependentTask
import net.nasirloo.startup.tasks.LoggerTask

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        StartupManager.init(
            tasks = listOf(
                LoggerTask(),
                AnalyticsTask(),
                CircularTask(),
                IndependentTask()
            ),
            scope = GlobalScope,
            isDebug = true,
        )
    }
}