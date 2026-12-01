import React, { useState } from 'react';
import { Send } from 'lucide-react';
import { API_BASE, apiFetch } from '../utils/api';
import { descargarArchivo } from '../utils/reportes';
import { validarEmail } from '../utils/correo';

const aBase64 = (bytes) => {
  let binario = '';
  bytes.forEach((b) => { binario += String.fromCharCode(b); });
  return btoa(binario);
};

/**
 * Formulario para enviar uno o varios reportes a un correo.
 * Si el servidor tiene correo configurado, envía directo. Si no, abre la app de correo del dispositivo.
 */
const EnvioCorreo = ({ crearArchivos, servidorEnvia }) => {
  const [destinatario, setDestinatario] = useState('');
  const [mensaje, setMensaje] = useState(null);
  const [enviando, setEnviando] = useState(false);

  const compartirDesdeDispositivo = async (correo) => {
    const archivos = crearArchivos();
    const adjuntos = archivos.map((a) => new File([a.bytes], a.nombre, { type: 'application/pdf' }));
    if (navigator.canShare?.({ files: adjuntos })) {
      // No se espera la copia: el menú de compartir debe abrirse dentro del mismo toque
      navigator.clipboard?.writeText(correo).catch(() => {});
      try {
        await navigator.share({ files: adjuntos, title: 'Reportes CONATACOCH' });
        setMensaje({ texto: `Elige Mail y pega ${correo} en «Para». Revisa que el correo se haya enviado.` });
      } catch (e) {
        if (e.name !== 'AbortError') setMensaje({ error: true, texto: 'No se pudo abrir el menú para compartir.' });
      }
      return;
    }
    archivos.forEach(descargarArchivo);
    window.location.href = `mailto:${encodeURIComponent(correo)}?subject=${encodeURIComponent('CONATACOCH: reportes de vigencia')}`;
    setMensaje({ texto: 'Se descargaron los PDF. Adjúntalos en el correo que se abrió y envíalo.' });
  };

  const enviar = async (e) => {
    e.preventDefault();
    const correo = destinatario.trim();
    if (!validarEmail(correo)) {
      setMensaje({ error: true, texto: 'Escribe un correo válido.' });
      return;
    }
    setMensaje(null);
    if (!servidorEnvia) {
      await compartirDesdeDispositivo(correo);
      return;
    }
    setEnviando(true);
    try {
      const res = await apiFetch(`${API_BASE}/reportes/correo`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          destinatario: correo,
          adjuntos: crearArchivos().map((a) => ({ nombre: a.nombre, contenido: aBase64(a.bytes) }))
        })
      });
      const body = await res.json().catch(() => ({}));
      setMensaje(res.ok
        ? { texto: `Correo enviado a ${correo}.` }
        : { error: true, texto: body.error || `No se pudo enviar (error ${res.status}).` });
    } catch {
      setMensaje({ error: true, texto: 'No se pudo conectar con el servidor.' });
    }
    setEnviando(false);
  };

  return (
    <form onSubmit={enviar} noValidate style={{ marginTop: '0.75rem', width: '100%' }}>
      <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
        <input
          type="email"
          className="form-control"
          placeholder="correo@destino.cl"
          aria-label="Correo de destino"
          autoComplete="email"
          value={destinatario}
          onChange={(e) => { setDestinatario(e.target.value); setMensaje(null); }}
          style={{ flex: '1 1 180px', padding: '0.55rem 0.75rem', borderRadius: '8px', border: '1px solid var(--border-color)', fontSize: '1rem' }}
        />
        <button type="submit" className="btn btn-primary" disabled={enviando}>
          <Send size={16} />
          {enviando ? 'Enviando…' : 'Enviar'}
        </button>
      </div>
      {mensaje && (
        <div role="status" className={mensaje.error ? 'text-danger' : ''} style={{ fontSize: '0.8rem', marginTop: '0.4rem' }}>
          {mensaje.texto}
        </div>
      )}
    </form>
  );
};

export default EnvioCorreo;
