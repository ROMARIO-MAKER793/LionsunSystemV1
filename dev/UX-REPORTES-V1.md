# Rediseño visual e interacción de Reportes V1

Fecha: 01/12/2026. Rama `feature/frontend-angular`. Sin commit ni push.

## Resultado y límite de alcance

Se rediseñaron las cuatro secciones con la identidad existente: cabecera integrada, etiqueta PEN/America/Lima, navegación segmentada con SVG, indicadores, filtros, resultados y tablas. No se añadieron librerías ni se modificaron contratos financieros.

- **Deudas:** barras interactivas de los cuatro tramos completos del endpoint existente. Se conservan indicadores, clientes deudores, importes, antigüedad y consulta explícita de guías. Los conteos por tramo siguen disponibles en un desplegable para evitar duplicar tarjetas.
- **Ingresos:** presentación renovada de los cinco indicadores y las vistas Movimientos/Método/Cobrador, filtros y CSV. **Las líneas y áreas temporales quedan pendientes:** el contrato actual no proporciona una serie diaria completa. Se muestra una explicación breve, sin puntos ni tendencias inventados; los períodos vacíos tienen un estado específico.
- **Movimientos:** selección de clientes más clara, tablas y SVG según el tipo de ajuste existente. Se conserva el aviso de que son ajustes de obligación, no auditoría técnica ni historial financiero completo. No se agregó una línea de tiempo que pudiera sugerir completitud de los eventos paginados.
- **Body Secret:** comparación de deuda de las cuatro empresas con el mismo componente de barras y sus fichas individuales. Crédito separado, sin compensación. En configuración deshabilitada o inválida no se muestran gráficos ni totales parciales.

No se añadió ranking gráfico de cinco deudores: el listado es paginado y puede estar ordenado por antigüedad; sus primeras cinco filas no garantizan un ranking global. Tampoco se duplicó el gráfico principal con otra distribución horizontal.

## Contratos inspeccionados y suficiencia de datos

### Deudas

`ReporteDeudoresResponse.Totales` contiene deuda total y cuatro tramos. `ReporteDeudoresServiceImpl.totales/validarTramos` consulta el conjunto completo y valida que la suma de tramos y conteos coincida con el total, independientemente de la página de clientes. `ReporteDeudoresRepository` calcula días desde fecha de entrega y tramos 0–30, 31–60, 61–90 y >90.

El gráfico toma únicamente `reporte.totales.tramos`; no suma las filas de clientes ni descuenta crédito. Su fecha de referencia es `fechaConsulta`, calculada por el backend en America/Lima.

### Ingresos: por qué no se dibuja una serie

Evidencia vigente:

- `src/main/java/com/lionsun/operaciones/controller/ReporteCobranzasController.java`: consultas de movimientos paginados, agrupaciones y CSV.
- `src/main/java/com/lionsun/operaciones/dto/ReporteCobranzasResponse.java`: totales del período y `Pagina<Evento>`; el enum Agrupacion admite solamente METODO y COBRADOR.
- `src/main/java/com/lionsun/operaciones/service/impl/ReporteCobranzasServiceImpl.java`: totales completos y una página se leen en SNAPSHOT para cada petición.
- `src/main/java/com/lionsun/operaciones/repository/ReporteCobranzasRepository.java`: eventos originales de pago y reversión; totales completos separados de la consulta OFFSET/FETCH.
- `frontend/src/app/reportes/ingresos.model.ts` e `ingresos.service.ts`: reflejan esos contratos. No contienen días agregados ni agrupación FECHA.

Los totales no permiten reconstruir su distribución por fecha. Una página visible tampoco representa el período entero. Recorrer todas las páginas introduciría carga y combinaría snapshots de peticiones distintas; no se añadió ese comportamiento. El CSV no sirve como fuente alternativa del gráfico: es ADMINISTRADOR, admite 31 días/1000 movimientos y tiene un alcance distinto del reporte de consulta.

### Consulta adicional propuesta, NO implementada ni autorizada

Una opción mínima sería `GET /api/admin/reportes/cobranzas/serie-diaria`, de solo lectura, con los filtros ya existentes: desde, hasta, clienteId, metodoPago y cobradorId. La ruta exacta y el límite de período requieren aprobación antes de implementar.

Respuesta necesaria:

