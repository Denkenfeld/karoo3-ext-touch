package com.example.karooshifter

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var statusText: TextView
    private lateinit var gearText: TextView

    private val listener: (Int, String) -> Unit = { gear, status ->
        runOnUiThread {
            statusText.text = status
            gearText.text = "Gang $gear (${String.format("%+.1f %%", KickrController.gearToGrade(gear))})"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(24, 32, 24, 32)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        statusText = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.parseColor("#FFCC00"))
            gravity = Gravity.CENTER
        }

        gearText = TextView(this).apply {
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 24)
        }

        val btnPlus = Button(this).apply {
            text = "+  GANG HOCH"
            textSize = 22f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1E7E34"))
            setOnClickListener { KickrController.shift(this@MainActivity, +1) }
        }

        val btnMinus = Button(this).apply {
            text = "−  GANG RUNTER"
            textSize = 22f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#C82333"))
            setOnClickListener { KickrController.shift(this@MainActivity, -1) }
        }

        root.addView(statusText)
        root.addView(gearText)
        root.addView(btnPlus)
        root.addView(btnMinus)
        setContentView(root)

        requestBlePermissions()
    }

    private fun requestBlePermissions() {
        val perms = arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        val missing = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 1001)
        } else {
            KickrController.connect(this)
        }
    }

    override fun onStart() {
        super.onStart()
        KickrController.addListener(listener)
    }

    override fun onStop() {
        super.onStop()
        KickrController.removeListener(listener)
    }
}
