package com.example

import android.app.Application
import com.example.data.GateRepository
import com.example.data.StationRepository
import com.example.data.TapSessionBus
import com.example.data.local.PyTapDatabase
import com.example.rules.RepeatReadGuard

class AppContainer(application: Application) {
    val database: PyTapDatabase = PyTapDatabase.getInstance(application)
    val stationRepository: StationRepository = StationRepository(application)
    val gateRepository: GateRepository = GateRepository(
        cardAccountDao = database.cardAccountDao(),
        gateTapEventDao = database.gateTapEventDao(),
    )
    val sessionBus: TapSessionBus = TapSessionBus(application)
    val repeatReadGuard: RepeatReadGuard = RepeatReadGuard()
}

class PyTapApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
