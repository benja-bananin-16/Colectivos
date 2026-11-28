package cl.conatacoch.colectivos.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class SolicitudViaje(
    var id: String,
    val pasajeroNombre: String,
    val lineaId: String,
    val lineaNombre: String,
    val conductorId: String?,
    val tarifa: Int,
    val metodoPago: String, // "EFECTIVO" o "DEBITO"
    val paraderoNombre: String,
    val asientos: Int = 1,
    val hora: String,
    var estado: String = "PENDIENTE", // "PENDIENTE", "SOLICITADO", "ACEPTADA", "A_BORDO", "FINALIZADA", "CANCELADO"
    val timestamp: Long = System.currentTimeMillis()
) : Serializable

object SolicitudesManager {

    private const val PREFS_NAME = "colectivos_solicitudes"
    private const val KEY_SOLICITUDES = "lista_solicitudes"
    private val gson = Gson()

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Synchronized
    fun obtenerTodas(context: Context): MutableList<SolicitudViaje> {
        val json = getPrefs(context).getString(KEY_SOLICITUDES, null) ?: return mutableListOf()
        val type = object : TypeToken<MutableList<SolicitudViaje>>() {}.type
        return try {
            gson.fromJson(json, type) ?: mutableListOf()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    @Synchronized
    fun guardarLista(context: Context, lista: List<SolicitudViaje>) {
        val json = gson.toJson(lista)
        getPrefs(context).edit().putString(KEY_SOLICITUDES, json).apply()
    }

    @Synchronized
    fun limpiarTodas(context: Context) {
        getPrefs(context).edit().remove(KEY_SOLICITUDES).apply()
    }

    /**
     * Comprueba si una solicitud coincide con la línea del conductor.
     * Soporta coincidencias flexibles por número (105, 1, MP) o nombre.
     */
    fun matchesLinea(solLineaId: String, solLineaNombre: String, filtro: String?): Boolean {
        if (filtro.isNullOrBlank()) return true
        val f = filtro.trim().lowercase()
        val lid = solLineaId.trim().lowercase()
        val lnom = solLineaNombre.trim().lowercase()

        // 1. Coincidencia directa
        if (lid == f || lnom == f) return true
        if (lnom.contains(f) || f.contains(lnom)) return true

        // 2. Línea 105 (Melipilla / AGRETACOMBO)
        val esF105 = f.contains("105") || f.contains("melipilla") || f.contains("agretacombo")
        val esS105 = lid.contains("105") || lnom.contains("105") || lnom.contains("melipilla") || lnom.contains("agretacombo")
        if (esF105 && esS105) return true

        // 3. Línea 1 (TRATCEN / Santiago / Vitacura / Providencia)
        val esF1 = (f == "1" || f.contains("línea 1") || f.contains("linea 1") || f.contains("tratcen") || f.contains("vitacura")) && !f.contains("105")
        val esS1 = (lid == "1" || lnom.contains("línea 1") || lnom.contains("linea 1") || lnom.contains("tratcen") || lnom.contains("vitacura")) && !lnom.contains("105") && !lid.contains("105")
        if (esF1 && esS1) return true

        // 4. María Pinto (MP / San Borja)
        val esFMP = f.contains("mp") || f.contains("maria") || f.contains("maría") || f.contains("pinto") || f.contains("500007")
        val esSMP = lid.contains("mp") || lnom.contains("maria") || lnom.contains("maría") || lnom.contains("pinto") || lnom.contains("san borja")
        if (esFMP && esSMP) return true

        return false
    }

    /**
     * Comprueba si la solicitud fue dirigida al conductor autenticado.
     * Si el pasajero seleccionó un conductor específico (ej: Rodrigo, Carlos, Alejandra),
     * SOLO ese conductor recibe la notificación, no otros conductores.
     */
    fun matchesConductor(solConductorId: String?, conductorNombre: String?, conductorRut: String?): Boolean {
        // Si no se asignó conductor específico, cualquier conductor de la línea la puede atender
        if (solConductorId.isNullOrBlank()) return true

        val cNombre = (conductorNombre ?: "").trim().lowercase()
        val cRut = (conductorRut ?: "").trim().lowercase()
        val solC = solConductorId.trim().lowercase()

        // 1. Coincidencia directa o mutua por nombre
        if (cNombre.isNotBlank() && (solC == cNombre || solC.contains(cNombre) || cNombre.contains(solC))) {
            return true
        }

        // 2. Conductor: Rodrigo Andrés Venegas Soto
        val esSolRodrigo = solC.contains("rodrigo") || solC.contains("venegas")
        if (esSolRodrigo) {
            return cNombre.contains("rodrigo") || cNombre.contains("venegas") || cRut.contains("14.832")
        }

        // 3. Conductor: Carlos Mauricio Tapia Castillo
        val esSolCarlos = solC.contains("carlos") || solC.contains("tapia")
        if (esSolCarlos) {
            return cNombre.contains("carlos") || cNombre.contains("tapia") || cRut.contains("16.294")
        }

        // 4. Conductor: Alejandra Mariela Fuentes Vergara
        val esSolAlejandra = solC.contains("alejandra") || solC.contains("fuentes")
        if (esSolAlejandra) {
            return cNombre.contains("alejandra") || cNombre.contains("fuentes") || cRut.contains("18.105")
        }

        return false
    }

    /**
     * Registra una nueva reserva/solicitud de viaje desde la vista del pasajero.
     */
    fun registrarSolicitud(
        context: Context,
        pasajeroNombre: String,
        lineaId: String,
        lineaNombre: String,
        conductorId: String?,
        tarifa: Int,
        metodoPago: String,
        paraderoNombre: String,
        asientos: Int = 1
    ): SolicitudViaje {
        val horaActual = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val tempId = UUID.randomUUID().toString().take(8)
        val ahora = System.currentTimeMillis()

        val nueva = SolicitudViaje(
            id = tempId,
            pasajeroNombre = pasajeroNombre,
            lineaId = lineaId,
            lineaNombre = lineaNombre,
            conductorId = conductorId,
            tarifa = tarifa,
            metodoPago = metodoPago,
            paraderoNombre = paraderoNombre,
            asientos = asientos,
            hora = horaActual,
            estado = "PENDIENTE",
            timestamp = ahora
        )

        val lista = obtenerTodas(context)
        lista.add(0, nueva)
        guardarLista(context, lista)

        // Sincronizar en segundo plano con el backend
        val token = SessionStore(context).getToken()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = ApiClient.service.crearViaje(
                    authorization = if (!token.isNullOrEmpty() && !token.startsWith("token_")) "Token $token" else null,
                    body = ViajeRequest(
                        pasajeroNombre = pasajeroNombre,
                        conductorId = conductorId,
                        lineaId = lineaId,
                        lineaNombre = lineaNombre,
                        paradaNombre = paraderoNombre,
                        asientos = asientos,
                        tarifa = tarifa,
                        metodoPago = metodoPago,
                        estado = "SOLICITADO"
                    )
                )
                if (response.isSuccessful && response.body()?.id != null) {
                    val backendId = response.body()!!.id!!
                    synchronized(this@SolicitudesManager) {
                        val currentList = obtenerTodas(context)
                        val item = currentList.find { it.id == tempId }
                        if (item != null) {
                            item.id = backendId
                            guardarLista(context, currentList)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        return nueva
    }

    /**
     * Sincroniza las solicitudes pendientes con el servidor Backend.
     */
    suspend fun sincronizarConBackend(
        context: Context,
        lineaIdFiltro: String? = null,
        conductorFiltro: String? = null
    ): List<SolicitudViaje> {
        return withContext(Dispatchers.IO) {
            try {
                val token = SessionStore(context).getToken()
                val response = ApiClient.service.getViajes(
                    authorization = if (!token.isNullOrEmpty() && !token.startsWith("token_")) "Token $token" else null,
                    estado = "SOLICITADO"
                )
                if (response.isSuccessful && response.body() != null) {
                    val listaBackend = response.body()!!
                    synchronized(this@SolicitudesManager) {
                        val listaLocal = obtenerTodas(context)
                        var huboCambios = false

                        for (v in listaBackend) {
                            val vId = v.id ?: continue
                            val itemLocal = listaLocal.find { it.id == vId }
                            if (itemLocal == null) {
                                val nuevo = SolicitudViaje(
                                    id = vId,
                                    pasajeroNombre = v.pasajeroNombre ?: "Pasajero",
                                    lineaId = v.lineaId ?: (lineaIdFiltro ?: "105"),
                                    lineaNombre = v.lineaNombre ?: "Línea ${v.lineaId ?: ""}",
                                    conductorId = v.conductorId,
                                    tarifa = v.tarifa ?: 1000,
                                    metodoPago = v.metodoPago ?: "EFECTIVO",
                                    paraderoNombre = v.paradaNombre ?: "Paradero asignado",
                                    asientos = v.asientos ?: 1,
                                    hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                                    estado = "PENDIENTE",
                                    timestamp = System.currentTimeMillis()
                                )
                                listaLocal.add(0, nuevo)
                                huboCambios = true
                            } else {
                                if (v.estado != null && v.estado != itemLocal.estado && itemLocal.estado != "ACEPTADA") {
                                    itemLocal.estado = v.estado
                                    huboCambios = true
                                }
                            }
                        }

                        if (huboCambios) {
                            guardarLista(context, listaLocal)
                        }
                    }
                }
            } catch (_: Exception) {
            }
            obtenerPendientes(context, lineaIdFiltro, conductorFiltro)
        }
    }

    /**
     * Obtiene las solicitudes activas pendientes para una línea y conductor.
     * Solo considera solicitudes en estado PENDIENTE o SOLICITADO creadas recientemente (< 30 minutos).
     */
    fun obtenerPendientes(
        context: Context,
        lineaIdFiltro: String? = null,
        conductorFiltro: String? = null
    ): List<SolicitudViaje> {
        val todas = obtenerTodas(context)
        val ahora = System.currentTimeMillis()
        val limiteTiempo = 30 * 60 * 1000L // 30 minutos

        val sessionStore = SessionStore(context)
        val nombreConductor = conductorFiltro ?: sessionStore.getUserName()
        val rutConductor = sessionStore.getUserRut()

        return todas.filter { sol ->
            val esPendiente = sol.estado == "PENDIENTE" || sol.estado == "SOLICITADO"
            val esReciente = (ahora - sol.timestamp) < limiteTiempo
            val coincideLinea = matchesLinea(sol.lineaId, sol.lineaNombre, lineaIdFiltro)
            val coincideConductor = matchesConductor(sol.conductorId, nombreConductor, rutConductor)

            esPendiente && esReciente && coincideLinea && coincideConductor
        }
    }

    /**
     * Actualiza el estado de una solicitud (ej. "ACEPTADA", "A_BORDO", "FINALIZADA", "CANCELADO").
     */
    @Synchronized
    fun actualizarEstado(context: Context, solicitudId: String, nuevoEstado: String) {
        val lista = obtenerTodas(context)
        val item = lista.find { it.id == solicitudId }
        if (item != null) {
            item.estado = nuevoEstado
            guardarLista(context, lista)

            // Sincronizar con backend si es posible
            val token = SessionStore(context).getToken()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val estadoApi = when (nuevoEstado) {
                        "ACEPTADA" -> "ACEPTADO"
                        "A_BORDO" -> "EN_CURSO"
                        else -> nuevoEstado
                    }
                    ApiClient.service.actualizarEstadoViaje(
                        authorization = if (!token.isNullOrEmpty() && !token.startsWith("token_")) "Token $token" else null,
                        id = solicitudId,
                        body = ActualizarEstadoViajeRequest(estado = estadoApi)
                    )
                } catch (_: Exception) {
                }
            }
        }
    }

    /**
     * Cuenta cuántas solicitudes pendientes hay activas para este conductor.
     */
    fun contarPendientes(context: Context, lineaIdFiltro: String? = null, conductorFiltro: String? = null): Int {
        return obtenerPendientes(context, lineaIdFiltro, conductorFiltro).size
    }
}
