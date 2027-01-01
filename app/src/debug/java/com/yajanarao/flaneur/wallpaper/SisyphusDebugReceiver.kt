package com.yajanarao.flaneur.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.yajanarao.flaneur.data.PrefsStore

class SisyphusDebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val prefs = PrefsStore(context)
        if (intent.hasExtra(EXTRA_NOW_MILLIS)) {
            prefs.setDebugNowMillis(intent.getLongExtra(EXTRA_NOW_MILLIS, 0L))
        } else {
            prefs.setDebugNowMillis(null)
        }
    }

    companion object {
        const val ACTION = "com.yajanarao.flaneur.DEBUG_SET_TIME"
        const val EXTRA_NOW_MILLIS = "nowMillis"
    }
}
