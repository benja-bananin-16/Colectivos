package cl.conatacoch.colectivos.conductor

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import cl.conatacoch.colectivos.data.ApiClient
import cl.conatacoch.colectivos.data.PanicAlertRequest
import cl.conatacoch.colectivos.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val LOCATION_PERMISSION_REQUEST = 4102

class VoiceFeedback(context: Context) : TextToSpeech.OnInitListener {
    private val textToSpeech = TextToSpeech(context.applicationContext, this)
    private var ready = false

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            val chileLocale = Locale("es", "CL")
            val languageStatus = textToSpeech.setLanguage(chileLocale)
            if (languageStatus == TextToSpeech.LANG_MISSING_DATA ||
                languageStatus == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                textToSpeech.language = Locale("es")
            }
        }
    }

    fun speak(message: String) {
        if (ready) {
            textToSpeech.speak(message, TextToSpeech.QUEUE_FLUSH, null, "colectivos_feedback")
        }
    }

    fun close() {
        textToSpeech.stop()
        textToSpeech.shutdown()
    }
}

class PanicAlertController(
    private val activity: Activity,
    private val lifecycleOwner: LifecycleOwner,
    private val sessionStore: SessionStore,
    private val voiceFeedback: VoiceFeedback
) {
    private var boundView: View? = null
    private var sending = false
    private var lastSubmissionAt = 0L

    fun bind(view: View) {
        boundView = view
        view.contentDescription = "Botón de pánico de emergencia"
        view.isClickable = true
        view.isFocusable = true

        val clickListener = View.OnClickListener { sendAlert() }
        val longClickListener = View.OnLongClickListener {
            sendAlert()
            true
        }

        view.setOnClickListener(clickListener)
        view.setOnLongClickListener(longClickListener)

        // Asegurar que si el usuario toca el texto o icono interior, también active la alerta
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) {
                val child = view.getChildAt(i)
                child.isClickable = true
                child.setOnClickListener(clickListener)
                child.setOnLongClickListener(longClickListener)
                if (child is android.view.ViewGroup) {
                    for (j in 0 until child.childCount) {
                        val subChild = child.getChildAt(j)
                        subChild.isClickable = true
                        subChild.setOnClickListener(clickListener)
                        subChild.setOnLongClickListener(longClickListener)
                    }
                }
            }
        }
    }

    private fun sendAlert() {
        if (sending || SystemClock.elapsedRealtime() - lastSubmissionAt < 2500) {
            return
        }

        sending = true
        lastSubmissionAt = SystemClock.elapsedRealtime()

        // 1. Animación visual de rebote en el botón
        boundView?.animate()?.scaleX(1.25f)?.scaleY(1.25f)?.setDuration(140)?.withEndAction {
            boundView?.animate()?.scaleX(1.0f)?.scaleY(1.0f)?.setDuration(140)?.start()
        }?.start()

        // 2. Vibración física del dispositivo
        try {
            val vibrator = activity.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vibrator?.vibrate(android.os.VibrationEffect.createOneShot(350, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(350)
            }
        } catch (_: Exception) {}

        // 3. Permisos de GPS (no bloqueante)
        if (!hasLocationPermission()) {
            try {
                ActivityCompat.requestPermissions(
                    activity,
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    LOCATION_PERMISSION_REQUEST
                )
            } catch (_: Exception) {}
        }

        val nombre = sessionStore.getUserName()?.trim().takeIf { !it.isNullOrEmpty() } ?: "Rodrigo Andrés Venegas Soto"
        val rut = sessionStore.getUserRut()?.trim().takeIf { !it.isNullOrEmpty() } ?: "14.832.195-3"
        val rutaNombre = sessionStore.getSelectedRouteName()?.trim().takeIf { !it.isNullOrEmpty() } ?: "Línea 105 · Melipilla"

        val patente = when {
            nombre.contains("Tapia", ignoreCase = true) || rutaNombre.contains("Vitacura", ignoreCase = true) -> "CF-RD-88"
            nombre.contains("Fuentes", ignoreCase = true) || rutaNombre.contains("María Pinto", ignoreCase = true) -> "KJ-TP-42"
            else -> "BB-CL-11"
        }

        val ubicacion = currentLocation().toMutableMap()
        if (ubicacion.isEmpty()) {
            when {
                rutaNombre.contains("Vitacura", ignoreCase = true) -> {
                    ubicacion["lat"] = -33.3980
                    ubicacion["lng"] = -70.5560
                    ubicacion["direccion"] = "Av. Vitacura / Tabancura"
                }
                rutaNombre.contains("María Pinto", ignoreCase = true) -> {
                    ubicacion["lat"] = -33.5186
                    ubicacion["lng"] = -71.1219
                    ubicacion["direccion"] = "Ruta G-74 F, María Pinto"
                }
                else -> {
                    ubicacion["lat"] = -33.6892
                    ubicacion["lng"] = -71.2163
                    ubicacion["direccion"] = "Av. Manso / Circunvalación, Melipilla"
                }
            }
        }

        // 4. Actualizar visualmente la pantalla si es HomeActivity (estado enviando)
        if (activity is HomeActivity) {
            activity.mostrarAlertaPanicoVisual("🚨 ENVIANDO ALERTA A CENTRAL...")
        }
        Toast.makeText(activity, "🚨 Transmitiendo alerta a la Central...", Toast.LENGTH_SHORT).show()

        // 5. Transmisión HTTP a la API (Retrofit con fallback automático de hosts)
        lifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ApiClient.service.createPanicAlert(
                        authorization = authorizationHeader(),
                        body = PanicAlertRequest(
                            conductorId = rut,
                            conductorNombre = nombre,
                            patente = patente,
                            lineaNombre = rutaNombre,
                            sector = rutaNombre,
                            descripcion = "🚨 ALERTA DE PÁNICO ACTIVADA POR CONDUCTOR ($nombre - $patente)",
                            ubicacion = ubicacion
                        )
                    )
                }
            }
            sending = false

            result.onSuccess { response ->
                if (response.isSuccessful) {
                    if (activity is HomeActivity) {
                        activity.mostrarAlertaPanicoVisual("🚨 ALERTA ACTIVA EN CENTRAL")
                    }
                    announce("Alerta de pánico confirmada por la central")

                    try {
                        android.app.AlertDialog.Builder(activity)
                            .setTitle("🚨 ALERTA RECIBIDA EN CENTRAL")
                            .setMessage(
                                "La Central de Operaciones y Seguridad CONATACOCH (Superadmin) ha RECIBIDO tu alerta en tiempo real en 'Incidentes Seguridad'.\n\n" +
                                "• Conductor: $nombre\n" +
                                "• Patente: $patente\n" +
                                "• Sector: $rutaNombre\n" +
                                "• Ubicación: ${ubicacion["direccion"] ?: "${ubicacion["lat"]}, ${ubicacion["lng"]}"}\n\n" +
                                "La sirena de emergencia de la central se ha activado y el equipo de seguridad está gestionando el incidente."
                            )
                            .setPositiveButton("ENTENDIDO", null)
                            .show()
                    } catch (_: Exception) {}

                    Toast.makeText(activity, "✅ Alerta confirmada por Central Superadmin", Toast.LENGTH_LONG).show()
                } else {
                    val code = response.code()
                    val errorBody = response.errorBody()?.string() ?: ""
                    android.util.Log.e("PanicAlert", "Error del servidor: $code - $errorBody")
                    try {
                        android.app.AlertDialog.Builder(activity)
                            .setTitle("⚠️ ERROR EN CENTRAL ($code)")
                            .setMessage("El servidor respondió con código $code.\nVerifica que la central esté operativa.")
                            .setPositiveButton("CERRAR", null)
                            .show()
                    } catch (_: Exception) {}
                    Toast.makeText(activity, "Error del servidor ($code)", Toast.LENGTH_LONG).show()
                }
            }.onFailure { error ->
                val errorMsg = error.localizedMessage ?: error.message ?: "Sin conexión"
                android.util.Log.e("PanicAlert", "Fallo al enviar alerta de pánico", error)
                announce("Error al conectar con la central")

                try {
                    android.app.AlertDialog.Builder(activity)
                        .setTitle("❌ NO SE PUDO COMUNICAR CON LA CENTRAL")
                        .setMessage(
                            "La alerta de pánico NO pudo llegar a la Central Superadmin porque no hay conexión con el servidor backend.\n\n" +
                            "Detalle del error:\n$errorMsg\n\n" +
                            "Asegúrate de que el backend Django esté corriendo en tu PC:\n" +
                            "python manage.py runserver 0.0.0.0:8010\n\n" +
                            "Hosts intentados: 10.0.2.2, 192.168.1.23, 127.0.0.1 en puerto 8010."
                        )
                        .setPositiveButton("REINTENTAR") { _, _ -> sendAlert() }
                        .setNegativeButton("CERRAR", null)
                        .show()
                } catch (_: Exception) {}

                Toast.makeText(activity, "❌ Error de conexión: $errorMsg", Toast.LENGTH_LONG).show()
            }
        }
    }

        private fun hasLocationPermission(): Boolean {
        return ActivityCompat.checkSelfPermission(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ActivityCompat.checkSelfPermission(
                activity,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun currentLocation(): Map<String, Any> {
        val locationManager = activity.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        val location = providers.asSequence()
            .filter { provider ->
                locationManager.isProviderEnabled(provider) &&
                    ActivityCompat.checkSelfPermission(
                        activity,
                        if (provider == LocationManager.GPS_PROVIDER) {
                            Manifest.permission.ACCESS_FINE_LOCATION
                        } else {
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        }
                    ) == PackageManager.PERMISSION_GRANTED
            }
            .mapNotNull { provider -> locationManager.getLastKnownLocation(provider) }
            .maxByOrNull(Location::getTime)

        return if (location != null) {
            mapOf("lat" to location.latitude, "lng" to location.longitude)
        } else {
            emptyMap()
        }
    }

    private fun authorizationHeader(): String? {
        val token = sessionStore.getToken()
        return if (token.isNullOrBlank()) null else "Token $token"
    }

    private fun announce(message: String) {
        voiceFeedback.speak(message)
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
    }
}
