from datetime import date, datetime, timezone

from bson import ObjectId
from django.conf import settings
from django.contrib.auth.hashers import make_password
from rest_framework.views import APIView
from rest_framework.response import Response
from rest_framework import status
from rest_framework.permissions import SAFE_METHODS

from apps.usuarios.permissions import (
    LecturaAutenticadaEscrituraAdmin, LecturaPublicaEscrituraAdmin, require_roles,
)
from apps.conductores.documents import Conductor, Movil, Linea, Documento
from apps.usuarios.documents import Usuario
from apps.common.sanitizers import (
    sanitizar_rut, sanitizar_nombre, sanitizar_telefono, sanitizar_patente, limpiar_rut,
)
from apps.common.validators import validar_datos_conductor, validar_conductor_nuevo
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


def buscar_usuario_por_rut(rut):
    """El RUT es el único identificador de una persona: no se empareja por nombre, correo ni ID."""
    limpio = limpiar_rut(rut)
    if not limpio:
        return None
    usuario = Usuario.objects(rut=sanitizar_rut(rut)).first()
    if usuario:
        return usuario
    return next((u for u in Usuario.objects.all() if limpiar_rut(u.rut) == limpio), None)


def dividir_nombre(nombre_completo: str):
    """Separa el nombre completo en (nombres, apellidos) sin repetir ni perder palabras."""
    partes = nombre_completo.split()
    corte = 2 if len(partes) >= 4 else 1
    return sanitizar_nombre(' '.join(partes[:corte])), sanitizar_nombre(' '.join(partes[corte:]))


def obtener_movil_de(conductor):
    if not conductor:
        return None
    movil = Movil.objects(conductor_id=str(conductor.id)).first()
    if not movil and conductor.usuario_id:
        movil = Movil.objects(conductor_id=conductor.usuario_id).first()
    return movil


def _tiene_dueno(movil) -> bool:
    """True si el móvil está asignado a un conductor que todavía existe."""
    cid = movil.conductor_id
    if not cid:
        return False
    if ObjectId.is_valid(cid) and Conductor.objects(id=cid).first():
        return True
    return Conductor.objects(usuario_id=cid).first() is not None


def verificar_patente_libre(patente, conductor=None):
    """Lanza ValueError si la patente pertenece a otro móvil que no se puede reasignar."""
    patente_fmt = sanitizar_patente(patente)
    existente = Movil.objects(patente=patente_fmt).first()
    if not existente:
        return
    propio = obtener_movil_de(conductor)
    if propio and propio.id == existente.id:
        return
    if propio or _tiene_dueno(existente):
        raise ValueError(f"La patente '{patente_fmt}' ya está registrada en otro móvil.")


def guardar_movil_de_conductor(conductor, item, crear_si_falta=True):
    patente = item.get('patente')
    if not patente:
        return
    patente_fmt = sanitizar_patente(patente)
    movil = obtener_movil_de(conductor)
    if not movil:
        movil = Movil.objects(patente=patente_fmt).first()  # móvil sin dueño: se reasigna
        if movil:
            movil.conductor_id = str(conductor.id)
        elif crear_si_falta:
            movil = Movil(conductor_id=str(conductor.id), marca='Toyota', modelo='Yaris', anio=2022)
        else:
            return
    movil.patente = patente_fmt
    partes = str(item.get('vehiculo') or '').split()
    if partes:
        movil.marca = partes[0]
        movil.modelo = ' '.join(partes[1:]) if len(partes) > 1 else movil.modelo
    movil.save()


def aplicar_datos_usuario(usuario, data):
    """Actualiza los datos de contacto. El RUT nunca se modifica."""
    if data.get('nombre'):
        usuario.nombre, usuario.apellido = dividir_nombre(data['nombre'])
    if data.get('email'):
        usuario.email = data['email'].strip().lower()
    if data.get('telefono'):
        usuario.telefono = sanitizar_telefono(data['telefono'])
    if data.get('password'):
        usuario.set_password(str(data['password']))


# Lo único que un conductor puede cambiar de su propio registro (lo usa la app móvil)
_CAMPOS_EDITABLES_POR_CONDUCTOR = {'asientos_disponibles', 'recibe_pasajeros'}

# La app móvil trata a la cuenta demo como la Línea 105 y publica sus asientos
# en el registro de ese conductor. Solo se permite con DEBUG activo.
_RUT_CONDUCTOR_DEMO = '11.111.111-1'
_RUT_REPRESENTADO_POR_DEMO = '14.832.195-3'


