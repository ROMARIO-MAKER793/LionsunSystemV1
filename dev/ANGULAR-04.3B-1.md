# Angular 04.3B-1 — Corrección básica de guías

27/11/2026. Rama `feature/frontend-angular`, base `7b3a90936005069d0eaac0c2131cfbcb2b188959`, árbol inicial limpio. Solo frontend, pruebas simuladas y documentación. Sin cambios backend, Flyway, SQL, autenticación o reglas financieras. Sin commit/push.

## Contrato verificado

`PATCH /api/guias/{id}`, HTTP **200**, sesión HTTP, CSRF y `Idempotency-Key` obligatorios. Se inspeccionaron GuiaController, CorregirGuiaBasicaRequest, GuiaServiceImpl.corregir, ConfiguracionSeguridad, EjecutorOperacion, DTO de recibo y pruebas existentes.

Request: `version` (Long no negativo), `motivo` obligatorio hasta 1000 caracteres y al menos un campo editable presente. Solo se envían los campos distintos de la lectura base:

| Campo | Semántica |
|---|---|
| cantidadDocenas | Entero positivo hasta 2147483647; ausencia conserva; nunca null |
| fechaEntrega | LocalDate válida, no futura según America/Lima; ausencia conserva; nunca null |
| observaciones | Hasta 1000 caracteres; ausencia conserva; null limpia |

No se envían cliente, número físico, vendedor, importe, estado, actor o instantes técnicos. El servicio Angular proyecta expresamente los campos permitidos. Modificar solo motivo, o devolver los datos a sus valores iniciales, no envía PATCH. Vaciar fecha/docenas existentes es inválido. Docenas e importe siguen siendo independientes.

Respuesta: `ReciboGuiaResponse {version:1, operacionId, guia}`. La versión contractual 1 no es `guia.version`. Se exige HTTP 200, operación válida, guía correspondiente, versión posterior a la enviada y valores editables compatibles con el intento. Un recibo inesperado se trata como resultado incierto.

## Permisos y antecedentes

ADMINISTRADOR puede intentar corregir guías vigentes de cualquier vendedor. VENDEDOR solo las propias. Guías anuladas y LECTOR no ofrecen formulario/acción; el servicio Angular también impide esos envíos. La autorización efectiva continúa en Spring Security y GuiaServiceImpl.

El backend rechaza **cualquier aplicación histórica**, incluso totalmente compensada/revertida, para ambos roles en esta corrección básica. El DTO de guía no incluye ese indicador. No se reconstruye mediante saldo ni cobranzas paginadas; se explica la restricción y se conserva el rechazo del servidor. Un 409 también puede representar versión, idempotencia u otra regla: no se le atribuye una causa única.

## Interfaz y recuperación

Desde el detalle, Corregir datos abre `/app/guias/:id/corregir`. Se obtiene un GET actualizado, se precargan los tres campos y se exige motivo y confirmación. Guardar bloquea doble envío y navegación en curso; Cancelar no escribe y confirma el descarte de un borrador.

El interceptor de Guías renueva el token JSON antes de cada PATCH básico explícito. Su selección exacta de ruta no habilita correcciones monetarias ni anulaciones. Conserva cookies HttpOnly e interceptor de sesión existente. No lee cookies desde JavaScript ni usa Authorization.

Cuerpo, versión base y clave UUID quedan inmovilizados en memoria. No se repite PATCH automáticamente. Desconexión, 5xx o recibo incompatible conservan el intento. Consultar guía actual sin reenviar hace únicamente GET y presenta datos separados del borrador; encontrar valores coincidentes no confirma la operación. Reintentar el mismo envío conserva cuerpo/clave y obtiene otro token. Un 403 CSRF permite ese reintento expreso; un rechazo de permisos no lo ofrece.

Tras 409 se conserva borrador/versión original. Recargar formulario con los datos consultados exige confirmación de descarte, reinicia el motivo y prepara un intento nuevo con otra clave. La advertencia explica que una lectura no descarta una petición aún en proceso. No se sobrescriben cambios silenciosamente.

