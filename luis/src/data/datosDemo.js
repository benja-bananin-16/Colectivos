/**
 * Registros FICTICIOS para demostrar los reportes de vigencia.
 * Llevan esDemo: true para que los PDF lo indiquen. Las fechas son relativas al día en que se cargan.
 */
const fecha = (dias) => {
  const d = new Date();
  d.setDate(d.getDate() + dias);
  return [d.getFullYear(), String(d.getMonth() + 1).padStart(2, '0'), String(d.getDate()).padStart(2, '0')].join('-');
};

const conductor = (n, nombre, rut, tipoLicencia, comuna, dias, patente, vehiculo, anioVehiculo) => ({
  id: `C-DEMO-${n}`,
  esDemo: true,
  nombre,
  rut,
  direccion: `Calle de Ejemplo ${n}00, ${comuna}`,
  telefono: `+56 9 0000 000${n}`,
  fonoDomicilio: `+56 2 2000 000${n}`,
  fechaIncorporacion: '2023-03-01',
  tipoLicencia,
  municipioLicencia: `I. Municipalidad de ${comuna}`,
  fechaObtencionLicencia: '2021-01-15',
  duracionLicenciaAnios: 6,
  vencimientoLicencia: fecha(dias),
  email: `conductor.demo${n}@ejemplo.cl`,
  patente,
  vehiculo,
  anioVehiculo,
  estado: 'Activo',
  rutaAsignadaId: '105',
  rutaAsignadaNombre: 'Línea 105 Melipilla',
  rutaDetalle: 'Recorrido de demostración',
  cuotaMensual: 35000,
  cuotasImpagas: 0,
  deudaTotal: 0,
  estadoCuotas: 'Al Día',
  historialCuotas: [],
  documentos: { licencia: fecha(dias) }
});

const movil = (n, patente, marca, modelo, anio, chofer, vence) => ({
  id: `AUT-DEMO-${n}`,
  esDemo: true,
  numeroInterno: `M-90${n}`,
  patente,
  marca,
  modelo,
  anio,
  combustible: 'Bencina',
  color: 'Blanco',
  capacidad: 4,
  // Un móvil con documentos vencidos no puede estar Activo
  estado: 'Mantenimiento',
  conductorId: chofer.id,
  conductorNombre: chofer.nombre,
  lineaId: '105',
  lineaNombre: 'Línea 105 Melipilla',
  permisoCirculacion: { comuna: 'Melipilla', fechaOtorgacion: '2025-03-10', vencimiento: fecha(vence.permiso) },
  revisionTecnica: { planta: 'Planta de Ejemplo', comuna: 'Melipilla', vencimiento: fecha(vence.revision) },
  seguroObligatorio: { compania: 'Aseguradora de Ejemplo', prima: '$18.000 CLP', vencimiento: fecha(vence.seguro) }
});

export const conductoresDemo = [
  conductor(1, 'MARCELO ANDRÉS ROJAS PINTO', '11.222.333-9', 'A2', 'Melipilla', 5, 'DM-AA-11', 'Hyundai Accent', 2021),
  conductor(2, 'PATRICIA ELENA SOTO VERA', '12.333.444-0', 'A3', 'Maipú', 12, 'DM-BB-22', 'Kia Rio', 2020),
  conductor(3, 'JORGE LUIS MUÑOZ CÁCERES', '13.444.555-1', 'A2', 'Talagante', 19, 'DM-CC-33', 'Suzuki Dzire', 2022),
  conductor(4, 'CLAUDIA BEATRIZ REYES MORA', '15.666.777-3', 'A3', 'Santiago', 27, 'DM-DD-44', 'Toyota Corolla', 2019)
];

export const automovilesDemo = [
  movil(1, 'DM-AA-11', 'Hyundai', 'Accent', 2021, conductoresDemo[0], { permiso: 90, revision: -11, seguro: 120 }),
  movil(2, 'DM-BB-22', 'Kia', 'Rio', 2020, conductoresDemo[1], { permiso: -45, revision: 60, seguro: -30 }),
  movil(3, 'DM-CC-33', 'Suzuki', 'Dzire', 2022, conductoresDemo[2], { permiso: 100, revision: 150, seguro: -8 }),
  movil(4, 'DM-DD-44', 'Toyota', 'Corolla', 2019, conductoresDemo[3], { permiso: -60, revision: -25, seguro: -3 })
];

/** Agrega los registros ficticios que falten, sin tocar lo ya guardado en el navegador. */
export const agregarDemo = (lista, demo) => [
  ...lista,
  ...demo.filter((d) => !lista.some((x) => x.id === d.id || (d.patente && x.id?.startsWith('AUT') && x.patente === d.patente)))
];
