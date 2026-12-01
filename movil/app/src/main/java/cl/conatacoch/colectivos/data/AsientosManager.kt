package cl.conatacoch.colectivos.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class EstadoColectivo(val asientos: Int, val disponible: Boolean)

/**
 * Disponibilidad y asientos libres de cada colectivo, compartidos entre conductor y pasajero.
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

    fun leerLocal(context: Context, colectivoId: String): EstadoColectivo =
        EstadoColectivo(
            asientos = prefs(context).getInt(colectivoId, CAPACIDAD),
            disponible = prefs(context).getBoolean(claveActivo(colectivoId), false)
        )

    private fun claveActivo(colectivoId: String) = "activo_$colectivoId"

    private fun guardarLocal(editor: SharedPreferences.Editor, id: String, estado: EstadoColectivo) {
        editor.putInt(id, estado.asientos).putBoolean(claveActivo(id), estado.disponible)
    }

    /** Publica el estado del conductor: al instante en el teléfono y luego en el backend. */
    fun publicar(context: Context, sesion: SessionStore) {
        val colectivoId = colectivoIdDeConductor(sesion.getUserRut()) ?: return
        val rutBackend = RUT_POR_COLECTIVO.getValue(colectivoId)
        val appContext = context.applicationContext
        val editor = prefs(appContext).edit()
        guardarLocal(
            editor,
            colectivoId,
            EstadoColectivo(sesion.getAsientosDisponibles(), sesion.recibePasajeros())
        )
        editor.apply()

        // Se lee ahora: al cerrar sesión, el token se borra justo después de publicar.
        // Los tokens "token_..." son del modo offline y el backend no los acepta.
        val autorizacion = sesion.getToken()
            ?.takeUnless { it.isEmpty() || it.startsWith("token_") }
            ?.let { "Token $it" }

        scope.launch {
            // En orden y siempre con el último valor, aunque se toque varias veces seguidas
            envio.withLock {
                try {
                    val actual = leerLocal(appContext, colectivoId)
                    ApiClient.service.actualizarEstadoColectivo(
                        autorizacion,
                        rutBackend,
                        EstadoColectivoRequest(actual.asientos, actual.disponible)
                    )
                } catch (_: Exception) {
                    // Sin servidor: queda el valor local y se reenvía en el próximo cambio
                }
            }
        }
    }

    /** Estado por id de colectivo: del backend si responde; si no, el local. */
    suspend fun obtener(context: Context): Map<String, EstadoColectivo> = withContext(Dispatchers.IO) {
        try {
            val conductores = ApiClient.service.getConductores(null).body().orEmpty()
            val editor = prefs(context).edit()
            RUT_POR_COLECTIVO.forEach { (colectivoId, rut) ->
                val conductor =
                    conductores.firstOrNull { it.usuario?.rut.equals(rut, ignoreCase = true) }
                val asientos = conductor?.asientosDisponibles
                val disponible = conductor?.recibePasajeros
                if (asientos != null && disponible != null) {
                    guardarLocal(editor, colectivoId, EstadoColectivo(asientos, disponible))
                }
            }
            editor.apply()
        } catch (_: Exception) {
            // Sin conexión: se usan los valores locales
        }
        locales(context)
    }

    fun locales(context: Context): Map<String, EstadoColectivo> =
        RUT_POR_COLECTIVO.keys.associateWith { leerLocal(context, it) }
}
