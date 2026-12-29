package com.example

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.nfc.GateIsoDepReader
import com.example.nfc.NfcStatusHelper
import com.example.ui.AppDestination
import com.example.ui.PyTapApp
import com.example.ui.PyTapViewModel
import com.example.ui.theme.PyTapPhoneTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as PyTapApplication).container

    private val viewModel: PyTapViewModel by viewModels {
        PyTapViewModel.factory(appContainer)
    }

    private lateinit var gateReader: GateIsoDepReader

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        gateReader = GateIsoDepReader(
            gateRepository = appContainer.gateRepository,
            sessionBus = appContainer.sessionBus,
            repeatReadGuard = appContainer.repeatReadGuard,
            scope = lifecycleScope,
        )

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.updateNfcAvailability(NfcStatusHelper.checkAvailability(this@MainActivity))
                viewModel.currentDestination.collectLatest { destination ->
                    syncReaderMode(destination)
                }
            }
        }

        setContent {
            PyTapPhoneTheme {
                PyTapApp(
                    viewModel = viewModel,
                    onOpenNfcSettings = ::openNfcSettings,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.updateNfcAvailability(NfcStatusHelper.checkAvailability(this))
        syncReaderMode(viewModel.currentDestination.value)
    }

    override fun onPause() {
        gateReader.disable(this)
        viewModel.setGateReaderActive(false)
        super.onPause()
    }

    private fun syncReaderMode(destination: AppDestination) {
        val availability = NfcStatusHelper.checkAvailability(this)
        viewModel.updateNfcAvailability(availability)

        if (destination == AppDestination.GATE && availability.hasNfcHardware && availability.isNfcEnabled) {
            val enabled = gateReader.enable(
                activity = this,
                stationProvider = { viewModel.selectedStation.value },
                modeProvider = { viewModel.gateMode.value },
                onOutcome = { outcome -> viewModel.onGateReadOutcome(outcome) },
            )
            viewModel.setGateReaderActive(enabled)
        } else {
            gateReader.disable(this)
            viewModel.setGateReaderActive(false)
        }
    }

    private fun openNfcSettings() {
        val intent = Intent(Settings.ACTION_NFC_SETTINGS)
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        }
    }
}
