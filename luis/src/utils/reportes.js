/**
 * Reportes de vigencia: filtros y emisión en PDF.
 */

export const DIAS_AVISO_LICENCIA = 30;

const DOCUMENTOS_VEHICULO = [
  { campo: 'permisoCirculacion', nombre: 'Permiso de circulación' },
  { campo: 'seguroObligatorio', nombre: 'Seguro obligatorio' },
  { campo: 'revisionTecnica', nombre: 'Revisión técnica' }
];

/** Días calendario entre hoy y una fecha 'AAAA-MM-DD', sin efectos de zona horaria. */
function diasHasta(fechaISO, hoy) {
  const partes = /^(\d{4})-(\d{2})-(\d{2})/.exec(fechaISO || '');
  if (!partes) return null;
  const destino = Date.UTC(+partes[1], +partes[2] - 1, +partes[3]);
  const origen = Date.UTC(hoy.getFullYear(), hoy.getMonth(), hoy.getDate());
  return Math.round((destino - origen) / 86400000);
}

const fechaCL = (fechaISO) => fechaISO.slice(0, 10).split('-').reverse().join('-');

/** Conductores cuya licencia vence entre hoy y los próximos 30 días. */
export function licenciasPorVencer(conductores, hoy = new Date()) {
  return conductores
    .map((c) => {
      const vencimiento = c.vencimientoLicencia || c.documentos?.licencia;
      return { ...c, vencimiento, dias: diasHasta(vencimiento, hoy) };
    })
    .filter((c) => c.dias !== null && c.dias >= 0 && c.dias <= DIAS_AVISO_LICENCIA)
    .sort((a, b) => a.dias - b.dias);
}

/** Vehículos con al menos un documento vencido (fecha anterior a hoy). */
export function vehiculosConDocumentosVencidos(automoviles, hoy = new Date()) {
  return automoviles
    .map((a) => ({
      ...a,
      vencidos: DOCUMENTOS_VEHICULO
        .map((d) => ({ nombre: d.nombre, fecha: a[d.campo]?.vencimiento }))
        .filter((d) => diasHasta(d.fecha, hoy) < 0 && diasHasta(d.fecha, hoy) !== null)
    }))
    .filter((a) => a.vencidos.length > 0);
}

const avisoDemo = (lista) => (lista.some((x) => x.esDemo) ? '  |  Incluye datos ficticios de demostración' : '');

/* ---------- Generador de PDF (A4 horizontal, fuente Helvetica) ---------- */

const ANCHO = 842;
const ALTO = 595;
const MARGEN = 40;

// Cada carácter se escribe como un byte; lo que no exista en Latin-1 se reemplaza
const limpiar = (texto) => String(texto ?? '')
  .replace(/[–—]/g, '-')
  .replace(/[^\x20-\x7E\xA0-\xFF]/g, '?');

const escapar = (texto) => limpiar(texto).replace(/[\\()]/g, '\\$&');

/** Corta un texto en líneas que quepan en el ancho de la columna (estimación conservadora). */
function ajustar(texto, ancho, tamano) {
  const maximo = Math.max(1, Math.floor((ancho - 8) / (tamano * 0.62)));
  const lineas = [];
  String(texto || '-').split('\n').forEach((parrafo) => {
    let actual = '';
    parrafo.split(/\s+/).forEach((palabra) => {
      let resto = palabra;
      if (actual && `${actual} ${resto}`.length > maximo) {
        lineas.push(actual);
        actual = '';
      }
      while (resto.length > maximo) {
        lineas.push(resto.slice(0, maximo));
        resto = resto.slice(maximo);
      }
      actual = actual ? `${actual} ${resto}` : resto;
    });
    lineas.push(actual);
  });
  return lineas;
}

const texto = (x, y, contenido, tamano = 9, negrita = false) =>
  `BT /${negrita ? 'F2' : 'F1'} ${tamano} Tf ${x} ${y} Td (${escapar(contenido)}) Tj ET`;

