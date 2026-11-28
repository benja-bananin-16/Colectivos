import uuid
from datetime import datetime, timezone
from rest_framework.views import APIView
from rest_framework.response import Response
from rest_framework import status
from rest_framework.permissions import AllowAny

from apps.incidentes.documents import Incidente
from apps.incidentes.serializers import IncidenteSerializer

# Respaldo en memoria transparente para pruebas, seeds y entorno local
_IN_MEMORY_INCIDENTES = [
    {
        'id': 'INC-101',
        'fecha': '2026-11-06 15:30',
        'tipo': 'Botón de Pánico',
        'origen': 'Conductor (BB-CL-11)',
        'sector': 'Melipilla Centro',
        'descripcion': 'Alerta de pánico preventiva en cruce Av. Manso.',
        'estado': 'RESUELTO',
        'ubicacion': {'lat': -33.6892, 'lng': -71.2163, 'direccion': 'Melipilla Centro'},
        'conductor_id': 'conductor_rodrigo',
        'patente': 'BB-CL-11',
        'creado_en': '2026-11-06T15:30:00Z',
    },
    {
        'id': 'INC-102',
        'fecha': '2026-11-07 09:15',
        'tipo': 'Consulta Pasajero',
        'origen': 'Pasajero',
        'sector': 'Santiago - Vitacura',
        'descripcion': 'Consulta por desvío en Tabancura.',
        'estado': 'RESUELTO',
        'ubicacion': {'lat': -33.3980, 'lng': -70.5560, 'direccion': 'Santiago - Vitacura'},
        'conductor_id': None,
        'patente': None,
        'creado_en': '2026-11-07T09:15:00Z',
    }
]


def registrar_incidente_panico(conductor_id, conductor_nombre, patente, linea_nombre, sector, ubicacion, descripcion):
    """
    Registra un incidente de seguridad de tipo 'Botón de Pánico' proveniente de un conductor móvil.
    Se persiste en MongoDB si está disponible y en memoria.
    """
    ahora = datetime.now(timezone.utc)
    inc_id = f"INC-PANIC-{int(ahora.timestamp() * 1000)}"
    fecha_formateada = ahora.strftime('%Y-%m-%d %H:%M')
    
    origen = f"Conductor {conductor_nombre} ({patente})" if conductor_nombre else (f"Conductor ({patente})" if patente else f"Conductor {conductor_id}")
    sector_str = sector or linea_nombre or "Melipilla Centro"
    desc_str = descripcion or f"🚨 ALERTA DE PÁNICO ACTIVADA por conductor {conductor_nombre or conductor_id} ({patente or 'Sin patente'}). Requiere asistencia de seguridad inmediata."

    dict_incidente = {
        'id': inc_id,
        'fecha': fecha_formateada,
        'tipo': 'Botón de Pánico',
        'origen': origen,
        'sector': sector_str,
        'descripcion': desc_str,
        'estado': 'ACTIVA',
        'ubicacion': ubicacion or {'lat': -33.6892, 'lng': -71.2163},
        'conductor_id': conductor_id,
        'patente': patente,
        'creado_en': ahora.isoformat(),
    }

    # Intentar guardar en MongoDB
    try:
        doc = Incidente(
            tipo='Botón de Pánico',
            descripcion=desc_str,
            usuario_id=str(conductor_id),
            origen=origen,
            sector=sector_str,
            ubicacion=ubicacion or {},
            estado='ACTIVA',
            creado_en=ahora,
        )
        doc.save()
        dict_incidente['id'] = str(doc.id)
    except Exception as exc:
        print(f"[Incidente] Guardado en MongoDB no disponible ({exc}), usando memoria.")

    # Guardar en memoria al inicio para que aparezca primero
    _IN_MEMORY_INCIDENTES.insert(0, dict_incidente)
    return dict_incidente


