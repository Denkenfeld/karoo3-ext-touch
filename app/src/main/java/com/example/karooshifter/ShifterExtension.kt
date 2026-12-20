package com.example.karooshifter

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.extension.KarooExtension
import io.hammerhead.karooext.internal.Emitter
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.DataPoint
import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.UpdateGraphicConfig
import io.hammerhead.karooext.models.ViewConfig

class VirtualGearDataType(extension: String) : DataTypeImpl(extension, "virtual-gear") {
    override fun startStream(emitter: Emitter<StreamState>) {
        val listener: (Int, String) -> Unit = { gear, _ ->
            emitter.onNext(
                StreamState.Streaming(
                    DataPoint(
                        dataTypeId = dataTypeId,
                        values = mapOf(DataType.Field.SINGLE to gear.toDouble())
                    )
                )
            )
        }
        KickrController.addListener(listener)
        emitter.setCancellable { KickrController.removeListener(listener) }
    }

    override fun startView(context: Context, config: ViewConfig, emitter: ViewEmitter) {
        emitter.onNext(UpdateGraphicConfig(showHeader = false))

        val downIntent = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, ShiftReceiver::class.java).setAction(ShiftReceiver.ACTION_SHIFT_DOWN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val upIntent = PendingIntent.getBroadcast(
            context, 2,
            Intent(context, ShiftReceiver::class.java).setAction(ShiftReceiver.ACTION_SHIFT_UP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val listener: (Int, String) -> Unit = { gear, _ ->
            val views = RemoteViews(context.packageName, R.layout.widget_shifter)
            views.setTextViewText(R.id.txt_gear, gear.toString())
            views.setTextViewText(
                R.id.txt_grade,
                String.format("%+.1f%%", KickrController.gearToGrade(gear))
            )
            views.setOnClickPendingIntent(R.id.btn_minus, downIntent)
            views.setOnClickPendingIntent(R.id.btn_plus, upIntent)
            emitter.updateView(views)
        }

        KickrController.addListener(listener)
        emitter.setCancellable { KickrController.removeListener(listener) }
    }
}

class ShifterExtension : KarooExtension("karoo-shifter", "1.1") {
    override val types: List<DataTypeImpl> by lazy {
        listOf(VirtualGearDataType(extension))
    }

    override fun onCreate() {
        super.onCreate()
        KickrController.connect(this)
    }

    override fun onBonusAction(actionId: String) {
        when (actionId) {
            "shift-up" -> KickrController.shift(this, +1)
            "shift-down" -> KickrController.shift(this, -1)
        }
    }
}
