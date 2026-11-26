# Angular 04.1 — Consulta y búsqueda de guías

Rama `feature/frontend-angular`. Se conserva el trabajo pendiente de Clientes 03.1–03.3. Incremento exclusivamente de lectura, sin cambios en Java, SQL, Flyway, autenticación, permisos o reglas financieras. Sin commit ni push.

## Contratos reales inspeccionados

| Consulta | Endpoint GET | Contrato |
|---|---|---|
| Número exacto | `/api/guias?numero=000012` | Un `GuiaResponse`; seis dígitos obligatorios, como texto. Número inexistente: 404 |
| Guías del cliente | `/api/clientes/{clienteId}/guias?page=0&size=20` | `PaginaGuiasResponse`: content, page, size, hasNext. Backend admite size 1–100; pantalla utiliza 20 |
| Selección de cliente | `/api/clientes?nombre=texto&page=0&size=20` | Lista simple de ClienteResponse; nombre parcial literal, sin total ni hasNext |
| Identificación del cliente | `/api/clientes/{id}` | ClienteResponse; se utiliza el nombre real, nunca se deduce del ID |

También existe GET `/api/guias/{id}`, reservado como contrato disponible para un futuro detalle. No se crea una ruta de detalle Angular en este incremento.

Las cuatro consultas utilizadas están autorizadas para ADMINISTRADOR, VENDEDOR y LECTOR en HTTP y en los servicios. VENDEDOR no consume reportes administrativos. Se conserva Spring Security como autoridad efectiva.

No existe listado general de guías. GET `/api/guias` requiere numero: no puede usarse sin ese parámetro como colección. No hay filtros de estado, fecha ni orden elegible. El listado por cliente viene ordenado por fechaEntrega descendente e ID descendente; Angular conserva ese orden.

## Pantalla y consultas

- `/app/guias`, con enlace activo en escritorio y menú móvil para los tres roles.
- Por número: entrada textual de seis dígitos, preservando ceros iniciales. Un GET de guía y, si existe, un GET del cliente identificado. La consulta del nombre tiene carga/error independiente. Si falla, se muestra explícitamente el ID y no se inventa un nombre.
- Por cliente: búsqueda por nombre con paginación; no se consultan guías hasta seleccionar un cliente. Cada página de guías usa un solo GET y reutiliza el nombre de la selección, sin enriquecimiento por fila.
- Restaurar una búsqueda por cliente al volver utiliza dos GET constantes: cliente y página de guías. Actualizar renueva ambos. Cambiar de página consulta solo guías.
- Repetir una búsqueda idéntica no duplica la petición; Actualizar permite forzar una lectura. Se cancelan consultas y nombres anteriores al cambiar el criterio, limpiar, salir o cerrar sesión.
- Las preferencias aplicadas de búsqueda y página se recuerdan solo en memoria, sin resultados financieros. Volver vuelve a leer el backend. Una recarga completa no conserva esas preferencias.
- La tabla muestra número, cliente, fecha de entrega, importe vigente, saldo pendiente y estado. PEN con dos decimales, sin restas ni agregados financieros en Angular.
- fechaEntrega es LocalDate: se muestra dd/MM/yyyy sin transformarla desde un instante UTC, conservando el día del negocio en Lima.
- VIGENTE y ANULADA se muestran como Vigente y Anulada. Saldo cero no se convierte en un estado inventado Saldada.
- Guías son texto, sin botones o enlaces a detalles inexistentes. El enlace del cliente sí apunta a su ficha ya implementada.
- Hay carga, vacío, validación y errores por sección. 404 de número se presenta como ausencia de resultado; 403 como permiso insuficiente; 401 utiliza la limpieza/redirección existente. No se reproducen cuerpos de error.

## Límites y propuesta para completar consultas

La pantalla no enumera clientes para reunir todas sus guías. No hay consulta global, filtros globales ni totales globales. La paginación de guías respeta hasNext; la búsqueda de clientes usa la limitación conocida de lista simple, avanzando cuando la página tiene 20 elementos y permitiendo volver de una página vacía.

Un listado global requeriría aprobar un contrato paginado de backend, con cliente incluido en cada fila o una proyección conjunta que evite N+1. Los futuros filtros y ordenamientos deben definir sus parámetros y permisos expresamente. No se implementa ni se inventa ese endpoint aquí.

