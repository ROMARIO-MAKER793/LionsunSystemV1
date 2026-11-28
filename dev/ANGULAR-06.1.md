# Angular 06.1 — Reporte de deudas y antigüedad

Base: `54d1812f9191a78bd33a7d02dcd2b742e3fb53cf`, rama `feature/frontend-angular`, inicialmente limpia. Alcance exclusivamente frontend y pruebas HTTP simuladas. Sin commits ni push.

## Contratos y autorización verificados

- `GET /api/admin/reportes/deudores`: `clienteId` opcional positivo, `orden=ANTIGUEDAD|DEUDA`, `page` desde cero, `size` de 1 a 100. La pantalla solicita 20 registros. Sin cliente, consulta global; con cliente, totales completos del cliente filtrado. Un ID positivo inexistente devuelve un reporte vacío.
- `GET /api/admin/reportes/deudores/{clienteId}/guias`: `page`, `size`; cliente inexistente 404. Cliente existente sin deuda devuelve resumen y página vacía, conservando el crédito de ese cliente.
- Selección por nombre reutiliza `GET /api/clientes?nombre=…&page=…&size=20`, únicamente al buscar expresamente. No se recorre el directorio ni se consultan cuentas de cada fila.
- Configuración de seguridad vigente y `ReporteDeudoresServiceImpl`: ADMINISTRADOR y LECTOR. VENDEDOR no tiene enlace, formulario ni solicitudes a los reportes, incluso entrando directamente en la ruta. No se cambiaron permisos ni autenticación.
- La página es `contenido,page,size,totalElementos,totalPaginas,hasNext`, diferente de las páginas `content` de Clientes/Cobranzas.

El reporte global incluye `fechaConsulta`, `consultadoEn`, `zonaNegocio`, filtros, orden, totales y clientes paginados. Totales: cantidad de clientes deudores, deuda pendiente, cantidad de guías pendientes, crédito disponible **solo de los deudores incluidos** y cuatro tramos. No es el crédito global de todos los clientes.

Cada cliente incluye deuda, cantidad de guías, crédito independiente, estado activo/inactivo, entrega pendiente más antigua, días máximos y tramos. El DTO también contiene último pago real; no se presenta en este incremento para mantener el alcance de deuda y antigüedad.

Cada guía pendiente incluye ID, número físico como texto de seis dígitos, entrega, docenas opcionales, importe vigente, aplicado neto, saldo pendiente, días y tramo. La pantalla muestra importes, fecha, días y tramo del servidor y enlaces a fichas reales; no necesita consultar cada guía para completar las filas.

## Reglas preservadas

- Solo clientes con deuda positiva en el listado; activos e inactivos. Solo guías con saldo positivo en el detalle: las saldadas y anuladas no constituyen deuda pendiente. No desaparecen de sus fichas e historial.
- `ANTIGUEDAD`: entrega pendiente más antigua ascendente, deuda descendente e ID ascendente. `DEUDA`: deuda descendente e ID ascendente. Guías: entrega ascendente e ID ascendente. Angular conserva el orden recibido.
- Fecha actual calculada por backend con America/Lima. Antigüedad desde la entrega vigente, sin reiniciarla por pagos o correcciones monetarias. No se usa el reloj local para calcular días ni tramos.
- `DIAS_0_30`: 0–30 inclusive; `DIAS_31_60`: 31–60; `DIAS_61_90`: 61–90; `MAS_90`: desde 91 días. Se muestran los importes pendientes y cantidades recibidos en esos cuatro tramos.
- Importes JSON leídos con el analizador decimal exacto compartido, conservados como cadenas y formateados sin convertirlos a Number. Solo IDs, páginas, días y conteos enteros pasan a números seguros.
- No se suman páginas, no se restan créditos, no se recalculan obligaciones, aplicaciones, tramos ni saldos. No se presentan aplicaciones o créditos como ingresos.
- Totales y página de cada respuesta pertenecen a su consulta SNAPSHOT del backend. El detalle de un cliente es una consulta posterior independiente: no reemplaza automáticamente el resumen global anterior. Se ofrece Actualizar.
- Se cancelan solicitudes anteriores de reporte, guías y búsqueda. Cambiar el cliente/orden/página descarta el detalle previo. Cierre de sesión y destrucción de la ruta cancelan y limpian el estado en memoria. Sin almacenamiento persistente ni reintentos automáticos.
- Errores 400/401/403/404, desconexión, contrato inválido y 5xx con mensajes españoles. 401 utiliza el flujo existente de limpieza y acceso al login.

## Archivos

Creados:

- `frontend/src/app/reportes/deudas.model.ts`: contratos y lectura exacta/validación estructural.
- `frontend/src/app/reportes/deudas.service.ts`: dos GET autorizados.
- `frontend/src/app/reportes/deudas.ts`, `.html`, `.css`: filtros existentes, resumen, tramos, deudores y detalle paginado bajo demanda.
- `frontend/src/app/reportes/deudas.spec.ts`: 48 pruebas HTTP simuladas.
- `dev/deudas-chrome.mjs`: ensayo de reporte con respuestas fijas en memoria.
- Este informe.

Modificados: `app.routes.ts` (ruta diferida `/app/reportes`), `layout.html` y `layout.ts` (navegación/título), `inicio.spec.ts` (Reportes habilitado para LECTOR), `dev/clientes-chrome.tests.mjs` (modo exclusivo `--deudas`). Sin eliminaciones ni archivos backend modificados.

## Verificación

