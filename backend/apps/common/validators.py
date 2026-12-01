"""
Reglas de validación de conductores y móviles.
Deben mantenerse iguales a las del panel (luis/src/utils/validators.js).
Todas las funciones lanzan ValueError con un mensaje en español.
"""
import re
from datetime import date

from apps.common.sanitizers import limpiar_rut, validar_patente

COMBUSTIBLES = ('Bencina', 'Diésel', 'Híbrido', 'Eléctrico', 'GLP', 'GNC')
ANIO_MINIMO_MOVIL = 2010
FECHA_MINIMA = date(1960, 1, 1)
FECHA_MINIMA_DOCUMENTO = date(2000, 1, 1)

# [^\W\d_] equivale a "cualquier letra", incluidas tildes y ñ
_L = r'[^\W\d_]'
RE_NOMBRE = re.compile(rf"^{_L}+(?:[ '’.-]+{_L}+)*\.?$")
RE_DIRECCION = re.compile(r"^(?:[^\W_]|[ .,#°º'’/()-])+$")
RE_LUGAR = re.compile(rf"^(?:{_L}|[ .'’-])+$")
RE_EMAIL = re.compile(r'^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$')
RE_MARCA = re.compile(rf'^{_L}(?:[^\W_]|[ .-])*$')
RE_MODELO = re.compile(r'^[^\W_](?:[^\W_]|[ .()/+-])*$')
RE_COMERCIAL = re.compile(r"^(?:[^\W_]|[ .,&'’()/-])+$")
RE_NUMERO_INTERNO = re.compile(r'^(?=.*\d)[A-Z0-9]{1,5}(-[A-Z0-9]{1,5})?$')
RE_PRIMA = re.compile(r'^\$?\s?(\d{1,3}(?:\.\d{3})+|\d+)(\s?CLP)?(\s?\(\d+([.,]\d{1,2})?\s?UF\))?$', re.I)
RE_TELEFONO_CARACTERES = re.compile(r'^[\d\s()+-]+$')


def limpiar_texto(valor) -> str:
    return ' '.join(str(valor if valor is not None else '').split())


def sumar_anios(fecha: date, anios: int) -> date:
    try:
        return fecha.replace(year=fecha.year + anios)
    except ValueError:  # 29 de febrero
        return fecha.replace(year=fecha.year + anios, day=28)


def validar_texto(valor, etiqueta, minimo, maximo, patron=None) -> str:
    texto = limpiar_texto(valor)
    if not texto:
        raise ValueError(f'{etiqueta}: campo obligatorio.')
    if not minimo <= len(texto) <= maximo:
        raise ValueError(f'{etiqueta}: debe tener entre {minimo} y {maximo} caracteres.')
    if patron and not patron.match(texto):
        raise ValueError(f'{etiqueta}: contiene caracteres no permitidos.')
    return texto


def validar_fecha(valor, etiqueta, minimo=FECHA_MINIMA, maximo=None) -> date:
    try:
        fecha = date.fromisoformat(str(valor or '').strip()[:10])
    except ValueError:
        raise ValueError(f'{etiqueta}: fecha inválida o vacía (use AAAA-MM-DD).')
    if fecha < minimo:
        raise ValueError(f'{etiqueta}: no puede ser anterior a {minimo.isoformat()}.')
    if maximo and fecha > maximo:
        raise ValueError(f'{etiqueta}: no puede ser posterior a {maximo.isoformat()}.')
    return fecha


def validar_entero(valor, etiqueta, minimo, maximo) -> int:
    texto = str(valor).strip()
    if isinstance(valor, bool) or not re.match(r'^-?\d+$', texto) or not minimo <= int(texto) <= maximo:
        raise ValueError(f'{etiqueta}: número entero entre {minimo} y {maximo}.')
    return int(texto)


# ---------- Conductor ----------

def calcular_dv(cuerpo: str) -> str:
    suma = sum(int(d) * (2 + i % 6) for i, d in enumerate(reversed(cuerpo)))
    resto = 11 - suma % 11
    return {11: '0', 10: 'K'}.get(resto, str(resto))