## Verificación

Desde frontend:

```powershell
npm.cmd run build
npm.cmd test
```

Desde la raíz, con Angular ya funcionando:

```powershell
node dev/clientes-chrome.tests.mjs --guias
```

Resultados ejecutados:

- Suite completa: 180 pruebas aprobadas, cero fallos y cero omitidas, en 43.91 s. Incluye 34 nuevas de Guías y las suites previas de autenticación, Inicio y Clientes. Se verifica también que un doble Actualizar por cliente no cancela ni duplica los GET en curso.
- Chrome aprobado en 1280, 375 y 320 px: ceros, fecha/PEN, ocho respuestas de guías simuladas, búsqueda por cliente, vacío 404, hasNext, ausencia de duplicados/N+1, regreso con consulta, menú móvil/teclado y ausencia de almacenamiento persistente.
- El ensayo intercepta TODA solicitud API. Fueron cero escrituras simuladas y no se accedió al backend ni a SQL. Sus ocho respuestas simuladas no constituyen validación del lote persistente.
- Sintaxis del snippet de validación real y `git diff --check` aprobados.
- Compilación final de producción aprobada en 31.774 s: 426.20 kB iniciales, sin errores TypeScript.

## Validación real de las ocho guías

No se dispuso de una sesión de usuario autenticada reutilizable por las herramientas. La comprobación real permanece pendiente de confirmación del propietario; no se imprimieron ni solicitaron credenciales en el chat.

Desde Chrome con sesión iniciada en `http://localhost:4200`, consultar en Guías cada número o ejecutar como Snippet (DevTools → Sources → Snippets) el archivo `dev/consultar-guias-ux021.js`. Este utiliza la sesión actual y hace únicamente GET: identidad, clientes acotados de UX021-01 y las ocho guías solicitadas. Imprime solo la tabla de datos ficticios recibidos y marca si el cliente coincide con el escenario. No hace login/logout, no lee cookies o tokens y no cambia datos.

| Número | Cliente del plan | Importe vigente esperado del plan | Saldo esperado del plan |
|---|---|---:|---:|
| 970001 | A | 100.00 | 100.00 |
| 970002 | B | 200.00 | 120.00 |
| 970003 | C | 150.00 | 0.00 |
| 970004 | D | 300.00 | 0.00 |
| 970005 | E | 120.00 | 0.00 |
| 970006 | F | 40.00 | 40.00 |
| 970007 | F | 60.00 | 60.00 |
| 970008 | F | 80.00 | 80.00 |

Esta matriz procede del generador original, no de consultas reales ejecutadas en este incremento. Contrastar fecha, importes y estado con el GET: no sobrescribir diferencias ni fabricar valores para hacerlos coincidir. No se vuelve a ejecutar el generador.

## Archivos de este incremento

Nuevos: `frontend/src/app/guias/guias.ts`, `guias.html`, `guias.css`, `guias.service.ts`, `guias.spec.ts`; `dev/consultar-guias-ux021.js`; este informe.

Modificados: `app.routes.ts`, `layout.ts`, `layout.html`, `inicio.spec.ts` (solo expectativas de navegación) y `dev/clientes-chrome.tests.mjs`. No se modifican el código productivo de Inicio ni los componentes/servicios de Clientes.

## Prueba manual y pendientes de 04.2

1. Abrir `/app/guias`: no debe emitirse un GET general de colección sin número.
2. Buscar número exacto y revisar Network: una consulta de guía y una de cliente. Probar ceros iniciales, número inválido y número inexistente.
3. Cambiar a Por cliente; buscar UX021-01, elegir cada cliente y revisar sus guías. No debe haber llamadas para todos los clientes ni una llamada de nombre por fila.
4. Probar Actualizar, Limpiar, paginación, navegar a la ficha de cliente y volver, 375/320 px, teclado y logout.
5. Revisar los escenarios reales anteriores sin editar ni anular guías.

04.2 queda sin implementar. Un futuro detalle puede partir de GET `/api/guias/{id}`, previa autorización de alcance y revisión de los movimientos disponibles. Creación, corrección, anulación, Cobranzas y Reportes quedan fuera.
