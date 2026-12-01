# UX-VISUAL-03 — Simplificación definitiva de Inicio

01/12/2026. Rama: `feature/frontend-angular`. Sin commit ni push. Se conservan los cambios visuales previos del árbol de trabajo.

## Resultado

Inicio conserva encabezado, sidebar, cuatro KPI, filtros, Actualizar y banner compacto. Los bloques independientes de antigüedad y movimientos se sustituyen por una sola tarjeta de ancho completo: **Clientes con mayor deuda**.

Se muestra el ranking del endpoint existente `/api/admin/reportes/deudores?orden=DEUDA&page=0&size=5`, sin ejemplos ni importes fijos en la aplicación. El orden del backend es deuda descendente e ID ascendente para empates; no se recalcula ni reordena en Angular. Cada fila tiene SVG de cliente, nombre completo, deuda en PEN y enlace a la ficha existente `/app/clientes/:id`. La lista se adapta a móvil sin elipsis ni desplazamiento horizontal.

Se conservan estados de carga, lista vacía, error, reintento y controles por rol. Un error de consulta no se presenta como ausencia de deudores ni como deuda cero. ADMINISTRADOR y LECTOR siguen teniendo el resumen financiero; VENDEDOR mantiene la vista operativa.

## Último pago: evidencia y representación

El contrato ya incluye `ultimoPagoReal`:

- `src/main/java/com/lionsun/operaciones/dto/ReporteDeudoresResponse.java`: `UltimoPagoReal(fechaPago, cantidadPagosEnFecha, cantidadRevertidosEnFecha)`.
- `src/main/java/com/lionsun/operaciones/repository/ReporteDeudoresRepository.java`: CTE `fechasPago` calcula `MAX(p.fecha_pago)` desde `pago` y `cobranza`; CTE `ultimos` cuenta pagos y reversiones de esa fecha. No usa la fecha de una aplicación de pago o crédito.
- `src/main/java/com/lionsun/operaciones/service/impl/ReporteDeudoresServiceImpl.java`: comprueba fecha y coherencia de los contadores.

Se añade únicamente la proyección de esos campos a la interfaz TypeScript de Inicio. No se cambia ningún DTO, endpoint o consulta backend ni se añaden peticiones por cliente.

- Objeto presente: **Último pago registrado: dd/MM/yyyy**, con fecha efectiva del pago y formato de fecha civil UTC, sin desplazamiento al día anterior.
- Reversiones en esa fecha: se muestran sus cantidades. El contrato también incluye pagos posteriormente revertidos; la fecha no se anuncia como ingreso vigente o no revertido.
- `null`: **Sin pagos registrados**.
- Campo ausente: se omite el dato. No se interpreta desconocido como ausencia de pagos.

Las rutas de ficha y sus GET ya admiten ADMINISTRADOR y LECTOR en `ConfiguracionSeguridad`, `ClienteServiceImpl` y el frontend. Se reutilizan, sin ampliar permisos ni acciones de escritura.

## Consultas y reglas preservadas

El resumen de los cuatro KPI se mantiene sin cambios, incluidas las cobranzas netas del período. La lista de movimientos no era su fuente de datos.

Al desaparecer ese bloque, Inicio deja de solicitar su lista de movimientos. Se mantienen los métodos de servicio y los endpoints existentes; otras pantallas no se modifican. Inicio pasa de tres a dos GET iniciales, uno por cambio de período con ranking vigente y dos al pulsar Actualizar. Se conservan las vigencias de 15 s para el resumen y 30 s para deudores, cancelación, invalidación y aislamiento por sesión. La deuda del ranking continúa siendo actual, independiente del período seleccionado.

Sin cambios en cálculos, reglas financieras, seguridad, contratos HTTP, transacciones, entidades o migraciones. Sin gráficos, nuevas tarjetas ni funcionalidades de V2.

## Archivos de esta iteración

Modificados:

1. `frontend/src/app/inicio/inicio.html` — tarjeta única, estados, enlaces y metadatos del pago.
2. `frontend/src/app/inicio/inicio.css` — filas responsive, nombres completos y contraste.
3. `frontend/src/app/inicio/inicio.ts` — retirada de la suscripción de movimientos que ya no se representa.
4. `frontend/src/app/inicio/inicio.service.ts` — proyección del `ultimoPagoReal` existente, sin cambiar la petición del ranking.
5. `frontend/src/app/inicio/inicio.spec.ts` — expectativas actualizadas y casos de ranking para ADMINISTRADOR y LECTOR; fechas reproducibles.
6. `dev/inicio-visual-chrome.mjs` — ensayo del ranking y dos consultas iniciales.

