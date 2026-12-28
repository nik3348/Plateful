package com.eightbitstack.plateful

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL

/** Collects changes an agent has queued on the user's own machine, over Tailscale.
 *  See docs/superpowers/specs/2026-12-27-connector-design.md. */
object Connector {
    val enabled = BuildConfig.CONNECTOR_URL.isNotEmpty()

    private val mutex = Mutex()

    /** False when there is nothing to connect to, or it did not work this time. */
    suspend fun sync(context: Context): Boolean {
        if (!enabled) return false
        // Before the repository is first used: without it, it would start from the sample data
        AndroidContext.applicationContext = context.applicationContext
        return mutex.withLock {
            try {
                withContext(Dispatchers.Main) { exchange(context) }
            } catch (e: IOException) {
                false
            } catch (e: JSONException) {
                false
            } catch (e: SecurityException) {
                false // the VPN does not cover this app
            }
        }
    }

    private suspend fun exchange(context: Context): Boolean {
        val vpn = vpn(context) ?: return false
        val repo = sharedRepository
        val log = AppliedLog(KeyValueStorage())
        repo.rolloverIfNeeded()
        val commands = post(vpn, repo, log)
        if (applyAll(repo, commands, log) > 0) {
            // The app's own listener does this only while a screen is open
            ReminderScheduler.sync(context, repo.state)
        }
        if (log.unsent().length() > 0) post(vpn, repo, log)
        return true
    }

    /** Tailscale's network. Sending through it, not just checking for it, keeps the data off any other. */
    @Suppress("DEPRECATION") // the replacement is a callback, and this only needs the answer now
    private fun vpn(context: Context): Network? {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        return manager.allNetworks.firstOrNull {
            manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true &&
                manager.getLinkProperties(it)?.linkAddresses.orEmpty().any { link -> isTailscaleAddress(link.address) }
        }
    }

    private suspend fun post(vpn: Network, repo: PlatefulRepository, log: AppliedLog): JSONArray {
        val results = log.unsent()
        val body = JSONObject()
            .put("snapshot", snapshot(repo.state, DateUtils.getTodayPlusDays(0)))
            .put("results", results)
            .toString()
        val reply = withContext(Dispatchers.IO) { request(vpn, body) }
        log.clearSent(results)
        return JSONObject(reply).getJSONArray("commands")
    }

    private fun request(vpn: Network, body: String): String {
        val connection = vpn.openConnection(URL(BuildConfig.CONNECTOR_URL + "/sync")) as HttpURLConnection
        try {
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer " + BuildConfig.CONNECTOR_TOKEN)
            connection.setRequestProperty("Content-Type", "application/json")
            val bytes = body.toByteArray()
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            connection.disconnect()
        }
    }
}

/** Tailscale gives every device an address in 100.64.0.0/10; other VPNs rarely do. */
internal fun isTailscaleAddress(address: InetAddress): Boolean {
    val bytes = address.address
    return bytes.size == 4 && bytes[0].toInt() == 100 && (bytes[1].toInt() and 0xC0) == 0x40
}

/** Which changes were applied, and the answers the machine has not confirmed yet. Kept in
 *  storage, so a change sent again after a lost reply is not applied again. */
class AppliedLog(private val storage: StorageProvider) {
    private val key = "connector-log"
    private val saved = storage.getString(key)?.let(::JSONObject) ?: JSONObject()

    val lastId: Long get() = saved.optLong("lastId")

    fun unsent(): JSONArray = JSONArray((saved.optJSONArray("unsent") ?: JSONArray()).toString())

    fun record(id: Long, message: String) {
        save(id, unsent().put(JSONObject().put("id", id).put("message", message)))
    }

    fun clearSent(sent: JSONArray) {
        if (sent.length() == 0) return
        val ids = (0 until sent.length()).map { sent.getJSONObject(it).getLong("id") }
        val all = unsent()
        val kept = (0 until all.length()).map { all.getJSONObject(it) }.filter { it.getLong("id") !in ids }
        save(lastId, JSONArray(kept))
    }

    private fun save(lastId: Long, unsent: JSONArray) {
        saved.put("lastId", lastId).put("unsent", unsent)
        storage.saveString(key, saved.toString())
    }
}

/** Applies the changes not seen before, oldest first. Returns how many there were. */
internal fun applyAll(repo: PlatefulRepository, commands: JSONArray, log: AppliedLog): Int {
    var count = 0
    for (i in 0 until commands.length()) {
        val entry = commands.optJSONObject(i) ?: continue
        val id = entry.optLong("id")
        if (id <= log.lastId) continue // also skips one without an id, which could not be answered
        val command = entry.optJSONObject("command")
        log.record(id, if (command == null) "error: not a command" else applyCommand(repo, command))
        count++
    }
    return count
}