| Campo | Semántica requerida |
|---|---|
| periodo y filtros | Exactamente los aplicados |
| zonaNegocio | America/Lima |
| consultadoEn | Instante de la misma lectura |
| totales | bruto, reversiones, neto y ambos conteos con las definiciones actuales |
| dias | Agregados completos por fecha efectiva, sin paginación |
| dias[].fechaEfectiva | Fecha de negocio, no fecha técnica de registro |
| dias[].bruto | Pagos originales recibidos ese día |
| dias[].reversiones | Pagos revertidos por su fecha efectiva de reversión |
| dias[].neto | Bruto menos reversiones; puede ser negativo |
| dias[].cantidadIngresos / cantidadReversiones | Conteos correspondientes |

Condiciones: misma fuente de eventos y filtros actuales; BigDecimal y dos decimales; un único SNAPSHOT para serie y totales; sumas exactas por serie iguales a sus indicadores; sin aplicaciones ni crédito como ingresos. Debe definirse expresamente la cobertura de días sin eventos. Si no existe ningún movimiento en el período, la interfaz debe mostrar vacío, sin tendencia. ADMINISTRADOR/LECTOR conservarían consulta y VENDEDOR seguiría denegado; no se cambian esos permisos en este incremento.

Pruebas necesarias antes de habilitarla: períodos de varias páginas, pago/reversión en fechas diferentes, neto negativo, período vacío, filtros combinados, días límite, fechas Lima, sumas/contadores, lectura concurrente consistente y permisos. No se creó el endpoint, SQL ni DTO nuevo.

## Componente gráfico y dependencias

`BarrasReporte` utiliza SVG nativo y se comparte entre dos consultas pequeñas de cuatro categorías. No hay una librería gráfica instalada en package.json; para estas barras no se justifica añadir una dependencia. No se instalaron paquetes ni se cambió el lockfile. La selección de una librería para curvas temporales puede evaluarse al aprobar la serie; no queda ninguna dependencia pendiente para ejecutar las barras actuales.

- Cursor, clic y foco/teclado para consultar una barra; Escape limpia el detalle.
- Leyenda textual, fecha de corte/consulta, importes PEN y alternativa completa en lista de definiciones.
- Escala desde cero, sin animaciones. Los importes originales permanecen como cadenas exactas; sumas y comparación de total utilizan BigInt. Solo la proporción geométrica normalizada utiliza Number.
- Si la suma no coincide con el total, no se dibujan barras y aparece un error explícito. Con todos los importes cero se presenta vacío.
- No se ajusta un saldo, no se registra dinero ni se convierte crédito en ingreso.

## Archivos de este incremento

Modificados en frontend:

- `frontend/src/app/reportes/reportes-nav.ts`
- `frontend/src/app/reportes/deudas.ts`, `deudas.html`, `deudas.css`
- `frontend/src/app/reportes/ingresos.ts`, `ingresos.html`, `ingresos.css`
- `frontend/src/app/reportes/movimientos.ts`, `movimientos.html`
- `frontend/src/app/reportes/body-secret.ts`, `body-secret.html`, `body-secret.css`
- `frontend/src/app/layout/layout.ts`, `layout.html`

Nuevos en frontend:

- `frontend/src/app/reportes/reportes-nav.css`
- `frontend/src/app/reportes/barras-reporte.ts`
- `frontend/src/app/reportes/barras-reporte.css`
- `frontend/src/app/reportes/barras-reporte.util.ts`

Herramientas modificadas:

- `dev/clientes-chrome.tests.mjs`
- `dev/deudas-chrome.mjs`
- `dev/ingresos-chrome.mjs`
- `dev/movimientos-chrome.mjs`
- `dev/body-secret-chrome.mjs`

Nuevos ensayos/documentación:

- `dev/reportes-visual-chrome.mjs`
- `dev/reportes-grafico.tests.mjs`
- `dev/UX-REPORTES-V1.md`

No se eliminaron ni trasladaron archivos. Se conservaron cambios preexistentes en otras pantallas. No hay cambios en servicios/modelos financieros, exportación, rutas, backend, migraciones, paquetes ni Docker.

## Verificación completada

Con Angular existente en 4200 y Chrome en Windows, secuencialmente:

```powershell
node --experimental-strip-types dev/reportes-grafico.tests.mjs
node dev/clientes-chrome.tests.mjs --deudas --capturar-reportes
node dev/clientes-chrome.tests.mjs --ingresos --csv --capturar-reportes
node dev/clientes-chrome.tests.mjs --movimientos --capturar-reportes
node dev/clientes-chrome.tests.mjs --body-secret --capturar-reportes
node --check dev/reportes-visual-chrome.mjs
node --check dev/deudas-chrome.mjs
node --check dev/ingresos-chrome.mjs
node --check dev/movimientos-chrome.mjs
node --check dev/body-secret-chrome.mjs
node --check dev/clientes-chrome.tests.mjs
git -c core.safecrlf=false diff --check
```

