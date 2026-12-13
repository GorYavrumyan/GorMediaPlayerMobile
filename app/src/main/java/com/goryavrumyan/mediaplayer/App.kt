package com.goryavrumyan.mediaplayer

import android.app.Application
import android.content.Intent
import android.os.Process
import java.io.PrintWriter
import java.io.StringWriter

/** Ловит любое падение и показывает текст ошибки на экране вместо тихого закрытия. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val info = "Gor Media Center v2.1.0\n" +
                    "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}), " +
                    "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
                    "Поток: ${thread.name}\n\n$sw"
                val intent = Intent(this, CrashActivity::class.java).apply {
                    putExtra("trace", info)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(intent)
                Process.killProcess(Process.myPid())
            } catch (_: Throwable) {
                previous?.uncaughtException(thread, error)
            }
        }
    }
}
