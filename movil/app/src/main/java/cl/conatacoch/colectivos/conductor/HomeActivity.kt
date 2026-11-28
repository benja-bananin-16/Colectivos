package cl.conatacoch.colectivos.conductor

import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import cl.conatacoch.colectivos.R
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import cl.conatacoch.colectivos.data.SolicitudViaje
import cl.conatacoch.colectivos.data.SolicitudesManager
import cl.conatacoch.colectivos.utils.NotificationHelper
import cl.conatacoch.colectivos.data.ApiClient
import cl.conatacoch.colectivos.data.AsientosManager
import cl.conatacoch.colectivos.data.RutaResponse
import cl.conatacoch.colectivos.data.SeleccionarLineaRequest
import cl.conatacoch.colectivos.data.SessionStore

class HomeActivity : AppCompatActivity() {

    private var seats = 4
    private lateinit var sessionStore: SessionStore
    private lateinit var voiceFeedback: VoiceFeedback
    private lateinit var panicAlertController: PanicAlertController
    private lateinit var voiceCommandManager: VoiceCommandManager
    private var rutasDisponibles: List<RutaSimple> = listOf(
        RutaSimple("105", "Línea 105 · AGRETACOMBO (Melipilla)", "105", "13_20061_itinerario-1_principal"),
        RutaSimple("1", "Línea 1 · TRATCEN (Santiago ↔ Vitacura)", "1", "13_230001_t_principal"),
        RutaSimple("MP", "Recorrido María Pinto (María Pinto ↔ San Borja)", "MP", "13_500007_itinerario-1_principal")
    )

    data class RutaSimple(
        val id: String,
        val nombre: String,
        val nroLinea: String,
        val codigo: String
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_home)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        sessionStore = SessionStore(this)
        seats = sessionStore.getAsientosDisponibles()
        voiceFeedback = VoiceFeedback(this)
        panicAlertController = PanicAlertController(this, this, sessionStore, voiceFeedback)
        voiceCommandManager = VoiceCommandManager(this, voiceFeedback, ::handleVoiceAction)
        AccessibilityPreferences.applyTo(this)
        val nombreUsuario = sessionStore.getUserName()
        if (!nombreUsuario.isNullOrEmpty()) {
            findViewById<TextView>(R.id.tv_name)?.text = nombreUsuario
        }
        findViewById<TextView>(R.id.tv_avatar_conductor)?.text = MatchUi.iniciales(nombreUsuario)

        // Mostrar vehículo del conductor
        val tvAsientosMovil = findViewById<TextView>(R.id.tv_asientos_movil)
        val rutUsuario = sessionStore.getUserRut() ?: ""
        val movilInfo = when {
            rutUsuario.contains("14.832") || rutUsuario.contains("rodrigo") -> "Móvil BB·CL 11 (Nissan Versa)"
            rutUsuario.contains("16.294") || rutUsuario.contains("carlos") -> "Móvil CF·RD 88 (Toyota Yaris)"
            rutUsuario.contains("18.105") || rutUsuario.contains("alejandra") -> "Móvil KJ·TP 42 (Chevrolet Sail)"
            else -> "Móvil Oficial · Capacidad 4"
        }
        tvAsientosMovil?.text = movilInfo

