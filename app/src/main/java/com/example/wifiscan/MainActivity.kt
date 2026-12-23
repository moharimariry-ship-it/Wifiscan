package com.example.wifiscan

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.*
import java.net.*
import java.util.concurrent.*
import kotlin.concurrent.thread

class MainActivity : Activity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val prefs = getPreferences(MODE_PRIVATE)
        val found = ConcurrentHashMap.newKeySet<String>()

        val scanButton = Button(this).apply { text = "Scan WiFi" }
        val saveButton = Button(this).apply { text = "Tanda semua sebagai dikenali" }
        val routerButton = Button(this).apply { text = "Buka router (untuk blok)" }
        val output = TextView(this).apply { textSize = 16f; setTextIsSelectable(true) }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            addView(scanButton)
            addView(saveButton)
            addView(routerButton)
            addView(output)
        }
        setContentView(ScrollView(this).apply { addView(layout) })

        saveButton.setOnClickListener {
            prefs.edit().putStringSet("known", HashSet(found)).apply()
            saveButton.text = "Disimpan"
        }

        routerButton.setOnClickListener {
            val prefix = found.firstOrNull()?.substringBeforeLast(".") ?: "192.168.0"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://$prefix.1")))
        }

        scanButton.setOnClickListener {
            scanButton.isEnabled = false
            saveButton.text = "Tanda semua sebagai dikenali"
            found.clear()
            output.text = "Sedang scan...\n"
            thread {
                val ip = NetworkInterface.getNetworkInterfaces().toList()
                    .filter { it.name.startsWith("wlan") }
                    .flatMap { it.inetAddresses.toList() }
                    .firstOrNull { it is Inet4Address }?.hostAddress
                if (ip != null) {
                    val prefix = ip.substringBeforeLast(".")
                    val pool = Executors.newFixedThreadPool(32)
                    for (i in 1..254) pool.execute {
                        val host = "$prefix.$i"
                        val p = Runtime.getRuntime()
                            .exec(arrayOf("/system/bin/ping", "-c", "1", "-W", "1", host))
                        if (p.waitFor() == 0) {
                            val name = InetAddress.getByName(host).canonicalHostName
                            val me = if (host == ip) " (telefon ini)" else ""
                            found.add(host)
                            val known = prefs.getStringSet("known", emptySet())!!
                            val tag = if (host in known) "" else "  ⚠️ BARU"
                            runOnUiThread { output.append("$host  $name$me$tag\n") }
                        }
                    }
                    pool.shutdown()
                    pool.awaitTermination(2, TimeUnit.MINUTES)
                }
                runOnUiThread {
                    output.append(if (ip == null) "Sambung ke WiFi dulu." else "Selesai.")
                    scanButton.isEnabled = true
                }
            }
        }
    }
}