def puede_publicar_estado(usuario, conductor) -> bool:
    """True si el usuario puede cambiar la disponibilidad de ese conductor."""
    if conductor.usuario_id == str(usuario.id):
        return True
    if not settings.DEBUG or limpiar_rut(usuario.rut) != limpiar_rut(_RUT_CONDUCTOR_DEMO):
        return False
    representado = buscar_usuario_por_rut(_RUT_REPRESENTADO_POR_DEMO)
    return bool(representado) and conductor.usuario_id == str(representado.id)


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
    GET  /api/conductores/  (público)
    POST /api/conductores/  (solo ADMIN)
    """
    permission_classes = [LecturaPublicaEscrituraAdmin]

    def get(self, request):
        conductores = Conductor.objects.all()
        resultado = [enriquecer_conductor(c) for c in conductores]
        return Response(resultado, status=status.HTTP_200_OK)

    def post(self, request):
        # Sincronización desde Administrador Web (un conductor o lista)
        try:
            if isinstance(request.data, dict) and 'conductores' in request.data:
                resultado = [
                    enriquecer_conductor(self._sincronizar_conductor_data(item))
                    for item in request.data['conductores']
                ]
                return Response(resultado, status=status.HTTP_200_OK)

            if isinstance(request.data, dict) and 'rut' in request.data:
                c = self._sincronizar_conductor_data(request.data, solo_crear=True)
                return Response(enriquecer_conductor(c), status=status.HTTP_201_CREATED)

            validar_datos_conductor(request.data)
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


    def _sincronizar_conductor_data(self, item: dict, solo_crear: bool = False):
        """
        Crea o actualiza un conductor identificándolo exclusivamente por su RUT.
        Todo se valida antes de escribir en la base de datos.
        """
        if not isinstance(item, dict) or not limpiar_rut(item.get('rut')):
            raise ValueError('RUT: campo obligatorio.')

        usuario = buscar_usuario_por_rut(item['rut'])
        conductor = Conductor.objects(usuario_id=str(usuario.id)).first() if usuario else None

        if conductor and solo_crear:
            raise ValueError(f"Ya existe un conductor con el RUT {usuario.rut}. Edite el registro existente.")
        if usuario and usuario.rol == 'ADMIN':
            raise ValueError('Ese RUT pertenece a un usuario administrador.')
        if not conductor:
            validar_conductor_nuevo(item)

        validar_datos_conductor(item)
        campos = normalizar_campos_conductor(item)
        if not conductor and not campos.get('vencimiento_licencia'):
            raise ValueError('Vencimiento de licencia: campo obligatorio.')
        if item.get('patente'):
            verificar_patente_libre(item['patente'], conductor)

        if not usuario:
            nombres, apellidos = dividir_nombre(item['nombre'])
            usuario = Usuario(
                rut=sanitizar_rut(item['rut']),
                nombre=nombres,
                apellido=apellidos,
                email=item['email'].strip().lower(),
                telefono=sanitizar_telefono(item['telefono']),
                rol='CONDUCTOR',
                activo=True
            )
            # Sin clave explícita la cuenta queda sin acceso hasta que se le asigne una
            if item.get('password'):
                usuario.set_password(str(item['password']))
            else:
                usuario.password = make_password(None)
        else:
            aplicar_datos_usuario(usuario, item)
            usuario.rol = 'CONDUCTOR'
        usuario.save()

        if not conductor:
            conductor = Conductor(
                usuario_id=str(usuario.id),
                licencia_profesional=campos.get('licencia_profesional', 'A2'),
                vencimiento_licencia=campos['vencimiento_licencia'],
                estado='EN_LINEA'
            )

        for campo, valor in campos.items():
            setattr(conductor, campo, valor)
        conductor.save()

        guardar_movil_de_conductor(conductor, item)
        return conductor

class ConductorDetailView(APIView):
    """
    Detalle, actualización y eliminación de un conductor por ID.
    GET    /api/conductores/<id>/  (público)
    PATCH  /api/conductores/<id>/  (ADMIN, o el propio conductor solo su disponibilidad)
    DELETE /api/conductores/<id>/  (solo ADMIN)
    """

    def get_permissions(self):
        if self.request.method in SAFE_METHODS:
            return []
        if self.request.method == 'PATCH':
            return [require_roles('ADMIN', 'CONDUCTOR')()]
        return [LecturaPublicaEscrituraAdmin()]

    def _obtener_conductor(self, pk: str):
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

        if request.user.rol != 'ADMIN':
            if not puede_publicar_estado(request.user, conductor):
                return Response(
                    {"error": "Solo puede modificar su propio registro."},
                    status=status.HTTP_403_FORBIDDEN
                )
            no_permitidos = sorted(set(request.data) - _CAMPOS_EDITABLES_POR_CONDUCTOR)
            if no_permitidos:
                return Response(
                    {"error": f"Solo un administrador puede modificar: {', '.join(no_permitidos)}."},
                    status=status.HTTP_403_FORBIDDEN
                )

        usuario = Usuario.objects(id=conductor.usuario_id).first() if conductor.usuario_id else None

        # El RUT identifica al conductor: un RUT distinto corresponde a otra persona
        nuevo_rut = request.data.get('rut')
        if nuevo_rut and usuario and limpiar_rut(nuevo_rut) != limpiar_rut(usuario.rut):
            return Response(
                {"error": f"El RUT no se puede modificar (registrado: {usuario.rut}). "
                          "Si es otra persona, créela como un conductor nuevo."},
                status=status.HTTP_400_BAD_REQUEST
            )

        # Validar todo antes de modificar nada
        try:
            validar_datos_conductor(request.data)
            campos = normalizar_campos_conductor(request.data)
            if request.data.get('patente'):
                verificar_patente_libre(request.data['patente'], conductor)
        except ValueError as exc:
            return Response({"error": str(exc)}, status=status.HTTP_400_BAD_REQUEST)

        # 1. Datos de contacto del usuario vinculado
        if usuario:
            aplicar_datos_usuario(usuario, request.data)
            usuario.save()

        # 2. Móvil vinculado
        guardar_movil_de_conductor(conductor, request.data, crear_si_falta=False)

        # 3. Campos del conductor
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


def error_reglas_movil(movil, revisar_vigencias=True):
    """Reglas que dependen de otros registros o de varios campos. Retorna el mensaje o None."""
    otros = Movil.objects(id__ne=movil.id) if movil.id else Movil.objects
    if movil.numero_interno and otros.filter(numero_interno=movil.numero_interno).first():
        return f"El N° interno '{movil.numero_interno}' ya está en uso."
    if movil.conductor_id:
        cid = movil.conductor_id
        if not ((ObjectId.is_valid(cid) and Conductor.objects(id=cid).first())
                or Conductor.objects(usuario_id=cid).first()):
            return "El conductor asignado no existe."
        otro = otros.filter(conductor_id=cid).first()
        if otro:
            return f"El conductor ya está asignado al móvil {otro.patente}."
    if revisar_vigencias and movil.estado == 'ACTIVO':
        hoy = date.today().isoformat()
        documentos = (movil.permiso_circulacion, movil.revision_tecnica, movil.seguro_obligatorio)
        if any(d.get('vencimiento') and str(d['vencimiento']) < hoy for d in documentos if d):
            return "Un móvil ACTIVO no puede tener documentos vencidos."
    return None


class MovilListCreateView(APIView):
    """
    Lista y creación de móviles/vehículos.
    GET  /api/moviles/  (autenticado)
    POST /api/moviles/  (solo ADMIN)
    """
    permission_classes = [LecturaAutenticadaEscrituraAdmin]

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
        error = error_reglas_movil(movil)
        if error:
            return Response({"error": error}, status=status.HTTP_400_BAD_REQUEST)
        movil.save()
        return Response(movil.to_dict(), status=status.HTTP_201_CREATED)


class MovilDetailView(APIView):
    """
    Detalle, actualización y eliminación de un móvil por ID.
    GET              /api/moviles/<pk>/  (autenticado)
    PUT/PATCH/DELETE /api/moviles/<pk>/  (solo ADMIN)
    """
    permission_classes = [LecturaAutenticadaEscrituraAdmin]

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

        vigencias = {'estado', 'permiso_circulacion', 'revision_tecnica', 'seguro_obligatorio'}
        error = error_reglas_movil(movil, revisar_vigencias=bool(vigencias & set(d)))
        if error:
            return Response({"error": error}, status=status.HTTP_400_BAD_REQUEST)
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
    GET  /api/lineas/ -> Lista todas las rutas (público)
    POST /api/lineas/ -> Crea una nueva ruta (solo ADMIN)
    """
    permission_classes = [LecturaPublicaEscrituraAdmin]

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
    GET              /api/lineas/<id>/  (público)
    PATCH/PUT/DELETE /api/lineas/<id>/  (solo ADMIN)
    """
    permission_classes = [LecturaPublicaEscrituraAdmin]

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
    Body: { "linea_id": "...", "conductor_id": "..." (opcional, se deduce del token) }
    Un conductor solo puede elegir su propia ruta; un ADMIN, la de cualquiera.
    """
    permission_classes = [require_roles('ADMIN', 'CONDUCTOR')]

    def post(self, request):
        linea_id = request.data.get('linea_id')
        if not linea_id:
            return Response({"error": "linea_id es requerido."}, status=status.HTTP_400_BAD_REQUEST)

        linea = Linea.objects(id=linea_id).first()
        if not linea:
            return Response({"error": "Línea no encontrada."}, status=status.HTTP_404_NOT_FOUND)

        conductor_id = request.data.get('conductor_id')
        if conductor_id:
            conductor = Conductor.objects(id=conductor_id).first() if ObjectId.is_valid(conductor_id) else None
            conductor = conductor or Conductor.objects(usuario_id=conductor_id).first()
        else:
            conductor = Conductor.objects(usuario_id=str(request.user.id)).first()

        if conductor and request.user.rol != 'ADMIN' and conductor.usuario_id != str(request.user.id):
            return Response(
                {"error": "Solo puede elegir su propia ruta."},
                status=status.HTTP_403_FORBIDDEN
            )

        movil = obtener_movil_de(conductor)
        if movil:
            movil.linea_id = str(linea.id)
            movil.save()

        return Response({
            "mensaje": f"Ruta {linea.nombre} seleccionada correctamente.",
            "linea": linea.to_dict(),
            "movil": movil.to_dict() if movil else None
        }, status=status.HTTP_200_OK)
