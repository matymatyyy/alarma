package com.maty.vencimientos

import android.app.Application
import com.maty.vencimientos.data.AppDb
import com.maty.vencimientos.notif.Avisos

class VencimientosApp : Application() {
    val db: AppDb by lazy { AppDb.get(this) }

    override fun onCreate() {
        super.onCreate()
        Avisos.crearCanal(this)
        Avisos.programar(this, reemplazar = false)
    }
}
