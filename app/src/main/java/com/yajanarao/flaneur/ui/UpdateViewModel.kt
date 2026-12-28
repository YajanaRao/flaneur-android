package com.yajanarao.flaneur.ui

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yajanarao.flaneur.BuildConfig
import com.yajanarao.flaneur.data.downloadUpdate
import com.yajanarao.flaneur.data.latestRelease
import com.yajanarao.flaneur.data.parseRelease
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("updates", 0)
    private val day = TimeUnit.DAYS.toMillis(1)
    var automatic by mutableStateOf(prefs.getBoolean("automatic", true))
        private set
    var release by mutableStateOf(runCatching { parseRelease(prefs.getString("latest", null)!!) }.getOrNull())
        private set
    var snoozed by mutableStateOf(false)
        private set
    var visible by mutableStateOf(false)
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
    var installer by mutableStateOf<Intent?>(null)
        private set

    fun toggle() {
        automatic = !automatic
        prefs.edit().putBoolean("automatic", automatic).apply()
        if (automatic) checkLatest()
    }

    fun later() {
        prefs.edit().putLong("later", System.currentTimeMillis()).apply()
        snoozed = true
        visible = false
    }

    fun checkLatest(manual: Boolean = false) {
        val now = System.currentTimeMillis()
        snoozed = now - prefs.getLong("later", 0) in 0 until day
        if (BuildConfig.DEBUG || busy || (!manual && (!automatic || visible ||
                now - prefs.getLong("checked", 0) in 0 until day))) return
        prefs.edit().putLong("checked", now).apply()
        runTask("Checking…", "Couldn’t check for updates. Try again.") {
            val json = withContext(Dispatchers.IO) { latestRelease() }
            release = parseRelease(json)
            prefs.edit().putString("latest", json).apply()
            message = if (release == null) "You’re up to date" else ""
        }
    }

    fun download() {
        val target = release ?: return
        if (busy) return
        runTask("Downloading…", "Download or verification failed. Try again.") {
            installer = withContext(Dispatchers.IO) { downloadUpdate(getApplication(), target) }
            message = ""
        }
    }

    fun consumeInstaller() {
        installer = null
    }

    private fun runTask(status: String, failure: String, action: suspend () -> Unit) {
        busy = true
        message = status
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = failure
            } finally {
                busy = false
            }
        }
    }
}
