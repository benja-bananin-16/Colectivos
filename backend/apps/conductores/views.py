from datetime import datetime, timezone

from bson import ObjectId
from rest_framework.views import APIView
from rest_framework.response import Response
from rest_framework import status
from rest_framework.permissions import AllowAny

from apps.usuarios.permissions import IsMongoAuthenticated
from apps.conductores.documents import Conductor, Movil, Linea, Documento
from apps.usuarios.documents import Usuario
from apps.conductores.serializers import (
    ConductorSerializer,
    ConductorUpdateSerializer,
    MovilSerializer,
    LineaSerializer,
)


# El panel web usa nombres en camelCase y estados en español; el modelo usa snake_case.
_CAMPOS_PANEL_A_MODELO = {
    'tipoLicencia': 'tipo_licencia',
    'fonoDomicilio': 'fono_domicilio',
    'municipioLicencia': 'municipio_licencia',
    'fechaIncorporacion': 'fecha_incorporacion',
    'fechaObtencionLicencia': 'fecha_obtencion_licencia',
    'duracionLicenciaAnios': 'duracion_licencia_anios',
    'vencimientoLicencia': 'vencimiento_licencia',
}
_ESTADO_PANEL_A_MODELO = {
    'Activo': 'EN_LINEA',
    'Inactivo': 'FUERA_SERVICIO',
    'Suspendido': 'SUSPENDIDO',
}
_CAMPOS_TEXTO = ('direccion', 'fono_domicilio', 'municipio_licencia', 'tipo_licencia', 'licencia_profesional')
_CAMPOS_FECHA = ('fecha_incorporacion', 'fecha_obtencion_licencia', 'vencimiento_licencia')


def _parsear_fecha(valor):
    if not valor:
        return None
    if isinstance(valor, datetime):
        return valor
    texto = str(valor).strip().replace('Z', '+00:00')
    dt = datetime.fromisoformat(texto)
    return dt if dt.tzinfo else dt.replace(tzinfo=timezone.utc)


def normalizar_campos_conductor(data) -> dict:
    """
    Convierte el payload del panel (camelCase, estados 'Activo'/'Suspendido')
    a campos válidos del modelo Conductor. Solo incluye los campos presentes.
    Lanza ValueError con un mensaje claro si algún valor es inválido.
    """
    campos = {}
    for clave, valor in data.items():
        campos[_CAMPOS_PANEL_A_MODELO.get(clave, clave)] = valor

    resultado = {}
    for campo in _CAMPOS_TEXTO:
        if campo in campos and campos[campo] is not None:
            resultado[campo] = str(campos[campo]).strip()

    for campo in _CAMPOS_FECHA:
        if campo in campos:
            try:
                resultado[campo] = _parsear_fecha(campos[campo])
            except ValueError:
                raise ValueError(f"Fecha inválida en '{campo}': {campos[campo]!r} (use AAAA-MM-DD).")

    if 'duracion_licencia_anios' in campos and campos['duracion_licencia_anios'] not in (None, ''):
        try:
            resultado['duracion_licencia_anios'] = int(campos['duracion_licencia_anios'])
        except (TypeError, ValueError):
            raise ValueError("'duracion_licencia_anios' debe ser un número entero.")

    if 'asientos_disponibles' in campos:
        try:
            asientos = int(campos['asientos_disponibles'])
        except (TypeError, ValueError):
            raise ValueError("'asientos_disponibles' debe ser un número entero.")
        if not 0 <= asientos <= 4:
            raise ValueError("'asientos_disponibles' debe estar entre 0 y 4.")
        resultado['asientos_disponibles'] = asientos

    if 'recibe_pasajeros' in campos:
        if not isinstance(campos['recibe_pasajeros'], bool):
            raise ValueError("'recibe_pasajeros' debe ser true o false.")
        resultado['recibe_pasajeros'] = campos['recibe_pasajeros']

    if 'estado' in campos and campos['estado']:
        estado = _ESTADO_PANEL_A_MODELO.get(campos['estado'], campos['estado'])
        validos = Conductor.estado.choices
        if estado not in validos:
            raise ValueError(f"Estado inválido: {campos['estado']!r}. Valores permitidos: {', '.join(validos)}.")
        resultado['estado'] = estado

    tipo = resultado.get('tipo_licencia')
    if tipo is not None:
        if tipo not in Conductor.tipo_licencia.choices:
            raise ValueError(f"Tipo de licencia inválido: {tipo!r}. Valores permitidos: {', '.join(Conductor.tipo_licencia.choices)}.")
        resultado.setdefault('licencia_profesional', tipo)

    return resultado


