package com.carui.tesla13

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter

data class CanbusVehicleState(
    val doorFl: Boolean? = null,
    val doorFr: Boolean? = null,
    val doorRl: Boolean? = null,
    val doorRr: Boolean? = null,
    val doorTrunk: Boolean? = null,
    val headlightsOn: Boolean? = null,
    val brakeLightsOn: Boolean? = null,
    val turnLeftOn: Boolean? = null,
    val turnRightOn: Boolean? = null,
    val hazardOn: Boolean? = null,
    val acLeftTemp: String? = null,
    val mrccActive: Boolean? = null,
    val mrccSetSpeed: Int? = null,
    val mrccGapLevel: Int? = null
)

class CanbusReceiver(
    private val onStateReceived: (CanbusVehicleState) -> Unit
) : BroadcastReceiver() {

    companion object {
        const val ACTION_CANBUS_UPDATE = "com.vsh.canbus.ACTION_VEHICLE_STATUS"

        fun createFilter(): IntentFilter = IntentFilter().apply {
            addAction(ACTION_CANBUS_UPDATE)
        }
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent == null) return
        if (intent.action == ACTION_CANBUS_UPDATE) {
            val state = CanbusVehicleState(
                doorFl = if (intent.hasExtra("door_fl")) intent.getBooleanExtra("door_fl", false) else null,
                doorFr = if (intent.hasExtra("door_fr")) intent.getBooleanExtra("door_fr", false) else null,
                doorRl = if (intent.hasExtra("door_rl")) intent.getBooleanExtra("door_rl", false) else null,
                doorRr = if (intent.hasExtra("door_rr")) intent.getBooleanExtra("door_rr", false) else null,
                doorTrunk = if (intent.hasExtra("door_trunk")) intent.getBooleanExtra("door_trunk", false) else null,
                headlightsOn = if (intent.hasExtra("headlight")) intent.getBooleanExtra("headlight", false) else null,
                brakeLightsOn = if (intent.hasExtra("brake")) intent.getBooleanExtra("brake", false) else null,
                turnLeftOn = if (intent.hasExtra("turn_left")) intent.getBooleanExtra("turn_left", false) else null,
                turnRightOn = if (intent.hasExtra("turn_right")) intent.getBooleanExtra("turn_right", false) else null,
                hazardOn = if (intent.hasExtra("hazard")) intent.getBooleanExtra("hazard", false) else null,
                acLeftTemp = intent.getStringExtra("ac_temp_left"),
                mrccActive = if (intent.hasExtra("mrcc_active")) intent.getBooleanExtra("mrcc_active", false) else null,
                mrccSetSpeed = if (intent.hasExtra("mrcc_speed")) intent.getIntExtra("mrcc_speed", 100) else null,
                mrccGapLevel = if (intent.hasExtra("mrcc_gap")) intent.getIntExtra("mrcc_gap", 3) else null
            )
            onStateReceived(state)
        }
    }
}
