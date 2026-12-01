package cl.conatacoch.colectivos.data

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// Solicitud de Login
data class LoginRequest(
    val rut: String,
    val password: String
)

// Datos del usuario en la respuesta de autenticación
data class UsuarioResponse(
    val id: String?,
    val rut: String?,
    val nombre: String?,
    val apellido: String?,
    @SerializedName("nombre_completo") val nombreCompleto: String?,
    val email: String?,
    val telefono: String?,
    val rol: String?,
    val activo: Boolean?
)

// Respuesta devuelta por los endpoints de autenticación (/auth/login y /auth/demo/*)
data class AuthResponse(
    val token: String,
    val usuario: UsuarioResponse
)

// Datos del móvil del conductor
data class MovilResponse(
    val id: String?,
    @SerializedName("numero_interno") val numeroInterno: String?,
    val patente: String?,
    val marca: String?,
    val modelo: String?,
    val anio: Int?,
    val capacidad: Int?,
    val estado: String?
)

// Datos de paradero en trazado
data class ParadaResponse(
    val orden: Int,
    val calle: String,
    val comuna: String?
) : java.io.Serializable

// Trazado de IDA y REGRESO
data class TrazadoResponse(
    @SerializedName("IDA") val ida: List<ParadaResponse>?,
    @SerializedName("REGRESO") val regreso: List<ParadaResponse>?
) : java.io.Serializable

// Modelo completo de Ruta / Línea devuelto por la API
data class RutaResponse(
    val id: String?,
    @SerializedName("codigo_recorrido") val codigoRecorrido: String?,
    val folio: Int?,
    @SerializedName("tipo_servicio") val tipoServicio: String?,
    @SerializedName("nro_linea") val nroLinea: String?,
    @SerializedName("flota_vigente") val flotaVigente: Int?,
    val responsable: String?,
    @SerializedName("nombre_fantasia") val nombreFantasia: String?,
    @SerializedName("tipo_persona") val tipoPersona: String?,
    @SerializedName("nombre_recorrido") val nombreRecorrido: String?,
    @SerializedName("tipo_trazado") val tipoTrazado: String?,
    val nombre: String,
    val origen: Map<String, Any>?,
    val destino: Map<String, Any>?,
    val trazado: TrazadoResponse?,
    val tarifa: Int?,
    val activa: Boolean?
) : java.io.Serializable

data class SeleccionarLineaRequest(
    @SerializedName("linea_id") val lineaId: String,
    @SerializedName("conductor_id") val conductorId: String? = null
)

data class PanicAlertRequest(
    @SerializedName("conductor_id") val conductorId: String? = null,
    @SerializedName("conductor_nombre") val conductorNombre: String? = null,
    @SerializedName("patente") val patente: String? = null,
    @SerializedName("linea_nombre") val lineaNombre: String? = null,
    @SerializedName("sector") val sector: String? = null,
    @SerializedName("descripcion") val descripcion: String? = null,
    val ubicacion: Map<String, Any> = emptyMap()
)

// Respuesta del listado de conductores (/conductores/)
data class ConductorResponse(
    val id: String?,
    @SerializedName("usuario_id") val usuarioId: String?,
    @SerializedName("licencia_profesional") val licenciaProfesional: String?,
    val estado: String?,
    @SerializedName("calificacion_promedio") val calificacionPromedio: Double?,
    val usuario: UsuarioResponse?,
    val movil: MovilResponse?,
    @SerializedName("asientos_disponibles") val asientosDisponibles: Int? = null,
    @SerializedName("recibe_pasajeros") val recibePasajeros: Boolean? = null
)

data class EstadoColectivoRequest(
    @SerializedName("asientos_disponibles") val asientosDisponibles: Int,
    @SerializedName("recibe_pasajeros") val recibePasajeros: Boolean
)

// Solicitud y respuesta de Viaje / Reserva
data class ViajeRequest(
    @SerializedName("pasajero_id") val pasajeroId: String? = null,
    @SerializedName("pasajero_nombre") val pasajeroNombre: String? = null,
    @SerializedName("conductor_id") val conductorId: String? = null,
    @SerializedName("linea_id") val lineaId: String? = null,
    @SerializedName("linea_nombre") val lineaNombre: String? = null,
    @SerializedName("parada_nombre") val paradaNombre: String? = null,
    @SerializedName("asientos") val asientos: Int = 1,
    @SerializedName("tarifa") val tarifa: Int = 1000,
    @SerializedName("metodo_pago") val metodoPago: String = "EFECTIVO",
    @SerializedName("estado") val estado: String = "SOLICITADO"
)

data class ViajeResponse(
    val id: String?,
    @SerializedName("pasajero_id") val pasajeroId: String?,
    @SerializedName("pasajero_nombre") val pasajeroNombre: String?,
    @SerializedName("conductor_id") val conductorId: String?,
    @SerializedName("linea_id") val lineaId: String?,
    @SerializedName("linea_nombre") val lineaNombre: String?,
    @SerializedName("parada_nombre") val paradaNombre: String?,
    val asientos: Int?,
    @SerializedName("metodo_pago") val metodoPago: String?,
    val tarifa: Int?,
    val estado: String?,
    val inicio: String?
)

data class ActualizarEstadoViajeRequest(
    val estado: String
)

