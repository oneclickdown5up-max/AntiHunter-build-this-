package com.deadman.security

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import java.io.FileInputStream
import java.nio.ByteBuffer
import kotlin.concurrent.thread

class FirewallVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var isRunning = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!isRunning) {
            setupVpn()
        }
        return START_STICKY
    }

    private fun setupVpn() {
        val builder = Builder()
        builder.setSession("DeadmanFirewall")
        // To avoid acting as a black hole for all traffic (which breaks the internet),
        // we use split-tunneling. We only route specific "malicious" subnets to the VPN.
        // For this proof of concept, we route TEST-NET-2 and TEST-NET-3 subnets.
        // Any traffic to these subnets will be intercepted, logged as an intrusion, and dropped.
        // Normal internet traffic will bypass the VPN and function normally.
        builder.addAddress("10.0.0.2", 32)
        builder.addRoute("198.51.100.0", 24)
        builder.addRoute("203.0.113.0", 24)

        try {
            vpnInterface = builder.establish()
            isRunning = true
            Log.i(TAG, "VPN established. Firewall active for target subnets.")
            broadcastLog("Firewall VPN Started. Protecting against target subnets.")

            thread {
                runFirewallLoop()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to establish VPN", e)
            broadcastLog("Failed to establish VPN: ${e.message}")
        }
    }

    private fun runFirewallLoop() {
        val fd = vpnInterface?.fileDescriptor ?: return
        val inputStream = FileInputStream(fd)
        val buffer = ByteBuffer.allocate(32767)

        while (isRunning) {
            try {
                buffer.clear()
                val length = inputStream.read(buffer.array())
                if (length > 0) {
                    inspectPacket(buffer.array(), length)
                }
            } catch (e: Exception) {
                if (isRunning) {
                    Log.e(TAG, "Error reading from VPN interface", e)
                }
            }
        }
    }

    private fun inspectPacket(packet: ByteArray, length: Int) {
        if (length < 20) return

        val version = (packet[0].toInt() and 0xF0) shr 4
        if (version == 4) {
            val srcIp = "${packet[12].toUByte()}.${packet[13].toUByte()}.${packet[14].toUByte()}.${packet[15].toUByte()}"
            val destIp = "${packet[16].toUByte()}.${packet[17].toUByte()}.${packet[18].toUByte()}.${packet[19].toUByte()}"

            val logMsg = "BLOCKED: Traffic to malicious IP $destIp"
            Log.d(TAG, logMsg)
            broadcastLog(logMsg)
        }
    }

    private fun broadcastLog(message: String) {
        val intent = Intent(ACTION_LOG_UPDATE)
        intent.putExtra(EXTRA_LOG_MESSAGE, message)
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    override fun onDestroy() {
        isRunning = false
        vpnInterface?.close()
        broadcastLog("Firewall VPN Stopped.")
        super.onDestroy()
    }

    companion object {
        private const val TAG = "FirewallVpnService"
        const val ACTION_LOG_UPDATE = "com.deadman.security.LOG_UPDATE"
        const val EXTRA_LOG_MESSAGE = "log_message"
    }
}
