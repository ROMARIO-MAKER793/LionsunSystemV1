# Frontend Lionsun

## Rediseño visual V1

Tema compartido, layout, Inicio con cuatro KPI y ranking de deudores, iconografía SVG, tablas y formularios. Se conservan contratos HTTP, rutas y permisos. Informes por incremento:

- [Base visual y arranque](../dev/UX-VISUAL-01.md), [refinamiento de Inicio](../dev/UX-VISUAL-02.md) y [simplificación de Inicio](../dev/UX-VISUAL-03.md).
- [Clientes y Ficha](../dev/UX-CORRECCION-CLIENTES-FICHA.md), [encabezados](../dev/UX-ENCABEZADOS-CLIENTES-FICHA.md) y [Guías](../dev/UX-GUIAS-V1.md).
- [Cobranzas](../dev/UX-COBRANZAS-V1.md) y [Reportes con barras interactivas](../dev/UX-REPORTES-V1.md).

La compilación de desarrollo y los ensayos Chrome con API simulada están documentados. El build de producción y el runner unitario Angular de este conjunto de cambios continúan pendientes por falta de RAM; no se declara aprobada integración SQL. La evolución temporal de ingresos requiere una serie diaria completa del backend y sigue pendiente, sin gráficos calculados desde páginas parciales. No se añadieron dependencias.

Con recursos suficientes y el backend listo: `npm.cmd start` desde esta carpeta; abrir `http://localhost:4200/login`. El backend existente utiliza **8484** y el proxy Angular lo mantiene; no requiere cambios de variables para el tema. Las evidencias de los incrementos históricos que siguen no sustituyen la validación del nuevo diseño.

## Angular 02.2 — Rendimiento de Inicio

Diagnóstico por código y conteo con HttpTestingController: antes se emitía un GET a resumen, otro a deudores (`orden=DEUDA&page=0&size=5`) y otro a cobranzas en cada carga/cambio, incluidos clics repetidos sobre el rango activo. No había efectos reactivos que duplicasen automáticamente una misma acción; la redundancia demostrada era recargar deudores con parámetros idénticos, y reiniciar las tres peticiones al repetir la selección. Existían cancelación de peticiones anteriores y limpieza al destruir/cerrar sesión; no había reutilización temporal.

| Acción | Antes | Después |
| --- | ---: | ---: |
| Entrada a Inicio | 3 GET | 3 GET |
| Cambiar a otro rango, deudores vigente o en curso | 3 GET | 2 GET |
| Repetir rango activo en curso o vigente | 3 GET | 0 GET, salvo deudores vencido |
| Volver a un rango tras consultar otro | 3 GET | 2 GET, salvo deudores vencido |
| Actualizar explícitamente | No existía | 3 GET |
| Reintentar una sección fallida | Recargaba las 3 | Solo la sección fallida |

Reutilización limitada a las instantáneas del componente abierto: deudores tiene vigencia de 30 segundos desde recibir su respuesta; el mismo rango activo evita repetición durante la petición y durante 15 segundos desde iniciarla. No hay un mapa de períodos anteriores ni caché compartida entre pantallas/usuarios. Al volver a un rango después de otro se consultan otra vez sus flujos. La caducidad se comprueba al interactuar; no hay polling ni promesa de actualización automática mientras la pantalla queda inactiva.

Las suscripciones son independientes por sección. Cambiar fechas cancela resumen/cobranzas anteriores, pero conserva deudores en curso y su resultado vigente. Las respuestas canceladas no sustituyen el rango nuevo. El botón Actualizar fuerza las tres consultas. Reintentar conserva las secciones correctas. Cerrar sesión cancela y borra datos; destruir la pantalla elimina su estado reutilizable. No se usa localStorage/sessionStorage ni se modifica autenticación.

Las futuras escrituras comerciales deben llamar a `InicioService.invalidarDatos()` después de confirmar éxito (incluidos pagos, reversiones, correcciones y cambios relevantes de clientes). Si Inicio está abierto, esto fuerza las tres consultas; si no está abierto, no queda caché que invalidar. No se implementaron escrituras ni otros módulos.

Verificación: `npm.cmd run build` aprobado en 20,210 s; bundle inicial 339,07 kB. `npm.cmd test`: 53 pruebas aprobadas, 0 fallidas/omitidas, Vitest 17,63 s más compilación 15,108 s. Se cubren conteos, repetición, cambios rápidos, respuesta antigua cancelada, sección lenta independiente, TTL, actualización, invalidación, logout, destrucción, otro usuario y reintento parcial.

