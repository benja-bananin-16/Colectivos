import React, { useState, useEffect, useRef } from 'react';
import { 
  ShieldAlert, 
  AlertTriangle, 
  CheckCircle2, 
  Clock, 
  MapPin, 
  Phone, 
  Car, 
  ExternalLink, 
  Volume2, 
  VolumeX, 
  RefreshCw,
  Send,
  Radio,
  Navigation
} from 'lucide-react';

const API_BASE = typeof window !== 'undefined' && window.location.hostname === 'localhost'
  ? 'http://localhost:8010/api'
  : (typeof window !== 'undefined' ? `http://${window.location.hostname || '127.0.0.1'}:8010/api` : 'http://127.0.0.1:8010/api');

const DEFAULT_INCIDENTES = [
  {
    id: 'INC-101',
    fecha: '2026-11-06 15:30',
    tipo: 'Botón de Pánico',
    origen: 'Conductor (BB-CL-11)',
    sector: 'Melipilla Centro',
    descripcion: 'Alerta de pánico preventiva en cruce Av. Manso.',
    estado: 'RESUELTO',
    ubicacion: { lat: -33.6892, lng: -71.2163 },
    conductor_id: 'conductor_rodrigo',
    patente: 'BB-CL-11'
  },
  {
    id: 'INC-102',
    fecha: '2026-11-07 09:15',
    tipo: 'Consulta Pasajero',
    origen: 'Pasajero',
    sector: 'Santiago - Vitacura',
    descripcion: 'Consulta por desvío en Tabancura.',
    estado: 'RESUELTO',
    ubicacion: { lat: -33.3980, lng: -70.5560 },
    conductor_id: null,
    patente: null
  }
];

const getStoredIncidentes = () => {
  try {
    const s = localStorage.getItem('conatacoch_incidentes_v2');
    if (s) {
      const p = JSON.parse(s);
      if (Array.isArray(p) && p.length > 0) return p;
    }
  } catch (e) {}
  return DEFAULT_INCIDENTES;
};

