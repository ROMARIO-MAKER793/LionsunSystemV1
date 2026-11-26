# Angular 03.3 — Gestión administrativa de clientes

Rama `feature/frontend-angular`. Se conservan los cambios pendientes de 03.1 y 03.2. No se modifican Java, SQL, Flyway, autenticación por sesión ni reglas financieras. Sin commit ni push.

## Contratos reales

| Operación | Método y ruta | Cuerpo | Respuesta y permisos |
|---|---|---|---|
| Alta | `POST /api/clientes` | `nombre`, `documento`, `telefono`, `direccion` | 201, `ReciboClienteResponse`; ADMINISTRADOR y VENDEDOR |
| Edición | `PUT /api/clientes/{id}` | Los cuatro datos generales, `version`, `motivo` | 200, mismo recibo; ADMINISTRADOR y VENDEDOR |
| Estado | `PATCH /api/clientes/{id}/estado` | `activo`, `version`, `motivo` | 200, mismo recibo; solo ADMINISTRADOR |

Las tres escrituras envían `Idempotency-Key`. El recibo contiene `contrato: 1`, `operacionId` y `cliente`. La ficha posterior consulta `GET /api/clientes/{id}` para leer el resultado actual, sin repetir la escritura si falla esa lectura.

Validaciones: nombre obligatorio de hasta 100 caracteres; documento y teléfono opcionales de hasta 20; dirección opcional de hasta 150. Motivo obligatorio en edición/estado, hasta 1000; versión no negativa obtenida de la lectura real. Opcionales vacíos se envían como null. Documento es texto: conserva ceros iniciales y admite caracteres no numéricos. No existe regla de DNI de ocho dígitos, formato de RUC ni unicidad por nombre/documento en el código y migraciones vigentes. No se inventa una detección de duplicados de negocio. Dos altas intencionales con claves diferentes pueden crear datos generales iguales.

El backend verifica permisos, control de versión, auditoría y atomicidad. No se envía actor arbitrario ni se añaden campos financieros. Un 409 puede ser versión desactualizada, conflicto de integridad/concurrencia o clave idempotente incompatible: la interfaz no lo atribuye automáticamente al documento.

## Formularios y navegación

- `/app/clientes/nuevo`: alta desde Nuevo cliente.
- `/app/clientes/{id}/editar`: edición con precarga completa y motivo. Sin modificaciones normalizadas no hay PUT; cambiar solo el motivo no genera una edición.
- `/app/clientes/{id}/estado`: motivo y confirmación expresa. Desactivar conserva historial; reactivar no modifica deuda ni crédito.
- LECTOR mantiene consulta. Las rutas de formulario y el servicio impiden sus escrituras; VENDEDOR puede crear/editar, pero no cambiar estado. Spring Security conserva la autoridad efectiva.
- Guardar bloquea doble envío. Mientras existe una solicitud en curso se impide salir por navegación Angular. Cancelar antes de enviar no escribe; un borrador solicita confirmación antes de descartarse.
- Un 409 mantiene el borrador y su versión original. Consultar datos actuales es un GET; recargar el formulario exige confirmación y prepara una operación nueva, sin sobrescribir silenciosamente los cambios del usuario.
- Después del recibo se navega a la ficha y se muestra confirmación. Al volver, el listado realiza su GET manteniendo filtros/página; un cliente puede quedar fuera de los filtros actuales.
- Se mantiene un único encabezado compacto y los controles se adaptan a celular.

## CSRF, cookies e idempotencia

El interceptor de autenticación existente no se modifica. Conserva sesión, cookies y manejo de 401. Se registra `clientesCsrfInterceptor` después de ese interceptor, limitado exactamente a las tres escrituras administrativas anteriores.

Antes de cada intento expreso, obtiene `/api/auth/csrf` por JSON y verifica su contrato. Sustituye la cabecera CSRF en la petición con el token recién recibido; no reutiliza el que pudo haber quedado en memoria del interceptor anterior. La cookie HttpOnly sigue gestionada por el navegador. No se leen cookies desde JavaScript ni se persisten tokens, credenciales o borradores.

Un error del preflight impide la escritura. Un 403 no provoca ningún reintento automático. Se distinguen los códigos vigentes `CSRF_INVALIDO` y `ACCESO_DENEGADO`; un rechazo CSRF permite un reintento manual con nueva obtención de token.

La clave UUID y una copia inmutable del cuerpo permanecen en memoria para un resultado incierto. Un reintento explícito conserva ambos y deja al backend resolver su replay. No se regenera una clave para repetir inadvertidamente una operación posiblemente confirmada. Un 400 permite corregir campos y preparar otra solicitud; un 409 requiere revisar el conflicto o reintentar expresamente el mismo envío. Cuerpos de error y valores privados no se reproducen en mensajes.