Observación local de infraestructura: SQL Server `healthy`, sin nuevos 701/17803 en los diez minutos de logs revisados, límite 3 GiB/2 CPU; `docker stats` mostró 1,166 GiB y CPU 53,98% en esa muestra. La lectura de sesiones en LionsunSystemV1_Dev mostró diez conexiones del backend en sleeping, sin solicitudes activas/esperas en ese instante. Esto no demuestra ausencia de esperas durante la navegación ni certifica estabilidad prolongada.

Inspección backend sin cambios: resumen usa una consulta nativa agregada; deudores ejecuta totales y página mediante dos consultas con CTE; cobranzas ejecuta totales y página de movimientos. No se observó N+1 por fila en estos recorridos. Las bases agregadas se repiten entre totales/página, pero no hay medición que justifique cambiar SQL, índices o aislamiento. HTTP Basic implica trabajo de autenticación por petición; su coste no se cuantificó aquí.

**Límite de la evidencia:** se verificó reducción de solicitudes, no reducción de segundos en navegador. No se dispuso de credenciales HTTP almacenadas ni herramienta de navegador para medir respuestas autenticadas, proxy y render real. El tiempo de unos tres segundos procede del reporte del PO. No se puede ordenar los tres endpoints por coste ni atribuir esa demora exclusivamente a Angular. Los tiempos de build/tests no son tiempos de respuesta de Inicio.

### Cómo comparar en Chrome

1. Entrar con ADMINISTRADOR o LECTOR. En Network filtrar `reportes`, limpiar la lista y activar Preserve log. No compartir HAR con credenciales, tokens o cookies.
2. Al entrar debe haber tres GET. Recorrer Hoy → Ayer → 7 días → Hoy en menos de 30 s: cada cambio debe emitir resumen/cobranzas, sin otra solicitud a deudores. Los GET de autenticación se contabilizan por separado.
3. Repetir el botón activo mientras carga o dentro de 15 s: no debe emitir nuevos GET del período. Un rango visitado anteriormente, pero distinto al activo, sí vuelve a consultar resumen/cobranzas.
4. Tras más de 30 s desde la respuesta de deudores, cambiar rango: deben consultarse las tres secciones. Pulsar Actualizar: debe forzar las tres sin esperar el TTL.
5. Cambiar rápidamente filtros: los períodos viejos aparecerán cancelados; deudores en curso debe continuar. Verificar que las tarjetas finales correspondan al último rango. La cancelación HTTP no garantiza que SQL Server abandone instantáneamente un trabajo ya iniciado.
6. Registrar por ruta estado, Duration y Timing/Waiting (TTFB), sin copiar cabeceras ni respuestas. Para comparar proxy/API hay que usar el mismo usuario, parámetros y condiciones; Duration del proxy incluye backend y transporte, no se debe restar una muestra aislada para atribuir un coste exacto al proxy.
7. En Performance grabar los cambios y separar espera de red, scripting, layout y paint. Las pruebas jsdom no miden renderizado de Chrome. Para evaluar antes/después en segundos aún se necesitan esas capturas.
8. Probar logout y reingreso con otro usuario: deben obtenerse tres respuestas nuevas. Ante fallo parcial, Reintentar debe pedir únicamente las secciones fallidas.

No se modificaron backend, SQL, roles, importes, filtros, paleta ni distribución. Se añadió únicamente Actualizar a la fila de filtros para refresco explícito. No se volvió a cargar UX021-01. Sin commit/push ni inicio de Angular 03.

## Ejecución local

Desde `frontend`, con la versión de Node admitida en `package.json` y dependencias instaladas:

```text
npm.cmd start
npm.cmd run build
npm.cmd test
```

Abrir `http://localhost:4200`. El proxy existente dirige `/api/**` a `http://localhost:8484`.
Desde SEC-PERF-02, la recarga restaura identidad con `/api/auth/me` y renueva CSRF mientras la sesión del servidor siga vigente. No se conservan contraseñas ni Authorization en Angular.
Se reutilizan AutenticacionService, interceptor y guard, adaptados a cookie de sesión HttpOnly. Cerrar sesión cancela consultas, borra datos financieros temporales y ejecuta `/api/auth/logout`; si la red falla, se informa que el cierre del servidor no está confirmado.

## Estructura y permisos

