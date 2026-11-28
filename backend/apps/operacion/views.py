from rest_framework.permissions import AllowAny
from datetime import datetime, timezone
from rest_framework.views import APIView
from rest_framework.response import Response
from rest_framework import status

from apps.usuarios.permissions import IsMongoAuthenticated
from apps.operacion.documents import Viaje, UbicacionEmbedded, AlertaPanico, Mensaje
from apps.operacion.serializers import ViajeSerializer, AlertaPanicoSerializer, MensajeSerializer
from apps.conductores.documents import Conductor


class ViajeListCreateView(APIView):
    """
    Lista y creación de viajes.
    GET  /api/viajes/
    POST /api/viajes/
    """
    permission_classes = [AllowAny]

    def get(self, request):
        qs = Viaje.objects.all()
        estado = request.query_params.get('estado')
        conductor_id = request.query_params.get('conductor_id')
        pasajero_id = request.query_params.get('pasajero_id')
        linea_id = request.query_params.get('linea_id')

        if estado:
            qs = qs.filter(estado=estado)
        if conductor_id:
            qs = qs.filter(conductor_id=conductor_id)
        if pasajero_id:
            qs = qs.filter(pasajero_id=pasajero_id)
        if linea_id:
            from mongoengine.queryset.visitor import Q
            qs = qs.filter(Q(linea_id=linea_id) | Q(linea_nombre__icontains=linea_id))

        qs = qs.order_by('-inicio')
        return Response([v.to_dict() for v in qs], status=status.HTTP_200_OK)

    def post(self, request):
        serializer = ViajeSerializer(data=request.data)
        if not serializer.is_valid():
            return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

        data = serializer.validated_data
        pasajero_id = data.get('pasajero_id') or (str(request.user.id) if hasattr(request, 'user') and request.user else 'pasajero_demo')
        pasajero_nombre = data.get('pasajero_nombre', '')
        if not pasajero_nombre and hasattr(request, 'user') and request.user:
            pasajero_nombre = getattr(request.user, 'nombre_completo', '') or getattr(request.user, 'nombre', 'Pasajero')

        origen_raw = data.get('origen', {})
        origen = UbicacionEmbedded(
            nombre=origen_raw.get('nombre', '') or data.get('parada_nombre', ''),
            lat=origen_raw.get('lat', 0.0),
            lng=origen_raw.get('lng', 0.0)
        )

        destino_raw = data.get('destino', {})
        destino = UbicacionEmbedded(
            nombre=destino_raw.get('nombre', ''),
            lat=destino_raw.get('lat', 0.0),
            lng=destino_raw.get('lng', 0.0)
        )

        viaje = Viaje(
            pasajero_id=pasajero_id,
            pasajero_nombre=pasajero_nombre,
            conductor_id=data.get('conductor_id') or None,
            movil_id=data.get('movil_id') or None,
            linea_id=data.get('linea_id') or None,
            linea_nombre=data.get('linea_nombre', ''),
            parada_nombre=data.get('parada_nombre', '') or origen.nombre,
            asientos=data.get('asientos', 1),
            metodo_pago=data.get('metodo_pago', 'EFECTIVO'),
            origen=origen,
            destino=destino,
            estado=data.get('estado', 'SOLICITADO'),
            tarifa=data.get('tarifa', 1000),
            inicio=datetime.now(timezone.utc),
        )
        viaje.save()

        return Response(viaje.to_dict(), status=status.HTTP_201_CREATED)


