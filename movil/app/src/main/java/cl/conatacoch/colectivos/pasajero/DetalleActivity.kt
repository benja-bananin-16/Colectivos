package cl.conatacoch.colectivos.pasajero

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import cl.conatacoch.colectivos.data.AsientosManager
import cl.conatacoch.colectivos.data.EstadoColectivo
import cl.conatacoch.colectivos.R
import cl.conatacoch.colectivos.data.SessionStore
import cl.conatacoch.colectivos.data.SolicitudesManager
import cl.conatacoch.colectivos.model.Colectivo

class DetalleActivity : AppCompatActivity() {

    private lateinit var colectivo: Colectivo
    private var metodoPagoSeleccionado = "EFECTIVO"
    private var paraderoNombre: String = "Paradero Central"
    private lateinit var sessionStore: SessionStore

    override fun onResume() {
        super.onResume()
        cl.conatacoch.colectivos.conductor.AccessibilityPreferences.applyTo(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalle)

        sessionStore = SessionStore(this)

        @Suppress("DEPRECATION")
        colectivo = intent.getSerializableExtra("colectivo") as? Colectivo
            ?: run { finish(); return }

        paraderoNombre = intent.getStringExtra("paraderoNombre")
            ?: colectivo.paraderos.firstOrNull()
            ?: "Paradero principal"

        val btnBack: ImageView = findViewById(R.id.btnBack)
        val tvTituloLinea: TextView = findViewById(R.id.tvTituloLinea)
        val tvConductorNombre: TextView = findViewById(R.id.tvConductorNombre)
        val tvVehiculoPatente: TextView = findViewById(R.id.tvVehiculoPatente)
        val tvBadgeRuta: TextView = findViewById(R.id.tvBadgeRuta)
        val tvAvatarConductor: TextView = findViewById(R.id.tvAvatarConductor)
        val tvEtaDetalle: TextView = findViewById(R.id.tvEtaDetalle)
        val tvAsientosDetalle: TextView = findViewById(R.id.tvAsientosDetalle)
        val tvMaleteroDetalle: TextView = findViewById(R.id.tvMaleteroDetalle)

        val filaPagoEfectivo: LinearLayout = findViewById(R.id.filaPagoEfectivo)
        val filaPagoDebito: LinearLayout = findViewById(R.id.filaPagoDebito)
        val ivCheckEfectivo: ImageView = findViewById(R.id.ivCheckEfectivo)
        val ivCheckDebito: ImageView = findViewById(R.id.ivCheckDebito)
        val tvSubtituloEfectivo: TextView = findViewById(R.id.tvSubtituloEfectivo)
        val tvAvisoPago: TextView = findViewById(R.id.tvAvisoPago)
        val tvTotalLabel: TextView = findViewById(R.id.tvTotalLabel)
        val tvTotalMonto: TextView = findViewById(R.id.tvTotalMonto)
        val btnReservar: Button = findViewById(R.id.btnReservar)

        // Configurar datos de la cabecera
        tvTituloLinea.text = "${colectivo.linea} · ${colectivo.destino}"
        tvConductorNombre.text = colectivo.conductorNombre.ifEmpty { "Conductor Oficial CONATACOCH" }
        tvVehiculoPatente.text = "${colectivo.vehiculo} · Patente ${colectivo.patente}"
        tvBadgeRuta.text = colectivo.linea.uppercase()
        val iniciales = colectivo.conductorNombre.split(" ")
            .filter { it.isNotEmpty() }
            .map { it.first().uppercase() }
            .take(2)
            .joinToString("")
        tvAvatarConductor.text = if (iniciales.isNotEmpty()) iniciales else "CO"

        tvEtaDetalle.text = "${colectivo.etaMinutos} min"
        tvAsientosDetalle.text = "${colectivo.asientosDisponibles}"
        tvMaleteroDetalle.text = if (colectivo.maleteroDisponible) "Disponible" else "Ocupado"
        tvSubtituloEfectivo.text = "Pagas $${colectivo.tarifa} directamente al conductor al abordar"
        tvTotalMonto.text = "$${colectivo.tarifa}"

        var reservando = false

        fun aplicarDisponibilidad() {
            if (reservando) return
            btnReservar.isEnabled = colectivo.disponible
            if (!colectivo.disponible) btnReservar.text = "Este conductor ya no está disponible"
        }

        fun actualizarVistaMetodoPago() {
            if (metodoPagoSeleccionado == "EFECTIVO") {
                filaPagoEfectivo.setBackgroundResource(R.drawable.bg_payment_row_selected)
                filaPagoDebito.setBackgroundResource(R.drawable.bg_payment_row_unselected)
                ivCheckEfectivo.visibility = View.VISIBLE
                ivCheckDebito.visibility = View.INVISIBLE

                tvTotalLabel.text = "Monto a pagar en efectivo:"
                tvTotalMonto.text = "$${colectivo.tarifa}"
                tvAvisoPago.text = "💵 Pagarás $${colectivo.tarifa} en efectivo directamente al conductor cuando subas al colectivo en $paraderoNombre. Se enviará una alerta inmediata a su pantalla de navegación."
                btnReservar.text = "Reservar y pagar en efectivo ($${colectivo.tarifa})"
            } else {
                filaPagoEfectivo.setBackgroundResource(R.drawable.bg_payment_row_unselected)
                filaPagoDebito.setBackgroundResource(R.drawable.bg_payment_row_selected)
                ivCheckEfectivo.visibility = View.INVISIBLE
                ivCheckDebito.visibility = View.VISIBLE

                tvTotalLabel.text = "Total a debitar por RutPay:"
                tvTotalMonto.text = "$${colectivo.tarifa}"
                tvAvisoPago.text = "💳 Se debitarán $${colectivo.tarifa} de tu cuenta RutPay de BancoEstado. El conductor recibirá la alerta con tu asiento ya pagado."
                btnReservar.text = "Reservar y pagar con RutPay ($${colectivo.tarifa})"
            }
        }

        // Disponibilidad y asientos en tiempo real mientras la pantalla está visible
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                fun mostrar(estados: Map<String, EstadoColectivo>) {
                    val estado = estados[colectivo.id] ?: return
                    val cambioDisponibilidad = colectivo.disponible != estado.disponible
                    colectivo.asientosDisponibles = estado.asientos
                    colectivo.disponible = estado.disponible
                    tvAsientosDetalle.text = "${estado.asientos}"
                    if (cambioDisponibilidad && !reservando) {
                        actualizarVistaMetodoPago()
                        aplicarDisponibilidad()
                    }
                }
                while (true) {
                    mostrar(AsientosManager.locales(this@DetalleActivity))
                    mostrar(AsientosManager.obtener(this@DetalleActivity))
                    delay(2500)
                }
            }
        }

        // Estado inicial
        actualizarVistaMetodoPago()
        aplicarDisponibilidad()

        btnBack.setOnClickListener { finish() }
        findViewById<View>(R.id.btnAccessibilityDetalle)?.setOnClickListener {
            cl.conatacoch.colectivos.conductor.AccessibilityPreferences.showAccessibilityDialog(this)
        }

        filaPagoEfectivo.setOnClickListener {
            metodoPagoSeleccionado = "EFECTIVO"
            actualizarVistaMetodoPago()
            aplicarDisponibilidad()
        }

        filaPagoDebito.setOnClickListener {
            metodoPagoSeleccionado = "DEBITO"
            actualizarVistaMetodoPago()
            aplicarDisponibilidad()
        }

        btnReservar.setOnClickListener {
            if (!colectivo.disponible) {
                aplicarDisponibilidad()
                return@setOnClickListener
            }
            if (colectivo.asientosDisponibles <= 0) {
                Toast.makeText(this, "No quedan asientos disponibles en este colectivo", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            reservando = true
            btnReservar.isEnabled = false
            btnReservar.text = if (metodoPagoSeleccionado == "EFECTIVO") {
                "Confirmando reserva en efectivo..."
            } else {
                "Procesando pago con RutPay..."
            }

            Handler(Looper.getMainLooper()).postDelayed({
                // Pudo quedar inactivo mientras se confirmaba
                if (!colectivo.disponible) {
                    reservando = false
                    aplicarDisponibilidad()
                    return@postDelayed
                }

                SolicitudesManager.registrarSolicitud(
                    context = this,
                    pasajeroNombre = "Pasajero",
                    lineaId = colectivo.id,
                    lineaNombre = colectivo.linea,
                    conductorId = colectivo.conductorNombre,
                    tarifa = colectivo.tarifa,
                    metodoPago = metodoPagoSeleccionado,
                    paraderoNombre = paraderoNombre,
                    asientos = 1
                )

                val dialogTitulo: String
                val dialogMensaje: String

                if (metodoPagoSeleccionado == "EFECTIVO") {
                    dialogTitulo = "¡Reserva confirmada con pago en efectivo!"
                    dialogMensaje = "Tu asiento ha sido reservado exitosamente en ${colectivo.linea}.\n\n" +
                            "💵 Monto a pagar en efectivo: $${colectivo.tarifa}\n" +
                            "📍 Paradero de abordaje: $paraderoNombre\n" +
                            "👨‍✈️ Conductor: ${colectivo.conductorNombre} (${colectivo.patente})\n\n" +
                            "🚨 ¡Alerta enviada al conductor! El chofer ya ve tu solicitud en su mapa y sabe que pagarás $${colectivo.tarifa} en efectivo al subir."
                } else {
                    dialogTitulo = "¡Pago exitoso mediante RutPay!"
                    dialogMensaje = "Se debitaron $${colectivo.tarifa} de tu cuenta RutPay de BancoEstado.\n\n" +
                            "Tu asiento en ${colectivo.linea} está confirmado y pagado.\n" +
                            "📍 Paradero: $paraderoNombre\n" +
                            "👨‍✈️ Conductor: ${colectivo.conductorNombre} (${colectivo.patente})\n\n" +
                            "🚨 ¡Alerta enviada al conductor! El chofer ya ve tu reserva confirmada y pagada en su mapa."
                }

                AlertDialog.Builder(this)
                    .setTitle(dialogTitulo)
                    .setMessage(dialogMensaje)
                    .setPositiveButton("Entendido") { _, _ ->
                        setResult(RESULT_OK)
                        finish()
                    }
                    .setCancelable(false)
                    .show()
            }, 800)
        }
    }
}
