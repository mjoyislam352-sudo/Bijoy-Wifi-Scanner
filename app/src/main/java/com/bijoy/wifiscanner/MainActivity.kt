
package com.bijoy.wifiscanner

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var wifi: WifiManager
    private lateinit var list: LinearLayout
    private lateinit var status: TextView

    private var pendingSsid = ""
    private var pendingCapabilities = ""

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
            text = "BIJOY Wi-Fi Scanner 2.0"
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 20)
        }

        status = TextView(this).apply {
            text = "Wi-Fi স্ক্যান করুন এবং অনুমতি নিয়ে Connect করুন।"
            textSize = 16f
            setPadding(0, 0, 0, 15)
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
            status.text = "ফোনের Wi-Fi চালু করুন।"
            return
        }

        status.text = "Wi-Fi স্ক্যান হচ্ছে..."

        @Suppress("DEPRECATION")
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

        if (grantResults.isEmpty() ||
            grantResults[0] != PackageManager.PERMISSION_GRANTED
        ) {
            status.text = "Permission দেওয়া হয়নি।"
            return
        }

        when (requestCode) {
            22 -> scanNow()
            23 -> showConnectDialog()
        }
    }

    private fun showResults() {
        list.removeAllViews()

        val results = try {
            @Suppress("DEPRECATION")
            wifi.scanResults
        } catch (_: SecurityException) {
            emptyList()
        }

        if (results.isEmpty()) {
            status.text = "কোনো Wi-Fi পাওয়া যায়নি।"
            return
        }

        status.text = "পাওয়া Wi-Fi: ${results.size}"

        results.sortedByDescending { it.level }.forEach { r ->

            val strength = WifiManager.calculateSignalLevel(
                r.level, 5
            )

            val name = r.SSID.ifBlank { "" }

            val item = Button(this).apply {
                text = """
                    ${name.ifBlank { "Hidden Wi-Fi" }}
                    Signal: ${r.level} dBm
                    Strength: $strength/5
                    ${r.capabilities}
                    TAP TO CONNECT
                """.trimIndent()

                textSize = 14f

                isEnabled = name.isNotBlank()

                setOnClickListener {
                    pendingSsid = name
                    pendingCapabilities = r.capabilities

                    if (Build.VERSION.SDK_INT >= 33 &&
                        checkSelfPermission(
                            Manifest.permission.NEARBY_WIFI_DEVICES
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        requestPermissions(
                            arrayOf(
                                Manifest.permission.NEARBY_WIFI_DEVICES
                            ),
                            23
                        )
                    } else {
                        showConnectDialog()
                    }
                }
            }

            list.addView(item)
        }
    }

    private fun showConnectDialog() {
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(
                this,
                "এই Connect সুবিধার জন্য Android 10 বা নতুন সংস্করণ প্রয়োজন।",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val caps = pendingCapabilities.uppercase()

        val isWpa3 = caps.contains("SAE")
        val isWpa2 = caps.contains("WPA") ||
                caps.contains("PSK")

        val isOpen = !isWpa2 &&
                !caps.contains("WEP") &&
                !caps.contains("EAP")

        if (!isOpen && !isWpa2) {
            Toast.makeText(
                this,
                "এই Wi-Fi নিরাপত্তা পদ্ধতি এখন সমর্থিত নয়।",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val password = EditText(this).apply {
            hint = "Wi-Fi Password লিখুন"
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val builder = AlertDialog.Builder(this)
            .setTitle("Connect: $pendingSsid")

        if (isOpen) {
            builder.setMessage(
                "এই নেটওয়ার্কে পাসওয়ার্ড নেই। Connect করতে চান?"
            )
        } else {
            builder.setMessage(
                "নিজের বা অনুমতি পাওয়া Wi-Fi-এর সঠিক Password লিখুন।"
            )
            builder.setView(password)
        }

        builder.setNegativeButton("CANCEL", null)

        builder.setPositiveButton("CONNECT") { _, _ ->
            val pass = password.text.toString()

            if (!isOpen && pass.isBlank()) {
                Toast.makeText(
                    this,
                    "Password লিখুন।",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                addWifiNetwork(pass, isOpen, isWpa3)
            }
        }

        builder.show()
    }

    private fun addWifiNetwork(
        pass: String,
        isOpen: Boolean,
        isWpa3: Boolean
    ) {
        try {
            val builder = WifiNetworkSuggestion.Builder()
                .setSsid(pendingSsid)

            if (!isOpen) {
                if (isWpa3) {
                    builder.setWpa3Passphrase(pass)
                } else {
                    builder.setWpa2Passphrase(pass)
                }
            }

            val suggestion = builder.build()
            val suggestions = arrayListOf(suggestion)

            if (Build.VERSION.SDK_INT >= 30) {
                val intent = Intent(
                    Settings.ACTION_WIFI_ADD_NETWORKS
                ).putParcelableArrayListExtra(
                    Settings.EXTRA_WIFI_NETWORK_LIST,
                    suggestions
                )

                startActivityForResult(intent, 24)

                status.text = "Android-এর অনুমতির অপেক্ষায়..."
            } else {
                val result = wifi.addNetworkSuggestions(
                    suggestions
                )

                if (result ==
                    WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS
                ) {
                    status.text =
                        "Wi-Fi অনুরোধ পাঠানো হয়েছে। সিস্টেমের অনুমতি দিন।"

                    Toast.makeText(
                        this,
                        "Wi-Fi যোগ করার অনুরোধ পাঠানো হয়েছে।",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    status.text = "Wi-Fi যোগ করা যায়নি।"
                }
            }

        } catch (_: Exception) {
            status.text = "Connect অনুরোধ ব্যর্থ হয়েছে।"
        }
    }

    @Deprecated("Activity result callback")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 24) {
            status.text = if (resultCode == RESULT_OK) {
                "Wi-Fi যোগ করার অনুমতি দেওয়া হয়েছে।"
            } else {
                "Wi-Fi যোগ করার অনুরোধ বাতিল হয়েছে।"
            }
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
