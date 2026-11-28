package cl.conatacoch.colectivos.conductor

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import cl.conatacoch.colectivos.R
import cl.conatacoch.colectivos.data.SessionStore
import cl.conatacoch.colectivos.data.SolicitudViaje
import cl.conatacoch.colectivos.data.SolicitudesManager
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import cl.conatacoch.colectivos.utils.NotificationHelper

class RouteActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var sessionStore: SessionStore
    private lateinit var voiceFeedback: VoiceFeedback
    private lateinit var panicAlertController: PanicAlertController

    private var solicitudesHandler: Handler? = null
    private var solicitudesRunnable: Runnable? = null
    private var ultimaSolicitudNotificadaId: String? = null
    private var solicitudDescartadaId: String? = null

    data class ParadaConductor(
        val orden: Int,
        val calle: String,
        val detalle: String,
        val geoPoint: GeoPoint
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().userAgentValue = packageName

        enableEdgeToEdge()
        setContentView(R.layout.activity_route)
        AccessibilityPreferences.applyTo(this)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        sessionStore = SessionStore(this)
        voiceFeedback = VoiceFeedback(this)
        panicAlertController = PanicAlertController(this, this, sessionStore, voiceFeedback)

        mapView = findViewById(R.id.map_view)
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)

        setupRutaSeleccionada()
        setupBottomNav()
        setupPanicButton()
        NotificationHelper.crearCanalSiEsNecesario(this)
        iniciarMonitoreoSolicitudes()
    }

    private fun setupRutaSeleccionada() {
        val rutaId = sessionStore.getSelectedRouteId() ?: "105"
        val nroLinea = sessionStore.getSelectedRouteNroLinea() ?: "105"

        val tvBadgeLineaTop = findViewById<TextView>(R.id.tv_badge_linea_top)
        val tvRouteTopTitle = findViewById<TextView>(R.id.tv_route_top_title)
        val tvRouteTopDest = findViewById<TextView>(R.id.tv_route_top_dest)
        val btnCenterMap = findViewById<ImageView>(R.id.btn_center_map)

        val paradas: List<ParadaConductor>
        val centroPoint: GeoPoint
        val nombreRuta: String
        val subtituloRuta: String
        val badgeText: String

        when {
            rutaId.contains("1") && !rutaId.contains("105") -> {
                // Línea 1 · TRATCEN (Santiago ↔ Vitacura)
                centroPoint = GeoPoint(-33.4270, -70.6380)
                nombreRuta = "Línea 1 · TRATCEN S.A."
                subtituloRuta = "Av. Cardenal Caro ↔ Tabancura / Kennedy"
                badgeText = "1"
                paradas = listOf(
                    ParadaConductor(1, "Av. Cardenal José María Caro", "Santiago · Inicio de trazado", GeoPoint(-33.4338, -70.6502)),
                    ParadaConductor(2, "Puente La Paz", "Santiago Centro · Conexión Mapocho", GeoPoint(-33.4312, -70.6485)),
                    ParadaConductor(3, "Av. Santa María", "Recoleta · Eje ribereño", GeoPoint(-33.4270, -70.6380)),
                    ParadaConductor(4, "Av. Vitacura", "Vitacura · Paradero comercial", GeoPoint(-33.4080, -70.5980)),
                    ParadaConductor(5, "Tabancura / Kennedy", "Vitacura · Paradero terminal", GeoPoint(-33.3875, -70.5520))
                )
            }
            rutaId.contains("MP") || rutaId.contains("500007") -> {
                // Servicio María Pinto
                centroPoint = GeoPoint(-33.5110, -71.0500)
                nombreRuta = "Recorrido María Pinto"
                subtituloRuta = "Plaza de Armas María Pinto ↔ Terminal San Borja"
                badgeText = "MP"
                paradas = listOf(
                    ParadaConductor(1, "Plaza de Armas María Pinto", "María Pinto · Inicio de recorrido", GeoPoint(-33.5220, -71.1210)),
                    ParadaConductor(2, "Ruta G-74 F (Cruce Ibacache)", "María Pinto · Parada intermedia", GeoPoint(-33.5110, -71.0500)),
                    ParadaConductor(3, "Autopista del Sol / Pajaritos", "Maipú · Conexión intermodal", GeoPoint(-33.4830, -70.7350)),
                    ParadaConductor(4, "Terminal San Borja", "Estación Central · Fin de recorrido", GeoPoint(-33.4530, -70.6780))
                )
            }
            else -> {
                // Por defecto: Línea 105 · AGRETACOMBO (Melipilla)
                centroPoint = GeoPoint(-33.6930, -71.2110)
                nombreRuta = "Línea 105 · AGRETACOMBO"
                subtituloRuta = "Av. Manso ↔ Circunvalación Santa Teresa"
                badgeText = "105"
                paradas = listOf(
                    ParadaConductor(1, "Av. Manso", "Melipilla · Inicio recorrido", GeoPoint(-33.6865, -71.2161)),
                    ParadaConductor(2, "Silva Chávez", "Melipilla · Centro comercial", GeoPoint(-33.6895, -71.2138)),
                    ParadaConductor(3, "Av. Vicuña Mackenna", "Melipilla · Eje principal", GeoPoint(-33.6930, -71.2110)),
                    ParadaConductor(4, "Av. José Massoud", "Melipilla · Zona residencial", GeoPoint(-33.6965, -71.2078)),
                    ParadaConductor(5, "Ruta G-74 F (Puertas Blancas)", "Melipilla · Sector rural", GeoPoint(-33.7020, -71.2025)),
                    ParadaConductor(6, "Circunvalación Santa Teresa", "Melipilla · Terminal de retorno", GeoPoint(-33.7090, -71.1955))
                )
            }
        }

        tvBadgeLineaTop?.text = badgeText
        tvRouteTopTitle?.text = nombreRuta
        tvRouteTopDest?.text = subtituloRuta

        // Centrado inicial del mapa
        val mapController = mapView.controller
        mapController.setZoom(14.5)
        mapController.setCenter(centroPoint)

        findViewById<View>(R.id.btn_accessibility_route)?.setOnClickListener {
            AccessibilityPreferences.showAccessibilityDialog(this)
        }
        btnCenterMap?.setOnClickListener {
            mapController.animateTo(centroPoint)
            mapController.setZoom(15.0)
            Toast.makeText(this, "Centrado en el recorrido", Toast.LENGTH_SHORT).show()
        }

        // Limpiar overlays y trazar ruta completa con Polyline y Marcadores de Paraderos
        mapView.overlays.clear()

        // 1. Trazado Polyline de la ruta
        val polyline = Polyline().apply {
            outlinePaint.color = Color.parseColor("#00A859")
            outlinePaint.strokeWidth = 12f
            paradas.forEach { addPoint(it.geoPoint) }
        }
        mapView.overlays.add(polyline)

        // 2. Marcadores para CADA paradero del recorrido
        paradas.forEach { parada ->
            val marker = Marker(mapView).apply {
                position = parada.geoPoint
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Paradero ${parada.orden}: ${parada.calle}"
                snippet = parada.detalle
            }
            mapView.overlays.add(marker)
        }

        // 3. Marcador del Móvil del Conductor
        val primerPunto = paradas.firstOrNull()?.geoPoint ?: centroPoint
        val markerConductor = Marker(mapView).apply {
            position = primerPunto
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = "Tu Colectivo en servicio ($nombreRuta)"
            snippet = "En ruta activa · Conductor oficial"
        }
        mapView.overlays.add(markerConductor)
        mapView.invalidate()

        // Configuración de la lista de paraderos flotante
        setupParaderosPanel(paradas)
    }

    private fun setupParaderosPanel(paradas: List<ParadaConductor>) {
        val tvParaderosTitulo = findViewById<TextView>(R.id.tv_paraderos_titulo)
        val tvParaderosSubtitulo = findViewById<TextView>(R.id.tv_paraderos_subtitulo)
        val btnToggle = findViewById<LinearLayout>(R.id.btn_toggle_paraderos_list)
        val scrollParaderos = findViewById<View>(R.id.scroll_paraderos_dinamicos)
        val ivArrow = findViewById<ImageView>(R.id.iv_arrow_paraderos)
        val llParadas = findViewById<LinearLayout>(R.id.ll_paradas_dinamicas)

        tvParaderosTitulo?.text = "Paraderos de tu recorrido (${paradas.size})"
        val proxima = paradas.getOrNull(1) ?: paradas.firstOrNull()
        tvParaderosSubtitulo?.text = "Próximo: ${proxima?.calle ?: "Inicio"} · Toca para ver lista"

        var expandido = false
        btnToggle?.setOnClickListener {
            expandido = !expandido
            scrollParaderos?.visibility = if (expandido) View.VISIBLE else View.GONE
            ivArrow?.rotation = if (expandido) 180f else 0f
        }

        llParadas?.removeAllViews()
        paradas.forEach { p ->
            val itemLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, 10, 0, 10)
                isClickable = true
                isFocusable = true
                setBackgroundResource(android.R.drawable.list_selector_background)

                setOnClickListener {
                    mapView.controller.animateTo(p.geoPoint)
                    mapView.controller.setZoom(16.5)
                    Toast.makeText(this@RouteActivity, "Paradero ${p.orden}: ${p.calle}", Toast.LENGTH_SHORT).show()
                }
            }

            val tvNumero = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(64, 64)
                gravity = android.view.Gravity.CENTER
                setBackgroundResource(if (p.orden == 1) R.drawable.bg_circle_yellow else R.drawable.bg_circle_gray)
                text = "${p.orden}"
                setTextColor(Color.WHITE)
                paint.isFakeBoldText = true
                textSize = 13f
            }

            val tvInfo = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = 20
                }
            }

            val tvCalle = TextView(this).apply {
                text = p.calle
                setTextColor(Color.WHITE)
                textSize = 14f
                paint.isFakeBoldText = true
            }

            val tvDetalle = TextView(this).apply {
                text = p.detalle
                setTextColor(Color.parseColor("#9EABA2"))
                textSize = 11f
            }

            tvInfo.addView(tvCalle)
            tvInfo.addView(tvDetalle)

            itemLayout.addView(tvNumero)
            itemLayout.addView(tvInfo)

            llParadas?.addView(itemLayout)
        }
    }

    private fun iniciarMonitoreoSolicitudes() {
        solicitudesHandler = Handler(Looper.getMainLooper())
        solicitudesRunnable = object : Runnable {
            override fun run() {
                verificarSolicitudesNuevas()
                solicitudesHandler?.postDelayed(this, 3000)
            }
        }
        solicitudesHandler?.post(solicitudesRunnable!!)
    }

    private fun verificarSolicitudesNuevas() {
        if (!sessionStore.recibePasajeros()) {
            ultimaSolicitudNotificadaId = null
            actualizarUISolicitudes(emptyList())
            return
        }
        val rutaId = sessionStore.getSelectedRouteId() ?: "105"
        val conductorNombre = sessionStore.getUserName()
        lifecycleScope.launch {
            val pendientes = SolicitudesManager.sincronizarConBackend(
                context = this@RouteActivity,
                lineaIdFiltro = rutaId,
                conductorFiltro = conductorNombre
            )
            if (sessionStore.recibePasajeros()) actualizarUISolicitudes(pendientes)
        }
    }

    private fun actualizarUISolicitudes(pendientes: List<SolicitudViaje>) {
        val cardPeticion = findViewById<MaterialCardView>(R.id.card_peticion_flotante)
        val btnPill = findViewById<MaterialCardView>(R.id.btn_toggle_peticiones)
        val tvPillCount = findViewById<TextView>(R.id.tv_peticiones_count_pill)

        if (pendientes.isEmpty()) {
            btnPill?.visibility = View.GONE
            cardPeticion?.visibility = View.GONE
            return
        }

        // Mostrar píldora
        btnPill?.visibility = View.VISIBLE
        tvPillCount?.text = if (pendientes.size == 1) "1 pasajero esperando"
            else "${pendientes.size} pasajeros esperando"

        btnPill?.setOnClickListener {
            cardPeticion?.visibility = if (cardPeticion?.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }

        val solicitud = pendientes.first()

        // Si es una solicitud nueva que no habíamos alertado con voz y no fue descartada
        if (solicitud.id != ultimaSolicitudNotificadaId && solicitud.id != solicitudDescartadaId) {
            ultimaSolicitudNotificadaId = solicitud.id
            cardPeticion?.visibility = View.VISIBLE

            val mensajeVoz = if (solicitud.metodoPago == "EFECTIVO") {
                "Atención conductor. Nueva solicitud de pasajero en ${solicitud.paraderoNombre}. Pago en efectivo por ${solicitud.tarifa} pesos."
            } else {
                "Atención conductor. Nueva reserva pagada con RutPay en ${solicitud.paraderoNombre}."
            }
            voiceFeedback.speak(mensajeVoz)
            NotificationHelper.notificarNuevaSolicitud(this, solicitud)
        }

        // Enlazar datos en la ficha de pasajero
        val ficha = cardPeticion ?: return
        MatchUi.enlazar(ficha, solicitud)
        val btnAceptar = ficha.findViewById<MaterialButton>(R.id.match_btn_aceptar)
        val btnMarcarAbordo = ficha.findViewById<MaterialButton>(R.id.match_btn_secundario)
        val btnCerrar = ficha.findViewById<ImageView>(R.id.match_btn_cerrar)
        btnMarcarAbordo.text = "Marcar a bordo"

        btnCerrar?.setOnClickListener {
            solicitudDescartadaId = solicitud.id
            cardPeticion?.visibility = View.GONE
        }

        btnAceptar?.setOnClickListener {
            SolicitudesManager.actualizarEstado(this, solicitud.id, "ACEPTADA")
            val libres = (sessionStore.getAsientosDisponibles() - solicitud.asientos).coerceAtLeast(0)
            sessionStore.setAsientosDisponibles(libres)
            cl.conatacoch.colectivos.data.AsientosManager.publicar(this, sessionStore)
            voiceFeedback.speak("Solicitud aceptada. Dirigiéndose a ${solicitud.paraderoNombre}")
            cardPeticion?.visibility = View.GONE
            MatchUi.mostrarConfirmacion(this, solicitud, sessionStore.getUserName(), "Continuar")
            verificarSolicitudesNuevas()
        }

        btnMarcarAbordo?.setOnClickListener {
            SolicitudesManager.actualizarEstado(this, solicitud.id, "A_BORDO")
            val avisoCobro = if (solicitud.metodoPago == "EFECTIVO") {
                "Pasajero a bordo. Cobro de $${solicitud.tarifa} en efectivo registrado."
            } else {
                "Pasajero a bordo. Asiento pagado por RutPay."
            }
            voiceFeedback.speak(avisoCobro)
            Toast.makeText(this, avisoCobro, Toast.LENGTH_LONG).show()
            cardPeticion?.visibility = View.GONE
            verificarSolicitudesNuevas()
        }
    }

    private fun setupBottomNav() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.selectedItemId = R.id.nav_route

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                R.id.nav_route -> true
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

    private fun setupPanicButton() {
        panicAlertController.bind(findViewById(R.id.btn_panic))
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
        verificarSolicitudesNuevas()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }

    override fun onDestroy() {
        solicitudesHandler?.removeCallbacksAndMessages(null)
        voiceFeedback.close()
        super.onDestroy()
    }
}
