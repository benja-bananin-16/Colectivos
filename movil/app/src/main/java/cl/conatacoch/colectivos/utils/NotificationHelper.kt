package cl.conatacoch.colectivos.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import cl.conatacoch.colectivos.R
import cl.conatacoch.colectivos.conductor.RouteActivity
import cl.conatacoch.colectivos.data.SolicitudViaje

object NotificationHelper {

    private const val CHANNEL_ID = "canal_solicitudes_colectivos"
    private const val CHANNEL_NAME = "Solicitudes y Reservas de Pasajeros"
    private const val CHANNEL_DESC = "Notificaciones prioritarias cuando un pasajero solicita un colectivo"

    fun crearCanalSiEsNecesario(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    null
                )
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(canal)
        }
    }

    fun notificarNuevaSolicitud(context: Context, solicitud: SolicitudViaje) {
        crearCanalSiEsNecesario(context)

        // Verificar permiso en Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        val intent = Intent(context, RouteActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            solicitud.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val detallePago = if (solicitud.metodoPago == "EFECTIVO") {
            "💵 Pago en efectivo: $${solicitud.tarifa}"
        } else {
            "💳 Pagado por RutPay: $${solicitud.tarifa}"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("🚨 Nueva solicitud de pasajero")
            .setContentText("📍 ${solicitud.paraderoNombre} · $detallePago")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Un pasajero solicita ${solicitud.asientos} asiento en ${solicitud.paraderoNombre}.\n$detallePago\nToca para ver en el mapa y aceptar.")
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(solicitud.id.hashCode(), notification)
    }
}
