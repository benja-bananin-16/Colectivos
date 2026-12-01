import React, { useState, useEffect, useRef } from 'react';
import { 
  MessageSquare, 
  Send, 
  Search, 
  Radio, 
  Clock, 
  CheckCheck,
  RefreshCw,
  Phone,
  User,
  Car
} from 'lucide-react';
import { API_BASE, apiFetch } from '../utils/api';


// Lista oficial y fija de contactos activos
const CONTACTOS_OFICIALES = [
  {
    canal: 'conductor_rodrigo',
    interlocutor_nombre: 'Rodrigo Venegas Soto',
    interlocutor_rol: 'CONDUCTOR',
    linea: 'Línea 105 Melipilla',
    patente: 'BB-CL-11',
    vehiculo: 'Nissan Versa Blanco',
    telefono: '+56 9 8451 2290',
    estado: 'En Servicio',
    ultimo_mensaje: 'Central, móvil BB-CL-11 iniciando recorrido en Terminal Melipilla.',
    ultimo_timestamp: '2026-11-17T12:00:00Z',
  },
  {
    canal: 'conductor_carlos',
    interlocutor_nombre: 'Carlos Tapia Castillo',
    interlocutor_rol: 'CONDUCTOR',
    linea: 'Línea 1 TRATCEN',
    patente: 'CF-RD-88',
    vehiculo: 'Toyota Yaris Blanco',
    telefono: '+56 9 9123 4872',
    estado: 'En Servicio',
    ultimo_mensaje: 'Central, móvil CF-RD-88 en servicio. Tráfico normal en tramo Providencia.',
    ultimo_timestamp: '2026-11-17T12:05:00Z',
  },
  {
    canal: 'conductor_alejandra',
    interlocutor_nombre: 'Alejandra Fuentes Vergara',
    interlocutor_rol: 'CONDUCTOR',
    linea: 'Línea María Pinto',
    patente: 'KJ-TP-42',
    vehiculo: 'Chevrolet Sail Blanco',
    telefono: '+56 9 7319 6604',
    estado: 'En Servicio',
    ultimo_mensaje: 'Central, móvil KJ-TP-42 saliendo de Terminal San Borja rumbo a María Pinto.',
    ultimo_timestamp: '2026-11-17T12:10:00Z',
  },
  {
    canal: 'pasajero_mj',
    interlocutor_nombre: 'María José Muñoz',
    interlocutor_rol: 'PASAJERO',
    linea: 'Melipilla Centro',
    patente: 'Pasajero',
    vehiculo: 'Plaza de Armas',
    telefono: '+56 9 7654 3210',
    estado: 'Pasajero',
    ultimo_mensaje: 'Hola buenas tardes, ¿con qué frecuencia pasan los colectivos por Plaza Melipilla?',
    ultimo_timestamp: '2026-11-17T12:15:00Z',
  },
  {
    canal: 'pasajero_benjamin',
    interlocutor_nombre: 'Benjamín Soto',
    interlocutor_rol: 'PASAJERO',
    linea: 'Santiago - Vitacura',
    patente: 'Pasajero',
    vehiculo: 'Santiago Centro',
    telefono: '+56 9 8765 4321',
    estado: 'Pasajero',
    ultimo_mensaje: 'Estimados, ¿el servicio de Línea 1 llega hasta Tabancura después de las 20:00?',
    ultimo_timestamp: '2026-11-17T12:20:00Z',
  }
];

