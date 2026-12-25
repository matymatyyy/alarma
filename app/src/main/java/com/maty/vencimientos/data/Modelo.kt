package com.maty.vencimientos.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class Repeticion(val etiqueta: String) {
    NINGUNA("No se repite"),
    MENSUAL("Todos los meses"),
    ANUAL("Todos los años"),
}

@Entity(tableName = "vencimientos")
data class Vencimiento(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    /** Fecha de vencimiento como epochDay (LocalDate.toEpochDay). */
    val fecha: Long,
    val monto: Double? = null,
    val repeticion: String = Repeticion.NINGUNA.name,
    /** Día del mes original, para que el 31 vuelva a ser 31 después de febrero. */
    val diaAncla: Int = LocalDate.ofEpochDay(fecha).dayOfMonth,
    /** Cuántos días antes llega el primer aviso. */
    val avisoDias: Int = 3,
    val nota: String = "",
    /** Solo para los que no se repiten: ya está pagado. */
    val pagado: Boolean = false,
    /** Último día (epochDay) en que se mandó un aviso, para no repetirlo. */
    val ultimoAviso: Long? = null,
)

val Vencimiento.fechaLocal: LocalDate get() = LocalDate.ofEpochDay(fecha)
val Vencimiento.rep: Repeticion
    get() = runCatching { Repeticion.valueOf(repeticion) }.getOrDefault(Repeticion.NINGUNA)

@Entity(tableName = "pagos")
data class Pago(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vencimientoId: Long,
    val nombre: String,
    val fechaVencimiento: Long,
    val monto: Double?,
    val pagadoEn: Long,
)

object Fechas {
    fun hoy(): LocalDate = LocalDate.now()

    fun diasRestantes(v: Vencimiento, hoy: LocalDate = hoy()): Long = v.fecha - hoy.toEpochDay()

    fun siguiente(fecha: LocalDate, rep: Repeticion, ancla: Int): LocalDate = when (rep) {
        Repeticion.NINGUNA -> fecha
        Repeticion.MENSUAL -> fecha.plusMonths(1).let { it.withDayOfMonth(minOf(ancla, it.lengthOfMonth())) }
        Repeticion.ANUAL -> fecha.plusYears(1).let { it.withDayOfMonth(minOf(ancla, it.lengthOfMonth())) }
    }
}