`layout/` contiene marca provisional, menú lateral de escritorio con identidad/rol/logout en su parte inferior y un panel móvil superpuesto mediante `dialog`. La barra móvil muestra Lionsun y Menú; no hay encabezado secundario con identidad repetida. El título Inicio se conserva visible en escritorio y accesible para lectores de pantalla en móvil. Se mantiene el outlet protegido `/app`.
`inicio/` contiene el panel, las proyecciones de DTO y los filtros con fechas inclusivas de America/Lima.
Los controles principales son Hoy, Ayer, 7 días, Este mes y Fechas, con desplazamiento horizontal en móvil y `aria-pressed` para la selección. Fechas abre el rango y solo consulta al aplicar. Las explicaciones financieras completas se conservan en Información de los indicadores, desplegable bajo las tarjetas.
La pantalla anterior de bienvenida se sustituye por Inicio; no hay implementaciones paralelas.

- ADMINISTRADOR: panel financiero; Clientes, Guías, Cobranzas y Reportes deshabilitados y señalados como pendientes.
- LECTOR: panel financiero y Reportes pendiente; sin acciones de escritura.
- VENDEDOR: accesos pendientes a Clientes, Guías y Cobranzas; no solicita reportes administrativos.

InicioService comprueba credenciales y rol antes de emitir consultas. Esto es una protección del cliente; la autorización efectiva permanece en Spring Security y los servicios del backend.
No se modifica backend, contratos, seguridad, dependencias ni persistencia.

## Contratos utilizados

Todas las consultas son GET, con cookie de sesión mediante el interceptor existente:

| Endpoint | Parámetros | Uso |
| --- | --- | --- |
| `/api/admin/reportes/resumen` | `desde`, `hasta` | Cuatro tarjetas F6-A |
| `/api/admin/reportes/deudores` | `orden=DEUDA&page=0&size=5` | Tramos globales de antigüedad y hasta cinco mayores deudores actuales |
| `/api/admin/reportes/cobranzas` | `desde`, `hasta`, `page=0&size=5` | Cinco últimos movimientos del período, incluidos ingresos y reversiones |

Autenticación conserva `/api/auth/me` y `/api/auth/csrf`.

Ventas muestra `ventasPorEntrega.importeVigenteActual`: guías por fecha de entrega del período, con correcciones y anulaciones acumuladas, incluso posteriores. No representa lo conocido históricamente en ese período.
Cobranzas muestra `cobranzasPeriodo.neto`, que puede ser negativo. Deuda y clientes deudores usan `saldosActuales`; no dependen del rango.
El frontend formatea importes PEN recibidos; no recalcula saldos ni suma páginas.
Los endpoints son consultas independientes: sus instantes de consulta pueden diferir si hay escrituras concurrentes.

## Límites y diferencias visuales

No se encontraron los cinco prototipos HTML en este checkout; no se certifica equivalencia visual con ellos. Se siguen la paleta, cabecera única compacta, tarjetas iguales y navegación solicitadas.
Antigüedad se presenta en un desglose legible por tramos. Pagos incluye explícitamente las reversiones y el estado actual del pago, conforme al contrato real; no se presenta una página parcial como historial completo.
No se implementa evolución de ventas/cobranzas: los contratos de agrupación de ventas permiten VENDEDOR/CLIENTE y los de cobranzas METODO/COBRADOR. No hay serie temporal; no se inventan datos ni se generan múltiples consultas diarias para simularla.
Clientes, Guías, Cobranzas y Reportes no tienen pantallas ficticias ni rutas nuevas.

## Verificación manual pendiente

1. Disponer del backend aprobado en 8484 y usuarios activos de cada rol. Iniciar Angular con `npm.cmd start`.
2. Entrar como ADMINISTRADOR y LECTOR. Comparar las cuatro tarjetas con F6-A para Hoy, Ayer, 7 días, Este mes y un rango personalizado. Revisar días cercanos a medianoche de Lima.
3. Confirmar que deuda/clientes deudores representan saldos actuales aunque cambie el período. Revisar tramos, mayores deudores, pagos y reversiones contra sus respuestas HTTP.
4. Entrar como VENDEDOR. En Network, comprobar ausencia de solicitudes a `/api/admin/reportes/`; verificar accesos pendientes sin navegación ficticia.
5. Reducir el ancho de ventana a celular, abrir/cerrar Menú, navegar con teclado y comprobar legibilidad, foco y Cerrar sesión visible.
6. Probar rango invertido, período vacío, backend desconectado y Reintentar. En un entorno de prueba, verificar 401/403/503: errores seguros, sin importes ficticios ni cuerpos internos del servidor.
7. Cerrar sesión durante una consulta; comprobar cancelación y retorno al login. Recargar `/app` y comprobar protección sin credenciales.

