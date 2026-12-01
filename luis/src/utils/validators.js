/**
 * Reglas de validación de conductores y móviles.
 * Deben mantenerse iguales a las del servidor (backend/apps/common/validators.py).
 */
import { isValidPatente, formatPatente } from './sanitizers';

export const COMBUSTIBLES = ['Bencina', 'Diésel', 'Híbrido', 'Eléctrico', 'GLP', 'GNC'];
export const ESTADOS_MOVIL = ['Activo', 'Mantenimiento', 'Inactivo'];
export const ANIO_MINIMO_MOVIL = 2010;
export const anioMaximoMovil = () => new Date().getFullYear() + 1;

const FECHA_MINIMA = '1960-01-01';

const RE_NOMBRE = /^\p{L}+(?:[ '’.-]+\p{L}+)*\.?$/u;
const RE_DIRECCION = /^[\p{L}\p{N} .,#°º'’/()-]+$/u;
const RE_TEXTO_LUGAR = /^[\p{L} .'’-]+$/u;
const RE_EMAIL = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$/;
const RE_MARCA = /^\p{L}[\p{L}\p{N} .-]*$/u;
const RE_MODELO = /^[\p{L}\p{N}][\p{L}\p{N} .()/+-]*$/u;
const RE_NOMBRE_COMERCIAL = /^[\p{L}\p{N} .,&'’()/-]+$/u;
const RE_COLOR = /^\p{L}+(?:[ /-]+\p{L}+)*$/u;
const RE_NUMERO_INTERNO = /^(?=.*\d)[A-Z0-9]{1,5}(-[A-Z0-9]{1,5})?$/;
const RE_PRIMA = /^\$?\s?(\d{1,3}(?:\.\d{3})+|\d+)(\s?CLP)?(\s?\(\d+([.,]\d{1,2})?\s?UF\))?$/i;
const RE_TELEFONO_CARACTERES = /^[\d\s()+-]+$/;

/* ---------- Utilidades ---------- */

export const limpiarTexto = (v) => String(v ?? '').replace(/\s+/g, ' ').trim();

export const limpiarRut = (v) => String(v ?? '').replace(/[^0-9kK]/g, '').toUpperCase();

export function calcularDv(cuerpo) {
  let suma = 0;
  let factor = 2;
  for (let i = cuerpo.length - 1; i >= 0; i -= 1) {
    suma += Number(cuerpo[i]) * factor;
    factor = factor === 7 ? 2 : factor + 1;
  }
  const resto = 11 - (suma % 11);
  if (resto === 11) return '0';
  if (resto === 10) return 'K';
  return String(resto);
}

/** Mientras se escribe: solo dígitos y K, con puntos y guion. */
export function formatRutInput(v) {
  const limpio = limpiarRut(v).slice(0, 9);
  if (limpio.length < 2) return limpio;
  const cuerpo = limpio.slice(0, -1).replace(/K/g, '').replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return `${cuerpo}-${limpio.slice(-1)}`;
}

/** Los 9 dígitos nacionales de un teléfono chileno (sin +56). */
function digitosNacionales(v) {
  const digitos = String(v ?? '').replace(/\D/g, '');
  return digitos.length === 11 && digitos.startsWith('56') ? digitos.slice(2) : digitos;
}

export function formatCelular(v) {
  const d = digitosNacionales(v);
  return /^9\d{8}$/.test(d) ? `+56 9 ${d.slice(1, 5)} ${d.slice(5)}` : limpiarTexto(v);
}

export function formatFonoFijo(v) {
  const d = digitosNacionales(v);
  if (!/^[2-7]\d{8}$/.test(d)) return limpiarTexto(v);
  return d.startsWith('2')
    ? `+56 2 ${d.slice(1, 5)} ${d.slice(5)}`
    : `+56 ${d.slice(0, 2)} ${d.slice(2, 5)} ${d.slice(5)}`;
}

export function hoyISO() {
  const d = new Date();
  const dos = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${dos(d.getMonth() + 1)}-${dos(d.getDate())}`;
}

export function sumarAnios(iso, anios) {
  return `${Number(iso.slice(0, 4)) + anios}${iso.slice(4)}`;
}

function esFechaReal(iso) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(iso || '')) return false;
  const d = new Date(`${iso}T00:00:00Z`);
  return !Number.isNaN(d.getTime()) && d.toISOString().slice(0, 10) === iso;
}

function validarTexto(valor, { etiqueta, min, max, patron }) {
  const texto = limpiarTexto(valor);
  if (!texto) return `${etiqueta}: campo obligatorio.`;
  if (texto.length < min || texto.length > max) return `${etiqueta}: debe tener entre ${min} y ${max} caracteres.`;
  if (patron && !patron.test(texto)) return `${etiqueta}: contiene caracteres no permitidos.`;
  return null;
}

function validarFecha(valor, { etiqueta, min = FECHA_MINIMA, max, mensajeMax }) {
  if (!valor) return `${etiqueta}: campo obligatorio.`;
  if (!esFechaReal(valor)) return `${etiqueta}: fecha inválida.`;
  if (valor < min) return `${etiqueta}: no puede ser anterior a ${min.split('-').reverse().join('-')}.`;
  if (max && valor > max) return mensajeMax || `${etiqueta}: no puede ser posterior a ${max.split('-').reverse().join('-')}.`;
  return null;
}

const sinNulos = (errores) => Object.fromEntries(Object.entries(errores).filter(([, v]) => v));

/* ---------- Conductor ---------- */

export function validarRut(valor) {
  const limpio = limpiarRut(valor);
  if (!limpio) return 'RUT: campo obligatorio.';
  if (!/^\d{7,8}[0-9K]$/.test(limpio)) return 'RUT: formato inválido (ej: 12.345.678-5).';
  if (calcularDv(limpio.slice(0, -1)) !== limpio.slice(-1)) return 'RUT: el dígito verificador no corresponde.';
  return null;
}

export function validarCelular(valor) {
  const texto = limpiarTexto(valor);
  if (!texto) return 'Celular: campo obligatorio.';
  if (!RE_TELEFONO_CARACTERES.test(texto) || !/^9\d{8}$/.test(digitosNacionales(texto))) {
    return 'Celular: use el formato +56 9 1234 5678.';
  }
  return null;
}

export function validarFonoFijo(valor) {
  const texto = limpiarTexto(valor);
  if (!texto) return 'Fono domicilio: campo obligatorio.';
  if (!RE_TELEFONO_CARACTERES.test(texto) || !/^[2-7]\d{8}$/.test(digitosNacionales(texto))) {
    return 'Fono domicilio: use un fijo chileno de 9 dígitos (ej: +56 2 2831 4490).';
  }
  return null;
}

/**
 * Valida el formulario de conductor. Devuelve { campo: mensaje }.
 * El RUT solo se valida al crear: es el identificador y luego no se puede cambiar.
 */
export function validarConductor(f, { esEdicion = false, conductores = [], idActual = null } = {}) {
  const hoy = hoyISO();
  const otros = conductores.filter(c => c.id !== idActual);
  const e = {};

  e.nombre = validarTexto(f.nombre, { etiqueta: 'Nombre', min: 5, max: 80, patron: RE_NOMBRE });
  if (!e.nombre && limpiarTexto(f.nombre).split(' ').length < 2) e.nombre = 'Nombre: ingrese al menos nombre y apellido.';

  if (!esEdicion) {
    e.rut = validarRut(f.rut);
    if (!e.rut && otros.some(c => limpiarRut(c.rut) === limpiarRut(f.rut))) {
      e.rut = 'RUT: ya existe un conductor registrado con este RUT.';
    }
  }

  e.direccion = validarTexto(f.direccion, { etiqueta: 'Dirección', min: 5, max: 120, patron: RE_DIRECCION });
  if (!e.direccion && !/\p{L}/u.test(f.direccion)) e.direccion = 'Dirección: debe incluir el nombre de la calle.';

  e.telefono = validarCelular(f.telefono);
  e.fonoDomicilio = validarFonoFijo(f.fonoDomicilio);

  const email = limpiarTexto(f.email);
  if (!email) e.email = 'Correo: campo obligatorio.';
  else if (email.length > 120 || !RE_EMAIL.test(email) || email.includes('..')) e.email = 'Correo: formato inválido (ej: nombre@dominio.cl).';

  e.fechaIncorporacion = validarFecha(f.fechaIncorporacion, {
    etiqueta: 'Incorporación', max: hoy, mensajeMax: 'Incorporación: no puede ser una fecha futura.'
  });

  e.municipioLicencia = validarTexto(f.municipioLicencia, { etiqueta: 'Municipio', min: 3, max: 80, patron: RE_TEXTO_LUGAR });

  e.fechaObtencionLicencia = validarFecha(f.fechaObtencionLicencia, {
    etiqueta: 'Obtención', max: hoy, mensajeMax: 'Obtención: no puede ser una fecha futura.'
  });

  const duracion = Number(f.duracionLicenciaAnios);
  if (!Number.isInteger(duracion) || duracion < 1 || duracion > 6) e.duracionLicenciaAnios = 'Duración: número entero entre 1 y 6 años.';

  e.vencimientoLicencia = validarFecha(f.vencimientoLicencia, { etiqueta: 'Vencimiento', max: sumarAnios(hoy, 6) });
  if (!e.vencimientoLicencia) {
    if (f.fechaObtencionLicencia && f.vencimientoLicencia <= f.fechaObtencionLicencia) {
      e.vencimientoLicencia = 'Vencimiento: debe ser posterior a la fecha de obtención.';
    } else if (f.estado === 'Activo' && f.vencimientoLicencia < hoy) {
      e.vencimientoLicencia = 'Licencia vencida: el conductor no puede quedar Activo.';
    }
  }

  const clave = String(f.password ?? '');
  // Al editar, vacío significa conservar la contraseña actual
  const sinCambioDeClave = esEdicion && !clave;
  if (!sinCambioDeClave && (clave.length < 8 || clave.length > 64 || /\s/.test(clave) || !/[A-Za-z]/.test(clave) || !/\d/.test(clave))) {
    e.password = 'Contraseña: 8 a 64 caracteres, sin espacios, con letras y números.';
  }

  if (!f.patente) e.patente = 'Patente: campo obligatorio.';
  else if (!isValidPatente(f.patente)) e.patente = 'Patente: formato chileno inválido (ej: BB-CL-11 o AA-12-34).';
  else if (otros.some(c => formatPatente(c.patente) === formatPatente(f.patente))) e.patente = 'Patente: ya está asignada a otro conductor.';

  e.vehiculo = validarTexto(f.vehiculo, { etiqueta: 'Vehículo', min: 2, max: 60, patron: RE_MODELO });

  return sinNulos(e);
}

/* ---------- Móvil ---------- */

/** Valida el formulario de automóvil. Devuelve { campo: mensaje }. */
export function validarMovil(f, { automoviles = [], conductores = [], idActual = null } = {}) {
  const hoy = hoyISO();
  const otros = automoviles.filter(a => a.id !== idActual);
  const e = {};

  if (!f.patente) e.patente = 'Patente: campo obligatorio.';
  else if (!isValidPatente(f.patente)) e.patente = 'Patente: formato chileno inválido (ej: BB-CL-11 o AA-12-34).';
  else if (otros.some(a => formatPatente(a.patente) === formatPatente(f.patente))) e.patente = 'Patente: ya está registrada en otro móvil.';

  const interno = limpiarTexto(f.numeroInterno).toUpperCase();
  if (interno) {
    if (!RE_NUMERO_INTERNO.test(interno)) e.numeroInterno = 'N° interno: letras, números y un guion (ej: M-105).';
    else if (otros.some(a => (a.numeroInterno || '').toUpperCase() === interno)) e.numeroInterno = 'N° interno: ya está en uso.';
  }

  e.marca = validarTexto(f.marca, { etiqueta: 'Marca', min: 2, max: 30, patron: RE_MARCA });
  e.modelo = validarTexto(f.modelo, { etiqueta: 'Modelo', min: 1, max: 50, patron: RE_MODELO });

  const anio = Number(f.anio);
  if (!Number.isInteger(anio) || anio < ANIO_MINIMO_MOVIL || anio > anioMaximoMovil()) {
    e.anio = `Año: entre ${ANIO_MINIMO_MOVIL} y ${anioMaximoMovil()}.`;
  }

  if (!COMBUSTIBLES.includes(f.combustible)) e.combustible = 'Combustible: seleccione una opción válida.';
  e.color = validarTexto(f.color, { etiqueta: 'Color', min: 3, max: 30, patron: RE_COLOR });

  const capacidad = Number(f.capacidad);
  if (!Number.isInteger(capacidad) || capacidad < 1 || capacidad > 4) e.capacidad = 'Capacidad: entre 1 y 4 pasajeros.';

  if (!ESTADOS_MOVIL.includes(f.estado)) e.estado = 'Estado: seleccione una opción válida.';

  if (f.conductorId) {
    if (!conductores.some(c => c.id === f.conductorId)) e.conductorId = 'Conductor: no existe en el registro.';
    else {
      const ocupado = otros.find(a => a.conductorId === f.conductorId);
      if (ocupado) e.conductorId = `Conductor: ya está asignado al móvil ${ocupado.patente}.`;
    }
  }

  e.permisoComuna = validarTexto(f.permisoComuna, { etiqueta: 'Comuna', min: 3, max: 50, patron: RE_TEXTO_LUGAR });
  e.permisoFechaOtorgacion = validarFecha(f.permisoFechaOtorgacion, {
    etiqueta: 'Otorgación', min: '2000-01-01', max: hoy, mensajeMax: 'Otorgación: no puede ser una fecha futura.'
  });
  e.permisoVencimiento = validarFecha(f.permisoVencimiento, { etiqueta: 'Vencimiento', min: '2000-01-01', max: sumarAnios(hoy, 2) });
  if (!e.permisoVencimiento && f.permisoFechaOtorgacion && f.permisoVencimiento <= f.permisoFechaOtorgacion) {
    e.permisoVencimiento = 'Vencimiento: debe ser posterior a la otorgación.';
  }

  e.revisionPlanta = validarTexto(f.revisionPlanta, { etiqueta: 'Planta', min: 3, max: 60, patron: RE_NOMBRE_COMERCIAL });
  e.revisionComuna = validarTexto(f.revisionComuna, { etiqueta: 'Comuna planta', min: 3, max: 50, patron: RE_TEXTO_LUGAR });
  e.revisionVencimiento = validarFecha(f.revisionVencimiento, { etiqueta: 'Vencimiento', min: '2000-01-01', max: sumarAnios(hoy, 3) });

  e.seguroCompania = validarTexto(f.seguroCompania, { etiqueta: 'Aseguradora', min: 3, max: 60, patron: RE_NOMBRE_COMERCIAL });
  const prima = limpiarTexto(f.seguroPrima).match(RE_PRIMA);
  const monto = prima ? Number(prima[1].replace(/\./g, '')) : 0;
  if (!prima || monto < 1000 || monto > 500000) e.seguroPrima = 'Prima: monto en pesos entre $1.000 y $500.000 (ej: $18.500 CLP).';
  e.seguroVencimiento = validarFecha(f.seguroVencimiento, { etiqueta: 'Vencimiento', min: '2000-01-01', max: sumarAnios(hoy, 2) });

  // Un móvil habilitado no puede tener documentos vencidos
  if (f.estado === 'Activo') {
    ['permisoVencimiento', 'revisionVencimiento', 'seguroVencimiento'].forEach((campo) => {
      if (!e[campo] && f[campo] < hoy) e[campo] = 'Documento vencido: cambie el estado a Mantenimiento o Inactivo.';
    });
  }

  return sinNulos(e);
}