def validar_rut(valor) -> str:
    """Formato y dígito verificador (módulo 11). Retorna el RUT limpio."""
    limpio = limpiar_rut(valor)
    if not re.match(r'^\d{7,8}[0-9K]$', limpio):
        raise ValueError('RUT: formato inválido (ej: 12.345.678-5).')
    if calcular_dv(limpio[:-1]) != limpio[-1]:
        raise ValueError('RUT: el dígito verificador no corresponde.')
    return limpio


def _digitos_nacionales(valor) -> str:
    digitos = re.sub(r'\D', '', str(valor or ''))
    return digitos[2:] if len(digitos) == 11 and digitos.startswith('56') else digitos


def _validar_telefono(valor, patron, mensaje) -> str:
    texto = limpiar_texto(valor)
    if not RE_TELEFONO_CARACTERES.match(texto) or not re.match(patron, _digitos_nacionales(texto)):
        raise ValueError(mensaje)
    return texto


def validar_celular(valor) -> str:
    return _validar_telefono(valor, r'^9\d{8}$', 'Celular: use el formato +56 9 1234 5678.')


def validar_fono_fijo(valor) -> str:
    return _validar_telefono(
        valor, r'^[2-7]\d{8}$', 'Fono domicilio: use un fijo chileno de 9 dígitos (ej: +56 2 2831 4490).'
    )


def validar_nombre_completo(valor) -> str:
    texto = validar_texto(valor, 'Nombre', 5, 80, RE_NOMBRE)
    if len(texto.split()) < 2:
        raise ValueError('Nombre: ingrese al menos nombre y apellido.')
    return texto


def validar_email(valor) -> str:
    texto = limpiar_texto(valor).lower()
    if len(texto) > 120 or '..' in texto or not RE_EMAIL.match(texto):
        raise ValueError('Correo: formato inválido (ej: nombre@dominio.cl).')
    return texto


def validar_password(valor) -> str:
    texto = str(valor or '')
    if (not 8 <= len(texto) <= 64 or re.search(r'\s', texto)
            or not re.search(r'[A-Za-z]', texto) or not re.search(r'\d', texto)):
        raise ValueError('Contraseña: 8 a 64 caracteres, sin espacios, con letras y números.')
    return texto


def validar_patente_chilena(valor) -> str:
    if not re.match(r'^[A-Za-z0-9 -]+$', str(valor or '').strip()) or not validar_patente(valor):
        raise ValueError('Patente: formato chileno inválido (ej: BB-CL-11 o AA-12-34).')
    return str(valor)


def validar_datos_conductor(data) -> None:
    """
    Valida los datos personales y de licencia presentes en el payload
    (acepta nombres camelCase del panel y snake_case del modelo).
    Solo revisa los campos enviados, para admitir actualizaciones parciales.
    El RUT se valida aparte porque solo se acepta al crear.
    """
    def obtener(*claves):
        for clave in claves:
            if clave in data:
                return True, data[clave]
        return False, None

    hoy = date.today()
    reglas = (
        (('nombre',), validar_nombre_completo),
        (('email',), validar_email),
        (('telefono',), validar_celular),
        (('fonoDomicilio', 'fono_domicilio'), validar_fono_fijo),
        (('password',), validar_password),
        (('patente',), validar_patente_chilena),
        (('vehiculo',), lambda v: validar_texto(v, 'Vehículo', 2, 60, RE_MODELO)),
        (('direccion',), lambda v: validar_texto(v, 'Dirección', 5, 120, RE_DIRECCION)),
        (('municipioLicencia', 'municipio_licencia'),
         lambda v: validar_texto(v, 'Municipio', 3, 80, RE_LUGAR)),
        (('fechaIncorporacion', 'fecha_incorporacion'),
         lambda v: validar_fecha(v, 'Incorporación', maximo=hoy)),
        (('fechaObtencionLicencia', 'fecha_obtencion_licencia'),
         lambda v: validar_fecha(v, 'Obtención de licencia', maximo=hoy)),
        (('vencimientoLicencia', 'vencimiento_licencia'),
         lambda v: validar_fecha(v, 'Vencimiento de licencia', maximo=sumar_anios(hoy, 6))),
        (('duracionLicenciaAnios', 'duracion_licencia_anios'),
         lambda v: validar_entero(v, 'Duración de licencia', 1, 6)),
    )
    for claves, validar in reglas:
        presente, valor = obtener(*claves)
        if presente:
            validar(valor)

    _, obtencion = obtener('fechaObtencionLicencia', 'fecha_obtencion_licencia')
    hay_vencimiento, vencimiento = obtener('vencimientoLicencia', 'vencimiento_licencia')
    if hay_vencimiento:
        fecha_venc = validar_fecha(vencimiento, 'Vencimiento de licencia')
        if obtencion and fecha_venc <= validar_fecha(obtencion, 'Obtención de licencia'):
            raise ValueError('Vencimiento de licencia: debe ser posterior a la fecha de obtención.')
        if data.get('estado') == 'Activo' and fecha_venc < hoy:
            raise ValueError('Licencia vencida: el conductor no puede quedar Activo.')


