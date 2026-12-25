package com.maty.vencimientos.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VencimientoDao {
    @Query("SELECT * FROM vencimientos ORDER BY pagado ASC, fecha ASC")
    fun todos(): Flow<List<Vencimiento>>

    @Query("SELECT * FROM vencimientos WHERE pagado = 0")
    suspend fun pendientes(): List<Vencimiento>

    @Query("SELECT * FROM vencimientos WHERE id = :id")
    suspend fun buscar(id: Long): Vencimiento?

    @Insert
    suspend fun insertar(v: Vencimiento): Long

    @Update
    suspend fun actualizar(v: Vencimiento)

    @Delete
    suspend fun borrar(v: Vencimiento)

    @Query("SELECT * FROM pagos ORDER BY pagadoEn DESC, id DESC")
    fun pagos(): Flow<List<Pago>>

    @Insert
    suspend fun insertarPago(p: Pago): Long

    @Query("DELETE FROM pagos WHERE id = :id")
    suspend fun borrarPago(id: Long)
}

@Database(entities = [Vencimiento::class, Pago::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): VencimientoDao

    /** Lo que hace falta para deshacer un "Pagado". */
    data class Deshacer(val original: Vencimiento, val pagoId: Long)

    suspend fun marcarPagado(v: Vencimiento): Deshacer = withTransaction {
        val pagoId = dao().insertarPago(
            Pago(
                vencimientoId = v.id,
                nombre = v.nombre,
                fechaVencimiento = v.fecha,
                monto = v.monto,
                pagadoEn = Fechas.hoy().toEpochDay(),
            )
        )
        val actualizado = if (v.rep == Repeticion.NINGUNA) {
            v.copy(pagado = true, ultimoAviso = null)
        } else {
            v.copy(fecha = Fechas.siguiente(v.fechaLocal, v.rep, v.diaAncla).toEpochDay(), ultimoAviso = null)
        }
        dao().actualizar(actualizado)
        Deshacer(v, pagoId)
    }

    suspend fun deshacer(d: Deshacer) = withTransaction {
        dao().actualizar(d.original)
        dao().borrarPago(d.pagoId)
    }

    companion object {
        @Volatile private var instancia: AppDb? = null

        fun get(context: Context): AppDb = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "vencimientos.db")
                .build().also { instancia = it }
        }
    }
}
