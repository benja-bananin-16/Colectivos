package cl.conatacoch.colectivos.chat

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import cl.conatacoch.colectivos.R
import cl.conatacoch.colectivos.data.MensajeResponse
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class MensajesAdapter(
    private val myRole: String,
    private val myId: String
) : RecyclerView.Adapter<MensajesAdapter.MensajeViewHolder>() {

    private val mensajes = mutableListOf<MensajeResponse>()

    fun setMensajes(nuevos: List<MensajeResponse>) {
        mensajes.clear()
        mensajes.addAll(nuevos)
        notifyDataSetChanged()
    }

    fun agregarMensaje(m: MensajeResponse) {
        mensajes.add(m)
        notifyItemInserted(mensajes.size - 1)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MensajeViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_chat_mensaje, parent, false)
        return MensajeViewHolder(view)
    }

    override fun onBindViewHolder(holder: MensajeViewHolder, position: Int) {
        holder.bind(mensajes[position])
    }

    override fun getItemCount(): Int = mensajes.size

    inner class MensajeViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val layoutOutgoing: LinearLayout = itemView.findViewById(R.id.layout_outgoing)
        private val tvOutgoingSender: TextView = itemView.findViewById(R.id.tv_outgoing_sender)
        private val tvOutgoingText: TextView = itemView.findViewById(R.id.tv_outgoing_text)
        private val tvOutgoingTime: TextView = itemView.findViewById(R.id.tv_outgoing_time)

        private val layoutIncoming: LinearLayout = itemView.findViewById(R.id.layout_incoming)
        private val tvIncomingSender: TextView = itemView.findViewById(R.id.tv_incoming_sender)
        private val tvIncomingText: TextView = itemView.findViewById(R.id.tv_incoming_text)
        private val tvIncomingTime: TextView = itemView.findViewById(R.id.tv_incoming_time)

        fun bind(m: MensajeResponse) {
            val hora = formatearHora(m.creadoEn)
            val esPropio = m.emisorRol == myRole || (m.emisorId != null && m.emisorId == myId)

            if (esPropio) {
                layoutOutgoing.visibility = View.VISIBLE
                layoutIncoming.visibility = View.GONE
                tvOutgoingSender.text = "Tú"
                tvOutgoingText.text = m.texto ?: ""
                tvOutgoingTime.text = hora
            } else {
                layoutOutgoing.visibility = View.GONE
                layoutIncoming.visibility = View.VISIBLE
                tvIncomingSender.text = m.emisorNombre ?: "Central CONATACOCH"
                tvIncomingText.text = m.texto ?: ""
                tvIncomingTime.text = hora
            }
        }

        private fun formatearHora(isoString: String?): String {
            if (isoString.isNullOrBlank()) return ""
            return try {
                val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val date = parser.parse(isoString.substringBefore("."))
                val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
                formatter.format(date ?: return "")
            } catch (e: Exception) {
                ""
            }
        }
    }
}
