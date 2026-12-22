package com.maty.alarma

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.maty.alarma.alarm.Notifications
import com.maty.alarma.data.AlarmDatabase
import com.maty.alarma.data.SettingsStore

class AlarmaApp : Application() {
    val db: AlarmDatabase by lazy {
        Room.databaseBuilder(this, AlarmDatabase::class.java, "alarmas.db").build()
    }
    val settings: SettingsStore by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }
}

val Context.app: AlarmaApp get() = applicationContext as AlarmaApp