const IncidentesSeguridad = ({ onNavigateChat }) => {
  const [incidentes, setIncidentes] = useState(getStoredIncidentes);
  const [loading, setLoading] = useState(false);
  const [filtro, setFiltro] = useState('TODOS');
  const [sonidoHabilitado, setSonidoHabilitado] = useState(true);
  const [mensajeFeedback, setMensajeFeedback] = useState(null);
  const [apiConectada, setApiConectada] = useState(null);
  const prevActivasRef = useRef(0);

  // Guardar en localStorage siempre que cambie la lista
  const actualizarIncidentesLocalmente = (nuevos) => {
    setIncidentes(nuevos);
    try {
      localStorage.setItem('conatacoch_incidentes_v2', JSON.stringify(nuevos));
      window.dispatchEvent(new Event('conatacoch_panico_alert'));
    } catch (e) {}
  };

  // Reproducir alerta sonora usando Web Audio API
  const reproducirSirena = () => {
    if (!sonidoHabilitado) return;
    try {
      const audioCtx = new (window.AudioContext || window.webkitAudioContext)();
      const osc = audioCtx.createOscillator();
      const gain = audioCtx.createGain();

      osc.type = 'sawtooth';
      osc.frequency.setValueAtTime(880, audioCtx.currentTime);
      osc.frequency.linearRampToValueAtTime(440, audioCtx.currentTime + 0.25);
      osc.frequency.linearRampToValueAtTime(880, audioCtx.currentTime + 0.5);

      gain.gain.setValueAtTime(0.2, audioCtx.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.01, audioCtx.currentTime + 0.6);

      osc.connect(gain);
      gain.connect(audioCtx.destination);

      osc.start();
      osc.stop(audioCtx.currentTime + 0.6);
    } catch (e) {
      console.warn("AudioContext no disponible:", e);
    }
  };

  // Cargar incidentes desde la API con fusión inteligente (sin perder previos)
  const fetchIncidentes = async (silencioso = false) => {
    try {
      if (!silencioso) setLoading(true);
      const res = await fetch(`${API_BASE}/incidentes/`);
      if (res.ok) {
        const data = await res.json();
        setApiConectada(true);
        if (Array.isArray(data)) {
          setIncidentes(prev => {
            const map = new Map();
            // 1. Agregar los que vengan de la API (incluye alertas del móvil)
            data.forEach(item => map.set(item.id, item));
            // 2. Mantener los existentes locales si no están en el backend
            prev.forEach(item => {
              if (!map.has(item.id)) map.set(item.id, item);
            });
            const merged = Array.from(map.values());
            merged.sort((a, b) => {
              if (a.estado === 'ACTIVA' && b.estado !== 'ACTIVA') return -1;
              if (b.estado === 'ACTIVA' && a.estado !== 'ACTIVA') return 1;
              return new Date(b.creado_en || b.fecha || 0) - new Date(a.creado_en || a.fecha || 0);
            });

            try {
              localStorage.setItem('conatacoch_incidentes_v2', JSON.stringify(merged));
              window.dispatchEvent(new Event('conatacoch_panico_alert'));
            } catch (e) {}

            const activasCount = merged.filter(i => i.estado === 'ACTIVA').length;
            if (activasCount > prevActivasRef.current) {
              reproducirSirena();
            }
            prevActivasRef.current = activasCount;

            return merged;
          });
        }
      } else {
        setApiConectada(false);
      }
    } catch (err) {
      setApiConectada(false);
    } finally {
      if (!silencioso) setLoading(false);
    }
  };

  // Polling automático cada 3 segundos
  useEffect(() => {
    fetchIncidentes(false);
    const interval = setInterval(() => {
      fetchIncidentes(true);
    }, 3000);

    const onStorageChange = () => {
      setIncidentes(getStoredIncidentes());
    };
    window.addEventListener('conatacoch_panico_alert', onStorageChange);

    return () => {
      clearInterval(interval);
      window.removeEventListener('conatacoch_panico_alert', onStorageChange);
    };
  }, []);

  // Actualizar estado de un incidente (Atender o Resolver)
  const cambiarEstado = async (id, nuevoEstado) => {
    // 1. Actualizar inmediatamente en estado local
    const actualizados = incidentes.map(inc => {
      if (inc.id === id) {
        return { ...inc, estado: nuevoEstado };
      }
      return inc;
    });
    actualizarIncidentesLocalmente(actualizados);
    setMensajeFeedback(`Incidente ${id} actualizado a '${nuevoEstado}'.`);
    setTimeout(() => setMensajeFeedback(null), 3500);

    // 2. Notificar al backend si está disponible
    try {
      await fetch(`${API_BASE}/incidentes/${id}/`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ estado: nuevoEstado })
      });
    } catch (err) {
      // Persistido localmente con éxito
    }
  };

  // Simular botón de pánico
  const handleSimularPanico = async (conductorNum = 1) => {
    const ahora = new Date();
    const fechaHora = ahora.toISOString().substring(0, 16).replace('T', ' ');

    const datosPrueba = conductorNum === 1 ? {
      conductor_id: '14.832.195-3',
      conductor_nombre: 'Rodrigo Andrés Venegas Soto',
      patente: 'BB-CL-11',
      linea_nombre: 'Línea 105 Melipilla',
      sector: 'Melipilla Centro · Av. Manso con Plaza',
      ubicacion: { lat: -33.6892, lng: -71.2163, direccion: 'Av. Manso 420, Melipilla' },
      descripcion: '🚨 BOTÓN DE PÁNICO ACTIVADO POR CONDUCTOR EN RECORRIDO'
    } : {
      conductor_id: '16.294.508-K',
      conductor_nombre: 'Carlos Mauricio Tapia Castillo',
      patente: 'CF-RD-88',
      linea_nombre: 'Línea 1 Santiago - Vitacura',
      sector: 'Santiago - Vitacura / Tabancura',
      ubicacion: { lat: -33.3980, lng: -70.5560, direccion: 'Tabancura con Kennedy, Vitacura' },
      descripcion: '🚨 BOTÓN DE PÁNICO ACTIVADO POR CONDUCTOR EN RUTA'
    };

    // 1. Crear inmediatamente objeto de emergencia local
    const nuevoIncidente = {
      id: `INC-PANIC-${Date.now()}`,
      fecha: fechaHora,
      tipo: 'Botón de Pánico',
      origen: `Conductor ${datosPrueba.conductor_nombre} (${datosPrueba.patente})`,
      sector: datosPrueba.sector,
      descripcion: datosPrueba.descripcion,
      estado: 'ACTIVA',
      ubicacion: datosPrueba.ubicacion,
      conductor_id: datosPrueba.conductor_id,
      patente: datosPrueba.patente,
      creado_en: ahora.toISOString()
    };

    const nuevaLista = [nuevoIncidente, ...incidentes];
    actualizarIncidentesLocalmente(nuevaLista);
    reproducirSirena();
    setMensajeFeedback(`🚨 ¡Alerta de pánico activada! Notificada a la central de seguridad.`);
    setTimeout(() => setMensajeFeedback(null), 4500);

    // 2. Notificar al backend
    try {
      await fetch(`${API_BASE}/panic/`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(datosPrueba)
      });
      fetchIncidentes(true);
    } catch (err) {
      console.warn("Backend no disponible en este instante, alerta guardada localmente.");
    }
  };

  // Filtrado de incidentes
  const incidentesFiltrados = incidentes.filter(inc => {
    if (filtro === 'TODOS') return true;
    if (filtro === 'ACTIVAS') return inc.estado === 'ACTIVA';
    if (filtro === 'EN_REVISION') return inc.estado === 'EN_REVISION';
    if (filtro === 'RESUELTO') return inc.estado === 'RESUELTO';
    return true;
  });

  const activas = incidentes.filter(i => i.estado === 'ACTIVA');
  const enRevision = incidentes.filter(i => i.estado === 'EN_REVISION');
  const resueltos = incidentes.filter(i => i.estado === 'RESUELTO');

  return (
    <div className="animate-fade-in incidentes-container" style={{ padding: '1rem 1.5rem', maxWidth: '1400px', margin: '0 auto' }}>
      
      {/* INDICADOR DE CONEXIÓN CON EL SERVIDOR BACKEND */}
      {apiConectada === false && (
        <div style={{
          background: '#fef2f2',
          border: '1px solid #f87171',
          borderRadius: '10px',
          padding: '0.85rem 1rem',
          marginBottom: '1rem',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          flexWrap: 'wrap',
          gap: '0.75rem'
        }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
            <span style={{ fontSize: '1.2rem' }}>🔴</span>
            <div>
              <strong style={{ color: '#991b1b', fontSize: '0.88rem' }}>Backend Desconectado ({API_BASE})</strong>
              <p style={{ margin: '0.15rem 0 0 0', color: '#b91c1c', fontSize: '0.78rem' }}>
                Para recibir la alerta del botón de pánico del móvil en tiempo real, inicia el servidor backend en tu terminal:
                <code style={{ background: '#fee2e2', padding: '0.15rem 0.35rem', borderRadius: '4px', marginLeft: '0.4rem', fontWeight: 'bold' }}>
                  python manage.py runserver 0.0.0.0:8010
                </code>
              </p>
            </div>
          </div>
          <button
            onClick={() => fetchIncidentes(false)}
            style={{
              background: '#ef4444',
              color: 'white',
              border: 'none',
              padding: '0.4rem 0.8rem',
              borderRadius: '6px',
              cursor: 'pointer',
              fontSize: '0.78rem',
              fontWeight: 'bold'
            }}
          >
            Reintentar Conexión
          </button>
        </div>
      )}

      {apiConectada === true && (
        <div style={{
          background: '#f0fdf4',
          border: '1px solid #86efac',
          borderRadius: '8px',
          padding: '0.4rem 0.8rem',
          marginBottom: '0.85rem',
          display: 'flex',
          alignItems: 'center',
          gap: '0.5rem',
          fontSize: '0.78rem',
          color: '#166534'
        }}>
          <span>🟢</span>
          <span><strong>Servidor Central Conectado:</strong> Sincronizando alertas en tiempo real con la App Móvil del conductor.</span>
        </div>
      )}

      {/* HEADER DE LA SECCIÓN */}
      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.25rem', flexWrap: 'wrap', gap: '0.75rem' }}>
        <div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
            <div style={{ background: '#fee2e2', padding: '0.5rem', borderRadius: '10px', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
              <ShieldAlert color="#ef4444" size={26} />
            </div>
            <div>
              <h1 className="page-title" style={{ margin: 0, fontSize: '1.45rem', fontWeight: '800' }}>
                Central de Incidentes y Seguridad
              </h1>
              <p style={{ margin: 0, fontSize: '0.82rem', color: 'var(--text-secondary)' }}>
                Recepción en tiempo real de Botones de Pánico y avisos de emergencia CONATACOCH
              </p>
            </div>
          </div>
        </div>

        {/* CONTROLES Y PRUEBAS */}
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
          <button
            onClick={() => setSonidoHabilitado(!sonidoHabilitado)}
            className="action-btn"
            style={{ 
              display: 'flex', 
              alignItems: 'center', 
              gap: '0.4rem', 
              padding: '0.45rem 0.8rem', 
              borderRadius: '8px',
              background: sonidoHabilitado ? '#ecfdf5' : '#f1f5f9',
              border: `1px solid ${sonidoHabilitado ? '#a7f3d0' : '#cbd5e1'}`,
              color: sonidoHabilitado ? '#059669' : '#64748b',
              cursor: 'pointer',
              fontSize: '0.8rem',
              fontWeight: '600'
            }}
            title={sonidoHabilitado ? "Alerta sonora activada" : "Alerta sonora silenciada"}
          >
            {sonidoHabilitado ? <Volume2 size={16} /> : <VolumeX size={16} />}
            <span>{sonidoHabilitado ? 'Sonido Activo' : 'Silenciado'}</span>
          </button>

          <button
            onClick={() => fetchIncidentes(false)}
            className="action-btn"
            style={{ 
              display: 'flex', 
              alignItems: 'center', 
              gap: '0.4rem', 
              padding: '0.45rem 0.8rem', 
              borderRadius: '8px',
              background: '#f8fafc',
              border: '1px solid #cbd5e1',
              color: '#334155',
              cursor: 'pointer',
              fontSize: '0.8rem',
              fontWeight: '600'
            }}
          >
            <RefreshCw size={15} className={loading ? 'animate-spin' : ''} />
            <span>Refrescar</span>
          </button>

          <button
            onClick={() => handleSimularPanico(1)}
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '0.45rem',
              background: 'linear-gradient(135deg, #ef4444, #dc2626)',
              color: 'white',
              border: 'none',
              borderRadius: '8px',
              padding: '0.5rem 0.95rem',
              fontWeight: '700',
              fontSize: '0.82rem',
              cursor: 'pointer',
              boxShadow: '0 2px 10px rgba(239, 68, 68, 0.4)',
              transition: 'transform 0.15s ease'
            }}
            title="Activa el botón de pánico de prueba"
          >
            <Radio size={16} />
            <span>🚨 Presionar Botón de Pánico</span>
          </button>
        </div>
      </div>

      {/* MENSAJE DE FEEDBACK TOAST */}
      {mensajeFeedback && (
        <div style={{
          background: '#dc2626',
          color: 'white',
          padding: '0.75rem 1rem',
          borderRadius: '8px',
          marginBottom: '1rem',
          fontSize: '0.85rem',
          fontWeight: '700',
          display: 'flex',
          alignItems: 'center',
          gap: '0.5rem',
          boxShadow: '0 3px 12px rgba(220, 38, 38, 0.35)',
          animation: 'fadeIn 0.3s ease'
        }}>
          <ShieldAlert size={20} />
          <span>{mensajeFeedback}</span>
        </div>
      )}

      {/* KPI CARDS RESUMEN */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(210px, 1fr))', gap: '0.9rem', marginBottom: '1.25rem' }}>
        {/* Pánicos Activos */}
        <div style={{
          background: activas.length > 0 ? '#fef2f2' : '#ffffff',
          border: `2px solid ${activas.length > 0 ? '#ef4444' : '#e2e8f0'}`,
          borderRadius: '12px',
          padding: '0.85rem 1rem',
          boxShadow: activas.length > 0 ? '0 4px 15px rgba(239, 68, 68, 0.2)' : '0 1px 4px rgba(0,0,0,0.04)',
          position: 'relative',
          overflow: 'hidden'
        }}>
          {activas.length > 0 && (
            <span style={{
              position: 'absolute',
              top: '8px',
              right: '8px',
              width: '10px',
              height: '10px',
              borderRadius: '50%',
              background: '#ef4444',
              boxShadow: '0 0 0 4px rgba(239, 68, 68, 0.3)',
              animation: 'pulse 1.5s infinite'
            }} />
          )}
          <div style={{ fontSize: '0.75rem', fontWeight: '700', color: activas.length > 0 ? '#dc2626' : '#64748b', textTransform: 'uppercase', letterSpacing: '0.5px' }}>
            🚨 Pánicos Activos
          </div>
          <div style={{ fontSize: '1.9rem', fontWeight: '800', color: activas.length > 0 ? '#dc2626' : '#0f172a', margin: '0.2rem 0' }}>
            {activas.length}
          </div>
          <div style={{ fontSize: '0.72rem', color: activas.length > 0 ? '#b91c1c' : '#94a3b8' }}>
            {activas.length > 0 ? 'Requiere intervención inmediata' : 'Sin emergencias activas'}
          </div>
        </div>

        {/* En Revisión */}
        <div style={{
          background: '#ffffff',
          border: '1px solid #e2e8f0',
          borderRadius: '12px',
          padding: '0.85rem 1rem',
          boxShadow: '0 1px 4px rgba(0,0,0,0.04)'
        }}>
          <div style={{ fontSize: '0.75rem', fontWeight: '700', color: '#d97706', textTransform: 'uppercase', letterSpacing: '0.5px' }}>
            ⚠️ En Revisión
          </div>
          <div style={{ fontSize: '1.9rem', fontWeight: '800', color: '#b45309', margin: '0.2rem 0' }}>
            {enRevision.length}
          </div>
          <div style={{ fontSize: '0.72rem', color: '#64748b' }}>
            Casos bajo gestión central
          </div>
        </div>

        {/* Resueltos */}
        <div style={{
          background: '#ffffff',
          border: '1px solid #e2e8f0',
          borderRadius: '12px',
          padding: '0.85rem 1rem',
          boxShadow: '0 1px 4px rgba(0,0,0,0.04)'
        }}>
          <div style={{ fontSize: '0.75rem', fontWeight: '700', color: '#059669', textTransform: 'uppercase', letterSpacing: '0.5px' }}>
            ✅ Resueltos
          </div>
          <div style={{ fontSize: '1.9rem', fontWeight: '800', color: '#047857', margin: '0.2rem 0' }}>
            {resueltos.length}
          </div>
          <div style={{ fontSize: '0.72rem', color: '#64748b' }}>
            Incidentes cerrados con éxito
          </div>
        </div>

        {/* Total Histórico */}
        <div style={{
          background: '#ffffff',
          border: '1px solid #e2e8f0',
          borderRadius: '12px',
          padding: '0.85rem 1rem',
          boxShadow: '0 1px 4px rgba(0,0,0,0.04)'
        }}>
          <div style={{ fontSize: '0.75rem', fontWeight: '700', color: '#475569', textTransform: 'uppercase', letterSpacing: '0.5px' }}>
            📋 Total Registros
          </div>
          <div style={{ fontSize: '1.9rem', fontWeight: '800', color: '#0f172a', margin: '0.2rem 0' }}>
            {incidentes.length}
          </div>
          <div style={{ fontSize: '0.72rem', color: '#64748b' }}>
            Registro auditable de seguridad
          </div>
        </div>
      </div>

      {/* BANNER DESTACADO SI HAY ALERTA ACTIVA DE PÁNICO */}
      {activas.length > 0 && (
        <div style={{
          background: 'linear-gradient(135deg, #fff5f5 0%, #fee2e2 100%)',
          border: '2px solid #ef4444',
          borderRadius: '12px',
          padding: '1.1rem 1.25rem',
          marginBottom: '1.5rem',
          boxShadow: '0 6px 20px rgba(239, 68, 68, 0.25)',
          position: 'relative'
        }}>
          <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between', flexWrap: 'wrap', gap: '1rem' }}>
            <div style={{ display: 'flex', alignItems: 'flex-start', gap: '0.85rem' }}>
              <div style={{
                background: '#ef4444',
                color: 'white',
                borderRadius: '50%',
                width: '44px',
                height: '44px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
                boxShadow: '0 0 0 6px rgba(239, 68, 68, 0.25)',
                animation: 'pulse 1.2s infinite'
              }}>
                <ShieldAlert size={26} />
              </div>

              <div>
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <span style={{
                    background: '#dc2626',
                    color: 'white',
                    padding: '0.2rem 0.55rem',
                    borderRadius: '6px',
                    fontSize: '0.75rem',
                    fontWeight: '800',
                    letterSpacing: '0.5px'
                  }}>
                    ALERTA DE PÁNICO ACTIVA
                  </span>
                  <span style={{ fontSize: '0.85rem', fontWeight: '700', color: '#991b1b' }}>
                    {activas[0].id}
                  </span>
                  <span style={{ fontSize: '0.8rem', color: '#7f1d1d' }}>
                    • {activas[0].fecha || 'Reciente'}
                  </span>
                </div>

                <h3 style={{ margin: '0.35rem 0 0.2rem', fontSize: '1.15rem', color: '#7f1d1d', fontWeight: '800' }}>
                  {activas[0].origen}
                </h3>

                <p style={{ margin: '0.2rem 0', fontSize: '0.85rem', color: '#991b1b' }}>
                  <strong>Sector / Línea:</strong> {activas[0].sector} {activas[0].ubicacion?.lat ? `(Lat: ${activas[0].ubicacion.lat}, Lng: ${activas[0].ubicacion.lng})` : ''}
                </p>

                <p style={{ margin: '0.2rem 0 0.4rem', fontSize: '0.82rem', color: '#b91c1c', fontStyle: 'italic' }}>
                  "{activas[0].descripcion}"
                </p>
              </div>
            </div>

            {/* BOTONES DE ACCIÓN INMEDIATA */}
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.45rem', minWidth: '180px' }}>
              <button
                onClick={() => cambiarEstado(activas[0].id, 'EN_REVISION')}
                style={{
                  background: '#f59e0b',
                  color: 'white',
                  border: 'none',
                  borderRadius: '7px',
                  padding: '0.5rem 0.85rem',
                  fontWeight: '700',
                  fontSize: '0.82rem',
                  cursor: 'pointer',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  gap: '0.4rem'
                }}
              >
                <Clock size={16} />
                <span>Atender / En Revisión</span>
              </button>

              <button
                onClick={() => cambiarEstado(activas[0].id, 'RESUELTO')}
                style={{
                  background: '#10b981',
                  color: 'white',
                  border: 'none',
                  borderRadius: '7px',
                  padding: '0.5rem 0.85rem',
                  fontWeight: '700',
                  fontSize: '0.82rem',
                  cursor: 'pointer',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  gap: '0.4rem'
                }}
              >
                <CheckCircle2 size={16} />
                <span>Marcar Resuelto</span>
              </button>

              {activas[0].ubicacion?.lat && (
                <a
                  href={`https://www.google.com/maps?q=${activas[0].ubicacion.lat},${activas[0].ubicacion.lng}`}
                  target="_blank"
                  rel="noreferrer"
                  style={{
                    background: '#ffffff',
                    color: '#1e293b',
                    border: '1px solid #cbd5e1',
                    borderRadius: '7px',
                    padding: '0.45rem 0.85rem',
                    fontWeight: '600',
                    fontSize: '0.8rem',
                    textDecoration: 'none',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    gap: '0.4rem'
                  }}
                >
                  <Navigation size={15} color="#00a859" />
                  <span>Ver en Google Maps</span>
                </a>
              )}
            </div>
          </div>
        </div>
      )}

      {/* FILTROS DE TABLA */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '0.85rem', flexWrap: 'wrap', gap: '0.5rem' }}>
        <div style={{ display: 'flex', gap: '0.4rem' }}>
          {[
            { id: 'TODOS', label: `Todos (${incidentes.length})` },
            { id: 'ACTIVAS', label: `🚨 Pánicos Activos (${activas.length})`, highlight: activas.length > 0 },
            { id: 'EN_REVISION', label: `⚠️ En Revisión (${enRevision.length})` },
            { id: 'RESUELTO', label: `✅ Resueltos (${resueltos.length})` },
          ].map(f => (
            <button
              key={f.id}
              onClick={() => setFiltro(f.id)}
              style={{
                padding: '0.4rem 0.75rem',
                borderRadius: '8px',
                fontSize: '0.78rem',
                fontWeight: filtro === f.id ? '700' : '500',
                cursor: 'pointer',
                border: filtro === f.id ? '1px solid #00a859' : '1px solid #e2e8f0',
                background: filtro === f.id ? '#e8f8f0' : (f.highlight ? '#fef2f2' : '#ffffff'),
                color: filtro === f.id ? '#00a859' : (f.highlight ? '#dc2626' : '#475569'),
                transition: 'all 0.15s ease'
              }}
            >
              {f.label}
            </button>
          ))}
        </div>

        <div style={{ fontSize: '0.78rem', color: '#64748b' }}>
          Mostrando {incidentesFiltrados.length} de {incidentes.length} incidentes
        </div>
      </div>

      {/* TABLA PRINCIPAL DE INCIDENTES */}
      <div className="glass-card" style={{ background: '#ffffff', borderRadius: '12px', border: '1px solid #e2e8f0', boxShadow: '0 1px 6px rgba(0,0,0,0.03)', overflow: 'hidden' }}>
        <div className="table-container" style={{ overflowX: 'auto' }}>
          <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.82rem' }}>
            <thead>
              <tr style={{ background: '#f8fafc', borderBottom: '1px solid #e2e8f0', textAlign: 'left', color: '#475569' }}>
                <th style={{ padding: '0.75rem 1rem' }}>ID</th>
                <th style={{ padding: '0.75rem 1rem' }}>Fecha y Hora</th>
                <th style={{ padding: '0.75rem 1rem' }}>Tipo</th>
                <th style={{ padding: '0.75rem 1rem' }}>Origen</th>
                <th style={{ padding: '0.75rem 1rem' }}>Sector / Ubicación</th>
                <th style={{ padding: '0.75rem 1rem' }}>Descripción</th>
                <th style={{ padding: '0.75rem 1rem' }}>Estado</th>
                <th style={{ padding: '0.75rem 1rem', textAlign: 'center' }}>Acciones</th>
              </tr>
            </thead>
            <tbody>
              {incidentesFiltrados.length === 0 ? (
                <tr>
                  <td colSpan="8" style={{ padding: '2.5rem', textAlign: 'center', color: '#94a3b8' }}>
                    No se encontraron incidentes con el filtro seleccionado.
                  </td>
                </tr>
              ) : (
                incidentesFiltrados.map((inc) => {
                  const esPanico = inc.tipo === 'Botón de Pánico';
                  const esActiva = inc.estado === 'ACTIVA';
                  const esEnRevision = inc.estado === 'EN_REVISION';
                  const esResuelto = inc.estado === 'RESUELTO';

                  return (
                    <tr 
                      key={inc.id}
                      style={{ 
                        borderBottom: '1px solid #f1f5f9',
                        background: esActiva ? '#fff5f5' : (esEnRevision ? '#fffbeb' : 'transparent'),
                        transition: 'background 0.15s ease'
                      }}
                    >
                      <td style={{ padding: '0.7rem 1rem', fontWeight: '700', color: esActiva ? '#dc2626' : '#1e293b' }}>
                        {inc.id}
                      </td>

                      <td style={{ padding: '0.7rem 1rem', whiteSpace: 'nowrap', color: '#64748b' }}>
                        {inc.fecha || (inc.creado_en ? inc.creado_en.substring(0, 16).replace('T', ' ') : 'N/A')}
                      </td>

                      <td style={{ padding: '0.7rem 1rem' }}>
                        <span 
                          style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: '0.3rem',
                            padding: '0.2rem 0.55rem',
                            borderRadius: '6px',
                            fontWeight: '700',
                            fontSize: '0.75rem',
                            background: esPanico ? '#fee2e2' : '#fef3c7',
                            color: esPanico ? '#dc2626' : '#b45309',
                            border: `1px solid ${esPanico ? '#fca5a5' : '#fde68a'}`
                          }}
                        >
                          {esPanico && <span>🚨</span>}
                          {inc.tipo}
                        </span>
                      </td>

                      <td style={{ padding: '0.7rem 1rem', fontWeight: '600', color: '#1e293b' }}>
                        {inc.origen}
                      </td>

                      <td style={{ padding: '0.7rem 1rem', color: '#334155' }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: '0.3rem' }}>
                          <MapPin size={14} color="#64748b" />
                          <span>{inc.sector || 'No especificado'}</span>
                        </div>
                      </td>

                      <td style={{ padding: '0.7rem 1rem', color: '#475569', maxWidth: '240px' }} title={inc.descripcion}>
                        <div style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                          {inc.descripcion || 'Sin descripción adicional'}
                        </div>
                      </td>

                      <td style={{ padding: '0.7rem 1rem' }}>
                        <span 
                          style={{
                            display: 'inline-block',
                            padding: '0.22rem 0.6rem',
                            borderRadius: '12px',
                            fontWeight: '700',
                            fontSize: '0.72rem',
                            textTransform: 'uppercase',
                            background: esActiva ? '#dc2626' : (esEnRevision ? '#f59e0b' : '#10b981'),
                            color: 'white'
                          }}
                        >
                          {esActiva ? '● ACTIVA' : (esEnRevision ? 'EN REVISIÓN' : 'RESUELTO')}
                        </span>
                      </td>

                      <td style={{ padding: '0.7rem 1rem', textAlign: 'center' }}>
                        <div style={{ display: 'inline-flex', gap: '0.35rem' }}>
                          {esActiva && (
                            <button
                              onClick={() => cambiarEstado(inc.id, 'EN_REVISION')}
                              style={{
                                padding: '0.3rem 0.55rem',
                                borderRadius: '5px',
                                border: '1px solid #d97706',
                                background: '#fef3c7',
                                color: '#b45309',
                                fontSize: '0.72rem',
                                fontWeight: '700',
                                cursor: 'pointer'
                              }}
                              title="Marcar en atención y revisión"
                            >
                              Atender
                            </button>
                          )}

                          {!esResuelto && (
                            <button
                              onClick={() => cambiarEstado(inc.id, 'RESUELTO')}
                              style={{
                                padding: '0.3rem 0.55rem',
                                borderRadius: '5px',
                                border: '1px solid #10b981',
                                background: '#ecfdf5',
                                color: '#047857',
                                fontSize: '0.72rem',
                                fontWeight: '700',
                                cursor: 'pointer'
                              }}
                              title="Cerrar incidente como resuelto"
                            >
                              Resolver
                            </button>
                          )}

                          {inc.ubicacion?.lat && (
                            <a
                              href={`https://www.google.com/maps?q=${inc.ubicacion.lat},${inc.ubicacion.lng}`}
                              target="_blank"
                              rel="noreferrer"
                              style={{
                                padding: '0.3rem 0.45rem',
                                borderRadius: '5px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff',
                                color: '#334155',
                                fontSize: '0.72rem',
                                textDecoration: 'none',
                                display: 'inline-flex',
                                alignItems: 'center'
                              }}
                              title="Abrir mapa GPS"
                            >
                              <ExternalLink size={13} />
                            </a>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

export default IncidentesSeguridad;
