/**
 * Acceso al backend: URL base, sesión del administrador y fetch con token.
 */
function urlBaseApi() {
  if (typeof window === 'undefined') return 'http://127.0.0.1:8010/api';
  // Por un túnel HTTPS la API pasa por el proxy de Vite, en el mismo dominio
  if (window.location.protocol === 'https:') return '/api';
  return `http://${window.location.hostname || '127.0.0.1'}:8010/api`;
}

export const API_BASE = urlBaseApi();

const CLAVE_SESION = 'conatacoch_admin_session';
export const EVENTO_SESION_EXPIRADA = 'conatacoch_sesion_expirada';

/** Sesión guardada, o null si no existe o no tiene token del servidor. */
export function leerSesion() {
  try {
    const sesion = JSON.parse(localStorage.getItem(CLAVE_SESION));
    return sesion?.token ? sesion : null;
  } catch {
    return null;
  }
}

export function guardarSesion(sesion) {
  localStorage.setItem(CLAVE_SESION, JSON.stringify(sesion));
}

export function borrarSesion() {
  localStorage.removeItem(CLAVE_SESION);
}

/** Igual que fetch, pero envía el token. Si el servidor lo rechaza, avisa para volver al login. */
export async function apiFetch(url, opciones = {}) {
  const token = leerSesion()?.token;
  const headers = { ...opciones.headers };
  if (token) headers.Authorization = `Token ${token}`;

  const res = await fetch(url, { ...opciones, headers });
  // Solo cuenta si el token rechazado sigue siendo el de la sesión actual
  if (res.status === 401 && token && leerSesion()?.token === token) {
    borrarSesion();
    window.dispatchEvent(new Event(EVENTO_SESION_EXPIRADA));
  }
  return res;
}