class ViajeDetailView(APIView):
    """
    Detalle y actualización de estado de un viaje.
    GET   /api/viajes/<pk>/
    PATCH /api/viajes/<pk>/
    """
    permission_classes = [AllowAny]

    def _obtener_viaje(self, pk: str):
        try:
            return Viaje.objects(id=pk).first()
        except Exception:
            return None

    def get(self, request, pk):
        viaje = self._obtener_viaje(pk)
        if not viaje:
            return Response({"error": "Viaje no encontrado."}, status=status.HTTP_404_NOT_FOUND)
        return Response(viaje.to_dict(), status=status.HTTP_200_OK)

    def patch(self, request, pk):
        viaje = self._obtener_viaje(pk)
        if not viaje:
            return Response({"error": "Viaje no encontrado."}, status=status.HTTP_404_NOT_FOUND)

        nuevo_estado = request.data.get('estado')
        if nuevo_estado:
            if nuevo_estado not in ('SOLICITADO', 'ACEPTADO', 'EN_CURSO', 'FINALIZADO', 'CANCELADO'):
                return Response({"error": f"Estado '{nuevo_estado}' no válido."}, status=status.HTTP_400_BAD_REQUEST)
            viaje.estado = nuevo_estado
            if nuevo_estado == 'FINALIZADO':
                viaje.fin = datetime.now(timezone.utc)

        if 'conductor_id' in request.data:
            viaje.conductor_id = request.data['conductor_id']
        if 'movil_id' in request.data:
            viaje.movil_id = request.data['movil_id']

        viaje.save()
        return Response(viaje.to_dict(), status=status.HTTP_200_OK)


class ViajeFinalizarView(APIView):
    """
    Finaliza un viaje en curso o aceptado.
    POST /api/viajes/<id>/finalizar
    """
    permission_classes = [AllowAny]

    def post(self, request, pk):
        try:
            viaje = Viaje.objects(id=pk).first()
        except Exception:
            viaje = None

        if not viaje:
            return Response(
                {"error": "Viaje no encontrado."},
                status=status.HTTP_404_NOT_FOUND
            )

        if viaje.estado == 'FINALIZADO':
            return Response(
                {"mensaje": "El viaje ya se encontraba finalizado.", "viaje": viaje.to_dict()},
                status=status.HTTP_200_OK
            )

        viaje.estado = 'FINALIZADO'
        viaje.fin = datetime.now(timezone.utc)
        viaje.save()

        return Response({
            "mensaje": "Viaje finalizado exitosamente.",
            "viaje": viaje.to_dict()
        }, status=status.HTTP_200_OK)


