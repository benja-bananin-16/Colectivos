package cl.conatacoch.colectivos.chat

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import cl.conatacoch.colectivos.R
import cl.conatacoch.colectivos.conductor.AccessibilityPreferences
import cl.conatacoch.colectivos.conductor.HomeActivity
import cl.conatacoch.colectivos.conductor.PaymentsActivity
import cl.conatacoch.colectivos.conductor.ProfileActivity
import cl.conatacoch.colectivos.conductor.RouteActivity
import cl.conatacoch.colectivos.data.ApiClient
import cl.conatacoch.colectivos.data.MensajeRequest
import cl.conatacoch.colectivos.data.MensajeResponse
import cl.conatacoch.colectivos.data.SessionStore
import java.util.Date

class CentralChatActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ROL = "extra_rol"
    }

    private lateinit var sessionStore: SessionStore
    private lateinit var rvMensajes: RecyclerView
    private lateinit var etMensaje: EditText
    private lateinit var btnEnviar: ImageButton
    private lateinit var layoutEmpty: LinearLayout
    private lateinit var tvChatTitle: TextView
    private lateinit var tvChatSubtitle: TextView
    private lateinit var bottomNav: BottomNavigationView
    private lateinit var scrollDestinatarios: HorizontalScrollView
    private lateinit var adapter: MensajesAdapter

    private var userRol: String = "CONDUCTOR"
    private var userId: String = "conductor_rodrigo"
    private var userName: String = "Rodrigo Venegas Soto"
    private var canalId: String = "conductor_rodrigo"
    private var receptorIdActual: String = "CENTRAL"
    private var receptorNombreActual: String = "Central de Operaciones"

    private val handler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() {
            cargarMensajes(silencioso = true)
            handler.postDelayed(this, 3000)
        }
    }

    override fun onResume() {
        super.onResume()
        AccessibilityPreferences.applyTo(this)
        handler.post(pollRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(pollRunnable)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_central_chat)
        AccessibilityPreferences.applyTo(this)

        sessionStore = SessionStore(this)
        userRol = intent.getStringExtra(EXTRA_ROL) ?: "CONDUCTOR"

        configurarIdentidad()
        configurarVistas()
        configurarDestinatariosConductor()
        configurarChips()
        configurarBottomNav()
        cargarMensajes(silencioso = false)
    }

    private fun configurarIdentidad() {
        if (userRol == "PASAJERO") {
            userId = "pasajero_mj"
            userName = "María José Muñoz"
            canalId = "pasajero_mj"
            receptorIdActual = "CENTRAL"
            receptorNombreActual = "Central de Pasajeros"
        } else {
            userRol = "CONDUCTOR"
            val storedNombre = sessionStore.getUserName()
            userId = "conductor_rodrigo"
            userName = if (!storedNombre.isNullOrBlank()) storedNombre else "Rodrigo Venegas Soto"
            canalId = "conductor_rodrigo"
            receptorIdActual = "CENTRAL"
            receptorNombreActual = "Central de Operaciones"
        }
    }

    private fun configurarVistas() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }

        tvChatTitle = findViewById(R.id.tvChatTitle)
        tvChatSubtitle = findViewById(R.id.tvChatSubtitle)
        rvMensajes = findViewById(R.id.rvMensajes)
        etMensaje = findViewById(R.id.etMensaje)
        btnEnviar = findViewById(R.id.btnEnviar)
        layoutEmpty = findViewById(R.id.layoutEmpty)
        bottomNav = findViewById(R.id.bottom_nav)
        scrollDestinatarios = findViewById(R.id.scrollDestinatarios)

        val btnBack = findViewById<ImageButton>(R.id.btnBack)
        btnBack.setOnClickListener { finish() }

        val btnAccessibility = findViewById<ImageView>(R.id.btnAccessibilityChat)
        btnAccessibility.setOnClickListener {
            AccessibilityPreferences.showAccessibilityDialog(this)
        }

        if (userRol == "PASAJERO") {
            tvChatTitle.text = "Central de Pasajeros"
            tvChatSubtitle.text = "● CONATACOCH · Asistencia al Usuario"
            bottomNav.visibility = View.GONE
            scrollDestinatarios.visibility = View.GONE
        } else {
            tvChatTitle.text = "Central CONATACOCH"
            tvChatSubtitle.text = "● Despacho y Coordinación en Ruta"
            bottomNav.visibility = View.VISIBLE
            scrollDestinatarios.visibility = View.VISIBLE
        }

        adapter = MensajesAdapter(myRole = userRol, myId = userId)
        rvMensajes.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        rvMensajes.adapter = adapter

        btnEnviar.setOnClickListener {
            enviarMensaje()
        }
    }

    private fun configurarDestinatariosConductor() {
        if (userRol != "CONDUCTOR") return

        val btnDestCentral = findViewById<TextView>(R.id.btnDestCentral)
        val btnDestFlota = findViewById<TextView>(R.id.btnDestFlota)
        val btnDestCarlos = findViewById<TextView>(R.id.btnDestCarlos)
        val btnDestAlejandra = findViewById<TextView>(R.id.btnDestAlejandra)
        val btnDestRodrigo = findViewById<TextView>(R.id.btnDestRodrigo)

        val botones = listOf(btnDestCentral, btnDestFlota, btnDestCarlos, btnDestAlejandra, btnDestRodrigo)

        fun resaltarBoton(seleccionado: TextView) {
            botones.forEach { btn ->
                if (btn == seleccionado) {
                    btn.setBackgroundResource(R.drawable.bg_payment_row_selected)
                    btn.setTextColor(ContextCompat.getColor(this, R.color.black_bg))
                    btn.setTypeface(null, android.graphics.Typeface.BOLD)
                } else {
                    btn.setBackgroundResource(R.drawable.bg_search_pill)
                    btn.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
                    btn.setTypeface(null, android.graphics.Typeface.NORMAL)
                }
            }
        }

        // 1. Central CONATACOCH
        btnDestCentral.setOnClickListener {
            resaltarBoton(btnDestCentral)
            canalId = "conductor_rodrigo"
            receptorIdActual = "CENTRAL"
            receptorNombreActual = "Central de Operaciones"
            tvChatTitle.text = "Central CONATACOCH"
            tvChatSubtitle.text = "● Despacho y Coordinación en Ruta"
            cargarMensajes(silencioso = false)
        }

        // 2. Frecuencia Flota Conductores (Canal grupal)
        btnDestFlota.setOnClickListener {
            resaltarBoton(btnDestFlota)
            canalId = "frecuencia_flota"
            receptorIdActual = "FLOTA_CONDUCTORES"
            receptorNombreActual = "Radio Flota (Todos los Conductores)"
            tvChatTitle.text = "Radio Flota Conductores"
            tvChatSubtitle.text = "● Canal Compartido en Ruta (3 Conductores)"
            cargarMensajes(silencioso = false)
        }

        // 3. Conductor Carlos Tapia (Línea 1 TRATCEN)
        btnDestCarlos.setOnClickListener {
            resaltarBoton(btnDestCarlos)
            canalId = "conductor_carlos"
            receptorIdActual = "conductor_carlos"
            receptorNombreActual = "Carlos Tapia Castillo"
            tvChatTitle.text = "Carlos Tapia Castillo"
            tvChatSubtitle.text = "● Conductor Línea 1 TRATCEN · CF-RD-88"
            cargarMensajes(silencioso = false)
        }

        // 4. Conductora Alejandra Fuentes (Línea María Pinto)
        btnDestAlejandra.setOnClickListener {
            resaltarBoton(btnDestAlejandra)
            canalId = "conductor_alejandra"
            receptorIdActual = "conductor_alejandra"
            receptorNombreActual = "Alejandra Fuentes Vergara"
            tvChatTitle.text = "Alejandra Fuentes Vergara"
            tvChatSubtitle.text = "● Conductora María Pinto · KJ-TP-42"
            cargarMensajes(silencioso = false)
        }

        // 5. Conductor Rodrigo Venegas (Línea 105 Melipilla)
        btnDestRodrigo.setOnClickListener {
            resaltarBoton(btnDestRodrigo)
            canalId = "conductor_rodrigo"
            receptorIdActual = "conductor_rodrigo"
            receptorNombreActual = "Rodrigo Venegas Soto"
            tvChatTitle.text = "Rodrigo Venegas Soto"
            tvChatSubtitle.text = "● Conductor Línea 105 Melipilla · BB-CL-11"
            cargarMensajes(silencioso = false)
        }
    }

    private fun configurarChips() {
        val chip1 = findViewById<TextView>(R.id.chip1)
        val chip2 = findViewById<TextView>(R.id.chip2)
        val chip3 = findViewById<TextView>(R.id.chip3)
        val chip4 = findViewById<TextView>(R.id.chip4)

        if (userRol == "PASAJERO") {
            chip1.text = "⏰ ¿Demora de próximo móvil?"
            chip2.text = "💰 Tarifa y recorrido"
            chip3.text = "🎒 Objeto olvidado"
            chip4.text = "💬 Consulta general"
        } else {
            chip1.text = "🚦 Tráfico pesado"
            chip2.text = "🔧 Falla mecánica"
            chip3.text = "🔄 Desvío en ruta"
            chip4.text = "❓ Reportar retraso"
        }

        val clickListener = View.OnClickListener { v ->
            val texto = (v as? TextView)?.text?.toString() ?: ""
            etMensaje.setText(texto)
            etMensaje.setSelection(texto.length)
        }

        chip1.setOnClickListener(clickListener)
        chip2.setOnClickListener(clickListener)
        chip3.setOnClickListener(clickListener)
        chip4.setOnClickListener(clickListener)
    }

    private fun configurarBottomNav() {
        if (userRol != "CONDUCTOR") return

        bottomNav.selectedItemId = R.id.nav_chat
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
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
                R.id.nav_chat -> true
                R.id.nav_profile -> {
                    startActivity(Intent(this, ProfileActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                else -> false
            }
        }
    }

    private fun cargarMensajes(silencioso: Boolean) {
        val canalACargar = canalId
        lifecycleScope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    ApiClient.service.getMensajes(
                        canal = canalACargar,
                        marcarLeidos = true,
                        lectorRol = userRol
                    )
                }

                if (res.isSuccessful && res.body() != null) {
                    val lista = res.body()!!
                    if (canalACargar == canalId) {
                        adapter.setMensajes(lista)
                        if (lista.isEmpty()) {
                            layoutEmpty.visibility = View.VISIBLE
                            rvMensajes.visibility = View.GONE
                        } else {
                            layoutEmpty.visibility = View.GONE
                            rvMensajes.visibility = View.VISIBLE
                            rvMensajes.scrollToPosition(lista.size - 1)
                        }
                    }
                } else if (!silencioso && adapter.itemCount == 0) {
                    cargarMensajesPorDefecto()
                }
            } catch (e: Exception) {
                if (!silencioso && adapter.itemCount == 0) {
                    cargarMensajesPorDefecto()
                }
            }
        }
    }

    private fun cargarMensajesPorDefecto() {
        val listaDefault = if (userRol == "CONDUCTOR") {
            listOf(
                MensajeResponse(
                    id = "local_1",
                    canal = canalId,
                    emisorId = userId,
                    emisorNombre = userName,
                    emisorRol = "CONDUCTOR",
                    receptorId = receptorIdActual,
                    receptorNombre = receptorNombreActual,
                    texto = "Móvil en servicio coordinando por esta frecuencia.",
                    leido = true,
                    creadoEn = "2026-11-17T12:00:00Z"
                ),
                MensajeResponse(
                    id = "local_2",
                    canal = canalId,
                    emisorId = receptorIdActual,
                    emisorNombre = receptorNombreActual,
                    emisorRol = if (receptorIdActual == "CENTRAL") "CENTRAL" else "CONDUCTOR",
                    receptorId = userId,
                    receptorNombre = userName,
                    texto = "Copiado colega. Canal verificado y operativo.",
                    leido = true,
                    creadoEn = "2026-11-17T12:01:30Z"
                )
            )
        } else {
            listOf(
                MensajeResponse(
                    id = "local_p1",
                    canal = canalId,
                    emisorId = "admin_central",
                    emisorNombre = "Central CONATACOCH",
                    emisorRol = "CENTRAL",
                    receptorId = userId,
                    receptorNombre = userName,
                    texto = "Bienvenido al canal de asistencia al pasajero CONATACOCH. ¿En qué podemos ayudarte hoy?",
                    leido = true,
                    creadoEn = "2026-11-17T12:10:00Z"
                )
            )
        }
        adapter.setMensajes(listaDefault)
        layoutEmpty.visibility = View.GONE
        rvMensajes.visibility = View.VISIBLE
        rvMensajes.scrollToPosition(listaDefault.size - 1)
    }

    private fun enviarMensaje() {
        val texto = etMensaje.text.toString().trim()
        if (texto.isEmpty()) return

        etMensaje.setText("")

        val msgLocal = MensajeResponse(
            id = "opt_${System.currentTimeMillis()}",
            canal = canalId,
            emisorId = userId,
            emisorNombre = userName,
            emisorRol = userRol,
            receptorId = receptorIdActual,
            receptorNombre = receptorNombreActual,
            texto = texto,
            leido = false,
            creadoEn = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.getDefault()).format(Date())
        )
        adapter.agregarMensaje(msgLocal)
        layoutEmpty.visibility = View.GONE
        rvMensajes.visibility = View.VISIBLE
        rvMensajes.scrollToPosition(adapter.itemCount - 1)

        val request = MensajeRequest(
            canal = canalId,
            emisorId = userId,
            emisorNombre = userName,
            emisorRol = userRol,
            receptorId = receptorIdActual,
            receptorNombre = receptorNombreActual,
            texto = texto
        )

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    ApiClient.service.enviarMensaje(request)
                }
            } catch (e: Exception) {
                // Silently handle
            }
        }
    }
}
