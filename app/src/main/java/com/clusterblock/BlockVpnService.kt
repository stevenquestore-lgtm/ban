package com.clusterblock

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.FileInputStream
import java.net.Inet6Address
import java.net.InetAddress

/**
 * Локальный VPN: в туннель направляются только IP заблокированных login-серверов.
 * Всё, что попало в туннель, читается и выбрасывается, поэтому подключение
 * к этим кластерам не проходит. Остальной трафик идёт мимо VPN, как обычно.
 */
class BlockVpnService : VpnService() {
    private var tun: ParcelFileDescriptor? = null
    private var worker: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopVpn()
            stopSelf()
            return START_NOT_STICKY
        }
        val ids = getSharedPreferences(Clusters.PREFS, MODE_PRIVATE)
            .getStringSet(Clusters.KEY_BLOCKED, emptySet())!!
            .mapNotNull { it.toIntOrNull() }
        val hosts = Clusters.all.filter { it.id in ids }.map { it.host }
        Thread { startVpn(hosts) }.start()
        return START_STICKY
    }

    @Synchronized
    private fun startVpn(hosts: List<String>) {
        stopVpn()
        // Резолвим до поднятия туннеля (DNS в туннель не попадает)
        val addrs = hosts.flatMap {
            runCatching { InetAddress.getAllByName(it).toList() }
                .onFailure { e -> Log.w(TAG, "DNS fail $it: $e") }
                .getOrDefault(emptyList())
        }.distinctBy { it.hostAddress }
        if (addrs.isEmpty()) { stopSelf(); return }

        val b = Builder().setSession("Блокировщик кластеров").addAddress("10.99.0.2", 32)
        if (addrs.any { it is Inet6Address }) b.addAddress("fd99::2", 128)
        for (a in addrs) b.addRoute(a, if (a is Inet6Address) 128 else 32)

        val fd = b.establish() ?: return
        tun = fd
        worker = Thread {
            val input = FileInputStream(fd.fileDescriptor)
            val buf = ByteArray(32767)
            try { while (!Thread.interrupted() && input.read(buf) >= 0) { /* drop */ } }
            catch (_: Exception) { }
        }.also { it.start() }
    }

    @Synchronized
    private fun stopVpn() {
        worker?.interrupt(); worker = null
        runCatching { tun?.close() }; tun = null
    }

    override fun onDestroy() { stopVpn(); super.onDestroy() }
    override fun onRevoke() { stopVpn(); super.onRevoke() }

    companion object {
        const val ACTION_STOP = "com.clusterblock.STOP"
        private const val TAG = "ClusterBlock"
    }
}