Las pruebas automatizadas usan Angular TestBed, RouterTestingHarness, Vitest/jsdom y HttpTestingController: no equivalen a una revisión visual en navegador ni a una integración SQL Server.

## Resultado histórico de Angular 02 — 25 de noviembre de 2026

- `npm.cmd run build`: aprobado; 27,644 s, bundle inicial 333,66 kB (transferencia estimada 88,31 kB).
- `npm.cmd test`: 44 pruebas aprobadas, 0 fallidas, 0 omitidas, en tres archivos; ejecución Vitest 20,07 s, compilación de pruebas 22,33 s.
- Cobertura dirigida: navegación protegida, menú móvil, logout, tres roles, ausencia de peticiones administrativas para VENDEDOR, Basic/CSRF existente, errores 0/400/401/403/500/503, reintento, cancelación, fechas de Lima, rangos inválidos, ceros confirmados, errores parciales y reversiones.
- `git diff --check`: sin errores de espacios; avisos de conversión LF/CRLF de Git.
- Integración real omitida: no se detectó listener en el puerto 8484 del proxy. No se inició backend ni se accedió a bases persistentes.
- Revisión visual/navegador no ejecutada. Pendiente contrastar los prototipos HTML, ausentes en el checkout.
- Rama `feature/frontend-angular`; cambios sin commit ni push. Sin cambios en backend o dependencias.

## Resultado de Angular 02.1 — 25 de noviembre de 2026

- Compilación aprobada: 21,226 s; bundle inicial 337,72 kB, transferencia estimada 89,83 kB.
- 48 pruebas Angular aprobadas, 0 fallidas y 0 omitidas, en 4 archivos; Vitest 14,82 s más compilación de pruebas 15,502 s.
- Se verifican botones de período, rango personalizado, navegación, rol vendedor sin peticiones administrativas, ubicación de identidad, apertura/cierre del panel, recuperación de foco y sincronización de cierre nativo. jsdom simula showModal/close: no verifica el focus trap real ni la disposición visual de Chrome.
- 31 validaciones del generador aprobadas sin red/base. Se ejecutaron plan/validar, sin carga. Procedimiento, importes y barreras en [dev/DATOS_INICIO.md](../dev/DATOS_INICIO.md).
- El backend local y el contenedor sí fueron detectados en esta revisión. La acreditación SQL de la base efectiva no pasó: timeout ODBC de login/prelogin. No hubo carga, reinicio ni cambio de timeouts. Pendiente recuperar conectividad y ejecutar comprobar antes de cualquier carga.
- No se encontraron mockups HTML adicionales; pendiente comparación visual exacta. No se añadió gráfica temporal ni otras secciones.
- Revisión real en navegador no ejecutada: no había herramienta de automatización de navegador disponible. El comportamiento modal y los tamaños deben verificarse en Chrome.

### Validación en Chrome

1. Abrir `http://localhost:4200` con los servicios locales activos; iniciar sesión como administrador y comprobar título Inicio, identidad al pie del lateral y cuatro tarjetas.
2. Pulsar Hoy, Ayer, 7 días y Este mes. Revisar selección, rango aplicado y parámetros `desde`/`hasta` en Network. Pulsar Fechas: no debe solicitar datos hasta Aplicar rango; probar fechas invertidas y verificar que los datos anteriores siguen asociados al período aplicado.
3. Abrir Información de los indicadores y comprobar que conserva la distinción entre fecha de entrega, importe vigente y saldos actuales.
4. En DevTools, usar 320, 375 y 760 píxeles de ancho. Desplazar horizontalmente los botones de período; el documento completo no debe desbordarse horizontalmente.
5. Abrir Menú: el contenido debe conservar su posición. Usar Tab/Shift+Tab dentro del diálogo, Escape y Cerrar menú; verificar retorno del foco al botón Menú y que el contenido vuelve a estar disponible. Repetir abrir/cerrar y comprobar scroll del panel en una ventana de poca altura.
6. Dentro del menú móvil, verificar nombre, rol y Cerrar sesión. Salir y volver a entrar como LECTOR y VENDEDOR. Para vendedor, comprobar cero solicitudes administrativas en Network y opciones operativas pendientes sin rutas ficticias.
7. Probar desconexión/reintento y período vacío. La preparación del plan no aporta datos al panel: solo tras una carga explícita aprobada podrán comprobarse los importes descritos en la guía de datos.
