import React from 'react';
import { 
  X,
  LayoutDashboard,  
  FileText, 
  DollarSign, 
  BarChart2, 
  ShieldAlert, 
  LogOut, 
  Car, 
  Route, 
  Users, 
  MessageSquare 
} from 'lucide-react';

const Sidebar = ({ activeTab, setActiveTab, onLogout, usuario, alertaPanicoCount = 0, abierto = false, onCerrar }) => {
  const menuItems = [
    { id: 'dashboard', label: 'Dashboard Ejecutivo', icon: LayoutDashboard },
    { id: 'central', label: 'Central y Chat', icon: MessageSquare },
    { id: 'rutas', label: 'Rutas y Paraderos', icon: Route },
    { id: 'conductores', label: 'Gestión de Conductores', icon: Users },
    { id: 'automoviles', label: 'Gestión de Automóviles', icon: Car },
    { id: 'documentacion', label: 'Documentación y Vigencias', icon: FileText },
    { id: 'cuotas', label: 'Cuotas Sociales', icon: DollarSign },
    { id: 'reportes', label: 'Indicadores y Reportes', icon: BarChart2 },
    { id: 'incidentes', label: 'Incidentes Seguridad', icon: ShieldAlert },
  ];

  return (
    <aside className={`sidebar ${abierto ? 'open' : ''}`}>
      {/* Cabecera / Marca */}
      <div className="brand" style={{ padding: '0.2rem 0.4rem 0.6rem', borderBottom: '1px solid var(--border-color)' }}>
        <Car color="#00a859" size={22} />
        <span style={{ fontSize: '1.05rem', fontWeight: '800' }}>CONATACOCH</span>
        <button type="button" className="sidebar-close" onClick={onCerrar} aria-label="Cerrar menú">
          <X size={20} />
        </button>
      </div>

      {/* Usuario actual */}
      {usuario && (
        <div style={{ padding: '0.5rem 0.4rem', borderBottom: '1px solid var(--border-color)', marginBottom: '0.4rem' }}>
          <div style={{ fontSize: '0.8rem', fontWeight: '700', color: 'var(--text-primary)', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
            {usuario.nombre}
          </div>
          <div style={{ fontSize: '0.7rem', color: '#10b981', display: 'flex', alignItems: 'center', gap: '0.25rem' }}>
            <span>●</span> {usuario.rol}
          </div>
        </div>
      )}
      
      {/* Menú de navegación */}
      <div className="nav-menu" style={{ flex: 1, overflowY: 'auto', paddingRight: '2px' }}>
        {menuItems.map((item) => {
          const Icon = item.icon;
          const esIncidentes = item.id === 'incidentes';
          const tieneAlertas = esIncidentes && alertaPanicoCount > 0;

          return (
            <div 
              key={item.id}
              className={`nav-item ${activeTab === item.id ? 'active' : ''} ${tieneAlertas ? 'item-has-alert' : ''}`}
              onClick={() => setActiveTab(item.id)}
              style={tieneAlertas ? {
                background: activeTab === item.id ? '#fee2e2' : '#fef2f2',
                border: '1px solid #fca5a5',
                color: '#dc2626',
                fontWeight: '700'
              } : {}}
            >
              <Icon size={16} color={tieneAlertas ? '#ef4444' : undefined} />
              <span>{item.label}</span>
              {tieneAlertas && (
                <span 
                  style={{
                    marginLeft: 'auto',
                    background: '#ef4444',
                    color: 'white',
                    padding: '0.12rem 0.45rem',
                    borderRadius: '10px',
                    fontSize: '0.68rem',
                    fontWeight: '800',
                    boxShadow: '0 0 6px rgba(239, 68, 68, 0.4)'
                  }}
                >
                  {alertaPanicoCount}
                </span>
              )}
            </div>
          );
        })}
      </div>

      {/* Botón Cerrar Sesión Pinned al fondo */}
      <div className="nav-menu mt-auto" style={{ paddingTop: '0.4rem', borderTop: '1px solid var(--border-color)' }}>
        <div 
          className="nav-item text-danger" 
          onClick={onLogout}
          style={{ cursor: 'pointer', transition: 'all 0.2s ease', padding: '0.45rem 0.65rem' }}
          title="Cerrar sesión actual"
        >
          <LogOut size={16} />
          <span>Cerrar Sesión</span>
        </div>
      </div>
    </aside>
  );
};

export default Sidebar;