def enriquecer_conductor(conductor: Conductor) -> dict:
    """Añade información de Usuario y Móvil a la respuesta del Conductor."""
    data = conductor.to_dict()
    usuario = Usuario.objects(id=conductor.usuario_id).first() if conductor.usuario_id else None
    if usuario:
        data['usuario'] = usuario.to_dict()
    else:
        data['usuario'] = None

    movil = Movil.objects(conductor_id=str(conductor.id)).first()
    if not movil and conductor.usuario_id:
        movil = Movil.objects(conductor_id=conductor.usuario_id).first()
    data['movil'] = movil.to_dict() if movil else None

    return data


class ConductorListCreateView(APIView):
    """
    Lista y creación de conductores.
    GET  /api/conductores/
    POST /api/conductores/
    """
    permission_classes = [AllowAny]

    def get(self, request):
        conductores = Conductor.objects.all()
        resultado = [enriquecer_conductor(c) for c in conductores]
        return Response(resultado, status=status.HTTP_200_OK)

    def post(self, request):
        # Sincronización desde Administrador Web (un conductor o lista)
        from apps.common.sanitizers import sanitizar_rut, sanitizar_nombre, sanitizar_telefono, sanitizar_patente, limpiar_rut

        try:
            if isinstance(request.data, dict) and 'conductores' in request.data:
                resultado = []
                for item in request.data['conductores']:
                    c = self._sincronizar_conductor_data(item)
                    if c:
                        resultado.append(enriquecer_conductor(c))
                return Response(resultado, status=status.HTTP_200_OK)

            if isinstance(request.data, dict) and 'rut' in request.data:
                c = self._sincronizar_conductor_data(request.data)
                if c:
                    return Response(enriquecer_conductor(c), status=status.HTTP_200_OK)
        except ValueError as exc:
            return Response({"error": str(exc)}, status=status.HTTP_400_BAD_REQUEST)

        serializer = ConductorSerializer(data=request.data)
        if not serializer.is_valid():
            return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

        data = serializer.validated_data
        if Conductor.objects(usuario_id=data['usuario_id']).first():
            return Response(
                {"error": "Ya existe un perfil de conductor para este usuario."},
                status=status.HTTP_400_BAD_REQUEST
            )

        conductor = Conductor(
            usuario_id=data['usuario_id'],
            direccion=data.get('direccion', ''),
            fono_domicilio=data.get('fono_domicilio', ''),
            fecha_incorporacion=data.get('fecha_incorporacion'),
            tipo_licencia=data.get('tipo_licencia', 'A2'),
            licencia_profesional=data.get('licencia_profesional') or data.get('tipo_licencia', 'A2'),
            municipio_licencia=data.get('municipio_licencia', ''),
            fecha_obtencion_licencia=data.get('fecha_obtencion_licencia'),
            duracion_licencia_anios=data.get('duracion_licencia_anios', 4),
            vencimiento_licencia=data['vencimiento_licencia'],
            estado=data.get('estado', 'EN_LINEA'),
            calificacion_promedio=data.get('calificacion_promedio', 5.0),
        )
        conductor.save()
        return Response(enriquecer_conductor(conductor), status=status.HTTP_201_CREATED)


    def _sincronizar_conductor_data(self, item: dict):
        from apps.common.sanitizers import sanitizar_rut, sanitizar_nombre, sanitizar_telefono, sanitizar_patente, limpiar_rut
        rut_raw = item.get('rut') or ''
        nombre_raw = item.get('nombre') or ''
        cid = str(item.get('id') or '')

        # Buscar usuario correspondiente
        rut_limpio = limpiar_rut(rut_raw)
        rut_fmt = sanitizar_rut(rut_raw) if rut_raw else ''
        usuario = None

        if rut_fmt:
            usuario = Usuario.objects(rut=rut_fmt).first()
        if not usuario and rut_limpio:
            for u in Usuario.objects.all():
                if limpiar_rut(u.rut) == rut_limpio:
                    usuario = u
                    break

        if not usuario and cid in ('C-001', '1', '105'):
            usuario = Usuario.objects(email__icontains='rodrigo.venegas').first() or Usuario.objects(rut__contains='14.832').first()
        elif not usuario and cid in ('C-002', '2'):
            usuario = Usuario.objects(email__icontains='carlos.tapia').first() or Usuario.objects(rut__contains='16.294').first()
        elif not usuario and cid in ('C-003', '3', 'MP'):
            usuario = Usuario.objects(email__icontains='alejandra.fuentes').first() or Usuario.objects(rut__contains='18.105').first()

        if not usuario and item.get('email'):
            usuario = Usuario.objects(email=item.get('email').strip().lower()).first()

        if not usuario and nombre_raw:
            nom_l = nombre_raw.lower()
            if 'rodrigo' in nom_l or 'venegas' in nom_l:
                usuario = Usuario.objects(email__icontains='rodrigo.venegas').first() or Usuario.objects(rut__contains='14.832').first()
            elif 'carlos' in nom_l or 'tapia' in nom_l:
                usuario = Usuario.objects(email__icontains='carlos.tapia').first() or Usuario.objects(rut__contains='16.294').first()
            elif 'alejandra' in nom_l or 'fuentes' in nom_l:
                usuario = Usuario.objects(email__icontains='alejandra.fuentes').first() or Usuario.objects(rut__contains='18.105').first()

        # Si aún no existe usuario, crearlo
        if not usuario and rut_fmt:
            partes = nombre_raw.strip().split()
            usuario = Usuario(
                rut=rut_fmt,
                nombre=sanitizar_nombre(' '.join(partes[:2])) if len(partes) >= 2 else (sanitizar_nombre(nombre_raw) or 'Conductor'),
                apellido=sanitizar_nombre(' '.join(partes[2:])) if len(partes) > 2 else (sanitizar_nombre(partes[1]) if len(partes) == 2 else 'Oficial'),
                email=item.get('email') or f"conductor_{rut_limpio}@conatacoch.cl",
                telefono=sanitizar_telefono(item.get('telefono', '')),
                rol='CONDUCTOR',
                activo=True
            )
            clave = item.get('password') or 'Conatacoch2026'
            usuario.set_password(clave)
            usuario.save()
        elif usuario:
            # Actualizar datos del usuario existente
            if rut_fmt:
                usuario.rut = rut_fmt
            if nombre_raw:
                partes = nombre_raw.strip().split()
                if len(partes) >= 2:
                    usuario.nombre = sanitizar_nombre(' '.join(partes[:2]))
                    usuario.apellido = sanitizar_nombre(' '.join(partes[2:])) if len(partes) > 2 else sanitizar_nombre(partes[1])
                else:
                    usuario.nombre = sanitizar_nombre(nombre_raw)
            if item.get('email'):
                usuario.email = item.get('email').strip().lower()
            if item.get('telefono'):
                usuario.telefono = sanitizar_telefono(item.get('telefono'))
            if item.get('password'):
                usuario.set_password(item['password'].strip())
            usuario.save()

        if not usuario:
            return None

        campos = normalizar_campos_conductor(item)

        conductor = Conductor.objects(usuario_id=str(usuario.id)).first()
        if not conductor:
            conductor = Conductor(
                usuario_id=str(usuario.id),
                licencia_profesional=campos.get('licencia_profesional', 'A2'),
                vencimiento_licencia=campos.get('vencimiento_licencia') or datetime.now(timezone.utc),
                estado='EN_LINEA'
            )
            conductor.save()

        # Actualizar datos del conductor
        for f, valor in campos.items():
            setattr(conductor, f, valor)
        conductor.save()

        # Actualizar móvil si se provee patente
        pat = item.get('patente')
        if pat:
            mov = Movil.objects(conductor_id=str(conductor.id)).first()
            if not mov and conductor.usuario_id:
                mov = Movil.objects(conductor_id=conductor.usuario_id).first()
            if not mov:
                mov = Movil(
                    patente=sanitizar_patente(pat),
                    conductor_id=str(conductor.id),
                    marca='Toyota',
                    modelo='Yaris',
                    anio=2022
                )
            else:
                mov.patente = sanitizar_patente(pat)
            if item.get('vehiculo'):
                partes_v = item['vehiculo'].split()
                mov.marca = partes_v[0] if partes_v else mov.marca
                mov.modelo = ' '.join(partes_v[1:]) if len(partes_v) > 1 else mov.modelo
            mov.save()

        return conductor

