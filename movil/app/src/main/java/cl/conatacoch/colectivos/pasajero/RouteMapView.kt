package cl.conatacoch.colectivos.pasajero

import android.content.Context
import android.util.AttributeSet
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import cl.conatacoch.colectivos.model.Colectivo

class RouteMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : MapView(context, attrs) {

    private val markers = mutableListOf<Marker>()
    private var markerUsuario: Marker? = null
    private var locationOverlay: MyLocationNewOverlay? = null

    init {
        // Optimización de configuración de OpenStreetMap
        Configuration.getInstance().userAgentValue = context.packageName

        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        controller.setZoom(13.0)

        // Coordenadas de Santiago de Chile por defecto
        val centroSantiago = GeoPoint(-33.4489, -70.6693)
        controller.setCenter(centroSantiago)

        setupLocationOverlay(context)
    }

    private fun setupLocationOverlay(context: Context) {
        try {
            val provider = GpsMyLocationProvider(context)
            locationOverlay = MyLocationNewOverlay(provider, this)
            overlays.add(locationOverlay)
        } catch (_: Exception) {
            // Manejo silencioso para no bloquear la UI si los servicios de ubicación tardan
        }
    }

    fun setColectivos(lista: List<Colectivo>) {
        markers.forEach { overlays.remove(it) }
        markers.clear()

        val baseLat = -33.4489
        val baseLon = -70.6693

        lista.forEach { c ->
            val marker = Marker(this)
            val punto = when (c.id) {
                "105" -> GeoPoint(-33.6895, -71.2138)
                "1" -> GeoPoint(-33.4270, -70.6380)
                "MP" -> GeoPoint(-33.4830, -70.7350)
                else -> GeoPoint(
                    baseLat + (c.puntoRutaY - 0.5) * 0.04,
                    baseLon + (c.puntoRutaX - 0.5) * 0.04
                )
            }
            marker.position = punto
            marker.title = "${c.linea} · ${c.conductorNombre}"
            marker.snippet = "${c.asientosDisponibles} asientos libres | Tarifa: $${c.tarifa} (Efectivo o Débito)"
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            overlays.add(marker)
            markers.add(marker)
        }

        invalidate()
    }

    fun centrarEnCoordenadas(lat: Double, lng: Double, zoom: Double = 16.0) {
        val destino = GeoPoint(lat, lng)
        controller.setZoom(zoom)
        controller.animateTo(destino)

        markerUsuario?.let { overlays.remove(it) }
        val nuevoMarker = Marker(this).apply {
            position = destino
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = "Tu ubicación actual"
            snippet = "Estás aquí buscando colectivos"
        }
        markerUsuario = nuevoMarker
        overlays.add(nuevoMarker)
        invalidate()
    }

    fun obtenerUbicacionOverlay(): GeoPoint? {
        return locationOverlay?.myLocation
    }

    fun habilitarOverlay() {
        try {
            locationOverlay?.enableMyLocation()
        } catch (_: Exception) {}
    }

    fun centrarUbicacionDefecto() {
        centrarEnCoordenadas(-33.4489, -70.6693, 13.0)
    }
}