Logout, 401 y cierre desde otra pestaña cancelan lectura/preflight/escritura y eliminan el borrador, el cliente y la confirmación temporal. Un cierre forzado o recarga puede perder la clave local: se avisa antes de abandonar. Si hubo un resultado incierto, revisar la persistencia antes de preparar otra alta; cancelar no revierte cambios que el servidor haya confirmado. No se añade almacenamiento persistente para resolver ese caso.

## Verificación

Desde `frontend`:

```powershell
npm.cmd run build
npm.cmd test
```

Desde la raíz, con Angular en localhost:4200:

```powershell
node dev/clientes-chrome.tests.mjs
node dev/clientes-chrome.tests.mjs --gestion
```

Ambos ensayos usan respuestas HTTP interceptadas. El segundo simula alta, edición y dos cambios de estado únicamente en memoria del proceso de prueba. Ningún POST/PUT/PATCH del ensayo llega al backend. Las simulaciones no demuestran persistencia ni rechazo CSRF del servidor real.

Resultados finales del 26/11/2026:

- Compilación de producción aprobada en 23.907 s; 407.37 kB iniciales, sin errores TypeScript.
- Suite completa: 146 aprobadas, cero fallos y cero omitidas, en 24.55 s. Incluye las 35 pruebas nuevas de gestión y una nueva de menú móvil. Una ejecución previa sufrió una pausa anómala de unos 15 minutos en una prueba anterior; la repetición pasó sin cambiar límites ni aserciones.
- Chrome `--gestion`: aprobado en 1280, 375 y 320 px; cuatro escrituras simuladas (crear, editar, desactivar, reactivar), CSRF renovado por intento, lectura posterior, preservación de opcionales, listado actualizado, cancelación sin escritura, teclado y ausencia de almacenamiento persistente.
- Chrome reprodujo un evento close atrasado que ocultaba la navegación de un diálogo ya reabierto. Se corrigió únicamente la sincronización del menú: un close atrasado se ignora mientras el diálogo vuelve a estar abierto. Se conserva diseño y comportamiento de logout.
- `git diff --check` correcto. Sin cambios en Java, recursos del backend o archivos de autenticación existentes; la integración CSRF específica se registra en app.config.

## Archivos de este incremento

Nuevos:

- `frontend/src/app/clientes/cliente-formulario.ts`, `.html`, `.css`, `.spec.ts`.
- `frontend/src/app/clientes/cliente-escritura.model.ts`.
- `frontend/src/app/clientes/clientes-csrf.interceptor.ts`.
- `dev/ANGULAR-03.3.md`.

Modificados sobre el trabajo pendiente de 03.1/03.2:

- `clientes.service.ts`, `clientes.ts`, `clientes.html`, `ficha-cliente.ts`, `ficha-cliente.html`.
- `app.config.ts`, `app.routes.ts`, `layout.ts`, `layout.spec.ts`.
- `dev/clientes-chrome.tests.mjs`.

## Validación manual real en Chrome

No se ejecutaron escrituras reales desde las herramientas de este incremento. UX021-01 permanece sin modificaciones; la conciliación financiera B–F continúa pendiente.

1. Con ADMINISTRADOR, abrir Clientes → Nuevo cliente. Usar un nombre único claramente ficticio, por ejemplo `PRUEBA UX033 AAAAMMDD-HHMM`. No reutilizar clientes UX021-01.
2. Probar Cancelar antes de guardar: no debe aparecer ningún POST. Guardar un alta válida; en Network verificar GET CSRF → POST clientes 201 con clave idempotente → GET de la ficha. No copiar cabeceras, cookies ni tokens.
3. Recargar la ficha: confirmar datos e ID persistidos. Crear no registra guías, pagos o créditos.
4. Editar: comprobar precarga de todos los opcionales. Guardar sin cambios debe quedar deshabilitado. Corregir un dato y escribir motivo; verificar PUT 200 con versión/claves y lectura posterior. Volver al listado, limpiar filtros si fuera necesario y comprobar el resultado.
5. Administrador: desactivar con motivo y confirmación, verificar PATCH 200 y lectura posterior; comprobar que la ficha/historial siguen disponibles. Reactivar del mismo modo.
6. VENDEDOR: crear/editar disponibles, estado ausente y ruta de estado rechazada. LECTOR: acciones de escritura ausentes y formularios en consulta sin envío.
7. Para conflicto de versión, abrir el mismo cliente ficticio en dos pestañas, guardar una edición y enviar la otra. Comprobar 409 y conservación del borrador. Consultar datos actuales y recargar solo después de confirmar.
8. A 375/320 px, probar etiquetas, teclado, Guardar/Cancelar, confirmación y navegación. En desconexión, no preparar otra alta con clave nueva si se desconoce el resultado de la anterior.

No se debe modificar Spring Security, reducir protección CSRF ni ejecutar operaciones financieras para validar esta pantalla.
