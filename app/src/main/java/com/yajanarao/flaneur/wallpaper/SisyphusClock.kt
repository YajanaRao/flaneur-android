package com.yajanarao.flaneur.wallpaper

import android.content.Context
import com.yajanarao.flaneur.BuildConfig
import com.yajanarao.flaneur.data.PrefsStore
import java.time.Instant
import java.time.ZoneId

object SisyphusClock {
    fun now(context: Context): Instant {
        if (BuildConfig.DEBUG) {
            PrefsStore(context).getDebugNowMillis()?.let { return Instant.ofEpochMilli(it) }
        }
        return Instant.now()
    }

    fun zone(): ZoneId = ZoneId.systemDefault()
}
