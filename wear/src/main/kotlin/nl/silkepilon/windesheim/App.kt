package nl.silkepilon.windesheim

import android.app.Application
import kotlinx.coroutines.runBlocking
import nl.silkepilon.windesheim.di.AppGraph

class App : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        // TODO(Task 11): remove
        if (BuildConfig.DEBUG) {
            runBlocking { graph.settings.update { it.copy(icalKey = "6015c61d-105f-48ca-aabc-d160903aa30e") } }
        }
    }
}