class ConductorDetailView(APIView):
    """
    Detalle, actualización y eliminación de un conductor por ID.
    GET/PATCH/DELETE /api/conductores/<id>/
    """
    permission_classes = [AllowAny]

    def _obtener_conductor(self, pk: str):
        from apps.common.sanitizers import limpiar_rut
        try:
            c = Conductor.objects(id=pk).first()
            if c:
                return c
        except Exception:
            pass

        # Buscar por id especial del frontend
        if pk in ('C-001', '1', '105'):
            u = Usuario.objects(email__icontains='rodrigo.venegas').first() or Usuario.objects(rut__contains='14.832').first()
            if u:
                return Conductor.objects(usuario_id=str(u.id)).first()
        elif pk in ('C-002', '2'):
            u = Usuario.objects(email__icontains='carlos.tapia').first() or Usuario.objects(rut__contains='16.294').first()
            if u:
                return Conductor.objects(usuario_id=str(u.id)).first()
        elif pk in ('C-003', '3', 'MP'):
            u = Usuario.objects(email__icontains='alejandra.fuentes').first() or Usuario.objects(rut__contains='18.105').first()
            if u:
                return Conductor.objects(usuario_id=str(u.id)).first()

        # Buscar por rut del usuario
        clean_pk = limpiar_rut(pk)
        for u in Usuario.objects.all():
            if limpiar_rut(u.rut) == clean_pk or u.rut == pk:
                c = Conductor.objects(usuario_id=str(u.id)).first()
                if c:
                    return c

        if '@' in str(pk):
            u = Usuario.objects(email=str(pk).strip().lower()).first()
            if u:
                c = Conductor.objects(usuario_id=str(u.id)).first()
                if c:
                    return c

        return None

    def get(self, request, pk):
        conductor = self._obtener_conductor(pk)
        if not conductor:
            return Response({"error": "Conductor no encontrado."}, status=status.HTTP_404_NOT_FOUND)
        return Response(enriquecer_conductor(conductor), status=status.HTTP_200_OK)

    def patch(self, request, pk):
        conductor = self._obtener_conductor(pk)
        if not conductor:
            return Response({"error": "Conductor no encontrado."}, status=status.HTTP_404_NOT_FOUND)

        from apps.common.sanitizers import sanitizar_rut, sanitizar_nombre, sanitizar_telefono, sanitizar_patente

        # Validar los campos del conductor antes de modificar nada
        try:
            campos = normalizar_campos_conductor(request.data)
        except ValueError as exc:
            return Response({"error": str(exc)}, status=status.HTTP_400_BAD_REQUEST)

        # 1. Actualizar Usuario vinculado (RUT, Nombre, Clave, Email, Teléfono)
        usuario = Usuario.objects(id=conductor.usuario_id).first() if conductor.usuario_id else None
        if usuario:
            nuevo_rut = request.data.get('rut')
            if nuevo_rut:
                rut_fmt = sanitizar_rut(nuevo_rut)
                otro = Usuario.objects(rut=rut_fmt).first()
                if otro and str(otro.id) != str(usuario.id):
                    return Response({"error": f"El RUT '{rut_fmt}' ya está registrado para otro usuario."}, status=status.HTTP_400_BAD_REQUEST)
                usuario.rut = rut_fmt

            nuevo_nombre = request.data.get('nombre')
            if nuevo_nombre:
                partes = nuevo_nombre.strip().split()
                if len(partes) >= 2:
                    usuario.nombre = sanitizar_nombre(' '.join(partes[:2]))
                    usuario.apellido = sanitizar_nombre(' '.join(partes[2:])) if len(partes) > 2 else sanitizar_nombre(partes[1])
                else:
                    usuario.nombre = sanitizar_nombre(nuevo_nombre)

            if request.data.get('email'):
                usuario.email = request.data['email'].strip().lower()
            if request.data.get('telefono'):
                usuario.telefono = sanitizar_telefono(request.data['telefono'])
            if request.data.get('password'):
                usuario.set_password(str(request.data['password']).strip())
            usuario.save()

        # 2. Actualizar Móvil vinculado (Patente, Vehículo)
        patente = request.data.get('patente')
        if patente:
            mov = Movil.objects(conductor_id=str(conductor.id)).first()
            if not mov and conductor.usuario_id:
                mov = Movil.objects(conductor_id=conductor.usuario_id).first()
            if mov:
                mov.patente = sanitizar_patente(patente)
                if request.data.get('vehiculo'):
                    partes_v = request.data['vehiculo'].split()
                    mov.marca = partes_v[0] if partes_v else mov.marca
                    mov.modelo = ' '.join(partes_v[1:]) if len(partes_v) > 1 else mov.modelo
                mov.save()

        # 3. Actualizar campos del Conductor
        for campo, valor in campos.items():
            setattr(conductor, campo, valor)
        conductor.save()

        return Response(enriquecer_conductor(conductor), status=status.HTTP_200_OK)

    def delete(self, request, pk):
        conductor = self._obtener_conductor(pk)
        if not conductor:
            return Response({"error": "Conductor no encontrado."}, status=status.HTTP_404_NOT_FOUND)

        # Elimina el registro del conductor
        conductor.delete()
        return Response({"mensaje": "Conductor eliminado exitosamente."}, status=status.HTTP_204_NO_CONTENT)


