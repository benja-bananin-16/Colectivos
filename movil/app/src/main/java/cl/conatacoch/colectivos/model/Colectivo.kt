package cl.conatacoch.colectivos.model

import java.io.Serializable

data class Colectivo(
    val id: String,
    val linea: String,
    val destino: String,
    var etaMinutos: Int,
    var asientosDisponibles: Int,
    val maleteroDisponible: Boolean,
    val tarifa: Int,
    val puntoRutaX: Float,
    val puntoRutaY: Float,
    val nombreFantasia: String = "",
    val conductorNombre: String = "",
    val patente: String = "",
    val vehiculo: String = "",
    val nroInterno: String = "",
    val paraderos: List<String> = emptyList(),
    var disponible: Boolean = false
) : Serializable

object ColectivoRepository {
    fun datosDeEjemplo(): MutableList<Colectivo> = mutableListOf(
        Colectivo(
            id = "105",
            linea = "Línea 105",
            destino = "Circunvalación Sta. Teresa (Melipilla)",
            etaMinutos = 3,
            asientosDisponibles = 4,
            maleteroDisponible = true,
            tarifa = 1000,
            puntoRutaX = 0.35f,
            puntoRutaY = 0.52f,
            nombreFantasia = "AGRETACOMBO",
            conductorNombre = "Rodrigo Andrés Venegas Soto",
            patente = "BB-CL-11",
            vehiculo = "Nissan Versa Sense 2022",
            nroInterno = "105-01",
            paraderos = listOf(
                "Av. Manso (Inicio)",
                "Silva Chávez",
                "Av. Vicuña Mackenna",
                "Av. José Massoud",
                "Ruta G-74 F (Puertas Blancas)",
                "Circunvalación Santa Teresa (Terminal)"
            )
        ),
        Colectivo(
            id = "1",
            linea = "Línea 1",
            destino = "Vitacura / Tabancura",
            etaMinutos = 5,
            asientosDisponibles = 4,
            maleteroDisponible = false,
            tarifa = 1200,
            puntoRutaX = 0.52f,
            puntoRutaY = 0.38f,
            nombreFantasia = "TRATCEN S.A.",
            conductorNombre = "Carlos Mauricio Tapia Castillo",
            patente = "CF-RD-88",
            vehiculo = "Toyota Yaris Sedan 2020",
            nroInterno = "01-08",
            paraderos = listOf(
                "Av. Cardenal José María Caro (Inicio)",
                "Puente La Paz",
                "Av. Santa María",
                "Av. Vitacura",
                "Tabancura / Kennedy (Terminal)"
            )
        ),
        Colectivo(
            id = "MP",
            linea = "María Pinto",
            destino = "Terminal San Borja (Est. Central)",
            etaMinutos = 7,
            asientosDisponibles = 4,
            maleteroDisponible = true,
            tarifa = 1500,
            puntoRutaX = 0.65f,
            puntoRutaY = 0.25f,
            nombreFantasia = "Recorrido María Pinto",
            conductorNombre = "Alejandra Mariela Fuentes Vergara",
            patente = "KJ-TP-42",
            vehiculo = "Chevrolet Sail LT 2023",
            nroInterno = "MP-03",
            paraderos = listOf(
                "Plaza de Armas María Pinto (Inicio)",
                "Ruta G-74 F (Cruce Ibacache)",
                "Autopista del Sol / Pajaritos",
                "Terminal San Borja (Terminal)"
            )
        )
    )
}