Nuevo: `dev/UX-VISUAL-03.md`.

No se eliminaron ni trasladaron archivos. Las herramientas y evidencias temporales bajo `.local/` permanecen ignoradas por Git.

## Verificaciones

- **Desarrollo Angular y navegador: aprobados.** El servidor existente sirvió y renderizó el código actualizado. Chrome con perfil aislado y todas las llamadas `/api/` interceptadas pasó en 1280, 1024, 768, 375 y 320 px.
- Ensayo: cinco clientes ficticios, ancho completo, nombre largo, enlaces correctos, importes de los cuatro KPI, último pago con fecha, ausencia confirmada, campo desconocido y reversiones. Sin bloques antiguos ni desbordamiento horizontal. También se comprueban lista vacía, error del ranking sin perder los KPI, error de resumen, períodos, Actualizar, foco de teclado, cierre del menú con Escape y VENDEDOR sin reportes.
- Resultado final del ensayo: `OK`, salida de proceso 0. Se confirmó que no quedaron procesos Chrome propios. Las capturas contienen exclusivamente datos ficticios: `.local/inicio-visual-1796143162893/` (`inicio-*.png`, `ranking-*.png`, `resultado.json`). No son evidencia de conciliación de datos reales.
- Sintaxis de los cinco archivos Angular cambiados: correcta mediante TypeScript, `parseTemplate` y PostCSS; sintaxis del ensayo y `git diff --check`: correctos.
- **Build de producción: no iniciado.** Un control previo impidió lanzarlo al detectar 654 MiB libres, por debajo de su umbral de 1.000 MiB. No es un fallo de compilación ni un build aprobado.
- **Suite unitaria Angular: no ejecutada.** Las nuevas expectativas no se presentan como aprobadas por el runner. La revisión de sintaxis no sustituye esa ejecución.

Las pruebas unitarias conservan verificaciones de cuatro KPI, cantidades negativas, errores, roles, cancelación, reutilización y aislamiento; añaden cinco filas, enlaces y distinción de ausencia/desconocimiento/reversión. Se fija únicamente Date en una fecha de prueba distinta del primer día del mes para que Hoy y Este mes no coincidan accidentalmente; los temporizadores asíncronos siguen siendo reales.

## Recursos y pausa autorizada

El PO autorizó pausar temporalmente backend y SQL para intentar completar build y pruebas. Se verificaron el proceso backend del proyecto, la etiqueta del contenedor `lionsun-dev-sqlserver` y el volumen protegido `lionsun_dev_sqlserver_data` antes de detenerlos.

La pausa no liberó el margen esperado: se midieron 628 MiB y después 470–468 MiB libres. No se inició la compilación pesada, no se modificaron ajustes Docker/WSL y no se cerraron procesos personales. Se procedió a restablecer los servicios. No se ejecutaron migraciones, pruebas SQL ni escrituras financieras.

Servicios restablecidos: el SQL existente volvió a `healthy`, conservando su volumen; `dev/local.ps1 backend` inició Spring Boot en 8484 en 47,518 s. Se confirmaron HTTP 200 en `http://localhost:4200/login`, `http://localhost:8484/api/auth/csrf` y `http://localhost:4200/api/auth/csrf`. Se reutilizó el Angular ya activo. Es necesario volver a iniciar sesión tras el reinicio del backend. Esta evidencia no certifica estabilidad prolongada ni resuelve la causa del incidente 701.

El control temporal de memoria, el registro de pausa y el log del backend se guardaron únicamente bajo `.local/`, fuera del incremento versionable. No se cambiaron límites o configuración de los servicios.

## Pendientes para pruebas locales integrales

Con memoria suficiente, desde `frontend`, ejecutar por separado:

```powershell
npm.cmd run build
npm.cmd test -- --include src/app/inicio/inicio.spec.ts --include src/app/layout/layout.spec.ts
```

Para repetir el ensayo visual en Windows con Chrome instalado y Angular en 4200, desde la raíz:

```powershell
node dev/inicio-visual-chrome.mjs
```

Revisar luego con el PO el ranking servido por sus registros reales. El ensayo simulado demuestra presentación y comportamiento de UI; no certifica los saldos reales ni constituye aceptación de integración SQL. Los gráficos comparativos y la antigüedad visual se reservan para incrementos futuros.
