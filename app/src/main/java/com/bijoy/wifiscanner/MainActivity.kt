package com.bijoy.wifiscanner

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var wifi: WifiManager
    private lateinit var list: LinearLayout
    private lateinit var status: TextView

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            showResults()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        wifi = applicationContext.getSystemService(
            Context.WIFI_SERVICE
        ) as WifiManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }

        val title = TextView(this).apply {
            text = "BIJOY Wi-Fi Scanner"
            textSize = 24f
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "Wi-Fi নেটওয়ার্ক স্ক্যান করুন।"
            textSize = 16f
        }

        val scan = Button(this).apply {
            text = "SCAN NETWORKS"
            setOnClickListener { scanNow() }
        }

        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        root.addView(title)
        root.addView(status)
        root.addView(scan)
        root.addView(list)

        setContentView(root)

        val filter = IntentFilter(
            WifiManager.SCAN_RESULTS_AVAILABLE_ACTION
        )

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }
    }

    private fun scanNow() {
        if (checkSelfPermission(
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                22
            )
            return
        }

        if (!wifi.isWifiEnabled) {
            status.text = "আগে ফোনের Wi-Fi চালু করুন।"
            return
        }

        status.text = "স্ক্যান হচ্ছে..."
        if (!wifi.startScan()) showResults()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        )

        if (requestCode == 22 &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            scanNow()
        } else {
            status.text = "Location permission প্রয়োজন।"
        }
    }

    private fun showResults() {
        list.removeAllViews()

        val results = try {
            wifi.scanResults
        } catch (_: SecurityException) {
            emptyList()
        }

        if (results.isEmpty()) {
            status.text = "কোনো নেটওয়ার্ক পাওয়া যায়নি।"
            return
        }

        status.text = "পাওয়া নেটওয়ার্ক: ${results.size}"

        results.sortedByDescending { it.level }.forEach { r ->
            val strength = WifiManager.calculateSignalLevel(
                r.level, 5
            )

            val item = TextView(this).apply {
                text = """

                    ${r.SSID.ifBlank { "(Hidden network)" }}
                    Signal: ${r.level} dBm
                    Strength: $strength/5
                    ${r.capabilities}

                """.trimIndent()
                textSize = 16f
                setPadding(12, 12, 12, 12)
            }

            list.addView(item)
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(receiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}
