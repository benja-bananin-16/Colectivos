import React, { useState, useEffect } from 'react';
import { mockData } from '../data/mockData';
import { Download, FileText, Mail } from 'lucide-react';
import EnvioCorreo from './EnvioCorreo';
import { API_BASE, apiFetch } from '../utils/api';
import {
  licenciasPorVencer, vehiculosConDocumentosVencidos,
  archivoLicencias, archivoVehiculos, descargarArchivo
} from '../utils/reportes';

const Reportes = ({ conductores = [], automoviles = [] }) => {
  // Formulario de correo abierto: el índice de un reporte, 'todos' o null
  const [envioAbierto, setEnvioAbierto] = useState(null);
  const [servidorEnvia, setServidorEnvia] = useState(false);
  const alternarEnvio = (id) => setEnvioAbierto((actual) => (actual === id ? null : id));

  useEffect(() => {
    apiFetch(`${API_BASE}/reportes/correo`)
      .then((res) => (res.ok ? res.json() : {}))
      .then((body) => setServidorEnvia(Boolean(body.configurado)))
      .catch(() => {});
  }, []);

  const reportesPdf = [
    {
      titulo: 'Licencias que vencen en 30 días',
      total: licenciasPorVencer(conductores).length,
      unidad: 'conductores',
      detalle: 'Conductores cuya licencia de conducir vence entre hoy y los próximos 30 días.',
      crear: () => archivoLicencias(conductores)
    },
    {
      titulo: 'Vehículos con documentación vencida',
      total: vehiculosConDocumentosVencidos(automoviles).length,
      unidad: 'vehículos',
      detalle: 'Permiso de circulación, seguro obligatorio o revisión técnica vencidos.',
      crear: () => archivoVehiculos(automoviles)
    }
  ];

  const { indicadores } = mockData;
  const noAtendidasPerc = ((indicadores.solicitudes.noAtendidas / indicadores.solicitudes.totales) * 100).toFixed(1);

  return (
    <div className="animate-fade-in">
      <div className="page-header">
        <h1 className="page-title">Indicadores y Reportes</h1>
        <button className="btn btn-primary">
          <Download size={18} />
          Exportar a Excel
        </button>
      </div>

      <div className="glass-card" style={{ marginBottom: '1.5rem' }}>
        <button type="button" className="btn btn-primary" onClick={() => alternarEnvio('todos')} aria-expanded={envioAbierto === 'todos'}>
          <Mail size={16} />
          Enviar los 2 informes a un correo
        </button>
        {envioAbierto === 'todos' && (
          <EnvioCorreo servidorEnvia={servidorEnvia} crearArchivos={() => reportesPdf.map((r) => r.crear())} />
        )}
      </div>

      <div className="grid-2" style={{ marginBottom: '1.5rem' }}>
        {reportesPdf.map((r, i) => (
          <div key={r.titulo} className="glass-card stat-card">
            <div className="stat-info" style={{ width: '100%' }}>
              <h3>{r.titulo}</h3>
              <div className="value">{r.total} {r.unidad}</div>
              <div className="subtitle" style={{ marginBottom: '0.75rem' }}>{r.detalle}</div>
              <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                <button type="button" className="btn btn-primary" onClick={() => descargarArchivo(r.crear())}>
                  <FileText size={16} />
                  Descargar PDF
                </button>
                <button type="button" className="btn btn-outline" onClick={() => alternarEnvio(i)} aria-expanded={envioAbierto === i}>
                  <Mail size={16} />
                  Enviar por correo
                </button>
              </div>
              {envioAbierto === i && (
                <EnvioCorreo servidorEnvia={servidorEnvia} crearArchivos={() => [r.crear()]} />
              )}
            </div>
          </div>
        ))}
      </div>

      <div className="grid-2">
        <div className="glass-card stat-card">
          <div className="stat-info">
            <h3>Solicitudes Atendidas vs Totales</h3>
            <div className="value">{indicadores.solicitudes.atendidas} / {indicadores.solicitudes.totales}</div>
            <div className="subtitle">
              <span className="text-danger">{noAtendidasPerc}% de solicitudes no atendidas</span> por falta de móviles.
            </div>
          </div>
        </div>

        <div className="glass-card stat-card">
          <div className="stat-info">
            <h3>Tiempo de Espera Promedio</h3>
            <div className="value">{indicadores.esperaPromedio}</div>
            <div className="subtitle">Basado en los últimos 30 días</div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Reportes;