class AlertaPanicoCreateView(APIView):
    """
    Registra una alerta de pánico emitida por un conductor o pasajero en emergencia.
    POST /api/panic/
    GET  /api/panic/
    """
    permission_classes = [AllowAny]

    def get(self, request):
        try:
            alertas = AlertaPanico.objects.all().order_by('-creado_en')
            return Response([a.to_dict() for a in alertas], status=status.HTTP_200_OK)
        except Exception:
            return Response([], status=status.HTTP_200_OK)

    def post(self, request):
        serializer = AlertaPanicoSerializer(data=request.data)
        if not serializer.is_valid():
            return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

        data = serializer.validated_data
        conductor_id = data.get('conductor_id')
        if not conductor_id and hasattr(request, 'user') and request.user:
            try:
                conductor = Conductor.objects(usuario_id=str(request.user.id)).first()
                if conductor:
                    conductor_id = str(conductor.id)
                else:
                    conductor_id = str(request.user.id)
            except Exception:
                conductor_id = str(request.user.id)

        if not conductor_id:
            conductor_id = 'conductor_rodrigo'

        conductor_nombre = data.get('conductor_nombre', '').strip()
        patente = data.get('patente', '').strip()
        linea_nombre = data.get('linea_nombre', '').strip()
        sector = data.get('sector', '').strip()
        ubicacion = data.get('ubicacion', {}) or {}
        descripcion = data.get('descripcion', '').strip()

        # Deducción de datos si faltan
        if not conductor_nombre:
            if 'carlos' in str(conductor_id).lower() or 'tapia' in str(conductor_id).lower():
                conductor_nombre = 'Carlos Mauricio Tapia Castillo'
                patente = patente or 'CF-RD-88'
                linea_nombre = linea_nombre or 'Línea 1 TRATCEN (Santiago ↔ Vitacura)'
            elif 'alejandra' in str(conductor_id).lower() or 'fuentes' in str(conductor_id).lower():
                conductor_nombre = 'Alejandra Mariela Fuentes Vergara'
                patente = patente or 'KJ-TP-42'
                linea_nombre = linea_nombre or 'Recorrido María Pinto'
            else:
                conductor_nombre = 'Rodrigo Andrés Venegas Soto'
                patente = patente or 'BB-CL-11'
                linea_nombre = linea_nombre or 'Línea 105 Melipilla'

        if not patente:
            if 'vitacura' in linea_nombre.lower():
                patente = 'CF-RD-88'
            elif 'maría pinto' in linea_nombre.lower():
                patente = 'KJ-TP-42'
            else:
                patente = 'BB-CL-11'

        if not sector:
            sector = linea_nombre or 'Melipilla Centro'

        if not ubicacion or not ubicacion.get('lat'):
            if 'vitacura' in linea_nombre.lower():
                ubicacion = {'lat': -33.3980, 'lng': -70.5560, 'direccion': 'Av. Vitacura / Tabancura'}
            elif 'maría pinto' in linea_nombre.lower():
                ubicacion = {'lat': -33.5186, 'lng': -71.1219, 'direccion': 'Ruta G-74 F, María Pinto'}
            else:
                ubicacion = {'lat': -33.6892, 'lng': -71.2163, 'direccion': 'Av. Manso / Circunvalación, Melipilla'}

        alerta_dict = {
            'id': f"PANIC-{int(datetime.now().timestamp() * 1000)}",
            'conductor_id': conductor_id,
            'conductor_nombre': conductor_nombre,
            'patente': patente,
            'ubicacion': ubicacion,
            'estado': 'ACTIVA',
            'creado_en': datetime.now(timezone.utc).isoformat(),
        }

        try:
            alerta = AlertaPanico(
                conductor_id=conductor_id,
                ubicacion=ubicacion,
                estado='ACTIVA',
                creado_en=datetime.now(timezone.utc),
            )
            alerta.save()
            alerta_dict['id'] = str(alerta.id)
        except Exception as exc:
            print(f"[AlertaPanico] Fallback en memoria ({exc})")

        from apps.incidentes.views import registrar_incidente_panico
        incidente_creado = registrar_incidente_panico(
            conductor_id=conductor_id,
            conductor_nombre=conductor_nombre,
            patente=patente,
            linea_nombre=linea_nombre,
            sector=sector,
            ubicacion=ubicacion,
            descripcion=descripcion
        )

        canal_conductor = f"conductor_{str(conductor_id).lower().replace(' ', '_').replace('.', '').replace('-', '')}"
        mensaje_texto = (
            f"🚨 ¡ALERTA DE PÁNICO ACTIVADA! Conductor {conductor_nombre} (Patente {patente}) "
            f"ha presionado el botón de pánico en {sector}. "
            f"Coordenadas: Lat {ubicacion.get('lat')}, Lng {ubicacion.get('lng')}. "
            f"Se ha notificado al Superadmin en Incidentes de Seguridad."
        )

        msg_dict = {
            'id': f"panic_msg_{int(datetime.now().timestamp() * 1000)}",
            'emisor_id': str(conductor_id),
            'emisor_nombre': f"{conductor_nombre} ({patente})",
            'emisor_rol': 'CONDUCTOR',
            'receptor_id': 'CENTRAL',
            'receptor_nombre': 'Central de Seguridad CONATACOCH',
            'canal': canal_conductor if 'conductor' in canal_conductor else 'conductor_rodrigo',
            'texto': mensaje_texto,
            'leido': False,
            'creado_en': datetime.now(timezone.utc).isoformat(),
        }

        try:
            msg_doc = Mensaje(
                emisor_id=str(conductor_id),
                emisor_nombre=f"{conductor_nombre} ({patente})",
                emisor_rol='CONDUCTOR',
                receptor_id='CENTRAL',
                receptor_nombre='Central de Seguridad CONATACOCH',
                canal=msg_dict['canal'],
                texto=mensaje_texto,
                leido=False,
                creado_en=datetime.now(timezone.utc),
            )
            msg_doc.save()
            msg_dict['id'] = str(msg_doc.id)
        except Exception:
            pass

        _IN_MEMORY_MENSAJES.append(msg_dict)

        return Response({
            "mensaje": "Alerta de pánico registrada con éxito y notificada a la central de seguridad.",
            "alerta": alerta_dict,
            "incidente": incidente_creado
        }, status=status.HTTP_201_CREATED)

