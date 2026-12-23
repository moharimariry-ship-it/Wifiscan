package com.example.wifiscan

import android.app.Activity
import android.os.Bundle
import android.widget.*
import java.net.*
import java.util.concurrent.*
import kotlin.concurrent.thread

class MainActivity : Activity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val button = Button(this).apply { text = "Scan WiFi" }
        val output = TextView(this).apply { textSize = 16f }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            addView(button)
            addView(output)
        }
        setContentView(ScrollView(this).apply { addView(layout) })

        button.setOnClickListener {
            button.isEnabled = false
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
                            runOnUiThread { output.append("$host  $name$me\n") }
                        }
                    }
                    pool.shutdown()
                    pool.awaitTermination(2, TimeUnit.MINUTES)
                }
                runOnUiThread {
                    output.append(if (ip == null) "Sambung ke WiFi dulu." else "Selesai.")
                    button.isEnabled = true
                }
            }
        }
    }
}
