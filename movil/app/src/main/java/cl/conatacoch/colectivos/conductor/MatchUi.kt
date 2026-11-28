package cl.conatacoch.colectivos.conductor

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import cl.conatacoch.colectivos.R
import cl.conatacoch.colectivos.data.SolicitudViaje
import java.text.NumberFormat
import java.util.Locale

/** Interfaz del match conductor-pasajero. */
object MatchUi {

    fun iniciales(nombre: String?): String =
        nombre.orEmpty()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "?" }

    private fun pesos(monto: Int): String =
        "$" + NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-CL")).format(monto)

    /** Rellena la ficha de pasajero (view_match_card) contenida en [card]. */
    fun enlazar(card: View, solicitud: SolicitudViaje) {
        val efectivo = solicitud.metodoPago == "EFECTIVO"
        val tarifa = pesos(solicitud.tarifa)

        card.findViewById<TextView>(R.id.match_titulo).text =
            if (solicitud.estado == "ACEPTADA") "PASAJERO ESPERANDO" else "NUEVO PASAJERO"
        card.findViewById<TextView>(R.id.match_asientos).text =
            if (solicitud.asientos == 1) "1 asiento" else "${solicitud.asientos} asientos"
        card.findViewById<TextView>(R.id.match_tarifa).text = tarifa
        card.findViewById<TextView>(R.id.match_paradero).text = solicitud.paraderoNombre
        card.findViewById<TextView>(R.id.match_pago_titulo).text =
            if (efectivo) "Cobrar $tarifa en efectivo" else "Ya pagado con RutPay"
        card.findViewById<TextView>(R.id.match_pago_detalle).text =
            if (efectivo) "Cuando el pasajero suba" else "No debes cobrar nada"
    }

    /** Pantalla "¡Match!" que une al conductor con el pasajero aceptado. */
    fun mostrarConfirmacion(
        activity: Activity,
        solicitud: SolicitudViaje,
        conductorNombre: String?,
        textoBoton: String,
        alContinuar: () -> Unit = {}
    ) {
        val dialog = Dialog(activity)
        dialog.setContentView(R.layout.dialog_match_confirmado)
        dialog.findViewById<TextView>(R.id.confirm_avatar_conductor).text = iniciales(conductorNombre)
        dialog.findViewById<TextView>(R.id.confirm_resumen).text =
            "Un pasajero te espera en ${solicitud.paraderoNombre}"
        val boton = dialog.findViewById<MaterialButton>(R.id.confirm_btn_continuar)
        boton.text = textoBoton
        boton.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener { alContinuar() }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(
                (activity.resources.displayMetrics.widthPixels * 0.9).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }
}