class MovilListCreateView(APIView):
    """
    Lista y creación de móviles/vehículos.
    GET  /api/moviles/
    POST /api/moviles/
    """
    permission_classes = [IsMongoAuthenticated]

    def get(self, request):
        moviles = Movil.objects.all()
        return Response([m.to_dict() for m in moviles], status=status.HTTP_200_OK)

    def post(self, request):
        serializer = MovilSerializer(data=request.data)
        if not serializer.is_valid():
            return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

        data = serializer.validated_data
        patente = data['patente'].upper().strip()
        if Movil.objects(patente=patente).first():
            return Response(
                {"error": f"El móvil con patente '{patente}' ya está registrado."},
                status=status.HTTP_400_BAD_REQUEST
            )

        movil = Movil(
            numero_interno=data.get('numero_interno', ''),
            patente=patente,
            conductor_id=data.get('conductor_id') or None,
            linea_id=data.get('linea_id') or None,
            marca=data['marca'],
            modelo=data['modelo'],
            anio=data['anio'],
            combustible=data.get('combustible', 'Bencina'),
            capacidad=data.get('capacidad', 4),
            estado=data.get('estado', 'ACTIVO'),
            permiso_circulacion=data.get('permiso_circulacion') or {},
            revision_tecnica=data.get('revision_tecnica') or {},
            seguro_obligatorio=data.get('seguro_obligatorio') or {},
        )
        movil.save()
        return Response(movil.to_dict(), status=status.HTTP_201_CREATED)