        setupButtons()
        setupVoiceCommands()
        setupRutaActual()
        setupEstadoTurnoUI()
        cargarRutasDesdeBackend()
        NotificationHelper.crearCanalSiEsNecesario(this)
        iniciarMonitoreoSolicitudes()
    }

    private fun setupEstadoTurnoUI() {
        val turnoActivo = sessionStore.isTurnoActivo()
        val estadoActual = sessionStore.getEstadoConductor()
        actualizarEstadoVisual(estadoActual, turnoActivo)
    }

    fun mostrarAlertaPanicoVisual(mensaje: String = "🚨 ALERTA DE PÁNICO ACTIVA") {

        val cardStatusBadge = findViewById<com.google.android.material.card.MaterialCardView>(R.id.card_status_badge)

        val dotStatusBadge = findViewById<android.view.View>(R.id.dot_status_badge)

        val tvStatusBadge = findViewById<android.widget.TextView>(R.id.tv_status_badge)

        val borderTurno = findViewById<android.view.View>(R.id.border_turno)

        val tvTurnoTime = findViewById<android.widget.TextView>(R.id.tv_turno_time)

        val colorRojo = android.graphics.Color.parseColor("#FF4D3D")

        val colorRojoBg = android.graphics.Color.parseColor("#331414")



        tvStatusBadge?.text = mensaje

        tvStatusBadge?.setTextColor(colorRojo)

        dotStatusBadge?.backgroundTintList = android.content.res.ColorStateList.valueOf(colorRojo)

        cardStatusBadge?.setCardBackgroundColor(colorRojoBg)

        cardStatusBadge?.strokeColor = colorRojo

        borderTurno?.setBackgroundColor(colorRojo)

        tvTurnoTime?.text = "Señal de emergencia emitida a la Central de Seguridad"

    }




    private fun actualizarEstadoVisual(estado: String, turnoActivo: Boolean) {
        val cardStatusBadge = findViewById<MaterialCardView>(R.id.card_status_badge)
        val dotStatusBadge = findViewById<View>(R.id.dot_status_badge)
        val tvStatusBadge = findViewById<TextView>(R.id.tv_status_badge)
        val borderTurno = findViewById<View>(R.id.border_turno)
        val tvTurnoTime = findViewById<TextView>(R.id.tv_turno_time)
        val tvTurnoPos = findViewById<TextView>(R.id.tv_turno_pos)
        val btnTurno = findViewById<MaterialButton>(R.id.btn_finalizar)

        val colorVerde = Color.parseColor("#00A859")
        val colorVerdeBg = Color.parseColor("#132E1D")
        val colorAmarillo = Color.parseColor("#10B981")
        val colorAmarilloBg = Color.parseColor("#132E1D")
        val colorGris = Color.parseColor("#94A39B")
        val colorGrisBg = Color.parseColor("#1A2920")
        val colorRojo = Color.parseColor("#FF4D3D")

        if (!turnoActivo || estado == "FUERA_SERVICIO") {
            // Estado: APAGADO / FUERA DE SERVICIO
            tvStatusBadge?.text = "Fuera de servicio"
            tvStatusBadge?.setTextColor(colorGris)
            dotStatusBadge?.backgroundTintList = ColorStateList.valueOf(colorGris)
            cardStatusBadge?.setCardBackgroundColor(colorGrisBg)
            cardStatusBadge?.strokeColor = colorGris

            borderTurno?.setBackgroundColor(colorGris)
            tvTurnoTime?.text = "Sin turno activo"
            tvTurnoPos?.text = "Inicia tu turno para recibir pasajeros"

            btnTurno?.text = "Iniciar turno"
            btnTurno?.backgroundTintList = ColorStateList.valueOf(colorVerde)
        } else if (estado == "EN_LINEA") {
            // Estado: EN LÍNEA (ACTIVO)
            tvStatusBadge?.text = "En línea"
            tvStatusBadge?.setTextColor(colorVerde)
            dotStatusBadge?.backgroundTintList = ColorStateList.valueOf(colorVerde)
            cardStatusBadge?.setCardBackgroundColor(colorVerdeBg)
            cardStatusBadge?.strokeColor = colorVerde

            borderTurno?.setBackgroundColor(colorVerde)
            val horaInicio = sessionStore.getTurnoInicio() ?: "08:00"
            tvTurnoTime?.text = "Activo desde $horaInicio • En recorrido"
            tvTurnoPos?.text = "Posición en la fila virtual: 1° lugar"

            btnTurno?.text = "Finalizar turno"
            btnTurno?.backgroundTintList = ColorStateList.valueOf(colorRojo)
        } else {
            // Estado: OCUPADO
            tvStatusBadge?.text = "Ocupado"
            tvStatusBadge?.setTextColor(colorAmarillo)
            dotStatusBadge?.backgroundTintList = ColorStateList.valueOf(colorAmarillo)
            cardStatusBadge?.setCardBackgroundColor(colorAmarilloBg)
            cardStatusBadge?.strokeColor = colorAmarillo

            borderTurno?.setBackgroundColor(colorAmarillo)
            tvTurnoTime?.text = "Vehículo completo · En ruta"
            tvTurnoPos?.text = "Fuera de fila temporalmente"

            btnTurno?.text = "Finalizar turno"
            btnTurno?.backgroundTintList = ColorStateList.valueOf(colorRojo)
        }

        marcarEstadoSeleccionado(if (!turnoActivo) "FUERA_SERVICIO" else estado)
    }

    /** Resalta en el selector solo el estado actual del móvil. */
    private fun marcarEstadoSeleccionado(estado: String) {
        pintarSegmento(R.id.btn_status_online, R.id.dot_seg_online, R.id.tv_seg_online,
            estado == "EN_LINEA", R.color.brand_green)
        pintarSegmento(R.id.btn_status_busy, R.id.dot_seg_busy, R.id.tv_seg_busy,
            estado == "OCUPADO", R.color.brand_green_dark)
        pintarSegmento(R.id.btn_status_offline, R.id.dot_seg_offline, R.id.tv_seg_offline,
            estado == "FUERA_SERVICIO", R.color.card_border)
    }

    private fun pintarSegmento(cardId: Int, dotId: Int, textId: Int, activo: Boolean, fondo: Int) {
        val colorTexto = getColor(if (activo) R.color.white else R.color.text_secondary)
        findViewById<MaterialCardView>(cardId)?.apply {
            setCardBackgroundColor(if (activo) getColor(fondo) else Color.TRANSPARENT)
            isSelected = activo
        }
        findViewById<View>(dotId)?.backgroundTintList = ColorStateList.valueOf(colorTexto)
        findViewById<TextView>(textId)?.setTextColor(colorTexto)
    }

    /** Guarda los asientos y los publica para que el pasajero los vea. */
    private fun guardarAsientos() {
        sessionStore.setAsientosDisponibles(seats)
        pintarAsientos()
        publicarEstado()
    }

    /** Avisa a los pasajeros si este móvil está activo y cuántos asientos tiene. */
    private fun publicarEstado() {
        AsientosManager.publicar(this, sessionStore)
        verificarSolicitudesNuevas()
    }

    /** Dibuja los 4 asientos: verde = libre, gris = ocupado. */
    private fun pintarAsientos() {
        findViewById<TextView>(R.id.tv_seats)?.text = seats.toString()
        listOf(R.id.iv_seat_1, R.id.iv_seat_2, R.id.iv_seat_3, R.id.iv_seat_4)
            .forEachIndexed { indice, id ->
                val color = if (indice < seats) R.color.brand_green else R.color.card_border
                findViewById<ImageView>(id)?.imageTintList = ColorStateList.valueOf(getColor(color))
            }
    }

    private fun iniciarTurno() {
        val horaActual = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        sessionStore.setTurnoActivo(true)
        sessionStore.setTurnoInicio(horaActual)
        sessionStore.setEstadoConductor("EN_LINEA")
        actualizarEstadoVisual("EN_LINEA", true)
        publicarEstado()
        voiceFeedback.speak("Conductor en línea")

        val rutaActual = sessionStore.getSelectedRouteName() ?: "tu ruta"
        Toast.makeText(this, "¡Turno iniciado! Ya estás en línea en $rutaActual", Toast.LENGTH_SHORT).show()
    }

    private fun confirmarFinalizarTurno() {
        AlertDialog.Builder(this)
            .setTitle("Finalizar turno")
            .setMessage("¿Deseas finalizar tu jornada y quedar fuera de servicio?")
            .setPositiveButton("Finalizar") { _, _ ->
                sessionStore.setTurnoActivo(false)
                sessionStore.setEstadoConductor("FUERA_SERVICIO")
                sessionStore.setTurnoInicio(null)
                actualizarEstadoVisual("FUERA_SERVICIO", false)
                publicarEstado()
                voiceFeedback.speak("Conductor fuera de servicio")
                Toast.makeText(this, "Turno finalizado. Has quedado fuera de servicio.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun setupRutaActual() {
        val tvNombreRuta = findViewById<TextView>(R.id.tv_nombre_ruta_actual)
        val tvBadgeNum = findViewById<TextView>(R.id.tv_badge_linea_num)

        val rutaNombreGuardada = sessionStore.getSelectedRouteName()
        val rutaNroGuardada = sessionStore.getSelectedRouteNroLinea()
        val userRut = sessionStore.getUserRut() ?: ""
        val userName = sessionStore.getUserName()?.lowercase() ?: ""

        // Asignación automática de ruta según conductor configurado por Superadmin
        val rutaAsignadaAuto: RutaSimple = when {
            userRut.contains("16.294") || userName.contains("tapia") -> {
                rutasDisponibles.firstOrNull { it.id.contains("1") && !it.id.contains("105") } ?: rutasDisponibles[1]
            }
            userRut.contains("18.105") || userName.contains("fuentes") || userName.contains("alejandra") -> {
                rutasDisponibles.firstOrNull { it.id.contains("MP") || it.id.contains("500007") } ?: rutasDisponibles[2]
            }
            else -> {
                // Rodrigo Venegas o por defecto: Línea 105 Melipilla
                rutasDisponibles[0]
            }
        }

        if (!rutaNombreGuardada.isNullOrEmpty()) {
            tvNombreRuta?.text = rutaNombreGuardada
            tvBadgeNum?.text = rutaNroGuardada ?: rutaAsignadaAuto.nroLinea
        } else {
            tvNombreRuta?.text = rutaAsignadaAuto.nombre
            tvBadgeNum?.text = rutaAsignadaAuto.nroLinea
            sessionStore.saveSelectedRoute(rutaAsignadaAuto.id, rutaAsignadaAuto.nombre, rutaAsignadaAuto.nroLinea)
        }
    }

    private fun cargarRutasDesdeBackend() {
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    ApiClient.service.getLineas()
                }
                if (response.isSuccessful && !response.body().isNullOrEmpty()) {
                    val lineasApi = response.body()!!
                    rutasDisponibles = lineasApi.map { r ->
                        val nombreNorm = r.nombre.lowercase()
                        val nroNorm = (r.nroLinea ?: "").lowercase()
                        val idNormalizado = when {
                            nroNorm.contains("105") || nombreNorm.contains("105") -> "105"
                            (nroNorm == "1" || nombreNorm.contains("línea 1") || nombreNorm.contains("linea 1") || nombreNorm.contains("tratcen")) && !nombreNorm.contains("105") -> "1"
                            nombreNorm.contains("maria") || nombreNorm.contains("maría") || nombreNorm.contains("pinto") || (r.codigoRecorrido ?: "").contains("500007") -> "MP"
                            else -> r.nroLinea?.ifEmpty { "1" } ?: "1"
                        }
                        val nroDisplay = when (idNormalizado) {
                            "105" -> "105"
                            "1" -> "1"
                            "MP" -> "MP"
                            else -> r.nroLinea ?: "1"
                        }
                        RutaSimple(
                            id = idNormalizado,
                            nombre = r.nombre,
                            nroLinea = nroDisplay,
                            codigo = r.codigoRecorrido ?: ""
                        )
                    }
                }
            } catch (_: Exception) {
                // Si está offline o error de red, mantiene las 3 rutas precargadas
            }
        }
    }

    private fun mostrarDialogoSeleccionarRuta() {
        val nombres = rutasDisponibles.map { it.nombre }.toTypedArray()
        val rutaActualId = sessionStore.getSelectedRouteId() ?: rutasDisponibles[0].id
        val selectedIndex = rutasDisponibles.indexOfFirst { it.id == rutaActualId }.let { if (it >= 0) it else 0 }

        AlertDialog.Builder(this)
            .setTitle("Elige tu ruta para hoy")
            .setSingleChoiceItems(nombres, selectedIndex) { dialog, which ->
                val rutaElegida = rutasDisponibles[which]
                sessionStore.saveSelectedRoute(rutaElegida.id, rutaElegida.nombre, rutaElegida.nroLinea)
                setupRutaActual()
                dialog.dismiss()

                // Notificar al backend sobre la línea elegida por el conductor
                notificarSeleccionBackend(rutaElegida.id)
                Toast.makeText(this, "Ruta establecida: ${rutaElegida.nombre}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun notificarSeleccionBackend(lineaId: String) {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    ApiClient.service.seleccionarLinea(
                        authorization = "Token ${sessionStore.getToken().orEmpty()}",
                        body = SeleccionarLineaRequest(lineaId = lineaId)
                    )
                }
            } catch (_: Exception) {
                // Sin bloqueo en caso de fallo de red
            }
        }
    }

    private fun setupButtons() {
        pintarAsientos()

        findViewById<View>(R.id.btn_minus)?.setOnClickListener {
            if (seats > 0) {
                seats--
                guardarAsientos()
            }
        }

        findViewById<View>(R.id.btn_plus)?.setOnClickListener {
            if (seats < 4) {
                seats++
                guardarAsientos()
            }
        }

        // Selección de ruta
        findViewById<MaterialButton>(R.id.btn_elegir_ruta)?.setOnClickListener {
            mostrarDialogoSeleccionarRuta()
        }
        findViewById<View>(R.id.btn_accessibility_top)?.setOnClickListener {
            AccessibilityPreferences.showAccessibilityDialog(this)
        }
        findViewById<MaterialCardView>(R.id.card_linea_badge)?.setOnClickListener {
            mostrarDialogoSeleccionarRuta()
        }

        val btnOnline = findViewById<MaterialCardView>(R.id.btn_status_online)
        val btnBusy = findViewById<MaterialCardView>(R.id.btn_status_busy)
        val btnOffline = findViewById<MaterialCardView>(R.id.btn_status_offline)

        btnOnline.setOnClickListener {
            if (!sessionStore.isTurnoActivo()) {
                iniciarTurno()
            } else {
                sessionStore.setEstadoConductor("EN_LINEA")
                actualizarEstadoVisual("EN_LINEA", true)
                publicarEstado()
                voiceFeedback.speak("Estado en línea")
                Toast.makeText(this, "Estado: En línea", Toast.LENGTH_SHORT).show()
            }
        }

        btnBusy.setOnClickListener {
            if (!sessionStore.isTurnoActivo()) {
                Toast.makeText(this, "Debes iniciar tu turno para cambiar a Ocupado", Toast.LENGTH_SHORT).show()
            } else {
                sessionStore.setEstadoConductor("OCUPADO")
                actualizarEstadoVisual("OCUPADO", true)
                publicarEstado()
                voiceFeedback.speak("Estado ocupado")
                Toast.makeText(this, "Estado: Ocupado (en recorrido)", Toast.LENGTH_SHORT).show()
            }
        }

        btnOffline.setOnClickListener {
            if (sessionStore.isTurnoActivo()) {
                confirmarFinalizarTurno()
            } else {
                Toast.makeText(this, "Ya te encuentras fuera de servicio", Toast.LENGTH_SHORT).show()
            }
        }

        panicAlertController.bind(findViewById(R.id.btn_panic))
        findViewById<android.view.View?>(R.id.card_panic)?.let { panicAlertController.bind(it) }

        // Botón Iniciar / Finalizar Turno dinámico
        val btnTurnoToggle = findViewById<MaterialButton>(R.id.btn_finalizar)
        btnTurnoToggle.setOnClickListener {
            if (sessionStore.isTurnoActivo()) {
                confirmarFinalizarTurno()
            } else {
                iniciarTurno()
            }
        }

        setupBottomNav()
    }

    private fun setupVoiceCommands() {
        voiceCommandManager.bind(
            findViewById(R.id.btn_voice),
            findViewById(R.id.tv_voice_state)
        )
    }

    private fun handleVoiceAction(action: VoiceAction) {
        if (!sessionStore.isLoggedIn()) {
            voiceFeedback.speak("La sesión no es válida. Inicia sesión nuevamente")
            return
        }
        if (!sessionStore.isTurnoActivo()) {
            voiceFeedback.speak("Debes iniciar tu turno antes de realizar esta operación")
            return
        }
        voiceFeedback.speak(
            when (action) {
                VoiceAction.ACCEPT_TRIP ->
                    "No hay un viaje pendiente disponible para aceptar"
                VoiceAction.CANCEL_TRIP ->
                    "No hay un viaje activo disponible para cancelar"
                VoiceAction.ACCEPT_PASSENGERS ->
                    "No hay una solicitud de pasajeros disponible para confirmar"
            }
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        voiceCommandManager.onPermissionResult(
            requestCode,
            grantResults.isNotEmpty() &&
                grantResults.all { it == android.content.pm.PackageManager.PERMISSION_GRANTED }
        )
    }

    private fun setupBottomNav() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.selectedItemId = R.id.nav_home

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> true
                R.id.nav_route -> {
                    startActivity(Intent(this, RouteActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                R.id.nav_payments -> {
                    startActivity(Intent(this, PaymentsActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                R.id.nav_profile -> {
                    startActivity(Intent(this, ProfileActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                                R.id.nav_chat -> {
                    val intent = Intent(this, cl.conatacoch.colectivos.chat.CentralChatActivity::class.java)
                    intent.putExtra(cl.conatacoch.colectivos.chat.CentralChatActivity.EXTRA_ROL, "CONDUCTOR")
                    startActivity(intent)
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                else -> false
            }

        }
    }


    private var solicitudesHandler: Handler? = null
    private var solicitudesRunnable: Runnable? = null
    private var ultimaSolicitudNotificadaId: String? = null
    private var solicitudDescartadaId: String? = null

    private fun iniciarMonitoreoSolicitudes() {
        solicitudesHandler = Handler(Looper.getMainLooper())
        solicitudesRunnable = object : Runnable {
            override fun run() {
                verificarSolicitudesNuevas()
                solicitudesHandler?.postDelayed(this, 2500)
            }
        }
        solicitudesHandler?.post(solicitudesRunnable!!)
    }

    private fun verificarSolicitudesNuevas() {
        if (!sessionStore.recibePasajeros()) {
            // Al volver a estar en línea, una solicitud aún pendiente se muestra de nuevo
            ultimaSolicitudNotificadaId = null
            actualizarSolicitudesHome(emptyList())
            return
        }
        val rutaId = sessionStore.getSelectedRouteId() ?: "105"
        val conductorNombre = sessionStore.getUserName()
        lifecycleScope.launch {
            val pendientes = SolicitudesManager.sincronizarConBackend(
                context = this@HomeActivity,
                lineaIdFiltro = rutaId,
                conductorFiltro = conductorNombre
            )
            // El estado pudo cambiar mientras se consultaba el servidor
            if (sessionStore.recibePasajeros()) actualizarSolicitudesHome(pendientes)
        }
    }

    private fun actualizarSolicitudesHome(pendientes: List<SolicitudViaje>) {
        val cardPeticion = findViewById<MaterialCardView>(R.id.card_peticion_home) ?: return
        if (pendientes.isEmpty()) {
            cardPeticion.visibility = View.GONE
            return
        }

        val solicitud = pendientes.first()

        // Si el conductor ya cerró manualmente esta solicitud específica, no volver a mostrarla
        if (solicitud.id == solicitudDescartadaId) {
            cardPeticion.visibility = View.GONE
            return
        }

        if (solicitud.id != ultimaSolicitudNotificadaId) {
            ultimaSolicitudNotificadaId = solicitud.id
            cardPeticion.visibility = View.VISIBLE

            val mensajeVoz = if (solicitud.metodoPago == "EFECTIVO") {
                "Atención conductor. Nueva solicitud de viaje en ${solicitud.paraderoNombre}. Pago en efectivo por ${solicitud.tarifa} pesos."
            } else {
                "Atención conductor. Nueva reserva pagada con RutPay en ${solicitud.paraderoNombre}."
            }
            voiceFeedback.speak(mensajeVoz)
            NotificationHelper.notificarNuevaSolicitud(this, solicitud)
        }

        MatchUi.enlazar(cardPeticion, solicitud)
        val btnAceptar = cardPeticion.findViewById<MaterialButton>(R.id.match_btn_aceptar)
        val btnVerRuta = cardPeticion.findViewById<MaterialButton>(R.id.match_btn_secundario)
        val btnCerrar = cardPeticion.findViewById<ImageView>(R.id.match_btn_cerrar)

        btnCerrar?.setOnClickListener {
            solicitudDescartadaId = solicitud.id
            cardPeticion.visibility = View.GONE
        }

        btnAceptar?.setOnClickListener {
            SolicitudesManager.actualizarEstado(this, solicitud.id, "ACEPTADA")
            seats = (seats - solicitud.asientos).coerceAtLeast(0)
            guardarAsientos()
            voiceFeedback.speak("Solicitud aceptada. Dirigiéndose a ${solicitud.paraderoNombre}")
            cardPeticion.visibility = View.GONE
            MatchUi.mostrarConfirmacion(this, solicitud, sessionStore.getUserName(), "Ir a la ruta") {
                if (!isFinishing && !isDestroyed) {
                    startActivity(Intent(this, RouteActivity::class.java))
                    finish()
                }
            }
        }

        btnVerRuta?.setOnClickListener {
            val intent = Intent(this, RouteActivity::class.java)
            startActivity(intent)
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        AccessibilityPreferences.applyTo(this)
        seats = sessionStore.getAsientosDisponibles()
        guardarAsientos()
        verificarSolicitudesNuevas()
    }

    override fun onDestroy() {
        solicitudesHandler?.removeCallbacksAndMessages(null)
        voiceCommandManager.release()
        voiceFeedback.close()
        super.onDestroy()
    }
}
