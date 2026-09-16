package nl.silkepilon.windesheim

import android.app.Application
import nl.silkepilon.windesheim.di.AppGraph

class App : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}