const CentralChat = ({ usuario }) => {
  const [canales, setCanales] = useState(CONTACTOS_OFICIALES);
  const [canalActivo, setCanalActivo] = useState('conductor_rodrigo');
  const [mensajes, setMensajes] = useState([]);
  const [nuevoMensaje, setNuevoMensaje] = useState('');
  const [filtroTipo, setFiltroTipo] = useState('TODOS'); // 'TODOS', 'CONDUCTOR', 'PASAJERO'
  const [busqueda, setBusqueda] = useState('');
  const [enviando, setEnviando] = useState(false);

  // Referencia mutable para evitar el bug de stale closure en el setInterval
  const canalActivoRef = useRef(canalActivo);
  const messagesEndRef = useRef(null);

  useEffect(() => {
    canalActivoRef.current = canalActivo;
  }, [canalActivo]);

  // Cargar lista de canales combinando con la API
  const cargarCanales = async () => {
    try {
      const res = await apiFetch(`${API_BASE}/central/mensajes/?canales=true`);
      if (res.ok) {
        const dataApi = await res.json();
        if (Array.isArray(dataApi) && dataApi.length > 0) {
          const mapaApi = new Map(dataApi.map(item => [item.canal, item]));
          setCanales(
            CONTACTOS_OFICIALES.map(oficial => {
              const apiInfo = mapaApi.get(oficial.canal);
              if (apiInfo) {
                return {
                  ...oficial,
                  ultimo_mensaje: apiInfo.ultimo_mensaje || oficial.ultimo_mensaje,
                  ultimo_timestamp: apiInfo.ultimo_timestamp || oficial.ultimo_timestamp,
                  no_leidos: apiInfo.no_leidos || 0
                };
              }
              return oficial;
            })
          );
        }
      }
    } catch (e) {
      // Si falla la red, mantenemos los contactos oficiales
    }
  };

  // Cargar mensajes del canal activo actual
  const cargarMensajes = async (canalId) => {
    if (!canalId) return;
    try {
      const res = await apiFetch(`${API_BASE}/central/mensajes/?canal=${canalId}&marcar_leidos=true&lector_rol=CENTRAL`);
      if (res.ok) {
        const data = await res.json();
        // Solo actualizar si la respuesta corresponde al canal que el usuario tiene abierto actualmente
        if (canalId === canalActivoRef.current) {
          if (Array.isArray(data) && data.length > 0) {
            setMensajes(data);
          } else {
            const contacto = CONTACTOS_OFICIALES.find(c => c.canal === canalId);
            if (contacto && contacto.ultimo_mensaje) {
              setMensajes([
                {
                  id: 'init_' + contacto.canal,
                  emisor_id: contacto.canal,
                  emisor_nombre: contacto.interlocutor_nombre,
                  emisor_rol: contacto.interlocutor_rol,
                  receptor_id: 'CENTRAL',
                  receptor_nombre: 'Central de Operaciones',
                  canal: contacto.canal,
                  texto: contacto.ultimo_mensaje,
                  leido: true,
                  creado_en: contacto.ultimo_timestamp
                }
              ]);
            } else {
              setMensajes([]);
            }
          }
        }
      }
    } catch (e) {
      console.warn('Error cargando mensajes:', e);
    }
  };

  // Configuración del polling periódico sin stale closure
  useEffect(() => {
    cargarCanales();
    cargarMensajes(canalActivoRef.current);

    const interval = setInterval(() => {
      cargarCanales();
      if (canalActivoRef.current) {
        cargarMensajes(canalActivoRef.current);
      }
    }, 3000);

    return () => clearInterval(interval);
  }, []);

  // Cambiar canal de conversación de manera garantizada
  const cambiarCanal = (nuevoCanal) => {
    canalActivoRef.current = nuevoCanal;
    setCanalActivo(nuevoCanal);
    setMensajes([]); // Limpiar mensajes mientras carga el nuevo canal
    cargarMensajes(nuevoCanal);
  };

  // Auto-scroll hacia el final
  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [mensajes]);

  // Enviar mensaje como Central
  const handleEnviar = async (e) => {
    if (e) e.preventDefault();
    const texto = nuevoMensaje.trim();
    if (!texto || !canalActivo || enviando) return;

    setNuevoMensaje('');
    setEnviando(true);

    const contactoDestino = canales.find(c => c.canal === canalActivo) || CONTACTOS_OFICIALES[0];

    const payload = {
      canal: canalActivo,
      emisor_id: usuario?.id || 'admin_central',
      emisor_nombre: usuario?.nombre ? `Central (${usuario.nombre})` : 'Central CONATACOCH',
      emisor_rol: 'CENTRAL',
      receptor_id: contactoDestino.canal,
      receptor_nombre: contactoDestino.interlocutor_nombre,
      texto: texto
    };

    const msgOptimista = {
      id: 'temp_' + Date.now(),
      ...payload,
      leido: false,
      creado_en: new Date().toISOString()
    };
    setMensajes(prev => [...prev, msgOptimista]);

    try {
      const res = await apiFetch(`${API_BASE}/central/mensajes/`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      if (res.ok) {
        const data = await res.json();
        setMensajes(prev => prev.map(m => m.id === msgOptimista.id ? data : m));
        cargarCanales();
      }
    } catch (e) {
      console.error('Error enviando mensaje:', e);
    } finally {
      setEnviando(false);
    }
  };

  const canalesFiltrados = canales.filter(c => {
    const cumpleTipo = filtroTipo === 'TODOS' || c.interlocutor_rol === filtroTipo;
    const cumpleBusqueda = c.interlocutor_nombre.toLowerCase().includes(busqueda.toLowerCase()) ||
                           (c.linea || '').toLowerCase().includes(busqueda.toLowerCase()) ||
                           (c.patente || '').toLowerCase().includes(busqueda.toLowerCase());
    return cumpleTipo && cumpleBusqueda;
  });

  const contactoActual = canales.find(c => c.canal === canalActivo) || CONTACTOS_OFICIALES[0];
  const esConductor = contactoActual.interlocutor_rol === 'CONDUCTOR';

  return (
    <div className="chat-shell" style={{
      height: 'calc(100vh - 1.25rem)',  
      display: 'flex', 
      flexDirection: 'column', 
      overflow: 'hidden' 
    }}>
      {/* Barra de Título Minimalista */}
      <div style={{ 
        display: 'flex', 
        justifyContent: 'space-between', 
        alignItems: 'center', 
        paddingBottom: '0.35rem', 
        marginBottom: '0.35rem',
        borderBottom: '1px solid var(--border-color)',
        flexShrink: 0
      }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
          <Radio color="#00a859" size={17} />
          <h2 style={{ fontSize: '0.95rem', fontWeight: '800', margin: 0, color: 'var(--text-primary)' }}>
            Central de Comunicaciones CONATACOCH
          </h2>
          <span style={{ 
            fontSize: '0.65rem', 
            background: '#e8f8f0', 
            color: '#00a859', 
            padding: '0.1rem 0.45rem', 
            borderRadius: '999px',
            fontWeight: '700'
          }}>
            ● En Línea
          </span>
        </div>

        <button 
          className="btn btn-secondary" 
          onClick={() => { cargarCanales(); cargarMensajes(canalActivo); }}
          style={{ padding: '0.2rem 0.5rem', fontSize: '0.7rem', display: 'flex', alignItems: 'center', gap: '0.25rem' }}
        >
          <RefreshCw size={11} /> Refrescar
        </button>
      </div>

      {/* Grid del Chat Limpio y Dividido en 2 Columnas */}
      <div className="chat-grid" style={{
        flex: 1,
        minHeight: 0,
        display: 'grid',  
        gridTemplateColumns: '250px 1fr', 
        background: '#ffffff', 
        borderRadius: '8px', 
        border: '1px solid var(--border-color)', 
        overflow: 'hidden'
      }}>
        {/* Columna Izquierda: Directorio de Usuarios */}
        <div style={{ 
          borderRight: '1px solid var(--border-color)', 
          display: 'flex', 
          flexDirection: 'column', 
          background: '#f8fafc',
          height: '100%',
          overflow: 'hidden'
        }}>
          {/* Buscador */}
          <div style={{ padding: '0.4rem 0.5rem', borderBottom: '1px solid var(--border-color)', flexShrink: 0 }}>
            <div style={{ position: 'relative', marginBottom: '0.3rem' }}>
              <Search size={12} style={{ position: 'absolute', left: 7, top: 7, color: 'var(--text-muted)' }} />
              <input 
                type="text" 
                placeholder="Buscar por nombre o línea..." 
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
                style={{ 
                  width: '100%', 
                  padding: '0.25rem 0.4rem 0.25rem 1.6rem', 
                  borderRadius: '5px', 
                  border: '1px solid var(--border-color)',
                  fontSize: '0.73rem',
                  outline: 'none',
                  background: '#ffffff'
                }}
              />
            </div>

            {/* Filtros Limpios */}
            <div style={{ display: 'flex', gap: '0.2rem' }}>
              {[
                { id: 'TODOS', label: 'Todos' },
                { id: 'CONDUCTOR', label: '🚗 Conductores' },
                { id: 'PASAJERO', label: '👤 Pasajeros' }
              ].map(f => (
                <button
                  key={f.id}
                  onClick={() => setFiltroTipo(f.id)}
                  style={{
                    flex: 1,
                    padding: '0.2rem 0.1rem',
                    borderRadius: '4px',
                    border: 'none',
                    fontSize: '0.67rem',
                    fontWeight: filtroTipo === f.id ? '700' : '500',
                    cursor: 'pointer',
                    background: filtroTipo === f.id ? '#00a859' : '#e2e8f0',
                    color: filtroTipo === f.id ? '#ffffff' : 'var(--text-secondary)'
                  }}
                >
                  {f.label}
                </button>
              ))}
            </div>
          </div>

          {/* Lista de Contactos */}
          <div style={{ flex: 1, overflowY: 'auto' }}>
            {canalesFiltrados.map((conv) => {
              const esActivo = conv.canal === canalActivo;
              const esCond = conv.interlocutor_rol === 'CONDUCTOR';

              return (
                <div
                  key={conv.canal}
                  onClick={() => cambiarCanal(conv.canal)}
                  style={{
                    padding: '0.45rem 0.55rem',
                    display: 'flex',
                    gap: '0.45rem',
                    alignItems: 'center',
                    cursor: 'pointer',
                    borderBottom: '1px solid #edf2f7',
                    background: esActivo ? '#e8f8f0' : '#ffffff',
                    borderLeft: esActivo ? '3px solid #00a859' : '3px solid transparent',
                    transition: 'background 0.1s ease'
                  }}
                >
                  {/* Avatar compacto */}
                  <div style={{
                    width: 28,
                    height: 28,
                    borderRadius: '50%',
                    background: esCond ? '#00a859' : '#3b82f6',
                    color: '#ffffff',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    fontSize: '0.78rem',
                    flexShrink: 0
                  }}>
                    {esCond ? '🚗' : '👤'}
                  </div>

                  {/* Nombre y subtítulo */}
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <span style={{ 
                        fontSize: '0.75rem', 
                        fontWeight: esActivo ? '800' : '600', 
                        color: 'var(--text-primary)',
                        whiteSpace: 'nowrap',
                        overflow: 'hidden',
                        textOverflow: 'ellipsis'
                      }}>
                        {conv.interlocutor_nombre}
                      </span>
                    </div>

                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.05rem' }}>
                      <span style={{
                        fontSize: '0.66rem',
                        color: 'var(--text-secondary)',
                        whiteSpace: 'nowrap',
                        overflow: 'hidden',
                        textOverflow: 'ellipsis',
                        maxWidth: '140px'
                      }}>
                        {conv.linea}
                      </span>
                      {conv.patente && conv.patente !== 'Pasajero' && (
                        <span style={{ 
                          fontSize: '0.6rem', 
                          background: '#e2e8f0', 
                          padding: '0.05rem 0.25rem', 
                          borderRadius: '3px',
                          fontWeight: '700'
                        }}>
                          {conv.patente}
                        </span>
                      )}
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        {/* Columna Derecha: Chat Activo */}
        <div style={{ 
          display: 'flex', 
          flexDirection: 'column', 
          height: '100%', 
          overflow: 'hidden',
          background: '#ffffff'
        }}>
          {/* Header del Chat Activo */}
          <div style={{ 
            padding: '0.4rem 0.75rem', 
            borderBottom: '1px solid var(--border-color)', 
            display: 'flex', 
            justifyContent: 'space-between', 
            alignItems: 'center',
            background: '#ffffff',
            flexShrink: 0
          }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <div style={{
                width: 30,
                height: 30,
                borderRadius: '50%',
                background: esConductor ? '#00a859' : '#3b82f6',
                color: '#ffffff',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                fontSize: '0.85rem'
              }}>
                {esConductor ? '🚗' : '👤'}
              </div>
              <div>
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem' }}>
                  <h3 style={{ fontSize: '0.82rem', fontWeight: '800', margin: 0, color: 'var(--text-primary)' }}>
                    {contactoActual.interlocutor_nombre}
                  </h3>
                  <span style={{ 
                    fontSize: '0.62rem', 
                    color: esConductor ? '#00a859' : '#3b82f6',
                    background: esConductor ? '#e8f8f0' : '#eff6ff',
                    padding: '0.05rem 0.3rem',
                    borderRadius: '3px',
                    fontWeight: '700'
                  }}>
                    {esConductor ? `Conductor · ${contactoActual.patente}` : 'Pasajero'}
                  </span>
                </div>
                <div style={{ fontSize: '0.65rem', color: 'var(--text-muted)' }}>
                  {contactoActual.linea} · {contactoActual.vehiculo}
                </div>
              </div>
            </div>

            <a 
              href={`tel:${contactoActual.telefono}`}
              style={{
                fontSize: '0.68rem',
                color: '#00a859',
                display: 'flex',
                alignItems: 'center',
                gap: '0.2rem',
                textDecoration: 'none',
                background: '#e8f8f0',
                padding: '0.2rem 0.45rem',
                borderRadius: '4px',
                fontWeight: '700'
              }}
            >
              <Phone size={10} /> {contactoActual.telefono}
            </a>
          </div>

          {/* Mensajes del Chat */}
          <div style={{ 
            flex: 1, 
            padding: '0.6rem 0.85rem', 
            overflowY: 'auto', 
            display: 'flex', 
            flexDirection: 'column', 
            gap: '0.4rem',
            background: '#f8fafc'
          }}>
            {mensajes.length === 0 ? (
              <div style={{ textAlign: 'center', color: 'var(--text-muted)', margin: 'auto' }}>
                <MessageSquare size={24} color="#cbd5e1" style={{ margin: '0 auto 0.25rem' }} />
                <p style={{ fontSize: '0.73rem', margin: 0 }}>Canal directo activo con {contactoActual.interlocutor_nombre}.</p>
                <p style={{ fontSize: '0.68rem', color: 'var(--text-secondary)', margin: '0.15rem 0 0' }}>Escribe un mensaje para comenzar.</p>
              </div>
            ) : (
              mensajes.map((m, idx) => {
                const esCentral = m.emisor_rol === 'CENTRAL' || m.emisor_rol === 'ADMIN';

                return (
                  <div
                    key={m.id || idx}
                    style={{
                      display: 'flex',
                      flexDirection: 'column',
                      alignItems: esCentral ? 'flex-end' : 'flex-start',
                      maxWidth: '82%',
                      alignSelf: esCentral ? 'flex-end' : 'flex-start'
                    }}
                  >
                    <span style={{ fontSize: '0.62rem', color: 'var(--text-muted)', marginBottom: '0.1rem' }}>
                      {esCentral ? 'Central CONATACOCH' : m.emisor_nombre || contactoActual.interlocutor_nombre}
                    </span>

                    <div style={{
                      padding: '0.4rem 0.7rem',
                      borderRadius: esCentral ? '8px 8px 1px 8px' : '8px 8px 8px 1px',
                      background: esCentral ? '#00a859' : '#ffffff',
                      color: esCentral ? '#ffffff' : 'var(--text-primary)',
                      border: esCentral ? 'none' : '1px solid var(--border-color)',
                      boxShadow: '0 1px 2px rgba(0,0,0,0.03)',
                      fontSize: '0.78rem',
                      lineHeight: '1.3',
                      wordBreak: 'break-word'
                    }}>
                      {m.texto}
                    </div>

                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.2rem', marginTop: '0.1rem' }}>
                      <span style={{ fontSize: '0.6rem', color: 'var(--text-muted)' }}>
                        {m.creado_en ? new Date(m.creado_en).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : ''}
                      </span>
                      {esCentral && <CheckCheck size={10} color="#00a859" />}
                    </div>
                  </div>
                );
              })
            )}
            <div ref={messagesEndRef} />
          </div>

          {/* Respuestas Rápidas Limpias */}
          <div style={{ 
            padding: '0.2rem 0.6rem', 
            background: '#f1f5f9', 
            borderTop: '1px solid var(--border-color)', 
            display: 'flex', 
            gap: '0.25rem', 
            overflowX: 'auto',
            whiteSpace: 'nowrap',
            flexShrink: 0
          }}>
            <span style={{ fontSize: '0.62rem', color: 'var(--text-muted)', alignSelf: 'center', fontWeight: '700' }}>
              Rápidas:
            </span>
            {[
              '✅ Recibido y confirmado en ruta.',
              '⚠️ Precaución por congestión.',
              '📍 Colectivo próximo a paradero.',
              '📞 Operador en contacto.'
            ].map((frase, i) => (
              <button
                key={i}
                type="button"
                onClick={() => setNuevoMensaje(frase)}
                style={{
                  background: '#ffffff',
                  border: '1px solid #cbd5e1',
                  borderRadius: '8px',
                  padding: '0.1rem 0.4rem',
                  fontSize: '0.65rem',
                  color: 'var(--text-secondary)',
                  cursor: 'pointer'
                }}
              >
                {frase}
              </button>
            ))}
          </div>

          {/* Formulario de Envío de Mensaje */}
          <form 
            onSubmit={handleEnviar}
            style={{ 
              padding: '0.4rem 0.6rem', 
              background: '#ffffff', 
              borderTop: '1px solid var(--border-color)', 
              display: 'flex', 
              gap: '0.35rem', 
              alignItems: 'center',
              flexShrink: 0
            }}
          >
            <input 
              type="text" 
              placeholder={`Escribir a ${contactoActual.interlocutor_nombre}...`}
              value={nuevoMensaje}
              onChange={(e) => setNuevoMensaje(e.target.value)}
              disabled={enviando}
              style={{
                flex: 1,
                padding: '0.35rem 0.55rem',
                borderRadius: '5px',
                border: '1px solid var(--border-color)',
                fontSize: '0.78rem',
                outline: 'none',
                background: '#f8fafc'
              }}
            />
            <button
              type="submit"
              disabled={enviando || !nuevoMensaje.trim()}
              style={{
                background: '#00a859',
                color: '#ffffff',
                border: 'none',
                borderRadius: '5px',
                padding: '0.35rem 0.75rem',
                display: 'flex',
                alignItems: 'center',
                gap: '0.25rem',
                fontWeight: '700',
                fontSize: '0.75rem',
                cursor: enviando || !nuevoMensaje.trim() ? 'not-allowed' : 'pointer',
                opacity: enviando || !nuevoMensaje.trim() ? 0.6 : 1
              }}
            >
              <Send size={12} /> Enviar
            </button>
          </form>
        </div>
      </div>
    </div>
  );
};

export default CentralChat;