_IN_MEMORY_MENSAJES = [
    {
        'id': 'seed_1',
        'emisor_id': 'conductor_rodrigo',
        'emisor_nombre': 'Rodrigo Venegas Soto (Línea 105 Melipilla · BB-CL-11)',
        'emisor_rol': 'CONDUCTOR',
        'receptor_id': 'CENTRAL',
        'receptor_nombre': 'Central de Operaciones',
        'canal': 'conductor_rodrigo',
        'texto': 'Central, móvil BB-CL-11 iniciando recorrido en Terminal Melipilla.',
        'leido': True,
        'creado_en': '2026-11-17T12:00:00Z',
    },
    {
        'id': 'seed_2',
        'emisor_id': 'admin_central',
        'emisor_nombre': 'Central CONATACOCH',
        'emisor_rol': 'CENTRAL',
        'receptor_id': 'conductor_rodrigo',
        'receptor_nombre': 'Rodrigo Venegas Soto',
        'canal': 'conductor_rodrigo',
        'texto': 'Recibido Rodrigo. Precaución en sector Plaza por trabajos en vía.',
        'leido': True,
        'creado_en': '2026-11-17T12:01:30Z',
    },
    {
        'id': 'seed_3',
        'emisor_id': 'conductor_carlos',
        'emisor_nombre': 'Carlos Tapia Castillo (Línea 1 TRATCEN · CF-RD-88)',
        'emisor_rol': 'CONDUCTOR',
        'receptor_id': 'CENTRAL',
        'receptor_nombre': 'Central de Operaciones',
        'canal': 'conductor_carlos',
        'texto': 'Central, móvil CF-RD-88 en servicio. Tráfico normal en tramo Providencia - Vitacura.',
        'leido': False,
        'creado_en': '2026-11-17T12:05:00Z',
    },
    {
        'id': 'seed_4',
        'emisor_id': 'conductor_alejandra',
        'emisor_nombre': 'Alejandra Fuentes Vergara (Línea María Pinto · KJ-TP-42)',
        'emisor_rol': 'CONDUCTOR',
        'receptor_id': 'CENTRAL',
        'receptor_nombre': 'Central de Operaciones',
        'canal': 'conductor_alejandra',
        'texto': 'Central, móvil KJ-TP-42 saliendo de Terminal San Borja rumbo a María Pinto.',
        'leido': False,
        'creado_en': '2026-11-17T12:10:00Z',
    },
    {
        'id': 'seed_5',
        'emisor_id': 'pasajero_mj',
        'emisor_nombre': 'María José Muñoz (Pasajero)',
        'emisor_rol': 'PASAJERO',
        'receptor_id': 'CENTRAL',
        'receptor_nombre': 'Central de Pasajeros',
        'canal': 'pasajero_mj',
        'texto': 'Hola buenas tardes, ¿con qué frecuencia pasan los colectivos por Plaza Melipilla?',
        'leido': False,
        'creado_en': '2026-11-17T12:15:00Z',
    },
    {
        'id': 'seed_6',
        'emisor_id': 'pasajero_benjamin',
        'emisor_nombre': 'Benjamín Soto (Pasajero)',
        'emisor_rol': 'PASAJERO',
        'receptor_id': 'CENTRAL',
        'receptor_nombre': 'Central de Pasajeros',
        'canal': 'pasajero_benjamin',
        'texto': 'Estimados, ¿el servicio de Línea 1 llega hasta Tabancura después de las 20:00?',
        'leido': False,
        'creado_en': '2026-11-17T12:20:00Z',
    }
]