Después de un recibo válido se navega al detalle, que consulta otra vez la guía y sus secciones. Un replay puede devolver una versión histórica inferior a la actual: no se sustituye el GET por el snapshot del recibo. Un fallo de lectura posterior no reenvía PATCH.

Logout, 401 y aviso de cierre de otra pestaña cancelan peticiones y limpian guía, comparación, borrador y clave. Recarga forzada/cierre de pestaña pierde la clave local; se advierte antes de salir. No existe persistencia de borradores ni resultados financieros.

## Archivos

Nuevos:

- `frontend/src/app/guias/guia-correccion.ts`, `.html`, `.css`, `.spec.ts`.
- `frontend/src/app/guias/correccion-guia.model.ts`.
- Este informe.

Modificados:

- `guias.service.ts`: permiso conocido, PATCH y validación de recibo.
- `guias-csrf.interceptor.ts`: renovación específica del PATCH básico.
- `guia-detalle.ts` / `.html`: acción según rol/propiedad/estado conocidos.
- `app.routes.ts` y `layout/layout.ts`: ruta, guarda de salida y título.
- `dev/clientes-chrome.tests.mjs`: modo `--correccion-guias`, íntegramente simulado.

Sin archivos trasladados/eliminados. Sin cambios en fuentes de Clientes, Inicio, autenticación, Java o recursos backend.

## Verificación reproducible

Desde frontend:

```powershell
npm.cmd run build
npm.cmd test
```

Con una sola instancia Angular en localhost:4200, desde la raíz:

```powershell
node dev/clientes-chrome.tests.mjs --correccion-guias
node dev/clientes-chrome.tests.mjs --gestion
node dev/clientes-chrome.tests.mjs --detalle-guias
node dev/clientes-chrome.tests.mjs --registro-guias
node --check dev/clientes-chrome.tests.mjs
git diff --check
```

Todos los ensayos Chrome interceptan cada `/api/` con fixtures; no requieren backend/SQL ni acreditan por sí solos las reglas internas del servidor. El ensayo nuevo usa una guía exclusiva en memoria, dos correcciones efectivas simuladas y cinco PATCH: respuesta perdida, replay, 409, 403 CSRF y reintento expreso. Cubre 1280/375/320 px, precarga, ausencia/null, cancelar, roles, menú móvil/Escape/foco, GET posterior, logout y ausencia de almacenamiento.

Incidencias de preparación: se corrigió una anotación de tipo en el helper de pruebas antes de ejecutar Vitest. El primer servidor Angular falló por permisos del sandbox; se cerró y se inició fuera de esa restricción. Chrome se sincroniza con el documento nuevo tras Page.reload para evitar consultar el DOM anterior. No se ampliaron timeouts ni se debilitaron aserciones.

Los resultados finales y duraciones figuran al cierre de este documento.

## Validación real separada — exclusivamente Product Owner

Esta sección prepara un ensayo futuro; **no autoriza ni ejecuta escrituras automáticas**.

