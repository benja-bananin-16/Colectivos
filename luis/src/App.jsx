import React, { useState, useEffect } from 'react';
import Sidebar from './components/Sidebar';
import Login from './components/Login';
import Dashboard from './components/Dashboard';
import GestionRutas from './components/GestionRutas';
import GestionConductores from './components/GestionConductores';
import GestionAutomoviles from './components/GestionAutomoviles';
import Documentacion from './components/Documentacion';
import Cuotas from './components/Cuotas';
import Reportes from './components/Reportes';
import Incidentes from './components/Incidentes';
import CentralChat from './components/CentralChat';
import { mockData } from './data/mockData';
import { conductoresDemo, automovilesDemo, agregarDemo } from './data/datosDemo';
import {
  API_BASE, apiFetch, leerSesion, guardarSesion, borrarSesion, EVENTO_SESION_EXPIRADA
} from './utils/api';
import { ArrowRight, Menu, Car } from 'lucide-react';

function App() {
  const [usuario, setUsuario] = useState(leerSesion);
  const [activeTab, setActiveTab] = useState('conductores'); // Abrir en Conductores
  const [menuAbierto, setMenuAbierto] = useState(false); // Solo se usa en pantallas angostas
  
  // Alertas activas de pánico detectadas en tiempo real
  const [alertasActivas, setAlertasActivas] = useState([]);

  // El token venció o fue revocado: volver al inicio de sesión
  useEffect(() => {
    const cerrar = () => setUsuario(null);
    window.addEventListener(EVENTO_SESION_EXPIRADA, cerrar);
    return () => window.removeEventListener(EVENTO_SESION_EXPIRADA, cerrar);
  }, []);

  // Monitoreo en tiempo real de incidentes de seguridad y botón de pánico
  useEffect(() => {
    const checkAlertas = async () => {
      let activas = [];
      try {
        const res = await apiFetch(`${API_BASE}/incidentes/?estado=ACTIVA`);
        if (res.ok) {
          const data = await res.json();
          if (Array.isArray(data)) activas = data;
        }
      } catch (e) {}

      // Si no hay respuesta de la API o está offline, revisar almacenamiento local sincronizado
      if (activas.length === 0) {
        try {
          const s = localStorage.getItem('conatacoch_incidentes_v2');
          if (s) {
            const parsed = JSON.parse(s);
            if (Array.isArray(parsed)) {
              activas = parsed.filter(i => i.estado === 'ACTIVA');
            }
          }
        } catch (e) {}
      }

      setAlertasActivas(activas);
    };

    checkAlertas();
    const interval = setInterval(checkAlertas, 2500);
    window.addEventListener('conatacoch_panico_alert', checkAlertas);
    return () => {
      clearInterval(interval);
      window.removeEventListener('conatacoch_panico_alert', checkAlertas);
    };
  }, []);

  // Estado de Conductores con persistencia
  const cargarConductores = () => {
    const saved = localStorage.getItem('conatacoch_conductores_v4');
    if (saved) {
      try {
        const parsed = JSON.parse(saved);
        // Versiones anteriores guardaban la clave de cada conductor en el navegador
        if (Array.isArray(parsed) && parsed.length > 0) return parsed.map(({ password: _clave, ...c }) => c);
      } catch (e) {
        console.error("Error parsing conductores:", e);
      }
    }
    return mockData.conductores;
  };
  const [conductores, setConductores] = useState(() => agregarDemo(cargarConductores(), conductoresDemo));

  // Sincronización bidireccional de conductores con el Backend MongoDB
  useEffect(() => {
    let cancelado = false;
    const sincronizarConBackend = async () => {
      try {
        const res = await apiFetch(`${API_BASE}/conductores/`);
        if (res.ok) {
          const conductoresDb = await res.json();
          if (Array.isArray(conductoresDb) && conductoresDb.length > 0 && !cancelado) {
            setConductores(prevConductores => {
              return prevConductores.map(cLocal => {
                const cRemoto = conductoresDb.find(dbItem => {
                  const u = dbItem.usuario || {};
                  if (dbItem.id === cLocal.id) return true;
                  const rutU = (u.rut || '').replace(/[^0-9kK]/g, '').toUpperCase();
                  const rutC = (cLocal.rut || '').replace(/[^0-9kK]/g, '').toUpperCase();
                  if (rutU && rutC && rutU === rutC) return true;
                  return false;
                });
                if (cRemoto) {
                  const u = cRemoto.usuario || {};
                  const m = cRemoto.movil || {};
                  return {
                    ...cLocal,
                    mongoId: cRemoto.id,
                    usuarioId: cRemoto.usuario_id,
                    rut: cLocal.rut || u.rut,
                    nombre: u.nombre_completo || cLocal.nombre,
                    email: u.email || cLocal.email,
                    telefono: u.telefono || cLocal.telefono,
                    patente: m.patente || cLocal.patente,
                    vehiculo: m.modelo ? `${m.marca || ''} ${m.modelo}`.trim() : cLocal.vehiculo,
                    estado: cRemoto.estado === 'EN_LINEA' ? 'Activo' : (cRemoto.estado === 'FUERA_SERVICIO' ? 'Inactivo' : cLocal.estado)
                  };
                }
                return cLocal;
              });
            });
          }
        }
      } catch (e) {
        console.warn('Backend no disponible al sincronizar conductores:', e);
      }
    };
    sincronizarConBackend();
    return () => { cancelado = true; };
  }, []);

  // Estado de Automóviles con persistencia
  const cargarAutomoviles = () => {
    const saved = localStorage.getItem('conatacoch_automoviles_v1');
    if (saved) {
      try {
        const parsed = JSON.parse(saved);
        if (Array.isArray(parsed) && parsed.length > 0) return parsed;
      } catch (e) {
        console.error("Error parsing automoviles:", e);
      }
    }
    return mockData.automoviles;
  };
  const [automoviles, setAutomoviles] = useState(() => agregarDemo(cargarAutomoviles(), automovilesDemo));

  useEffect(() => {
    localStorage.setItem('conatacoch_conductores_v4', JSON.stringify(conductores));
  }, [conductores]);

  useEffect(() => {
    localStorage.setItem('conatacoch_automoviles_v1', JSON.stringify(automoviles));
  }, [automoviles]);

  const handleLogin = (user) => {
    guardarSesion(user);
    setUsuario(user);
  };

  const handleLogout = () => {
    borrarSesion();
    setUsuario(null);
  };

  if (!usuario) {
    return <Login onLogin={handleLogin} />;
  }

  const renderContent = () => {
    switch (activeTab) {
      case 'dashboard':
        return <Dashboard />;
      case 'central':
        return <CentralChat usuario={usuario} />;
      case 'rutas':
        return <GestionRutas />;
      case 'conductores':
        return (
          <GestionConductores 
            conductores={conductores} 
            setConductores={setConductores} 
            automoviles={automoviles}
            onNavigateCuotas={() => setActiveTab('cuotas')} 
          />
        );
      case 'automoviles':
        return (
          <GestionAutomoviles 
            automoviles={automoviles} 
            setAutomoviles={setAutomoviles} 
            conductores={conductores}
          />
        );
      case 'documentacion':
        return (
          <Documentacion 
            conductores={conductores} 
            automoviles={automoviles}
            onNavigateAutos={() => setActiveTab('automoviles')}
          />
        );
      case 'cuotas':
        return <Cuotas conductores={conductores} setConductores={setConductores} />;
      case 'reportes':
        return <Reportes conductores={conductores} automoviles={automoviles} />;
      case 'incidentes':
        return <Incidentes onNavigateChat={() => setActiveTab('central')} />;
      default:
        return <Dashboard />;
    }
  };

  return (
    <div className="app-container">
      <header className="mobile-topbar">
        <button type="button" className="menu-button" onClick={() => setMenuAbierto(true)} aria-label="Abrir menú">
          <Menu size={22} />
          {alertasActivas.length > 0 && <span className="menu-dot" />}
        </button>
        <Car color="#00a859" size={20} />
        <strong>CONATACOCH</strong>
      </header>

      {menuAbierto && <div className="sidebar-overlay" onClick={() => setMenuAbierto(false)} />}

      <Sidebar
        abierto={menuAbierto}
        onCerrar={() => setMenuAbierto(false)}
        activeTab={activeTab}
        setActiveTab={(tab) => { setActiveTab(tab); setMenuAbierto(false); }}
        onLogout={handleLogout} 
        usuario={usuario}
        alertaPanicoCount={alertasActivas.length}
      />
      
      <main className={`main-content ${activeTab === 'central' ? 'central-active' : ''}`} style={{ display: 'flex', flexDirection: 'column', height: '100vh', overflowY: 'auto' }}>
        
        {/* BANNER GLOBAL FLOTANTE DE EMERGENCIA CUANDO HAY ALERTA ACTIVA Y EL USUARIO ESTÁ EN OTRA PESTAÑA */}
        {alertasActivas.length > 0 && activeTab !== 'incidentes' && (
          <div 
            className="panic-banner"
            onClick={() => setActiveTab('incidentes')}
            style={{
              background: 'linear-gradient(90deg, #dc2626 0%, #b91c1c 100%)',
              color: 'white',
              padding: '0.65rem 1.25rem',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              cursor: 'pointer',
              boxShadow: '0 4px 14px rgba(220, 38, 38, 0.4)',
              zIndex: 100,
              flexShrink: 0,
              animation: 'pulse 1.8s infinite'
            }}
            title="Presiona para ver el detalle de la emergencia en Incidentes Seguridad"
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
              <div style={{
                background: 'white',
                color: '#dc2626',
                borderRadius: '50%',
                width: '26px',
                height: '26px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                fontWeight: '900',
                fontSize: '0.9rem'
              }}>
                !
              </div>
              <span style={{ fontWeight: '800', fontSize: '0.9rem', letterSpacing: '0.3px' }}>
                🚨 ¡ALERTA DE PÁNICO ACTIVADA!
              </span>
              <span style={{ fontSize: '0.85rem', opacity: 0.95 }}>
                {alertasActivas[0].origen || 'Conductor'} en {alertasActivas[0].sector || 'recorrido'} activó el botón de pánico.
              </span>
            </div>

            <div style={{
              display: 'flex',
              alignItems: 'center',
              gap: '0.35rem',
              background: 'rgba(255, 255, 255, 0.2)',
              padding: '0.3rem 0.75rem',
              borderRadius: '20px',
              fontSize: '0.8rem',
              fontWeight: '700'
            }}>
              <span>Atender en Incidentes Seguridad</span>
              <ArrowRight size={15} />
            </div>
          </div>
        )}

        <div style={{ flex: 1 }}>
          {renderContent()}
        </div>
      </main>
    </div>
  );
}

export default App;
