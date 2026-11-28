package com.boctv.gamepadfix

import android.app.Application

class App : Application() {
    companion object {
        /** Porta do servidor local de relatório, ou -1 se não abriu. */
        @Volatile
        var port: Int = -1
    }

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        MeusPerfis.init(this)
        BuildConfigInfo.version = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        } catch (t: Throwable) {
            "?"
        }
        port = ReportServer.start(this)
    }
}