1. Revisar `.\dev\local.ps1 estado` y puertos antes de iniciar servicios. Usar SQL saludable existente; iniciar backend y Angular solo si no están activos. No ejecutar generador, migraciones o bootstrap.
2. Autorizar expresamente la creación de una guía ficticia para este ensayo, en un cliente ficticio activo ajeno a UX021-01. Usar un número físico disponible de seis dígitos elegido manualmente; no reutilizar 970001–970008 ni la guía previa de S/ 1.50. No efectuar pagos/aplicaciones sobre esta nueva guía.
3. El PO crea esa guía mediante Nueva guía, con valores e importe pequeño aprobados y observación `PRUEBA UX043B1 <fecha-hora>`. Registrar su ID/número de prueba; el PO realiza las escrituras.
4. Abrir su detalle → Corregir datos. Comprobar precarga. Primero pulsar Cancelar sin editar: no debe haber PATCH. Cambiar únicamente el motivo tampoco debe permitir guardar.
5. Cambiar solo docenas, escribir motivo y confirmar. En Network revisar GET CSRF → PATCH con Idempotency-Key y únicamente version/motivo/cantidadDocenas → 200 con recibo versión 1 → GET del detalle con guía actualizada. Cliente, número e importe deben conservarse. No copiar tokens/cookies al chat.
6. Repetir con fecha actual/pasada válida en Lima, luego observaciones y finalmente limpieza de observaciones. Cada corrección intencional es una operación distinta: usar la versión del GET actual y un motivo propio. Verificar que limpiar envía null y que lo intacto se omite. Fecha/docenas vacías deben impedir el envío.
7. Si el PO autoriza una prueba de conflicto, abrir únicamente esta guía ficticia en dos pestañas. Confirmar un cambio en una; guardar el borrador con versión anterior en la otra. Esperar 409, conservar borrador, consultar datos sin PATCH y recargar formulario solo tras confirmar el descarte. No reenviar ciegamente con otra clave.
8. Comprobar perfiles: vendedor responsable puede intentar corregir; otro vendedor y LECTOR no muestran la acción. ADMINISTRADOR está sujeto a la regla de antecedentes. No crear aplicaciones reales para probar esa restricción durante este incremento: su rechazo se cubre con HTTP simulado y la evidencia backend preexistente.
9. Revisar a 375/320 px, teclado y logout. Si se pierde una respuesta, consultar antes de salir; solo un reintento expreso debe conservar cuerpo/clave. No provocar fallos ni reintentos artificiales sobre datos persistentes para imitar el ensayo automatizado.

## Límites y siguiente incremento

No se puede anticipar con certeza el antecedente de aplicaciones a partir de los DTO actuales. La validación real del PO permanece pendiente. Persisten SQL 701/17803 sin causa raíz demostrada y conciliación B–F pendiente. No se ejecutaron pruebas Java ni integraciones SQL porque no se modificó backend.

04.3B-2 requiere autorización separada. Para corrección de importe deberán revisarse sus recibos v1/v2, compensaciones, crédito liberado, permisos y presentación financiera; no reutilizar sin adaptación el recibo básico. Anulación, cambio de cliente y pagos no están implementados en este incremento. La prioridad de funcionalidad/seguridad/pruebas antes del rediseño se conserva.

## Resultados finales

| Verificación | Resultado |
|---|---|
| Build producción final | Aprobado, 25.661 s; bundle inicial 485.59 kB, sin errores TypeScript |
| Suite Angular final | **321/321 aprobadas**, 11 archivos, cero fallos/omisiones; Vitest 46.55 s más compilación 25.352 s |
| Cobertura nueva | 61 casos de corrección, además de las 260 pruebas anteriores |
| Chrome `--correccion-guias` | Aprobado, comando 3.87 s; 2 cambios efectivos y 5 PATCH simulados |
| Chrome `--gestion` | Aprobado, comando 10.00 s; 4 escrituras simuladas |
| Chrome `--detalle-guias` | Aprobado; comando devolvió sesión al superar 10 s y terminó con código 0; cero escrituras |
| Chrome `--registro-guias` | Aprobado, comando 4.67 s; 1 registro simulado y replay sin duplicar |
| Sintaxis Node / git diff --check | Aprobados; únicamente avisos de normalización LF/CRLF |
| Backend / SQL / escritura real | No ejecutados; sin cambios en esas capas ni datos persistentes |

La primera suite ejecutada después de corregir el tipo del helper aprobó 316 casos. La suite final añade cinco comprobaciones de visibilidad del enlace/lectura incompleta y vuelve a verificar todos los casos; 321 es el resultado vigente. No quedan fallos de pruebas abiertos.

Git conserva rama y HEAD originales, con 7 archivos modificados y 6 nuevos, incluidos pruebas e informe, sin staging/commit/push. No hay traslados ni eliminaciones. SQL y backend no se iniciaron, detuvieron ni reiniciaron. Angular se inició exclusivamente para estos ensayos tras comprobar libre 4200 y se cerró al finalizar.
