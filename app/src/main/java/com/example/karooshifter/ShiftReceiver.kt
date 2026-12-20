package com.example.karooshifter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ShiftReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_SHIFT_UP = "com.example.karooshifter.SHIFT_UP"
        const val ACTION_SHIFT_DOWN = "com.example.karooshifter.SHIFT_DOWN"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SHIFT_UP -> KickrController.shift(context, +1)
            ACTION_SHIFT_DOWN -> KickrController.shift(context, -1)
        }
    }
}
