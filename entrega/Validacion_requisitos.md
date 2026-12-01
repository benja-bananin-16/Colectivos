# Plan y resultado de validación · 1 de diciembre de 2026

## Plan

1. **Exigencias:** protocolo, rúbrica y plantilla.
2. **Evidencia:** código actual (incluye cambios sin commit), pruebas y compilación.
3. **Entregables:** informe, presentación y guion.
4. **Demostración:** ensayo con dos dispositivos, con cronómetro.
5. **Cierre:** completar datos pendientes y revisar el formato antes de subir.

Los pasos 1 a 3 se revisaron. Los pasos 4 y 5 están pendientes.

## Protocolo

| Requisito | Estado | Evidencia o falta |
|---|---|---|
| Informe final | Borrador | Sin campos en rojo; falta revisar formato e instrucciones de AAI |
| Presentación | Actualizada | 18 diapositivas con notas, incluye envío por correo; no se revisó su diseño visual |
| Máximo 10 minutos | Planificado | 9:10 según las notas; falta ensayar con cronómetro |
| PDF: licencias que vencen a 30 días | **Implementado** | Panel > Indicadores y Reportes. Entre hoy y 30 días; no incluye licencias ya vencidas |
| PDF: vehículos con documentación vencida | **Implementado** | Permiso, seguro o revisión técnica con fecha anterior a hoy |
| Demostrar el software | Parcial | Falta ensayo completo con dos dispositivos |
| Resultados frente a las necesidades | Incluido | Diapositiva 15 e informe |
| Plan de mantención y transferencia | Incluido | Diapositiva 16 e informe; roles y plazos son propuestas |
| Normativas y estándares | Parcial | Revisado el 01-12 (ver informe): datos personales accesibles sin sesión, falta clase A1 por confirmar, riesgo de uso del celular al conducir; D.S. 212 sin verificar |

Función adicional (no exigida por el protocolo): envío de los reportes por correo. El equipo confirmó el 01-12 que un correo enviado desde el panel llegó; falta confirmar cada uno de los tres botones con entrega real.

Los reportes usan los datos que el panel guarda en el navegador (parte son locales), no una consulta nueva al servidor.

## Verificaciones ejecutadas hoy

- Pruebas unitarias del backend: 7 de 7 aprobadas. `manage.py check`: sin problemas.
- Compilación del panel: correcta.
- Filtros de reportes: 3 de 3 comprobaciones con fecha fija. PDF de 1 y 4 páginas revisados.
- Botones de descarga: generan los dos archivos (sesión simulada, sin servidor, descarga interceptada).
- No ejecutadas: Android, demostración en vivo, login real con estos cambios, integración y rendimiento.

## Antes de presentar

1. Revisar las 18 diapositivas en PowerPoint.
2. Los reportes muestran 4 conductores y 4 vehículos ficticios (`luis/src/data/datosDemo.js`), rotulados en el PDF. Decirlo a la comisión, no usar «Restablecer» antes de mostrarlos y guardar una copia de ambos PDF.
3. Reinstalar la app y probar el ingreso al panel con una cuenta ADMIN.
4. Ensayar con cronómetro y dos dispositivos; grabar un video de respaldo.
5. No mostrar la captura `panel_conductores.png`: muestra una clave por defecto.
6. Seguridad: se protegió la gestión de conductores, móviles y líneas; viajes, pánico, incidentes y chat siguen abiertos.

## Pendiente en el informe

- Datos completados: metodología (Scrum), responsables, ausencia de pruebas con usuarios y costos estimados.
- Confirmar el reparto de responsables y los plazos propuestos del plan de mantención.
- Revisar las instrucciones de AAI, el formato y el índice en Word.
