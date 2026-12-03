package com.bijoy.wifiscanner

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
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
            showResults(intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false))
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24,24,24,24) }
        val title = TextView(this).apply { text = "BIJOY Wi-Fi Scanner"; textSize = 24f; gravity = Gravity.CENTER; setPadding(0,8,0,18) }
        status = TextView(this).apply { text = "Wi-Fi নাম ও সিগন্যাল দেখুন। পাসওয়ার্ড দেখায় না।"; textSize = 16f; setPadding(0,0,0,14) }
        val scan = Button(this).apply { text = "SCAN NETWORKS"; setOnClickListener { scanNow() } }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(title); root.addView(status); root.addView(scan); root.addView(list)
        setContentView(root)
        registerReceiver(receiver, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION))
    }
    private fun scanNow() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 22); return
        }
        if (!wifi.isWifiEnabled) { status.text = "আগে ফোনের Wi-Fi চালু করুন।"; return }
        status.text = "স্ক্যান হচ্ছে… ফোনের Location চালু রাখুন।"
        val ok = wifi.startScan()
        if (!ok) showResults(false)
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 22 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) scanNow()
        else status.text = "Wi-Fi স্ক্যানের জন্য Location permission দরকার।"
    }
    private fun showResults(updated: Boolean) {
        list.removeAllViews()
        val results = try { wifi.scanResults } catch (_: SecurityException) { emptyList() }
        if (results.isEmpty()) { status.text = "নেটওয়ার্ক পাওয়া যায়নি। Wi-Fi ও Location চালু করে আবার স্ক্যান করুন।"; return }
        status.text = "পাওয়া নেটওয়ার্ক: ${results.size} (শুধু তথ্য; পাসওয়ার্ড বের করে না)"
        results.sortedByDescending { it.level }.forEach { r ->
            val strength = WifiManager.calculateSignalLevel(r.level, 5)
            val secured = r.capabilities.contains("WPA") || r.capabilities.contains("WEP") || r.capabilities.contains("SAE")
            val card = TextView(this).apply {
                text = "\n${r.SSID.ifBlank { "(Hidden network)" }}\nসিগন্যাল: ${r.level} dBm • ${strength}/5\n${if (secured) "🔒 Password protected" else "🔓 Open network (may require sign-in)"}\n"
                textSize = 16f; setPadding(14,12,14,12)
            }
            list.addView(card)
        }
    }
    override fun onDestroy() { try { unregisterReceiver(receiver) } catch (_: Exception) {}; super.onDestroy() }
}
