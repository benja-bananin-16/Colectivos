package cl.conatacoch.colectivos.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Asientos libres de cada colectivo, compartidos entre conductor y pasajero.
 * El conductor es quien los modifica. Se guardan en el backend y, como respaldo
 * para probar en un solo teléfono sin servidor, también en el dispositivo.
 */
object AsientosManager {

    const val CAPACIDAD = 4

    private const val PREFS_NAME = "colectivos_asientos"

    // Id del colectivo en la vista pasajero -> RUT del conductor en el backend
    private val RUT_POR_COLECTIVO = mapOf(
        "105" to "14.832.195-3",
        "1" to "16.294.508-K",
        "MP" to "18.105.772-4"
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val envio = Mutex()

    fun colectivoIdDeConductor(rut: String?): String? {
        // 11.111.111-1 es la cuenta demo, que la app trata como la Línea 105
        if (rut == "11.111.111-1") return "105"
        return RUT_POR_COLECTIVO.entries.firstOrNull { it.value.equals(rut, ignoreCase = true) }?.key
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun leerLocal(context: Context, colectivoId: String): Int =
        prefs(context).getInt(colectivoId, CAPACIDAD)

    /** Publica los asientos del conductor: al instante en el teléfono y luego en el backend. */
    fun publicar(context: Context, rutConductor: String?, asientos: Int) {
        val colectivoId = colectivoIdDeConductor(rutConductor) ?: return
        val rutBackend = RUT_POR_COLECTIVO.getValue(colectivoId)
        val appContext = context.applicationContext
        prefs(appContext).edit().putInt(colectivoId, asientos).apply()

        scope.launch {
            // En orden y siempre con el último valor, aunque se toque varias veces seguidas
            envio.withLock {
                try {
                    ApiClient.service.actualizarAsientos(
                        rutBackend,
                        AsientosRequest(leerLocal(appContext, colectivoId))
                    )
                } catch (_: Exception) {
                    // Sin servidor: queda el valor local y se reenvía en el próximo cambio
                }
            }
        }
    }

    /** Asientos libres por id de colectivo: del backend si responde; si no, los locales. */
    suspend fun obtener(context: Context): Map<String, Int> = withContext(Dispatchers.IO) {
        try {
            val conductores = ApiClient.service.getConductores(null).body().orEmpty()
            val editor = prefs(context).edit()
            RUT_POR_COLECTIVO.forEach { (colectivoId, rut) ->
                conductores.firstOrNull { it.usuario?.rut.equals(rut, ignoreCase = true) }
                    ?.asientosDisponibles
                    ?.let { editor.putInt(colectivoId, it) }
            }
            editor.apply()
        } catch (_: Exception) {
            // Sin conexión: se usan los valores locales
        }
        locales(context)
    }

    fun locales(context: Context): Map<String, Int> =
        RUT_POR_COLECTIVO.keys.associateWith { leerLocal(context, it) }
}
