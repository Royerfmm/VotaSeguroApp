package com.votaseguro.mobile

import android.app.Application

class VotaSeguroApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer()
    }
}