export function crearPdfTabla({ titulo, subtitulo, columnas, filas, mensajeVacio }) {
  const paginas = [];
  let ops;
  let y;

  const filaTabla = (celdas, negrita) => {
    const lineas = celdas.map((c, i) => ajustar(c, columnas[i].ancho, 9));
    const alto = Math.max(...lineas.map((l) => l.length)) * 12 + 8;
    if (negrita) ops.push(`0.86 0.95 0.90 rg ${MARGEN} ${y - alto} ${ANCHO - 2 * MARGEN} ${alto} re f 0 g`);
    let x = MARGEN;
    lineas.forEach((celda, i) => {
      celda.forEach((linea, n) => ops.push(texto(x + 4, y - 13 - n * 12, linea, 9, negrita)));
      x += columnas[i].ancho;
    });
    y -= alto;
    ops.push(`0.75 G 0.5 w ${MARGEN} ${y} m ${ANCHO - MARGEN} ${y} l S 0 G`);
  };

  const altoFila = (celdas) =>
    Math.max(...celdas.map((c, i) => ajustar(c, columnas[i].ancho, 9).length)) * 12 + 8;

  const nuevaPagina = () => {
    ops = [];
    paginas.push(ops);
    ops.push(texto(MARGEN, ALTO - 45, 'CONATACOCH', 10, true));
    ops.push(texto(MARGEN, ALTO - 68, titulo, 15, true));
    ops.push(texto(MARGEN, ALTO - 86, subtitulo, 9));
    y = ALTO - 100;
    filaTabla(columnas.map((c) => c.titulo), true);
  };

  nuevaPagina();
  filas.forEach((fila) => {
    if (y - altoFila(fila) < MARGEN + 20) nuevaPagina();
    filaTabla(fila, false);
  });
  if (filas.length === 0) ops.push(texto(MARGEN + 4, y - 20, mensajeVacio, 10));
  paginas.forEach((p, i) => p.push(texto(ANCHO - MARGEN - 70, 25, `Página ${i + 1} de ${paginas.length}`, 8)));

  // Objetos: 1 catálogo, 2 árbol de páginas, 3 y 4 fuentes, luego un par por página
  const objetos = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    `<< /Type /Pages /Kids [${paginas.map((_, i) => `${5 + i * 2} 0 R`).join(' ')}] /Count ${paginas.length} >>`,
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>',
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>'
  ];
  paginas.forEach((p, i) => {
    const contenido = p.join('\n');
    objetos.push(`<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${ANCHO} ${ALTO}] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents ${6 + i * 2} 0 R >>`);
    objetos.push(`<< /Length ${contenido.length} >>\nstream\n${contenido}\nendstream`);
  });

  let pdf = '%PDF-1.4\n';
  const posiciones = objetos.map((objeto, i) => {
    const posicion = pdf.length;
    pdf += `${i + 1} 0 obj\n${objeto}\nendobj\n`;
    return posicion;
  });
  const inicioXref = pdf.length;
  pdf += `xref\n0 ${objetos.length + 1}\n0000000000 65535 f \n`;
  pdf += posiciones.map((p) => `${String(p).padStart(10, '0')} 00000 n \n`).join('');
  pdf += `trailer\n<< /Size ${objetos.length + 1} /Root 1 0 R >>\nstartxref\n${inicioXref}\n%%EOF`;

  return Uint8Array.from(pdf, (caracter) => caracter.charCodeAt(0));
}

function descargar(bytes, nombre) {
  const url = URL.createObjectURL(new Blob([bytes], { type: 'application/pdf' }));
  const enlace = document.createElement('a');
  enlace.href = url;
  enlace.download = nombre;
  document.body.appendChild(enlace);
  enlace.click();
  enlace.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

const sello = (hoy) =>
  [hoy.getFullYear(), String(hoy.getMonth() + 1).padStart(2, '0'), String(hoy.getDate()).padStart(2, '0')].join('-');

export function pdfLicenciasPorVencer(conductores, hoy = new Date()) {
  const lista = licenciasPorVencer(conductores, hoy);
  return crearPdfTabla({
    titulo: `Conductores con licencia que vence en los próximos ${DIAS_AVISO_LICENCIA} días`,
    subtitulo: `Emitido el ${fechaCL(sello(hoy))}  |  Registros: ${lista.length}${avisoDemo(lista)}`,
    columnas: [
      { titulo: 'Conductor', ancho: 230 },
      { titulo: 'RUT', ancho: 85 },
      { titulo: 'Clase', ancho: 50 },
      { titulo: 'Municipio emisor', ancho: 167 },
      { titulo: 'Teléfono', ancho: 100 },
      { titulo: 'Vencimiento', ancho: 75 },
      { titulo: 'Días', ancho: 55 }
    ],
    filas: lista.map((c) => [c.nombre, c.rut, c.tipoLicencia, c.municipioLicencia, c.telefono, fechaCL(c.vencimiento), String(c.dias)]),
    mensajeVacio: `No hay licencias que venzan en los próximos ${DIAS_AVISO_LICENCIA} días.`
  });
}

export function pdfVehiculosVencidos(automoviles, hoy = new Date()) {
  const lista = vehiculosConDocumentosVencidos(automoviles, hoy);
  return crearPdfTabla({
    titulo: 'Vehículos con documentación vencida',
    subtitulo: `Emitido el ${fechaCL(sello(hoy))}  |  Vehículos: ${lista.length}  |  Permiso de circulación, seguro obligatorio y revisión técnica${avisoDemo(lista)}`,
    columnas: [
      { titulo: 'Patente', ancho: 80 },
      { titulo: 'Vehículo', ancho: 175 },
      { titulo: 'Conductor asignado', ancho: 220 },
      { titulo: 'Documentos vencidos (fecha de vencimiento)', ancho: 287 }
    ],
    filas: lista.map((a) => [
      a.patente,
      `${a.marca} ${a.modelo} (${a.anio})`,
      a.conductorNombre || 'Sin asignar',
      a.vencidos.map((d) => `${d.nombre}: ${fechaCL(d.fecha)}`).join('\n')
    ]),
    mensajeVacio: 'No hay vehículos con documentación vencida.'
  });
}

/** Archivos listos para adjuntar o descargar. */
export const archivoLicencias = (conductores, hoy = new Date()) => ({
  nombre: `licencias_por_vencer_${sello(hoy)}.pdf`,
  bytes: pdfLicenciasPorVencer(conductores, hoy)
});

export const archivoVehiculos = (automoviles, hoy = new Date()) => ({
  nombre: `vehiculos_documentacion_vencida_${sello(hoy)}.pdf`,
  bytes: pdfVehiculosVencidos(automoviles, hoy)
});

export const descargarArchivo = ({ bytes, nombre }) => descargar(bytes, nombre);

export const descargarLicenciasPorVencer = (conductores, hoy = new Date()) =>
  descargar(pdfLicenciasPorVencer(conductores, hoy), `licencias_por_vencer_${sello(hoy)}.pdf`);

export const descargarVehiculosVencidos = (automoviles, hoy = new Date()) =>
  descargar(pdfVehiculosVencidos(automoviles, hoy), `vehiculos_documentacion_vencida_${sello(hoy)}.pdf`);