class MovilDetailView(APIView):
    """
    Detalle, actualización y eliminación de un móvil por ID.
    GET/PUT/PATCH/DELETE /api/moviles/<pk>/
    """
    permission_classes = [IsMongoAuthenticated]

    def _obtener_movil(self, pk: str):
        try:
            return Movil.objects(id=pk).first()
        except Exception:
            return None

    def get(self, request, pk):
        movil = self._obtener_movil(pk)
        if not movil:
            return Response({"error": "Móvil no encontrado."}, status=status.HTTP_404_NOT_FOUND)
        return Response(movil.to_dict(), status=status.HTTP_200_OK)

    def put(self, request, pk):
        movil = self._obtener_movil(pk)
        if not movil:
            return Response({"error": "Móvil no encontrado."}, status=status.HTTP_404_NOT_FOUND)

        serializer = MovilSerializer(data=request.data, partial=True)
        if not serializer.is_valid():
            return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

        d = serializer.validated_data
        if 'patente' in d:
            patente = d['patente'].upper().strip()
            otro = Movil.objects(patente=patente, id__ne=movil.id).first()
            if otro:
                return Response({"error": f"La patente '{patente}' ya está en uso por otro vehículo."}, status=status.HTTP_400_BAD_REQUEST)
            movil.patente = patente

        campos = [
            'numero_interno', 'conductor_id', 'linea_id', 'marca', 'modelo',
            'anio', 'combustible', 'capacidad', 'estado',
            'permiso_circulacion', 'revision_tecnica', 'seguro_obligatorio'
        ]
        for campo in campos:
            if campo in d:
                setattr(movil, campo, d[campo])

        movil.save()
        return Response(movil.to_dict(), status=status.HTTP_200_OK)

    def patch(self, request, pk):
        return self.put(request, pk)

    def delete(self, request, pk):
        movil = self._obtener_movil(pk)
        if not movil:
            return Response({"error": "Móvil no encontrado."}, status=status.HTTP_404_NOT_FOUND)
        movil.delete()
        return Response({"mensaje": "Móvil eliminado exitosamente."}, status=status.HTTP_204_NO_CONTENT)