def validar_conductor_nuevo(data) -> None:
    """Exige los datos mínimos para registrar un conductor desde el panel."""
    obligatorios = {'rut': 'RUT', 'nombre': 'Nombre', 'email': 'Correo', 'telefono': 'Celular'}
    for clave, etiqueta in obligatorios.items():
        if not limpiar_texto(data.get(clave)):
            raise ValueError(f'{etiqueta}: campo obligatorio.')
    validar_rut(data['rut'])


# ---------- Móvil ----------

def validar_numero_interno(valor) -> str:
    texto = limpiar_texto(valor).upper()
    if texto and not RE_NUMERO_INTERNO.match(texto):
        raise ValueError('N° interno: letras, números y un guion (ej: M-105).')
    return texto


def validar_anio_movil(valor) -> int:
    return validar_entero(valor, 'Año', ANIO_MINIMO_MOVIL, date.today().year + 1)


def _validar_documento(valor, etiqueta, esquema) -> dict:
    """Valida un subdocumento: exige un objeto y descarta cualquier clave desconocida."""
    if not isinstance(valor, dict):
        raise ValueError(f'{etiqueta}: debe ser un objeto.')
    return {clave: validar(valor.get(clave)) for clave, validar in esquema.items()}


def _fecha_texto(valor, etiqueta, maximo) -> str:
    return validar_fecha(valor, etiqueta, FECHA_MINIMA_DOCUMENTO, maximo).isoformat()


def validar_permiso_circulacion(valor) -> dict:
    hoy = date.today()
    doc = _validar_documento(valor, 'Permiso de circulación', {
        'comuna': lambda v: validar_texto(v, 'Comuna del permiso', 3, 50, RE_LUGAR),
        'fecha_otorgacion': lambda v: _fecha_texto(v, 'Otorgación del permiso', hoy),
        'vencimiento': lambda v: _fecha_texto(v, 'Vencimiento del permiso', sumar_anios(hoy, 2)),
    })
    if doc['vencimiento'] <= doc['fecha_otorgacion']:
        raise ValueError('Vencimiento del permiso: debe ser posterior a la otorgación.')
    return doc


def validar_revision_tecnica(valor) -> dict:
    return _validar_documento(valor, 'Revisión técnica', {
        'planta': lambda v: validar_texto(v, 'Planta de revisión', 3, 60, RE_COMERCIAL),
        'comuna': lambda v: validar_texto(v, 'Comuna de la planta', 3, 50, RE_LUGAR),
        'vencimiento': lambda v: _fecha_texto(v, 'Vencimiento de la revisión', sumar_anios(date.today(), 3)),
    })


def validar_prima(valor) -> str:
    texto = limpiar_texto(valor)
    coincidencia = RE_PRIMA.match(texto)
    if not coincidencia or not 1000 <= int(coincidencia.group(1).replace('.', '')) <= 500000:
        raise ValueError('Prima: monto en pesos entre $1.000 y $500.000 (ej: $18.500 CLP).')
    return texto


def validar_seguro_obligatorio(valor) -> dict:
    return _validar_documento(valor, 'Seguro obligatorio', {
        'compania': lambda v: validar_texto(v, 'Aseguradora', 3, 60, RE_COMERCIAL),
        'prima': validar_prima,
        'vencimiento': lambda v: _fecha_texto(v, 'Vencimiento del seguro', sumar_anios(date.today(), 2)),
    })
