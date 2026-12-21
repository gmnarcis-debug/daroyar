package com.example

import android.app.Application
import com.example.alarm.NotificationHelper
import com.example.billing.BillingManager
import com.example.billing.CafeBazaarBillingManager
import com.example.data.local.DaroYarDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.DaroYarRepository

class DaroYarApp : Application() {
    lateinit var database: DaroYarDatabase
        private set
    lateinit var repository: DaroYarRepository
        private set
    lateinit var preferences: PreferencesManager
        private set
    lateinit var billingManager: BillingManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = DaroYarDatabase.getInstance(this)
        repository = DaroYarRepository(database.dao(), database)
        preferences = PreferencesManager(this)
        billingManager = CafeBazaarBillingManager(applicationContext)
        NotificationHelper.createChannels(this)
    }
}
