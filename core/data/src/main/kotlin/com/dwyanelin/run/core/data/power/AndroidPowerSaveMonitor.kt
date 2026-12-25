package com.dwyanelin.run.core.data.power

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.dwyanelin.run.core.domain.model.PowerSaveLocationImpact
import com.dwyanelin.run.core.domain.port.PowerSaveMonitor
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal object PowerSavePolicyEvaluator {
    fun evaluate(isPowerSaveMode: Boolean): PowerSaveLocationImpact = if (isPowerSaveMode) {
        PowerSaveLocationImpact.SCREEN_OFF_RESTRICTED
    } else {
        PowerSaveLocationImpact.NONE
    }
}

@Singleton
public class AndroidPowerSaveMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) : PowerSaveMonitor {
    private val powerManager: PowerManager? =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private val mutableLocationImpact = MutableStateFlow(readCurrentImpact())
    public override val locationImpact: StateFlow<PowerSaveLocationImpact> =
        mutableLocationImpact.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                refresh()
            }
        }
    }

    init {
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun refresh() {
        mutableLocationImpact.value = readCurrentImpact()
    }

    private fun readCurrentImpact(): PowerSaveLocationImpact =
        PowerSavePolicyEvaluator.evaluate(powerManager?.isPowerSaveMode == true)
}