- **Compilación Angular de desarrollo: aprobada**, con componentes actualizados servidos en localhost. No equivale al build de producción.
- **Pruebas puras: 10/10 aprobadas**. Decimales exactos, cuatro tramos, cero individual/global, inconsistencia, negativo y exceso de decimales rechazados, importes por encima de Number seguro y ausencia de mutación. Node emitió una advertencia de detección del formato ESM del archivo TypeScript; no afectó el resultado y no se cambió package.json para silenciarla.
- **Deudas: OK, salida 0, 9,03 s final.** Totales globales y filtrados independientes de página, cuatro tramos, guías por cliente, orden/paginación, crédito separado, estados vacío/error, roles y teclado.
- **Ingresos/CSV: OK, salida 0, 6,57 s.** Totales de 25 eventos en más de una página sin sumar solamente filas visibles, períodos con/sin movimientos, reversión en fecha distinta, original revertido conservado, filtros, grupos, roles, CSV/descarga simulados y ausencia de serie inventada.
- **Movimientos: OK, salida 0, 6,30 s.** Cuatro tipos de ajuste, signos, registro Lima, filtro por guía, detalle por teclado, errores, roles y ausencia de escrituras.
- **Body Secret: OK, salida 0, 4,70 s final.** Cuatro empresas, una sin deuda, suma exacta, créditos independientes, enlaces individuales, refresco, configuración deshabilitada/inválida y roles.
- Etapas visuales a **1440, 1280, 1024, 768, 375 y 320 px**, sin desbordamiento de página, con una etiqueta monetaria, cuatro pestañas y selección activa. Se inspeccionaron imágenes de las cuatro secciones en escritorio, tablet y móvil.
- Interacción de barras: foco, detalle con importe/fecha, Escape, clic y comparación exacta de los importes de la alternativa textual con el indicador. Se capturó también el detalle activo en móvil.
- Comparación estática de los cuatro componentes anteriores: se mantienen métodos, controles, eventos y bindings financieros, descontando únicamente imports, estilos y los dos computed de presentación. Inicio, Clientes, Ficha, Guías y Cobranzas conservaron sus archivos respecto al inicio de este incremento.

Todos los ensayos de navegador usan los componentes reales de Angular con respuestas API ficticias interceptadas. No consultaron SQL ni validaron cuentas comerciales reales; no se añadieron fixtures a producción. Una expectativa del ensayo de Ingresos pasó de buscar el primer h3 a buscar el h3 directo del desglose, porque ahora existe un encabezado dentro del aviso de evolución no disponible; no se eliminó la comprobación del desglose por método.

## Evidencias finales

- Deudas: `.local/reportes-visual-1796162094015/`.
- Ingresos: `.local/reportes-visual-1796161271711/`.
- Movimientos: `.local/reportes-visual-1796161314928/`.
- Body Secret: `.local/reportes-visual-1796162108373/`.

Incluyen PNG y `resultado.json` por etapas. Los nombres `deudas-barras-interaccion-375.png` y `body-secret-resumen-interaccion-375.png` muestran detalle activo. La salida final del lanzador acredita además el flujo completo. Evidencias ignoradas por Git, con datos ficticios.

## Verificaciones pendientes y recursos

Runner Angular dirigido a Reportes/Layout: no iniciado por la protección previa, **804 MiB de RAM libres**, por debajo del mínimo operativo de 1000 MiB utilizado en la laptop. Build de producción: no iniciado, **487 MiB libres** en su control previo. No se presentan como aprobados ni como fallos de código. No se reiniciaron servicios, instalaron dependencias ni borraron archivos.

Con recursos suficientes, desde `frontend`, ejecutar secuencialmente:

```powershell
npm.cmd run build
npm.cmd test -- --include src/app/reportes/deudas.spec.ts --include src/app/reportes/ingresos.spec.ts --include src/app/reportes/movimientos.spec.ts --include src/app/reportes/body-secret.spec.ts --include src/app/layout/layout.spec.ts
```

Pendiente también la aprobación visual del PO y la autorización de un contrato diario si se desean líneas/áreas de ingresos. No se realizaron integraciones SQL. Body Secret sigue pendiente de conciliación contra las cuatro cuentas reales.

Revisión: `http://localhost:4200/app/reportes` y las pestañas Ingresos, Movimientos y Body Secret. No se cambiaron puertos ni configuración de acceso. Cambios sin staging, sin commit y sin push; main permanece intacta.