class IncidenteListCreateView(APIView):
    """
    Listado y registro de incidentes o reportes de seguridad.
    GET  /api/incidentes/
    POST /api/incidentes/
    """
    permission_classes = [AllowAny]

    def get(self, request):
        lista_final = []
        ids_vistos = set()

        # 1. Intentar cargar desde MongoDB
        try:
            qs = Incidente.objects.all().order_by('-creado_en')
            estado = request.query_params.get('estado')
            tipo = request.query_params.get('tipo')
            if estado:
                qs = qs.filter(estado=estado)
            if tipo:
                qs = qs.filter(tipo=tipo)

            for doc in qs:
                d = doc.to_dict()
                ids_vistos.add(d['id'])
                lista_final.append(d)
        except Exception:
            pass

        # 2. Agregar elementos de respaldo en memoria si no están duplicados
        estado_filtro = request.query_params.get('estado')
        tipo_filtro = request.query_params.get('tipo')

        for inc in _IN_MEMORY_INCIDENTES:
            if inc['id'] not in ids_vistos:
                if estado_filtro and inc.get('estado') != estado_filtro:
                    continue
                if tipo_filtro and inc.get('tipo') != tipo_filtro:
                    continue
                lista_final.append(inc)

        # Ordenar: primero 'ACTIVA', luego por fecha más reciente
        def orden_prioridad(item):
            es_activa = 0 if item.get('estado') == 'ACTIVA' else 1
            fecha = item.get('creado_en') or ''
            return (es_activa, -datetime.fromisoformat(fecha.replace('Z', '+00:00')).timestamp() if fecha else 0)

        try:
            lista_final.sort(key=orden_prioridad)
        except Exception:
            pass

        return Response(lista_final, status=status.HTTP_200_OK)

    def post(self, request):
        serializer = IncidenteSerializer(data=request.data)
        if not serializer.is_valid():
            return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

        data = serializer.validated_data
        ahora = datetime.now(timezone.utc)
        nuevo_id = f"INC-{int(ahora.timestamp() * 1000)}"

        usuario_id = data.get('usuario_id') or (str(request.user.id) if hasattr(request, 'user') and request.user else 'central_admin')
        origen = data.get('origen') or f"Usuario {usuario_id}"
        sector = data.get('sector') or 'No especificado'
        ubicacion = data.get('ubicacion') or {}
        estado_val = data.get('estado', 'ACTIVA')

        incidente_dict = {
            'id': nuevo_id,
            'tipo': data['tipo'],
            'descripcion': data['descripcion'],
            'usuario_id': usuario_id,
            'origen': origen,
            'sector': sector,
            'ubicacion': ubicacion,
            'viaje_id': data.get('viaje_id'),
            'estado': estado_val,
            'creado_en': ahora.isoformat(),
            'fecha': ahora.strftime('%Y-%m-%d %H:%M'),
        }

        try:
            doc = Incidente(
                tipo=data['tipo'],
                descripcion=data['descripcion'],
                usuario_id=usuario_id,
                origen=origen,
                sector=sector,
                ubicacion=ubicacion,
                viaje_id=data.get('viaje_id') or None,
                estado=estado_val,
                creado_en=ahora,
            )
            doc.save()
            incidente_dict['id'] = str(doc.id)
        except Exception as exc:
            print(f"[Incidente] Error guardando en Mongo: {exc}")

        _IN_MEMORY_INCIDENTES.insert(0, incidente_dict)
        return Response(incidente_dict, status=status.HTTP_201_CREATED)


class IncidenteDetailView(APIView):
    """
    Consulta y actualización de un incidente específico (cambio de estado a EN_REVISION o RESUELTO).
    GET   /api/incidentes/<pk>/
    PATCH /api/incidentes/<pk>/
    """
    permission_classes = [AllowAny]

    def get(self, request, pk):
        # Buscar en Mongo
        try:
            doc = Incidente.objects(id=pk).first()
            if doc:
                return Response(doc.to_dict(), status=status.HTTP_200_OK)
        except Exception:
            pass

        # Buscar en memoria
        for inc in _IN_MEMORY_INCIDENTES:
            if inc['id'] == pk:
                return Response(inc, status=status.HTTP_200_OK)

        return Response({"error": "Incidente no encontrado."}, status=status.HTTP_404_NOT_FOUND)

    def patch(self, request, pk):
        nuevo_estado = request.data.get('estado')
        nueva_descripcion = request.data.get('descripcion')

        actualizado = None

        # Actualizar en Mongo
        try:
            doc = Incidente.objects(id=pk).first()
            if doc:
                if nuevo_estado:
                    doc.estado = nuevo_estado
                if nueva_descripcion:
                    doc.descripcion = nueva_descripcion
                doc.save()
                actualizado = doc.to_dict()
        except Exception:
            pass

        # Actualizar en memoria
        for inc in _IN_MEMORY_INCIDENTES:
            if inc['id'] == pk:
                if nuevo_estado:
                    inc['estado'] = nuevo_estado
                if nueva_descripcion:
                    inc['descripcion'] = nueva_descripcion
                if not actualizado:
                    actualizado = inc

        if actualizado:
            return Response(actualizado, status=status.HTTP_200_OK)

        return Response({"error": "Incidente no encontrado."}, status=status.HTTP_404_NOT_FOUND)