class MensajeCentralListCreateView(APIView):
    """
    Centro de mensajería y chat entre Conductor/Pasajero y la Central (Administrador).
    Soporta persistencia en MongoDB con respaldo transparente en memoria.
    """
    permission_classes = [AllowAny]

    def _obtener_mensajes(self, canal=None):
        mensajes_db = []
        try:
            qs = Mensaje.objects(canal=canal).order_by('creado_en') if canal else Mensaje.objects.order_by('creado_en')
            mensajes_db = [m.to_dict() for m in qs]
        except Exception:
            pass

        # Combinar con memoria (evitando duplicar IDs)
        vistos = {m['id'] for m in mensajes_db if 'id' in m}
        combinados = list(mensajes_db)
        for mem in _IN_MEMORY_MENSAJES:
            if mem['id'] not in vistos:
                if not canal or mem.get('canal') == canal:
                    combinados.append(mem)
                    vistos.add(mem['id'])

        combinados.sort(key=lambda x: x.get('creado_en') or '')
        return combinados

    def get(self, request):
        canal = request.query_params.get('canal')
        canales = request.query_params.get('canales')
        resumen = request.query_params.get('resumen')
        marcar = request.query_params.get('marcar_leidos')
        lector_rol = request.query_params.get('lector_rol', 'CENTRAL')

        # Si se solicitan los canales / lista de conversaciones para la Central
        if canales == 'true' or resumen == 'true':
            todos = self._obtener_mensajes()
            todos.sort(key=lambda x: x.get('creado_en') or '', reverse=True)
            conversaciones = {}
            for m in todos:
                c_id = m.get('canal')
                if not c_id:
                    continue
                if c_id not in conversaciones:
                    nombre = m.get('emisor_nombre') if m.get('emisor_rol') not in ('ADMIN', 'CENTRAL') else m.get('receptor_nombre')
                    rol = m.get('emisor_rol') if m.get('emisor_rol') not in ('ADMIN', 'CENTRAL') else 'CONDUCTOR'
                    conversaciones[c_id] = {
                        'canal': c_id,
                        'interlocutor_nombre': nombre or c_id,
                        'interlocutor_rol': rol,
                        'ultimo_mensaje': m.get('texto', ''),
                        'ultimo_timestamp': m.get('creado_en'),
                        'no_leidos': 0
                    }
                if not m.get('leido') and m.get('emisor_rol') not in ('ADMIN', 'CENTRAL'):
                    conversaciones[c_id]['no_leidos'] += 1

            return Response(list(conversaciones.values()), status=status.HTTP_200_OK)

        # Si se pide un canal específico
        if canal:
            mensajes = self._obtener_mensajes(canal=canal)
            if marcar == 'true':
                for m in mensajes:
                    if not m.get('leido') and m.get('emisor_rol') != lector_rol:
                        m['leido'] = True
                        try:
                            doc = Mensaje.objects(id=m['id']).first()
                            if doc:
                                doc.leido = True
                                doc.save()
                        except Exception:
                            pass
            return Response(mensajes, status=status.HTTP_200_OK)

        todos = self._obtener_mensajes()
        return Response(todos, status=status.HTTP_200_OK)

    def post(self, request):
        serializer = MensajeSerializer(data=request.data)
        if not serializer.is_valid():
            return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

        data = serializer.validated_data
        canal = data['canal']
        texto = data['texto'].strip()
        if not texto:
            return Response({'error': 'El mensaje no puede estar vacío'}, status=status.HTTP_400_BAD_REQUEST)

        emisor_id = data.get('emisor_id') or 'anonimo'
        emisor_nombre = data.get('emisor_nombre') or ('Central CONATACOCH' if data.get('emisor_rol') in ('ADMIN', 'CENTRAL') else 'Usuario')
        emisor_rol = data.get('emisor_rol', 'CONDUCTOR')
        receptor_id = data.get('receptor_id') or 'CENTRAL'
        receptor_nombre = data.get('receptor_nombre') or 'Central de Operaciones'

        nuevo_dict = None
        try:
            mensaje = Mensaje(
                emisor_id=emisor_id,
                emisor_nombre=emisor_nombre,
                emisor_rol=emisor_rol,
                receptor_id=receptor_id,
                receptor_nombre=receptor_nombre,
                canal=canal,
                texto=texto,
                leido=False,
                creado_en=datetime.now(timezone.utc),
            )
            mensaje.save()
            nuevo_dict = mensaje.to_dict()
        except Exception:
            pass

        if not nuevo_dict:
            nuevo_dict = {
                'id': f'mem_{len(_IN_MEMORY_MENSAJES) + 100}',
                'emisor_id': emisor_id,
                'emisor_nombre': emisor_nombre,
                'emisor_rol': emisor_rol,
                'receptor_id': receptor_id,
                'receptor_nombre': receptor_nombre,
                'canal': canal,
                'texto': texto,
                'leido': False,
                'creado_en': datetime.now(timezone.utc).isoformat(),
            }

        _IN_MEMORY_MENSAJES.append(nuevo_dict)
        return Response(nuevo_dict, status=status.HTTP_201_CREATED)