class LineaListCreateView(APIView):
    """
    Lista y creación de líneas/rutas.
    GET  /api/lineas/ -> Lista todas las rutas (público o autenticado)
    POST /api/lineas/ -> Crea una nueva ruta (Super Admin)
    """
    permission_classes = [AllowAny]

    def get(self, request):
        lineas = Linea.objects.all()
        return Response([l.to_dict() for l in lineas], status=status.HTTP_200_OK)

    def post(self, request):
        serializer = LineaSerializer(data=request.data)
        if not serializer.is_valid():
            return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

        d = serializer.validated_data
        linea = Linea(
            codigo_recorrido=d.get('codigo_recorrido', ''),
            folio=d.get('folio'),
            tipo_servicio=d.get('tipo_servicio', ''),
            nro_linea=str(d.get('nro_linea', '')),
            flota_vigente=d.get('flota_vigente', 0),
            responsable=d.get('responsable', ''),
            nombre_fantasia=d.get('nombre_fantasia', ''),
            tipo_persona=d.get('tipo_persona', ''),
            nombre_recorrido=d.get('nombre_recorrido', ''),
            tipo_trazado=d.get('tipo_trazado', ''),
            nombre=d['nombre'],
            origen=d.get('origen', {}),
            destino=d.get('destino', {}),
            trazado=d.get('trazado', {}),
            tarifa=d.get('tarifa', 1000),
            activa=d.get('activa', True),
        )
        linea.save()
        return Response(linea.to_dict(), status=status.HTTP_201_CREATED)


class LineaDetailView(APIView):
    """
    Detalle, actualización y eliminación de una línea/ruta por ID.
    GET/PATCH/PUT/DELETE /api/lineas/<id>/
    """
    permission_classes = [AllowAny]

    def _obtener_linea(self, pk: str):
        try:
            return Linea.objects(id=pk).first()
        except Exception:
            return None

    def get(self, request, pk):
        linea = self._obtener_linea(pk)
        if not linea:
            return Response({"error": "Línea/Ruta no encontrada."}, status=status.HTTP_404_NOT_FOUND)
        return Response(linea.to_dict(), status=status.HTTP_200_OK)

    def put(self, request, pk):
        linea = self._obtener_linea(pk)
        if not linea:
            return Response({"error": "Línea/Ruta no encontrada."}, status=status.HTTP_404_NOT_FOUND)

        serializer = LineaSerializer(data=request.data, partial=True)
        if not serializer.is_valid():
            return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)

        d = serializer.validated_data
        for campo, valor in d.items():
            setattr(linea, campo, valor)
        linea.save()
        return Response(linea.to_dict(), status=status.HTTP_200_OK)

    def patch(self, request, pk):
        return self.put(request, pk)

    def delete(self, request, pk):
        linea = self._obtener_linea(pk)
        if not linea:
            return Response({"error": "Línea/Ruta no encontrada."}, status=status.HTTP_404_NOT_FOUND)
        linea.delete()
        return Response({"mensaje": "Línea eliminada exitosamente."}, status=status.HTTP_200_OK)


class ConductorSeleccionarLineaView(APIView):
    """
    Permite al conductor seleccionar la línea/ruta en la que va a trabajar.
    POST /api/conductores/seleccionar-linea/
    Body: { "linea_id": "...", "conductor_id": "..." (opcional si viene en token) }
    """
    permission_classes = [AllowAny]

    def post(self, request):
        linea_id = request.data.get('linea_id')
        if not linea_id:
            return Response({"error": "linea_id es requerido."}, status=status.HTTP_400_BAD_REQUEST)

        linea = Linea.objects(id=linea_id).first()
        if not linea:
            return Response({"error": "Línea no encontrada."}, status=status.HTTP_404_NOT_FOUND)

        conductor_id = request.data.get('conductor_id')
        # Si no se pasó conductor_id explícito, intentar obtenerlo del usuario autenticado
        if not conductor_id and hasattr(request, 'usuario') and request.usuario:
            conductor = Conductor.objects(usuario_id=str(request.usuario.id)).first()
            if conductor:
                conductor_id = str(conductor.id)

        # Si aún no tenemos conductor_id, podemos buscar el primer conductor activo o devolver éxito con la línea
        movil = None
        if conductor_id:
            conductor = Conductor.objects(id=conductor_id).first()
            if not conductor and Conductor.objects(usuario_id=conductor_id).first():
                conductor = Conductor.objects(usuario_id=conductor_id).first()

            if conductor:
                # Buscar móvil asociado
                movil = Movil.objects(conductor_id=str(conductor.id)).first()
                if not movil:
                    movil = Movil.objects(conductor_id=conductor.usuario_id).first()
                if movil:
                    movil.linea_id = str(linea.id)
                    movil.save()

        return Response({
            "mensaje": f"Ruta {linea.nombre} seleccionada correctamente.",
            "linea": linea.to_dict(),
            "movil": movil.to_dict() if movil else None
        }, status=status.HTTP_200_OK)