data class MensajeRequest(
    @SerializedName("canal") val canal: String,
    @SerializedName("emisor_id") val emisorId: String,
    @SerializedName("emisor_nombre") val emisorNombre: String,
    @SerializedName("emisor_rol") val emisorRol: String,
    @SerializedName("receptor_id") val receptorId: String = "CENTRAL",
    @SerializedName("receptor_nombre") val receptorNombre: String = "Central de Operaciones",
    @SerializedName("texto") val texto: String
)

data class MensajeResponse(
    val id: String?,
    val canal: String?,
    @SerializedName("emisor_id") val emisorId: String?,
    @SerializedName("emisor_nombre") val emisorNombre: String?,
    @SerializedName("emisor_rol") val emisorRol: String?,
    @SerializedName("receptor_id") val receptorId: String?,
    @SerializedName("receptor_nombre") val receptorNombre: String?,
    val texto: String?,
    val leido: Boolean?,
    @SerializedName("creado_en") val creadoEn: String?
) : java.io.Serializable


interface ApiService {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<AuthResponse>

    @POST("auth/demo/conductor")
    suspend fun loginDemoConductor(): Response<AuthResponse>

    @POST("auth/demo/pasajero")
    suspend fun loginDemoPasajero(): Response<AuthResponse>

    @GET("conductores/")
    suspend fun getConductores(@Header("Authorization") authHeader: String? = null): Response<List<ConductorResponse>>

    @PATCH("conductores/{rut}/")
    suspend fun actualizarEstadoColectivo(
        @Header("Authorization") authorization: String?,
        @Path("rut") rut: String,
        @Body body: EstadoColectivoRequest
    ): Response<ConductorResponse>

    @GET("lineas/")
    suspend fun getLineas(): Response<List<RutaResponse>>

    @POST("conductores/seleccionar-linea/")
    suspend fun seleccionarLinea(
        @Header("Authorization") authorization: String,
        @Body body: SeleccionarLineaRequest
    ): Response<Any>

    @POST("panic/")
    suspend fun createPanicAlert(
        @Header("Authorization") authorization: String? = null,
        @Body body: PanicAlertRequest
    ): Response<Map<String, Any>>

    @POST("incidentes/")
    suspend fun crearIncidente(
        @Header("Authorization") authorization: String? = null,
        @Body body: Map<String, Any>
    ): Response<Map<String, Any>>

    @POST("viajes/")
    suspend fun crearViaje(
        @Header("Authorization") authorization: String? = null,
        @Body body: ViajeRequest
    ): Response<ViajeResponse>

    @GET("viajes/")
    suspend fun getViajes(
        @Header("Authorization") authorization: String? = null,
        @Query("linea_id") lineaId: String? = null,
        @Query("conductor_id") conductorId: String? = null,
        @Query("estado") estado: String? = null
    ): Response<List<ViajeResponse>>

    @PATCH("viajes/{id}/")
    suspend fun actualizarEstadoViaje(
        @Header("Authorization") authorization: String? = null,
        @Path("id") id: String,
        @Body body: ActualizarEstadoViajeRequest
    ): Response<ViajeResponse>

    @GET("central/mensajes/")
    suspend fun getMensajes(
        @Query("canal") canal: String,
        @Query("marcar_leidos") marcarLeidos: Boolean = true,
        @Query("lector_rol") lectorRol: String? = null
    ): Response<List<MensajeResponse>>

    @POST("central/mensajes/")
    suspend fun enviarMensaje(
        @Body body: MensajeRequest
    ): Response<MensajeResponse>

}

class FallbackHostInterceptor : okhttp3.Interceptor {
    companion object {
        @Volatile
        var workingHost: String? = null
        val CANDIDATE_HOSTS = listOf("10.0.2.2", "192.168.1.23", "127.0.0.1")
    }

    override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
        val originalRequest = chain.request()
        val hostsToTry = linkedSetOf<String>()

        // 1. Priorizar el host que ya confirmamos que responde
        workingHost?.let { hostsToTry.add(it) }

        // 2. Agregar los candidatos estándar (emulador, LAN WiFi, loopback)
        hostsToTry.addAll(CANDIDATE_HOSTS)
        hostsToTry.add(originalRequest.url.host)

        var lastException: java.io.IOException? = null
        for (host in hostsToTry) {
            val targetUrl = originalRequest.url.newBuilder().host(host).build()
            val newRequest = originalRequest.newBuilder().url(targetUrl).build()
            try {
                val response = chain.proceed(newRequest)
                workingHost = host
                return response
            } catch (e: java.io.IOException) {
                lastException = e
                android.util.Log.w("ApiClient", "No responde host $host:8010 -> ${e.message}")
            }
        }
        throw lastException ?: java.io.IOException("No fue posible conectar con ningún host: $hostsToTry")
    }
}

object ApiClient {
    /**
     * URL BASE DE LA API DE CONATACOCH:
     * - Emulador Android: 10.0.2.2:8010 (rápido y nativo)
     * - Dispositivo físico en Wi-Fi: 192.168.1.23:8010
     * - Loopback local / adb reverse: 127.0.0.1:8010
     */
    const val BASE_URL: String = "http://10.0.2.2:8010/api/"

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .addInterceptor(FallbackHostInterceptor())
        .addInterceptor(loggingInterceptor)
        .build()

    val service: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