- `npm.cmd run build`: aprobado, 22,753 s; carga inicial 498,98 kB, reporte como módulo diferido de 20,10 kB. Presupuestos originales conservados.
- `npm.cmd test`: **617/617**, 17 archivos, 0 fallos, ejecución 53,46 s; compilación 29,097 s. Base 569 más 48 nuevas. Incluye Inicio, Clientes, Guías, Cobranzas, autenticación y layout.
- Primera ejecución dirigida: **48/48**; 9,85 s, compilación 24,942 s.
- Se precisaron después únicamente las fechas y resúmenes de los fixtures de los siete límites 0/30/31/60/61/90/91, para que sean coherentes con la fecha de entrega. Repetición dirigida final: **48/48 aprobadas**, 11,52 s de ejecución y 24,836 s de compilación. Sin cambios productivos posteriores a la compilación y suite completa.
- Chrome: `--deudas`, `--cobranzas`, `--registro-cobranzas`, `--credito-existente`, `--reversion-pagos`, `--gestion`, `--detalle-guias`, `--finanzas-guias`: **8 ensayos aprobados**, 1280/375/320 px, API totalmente interceptada, sin backend ni SQL. Reporte: teclado, selección por ID, totales que no cambian al paginar, filtros reales, guías sin N+1, crédito separado, roles, 403/503, reconsulta, menú móvil y logout.
- El primer ensayo nuevo falló porque comprobaba un tbody durante el estado de carga, cuando todavía no existe. Se corrigió la espera del DOM; se mantuvieron las comprobaciones y no se cambió código funcional por ese fallo. La repetición aprobó.
- Sintaxis Node y `git diff --check` aprobados; avisos de conversión LF/CRLF según configuración existente, sin errores de whitespace.
- No se ejecutaron pruebas Java/SQL, migraciones, lecturas de la base persistente ni pruebas de carga. Las reglas SQL se verificaron mediante inspección del repositorio y pruebas Java existentes, sin ejecutarlas. La validación real de 06.1 fue confirmada posteriormente por el Product Owner al solicitar Angular 06.2; no se atribuye esa validación a las pruebas simuladas.

## Validación manual de solo lectura en Chrome

1. Con el entorno ya disponible y saludable, entrar como ADMINISTRADOR o LECTOR y abrir **Reportes**, `/app/reportes`. No usar acciones de registro, corrección, aplicación o reversión.
2. Sin filtros, comprobar fecha en America/Lima, deuda vigente global, clientes y guías pendientes, crédito separado de los deudores y los cuatro tramos. El total de UX021-01 **no equivale al total de toda la base**.
3. Buscar por nombre un cliente ficticio de UX021-01, seleccionar su botón y revisar el filtro visible. Repetir A–F de uno en uno; no buscar un total financiero sumando páginas. Un cliente sin deuda puede no aparecer como deudor aunque conserve crédito. Abrir su ficha para contrastar si es necesario.
4. Pulsar **Ver guías pendientes**: contrastar número, entrega, importe vigente, aplicado neto, saldo, días y tramo con las fichas. Las edades dependen de la entrega actual y de la fecha de consulta del servidor. Revisar ambos órdenes, paginación disponible, Actualizar y Limpiar filtros.
5. Consultar los clientes PRUEBA UX052-A/B/C y PRUEBA UX054-REV. Referencias de las últimas validaciones del PO, siempre sujetas a movimientos posteriores:
   - 980010: importe corregido a S/ 50 y aplicación neta S/ 50; no debería figurar como pendiente.
   - 980011: anulada; no debería figurar como pendiente. Su historial sigue en Guías.
   - 980012: S/ 100 totalmente aplicado; no debería figurar como pendiente. Su crédito no se descuenta de otras deudas.
   - 980013: deuda S/ 10 después de aplicar explícitamente S/ 10; último crédito del cliente A S/ 20. Mostrar ambos separados.
   - 980014: tras reversión, deuda S/ 100, pago original REVERTIDO en Cobranzas e historial conservado. El reporte solo presenta la deuda vigente.
6. Probar 375/320 px: menú Reportes, búsqueda, botones, tablas desplazables dentro de su región y enlaces. Con teclado, usar Tab/Enter y verificar foco visible. Con VENDEDOR, no debe existir enlace ni ejecutarse reporte administrativo desde la ruta directa.
7. En Network, las consultas del reporte son GET a los contratos documentados. No realizar POST/PATCH/PUT/DELETE financieros. Ante nueva lentitud o indisponibilidad SQL, detener la prueba y comunicarla; no insistir, reiniciar ni ajustar recursos automáticamente.

## Limitaciones y pendientes

- Sin fecha de corte histórica, período ni filtro por tramo: no existen en estos contratos. No se inventan combinando consultas.
- Sin ingresos, reversiones como reporte, exportaciones ni nuevos gráficos. No se reconstruye un reporte para VENDEDOR.
- El crédito agregado corresponde exclusivamente a deudores del filtro; consultar un cliente sin deuda no convierte su crédito en parte de ese total.
- Estabilidad SQL 701/17803 y causa raíz continúan abiertas. El reinicio previo recuperó disponibilidad; no demuestra solución definitiva. Sin cambios de Docker/SQL/recursos ni consultas masivas en esta tarea.
- Conciliación B–F, casos límite financieros no validados manualmente y rediseño integral UX siguen pendientes.
- Angular 06.2 requiere su propio alcance y aprobación, inspección de contratos y pruebas. No se inició.

Fuentes: controller/DTO/service/repository de ReporteDeudores, ConfiguracionSeguridad, ReporteDeudoresTest e IT, InicioService, utilidades decimales y Clientes existentes, `RESULTADO_F6_D_DEUDORES_ANTIGUEDAD.md` (histórico: su restricción inicial solo ADMINISTRADOR fue ampliada posteriormente a LECTOR en el código vigente), documentación base del proyecto e informes previos de Angular.
