# Angular 05.2 — Registro seguro de cobranzas

Actualización GIT-04: el Product Owner confirmó visualmente los casos reales A/B/C con Angular, backend y SQL Server. Los dos escenarios de Guías 04.3B con aplicaciones y el registro FIFO con excedente quedan validados según su confirmación; las menciones posteriores a pendientes reflejan el estado previo. Evidencia declarada y pendientes vigentes en GIT-04.md. No repetir esos pagos como preparación.

27/11/2026. Rama `feature/frontend-angular`, HEAD base `14b6e7f8141c553ef7f47e517f2d16330cf2ed33`. Se conservan los cambios pendientes de 05.1, cuya validación real UX021-01 confirmó el PO al autorizar este incremento. No se realizan commits, push, cambios Java, SQL, Flyway, autenticación ni operaciones comerciales persistentes.

## Contratos y reglas comprobados

Fuentes: CobranzaController, RegistrarCobranzaRequest, PagoServiceImpl, ReciboCobranzaResponse, ReciboCobranzaDistribuidaResponse, ReciboCobranzaCreditoResponse, MetodoPago, ModoDistribucion, EjecutorOperacion, contratos GET de clientes/guías/crédito/cobranzas y pruebas Java existentes de C3/FIFO/registro en LionsunSystemV1ApplicationIT. Se contrastan los antecedentes de arquitectura, requisitos, diseño SQL, planificación y resultados F0/F1/F2 con el código vigente; las menciones históricas a finanzas inactivas/HTTP Basic no se reactivan.

`POST /api/cobranzas`, respuesta **201 application/json**, sesión HTTP y `Idempotency-Key`. Entrada implementada:

```json
{
  "clienteId": 50,
  "monto": 80.00,
  "metodoPago": "EFECTIVO",
  "fechaPago": "2026-11-27",
  "modoDistribucion": "GUIA",
  "guiaId": 120,
  "referencia": null,
  "observaciones": "Ensayo ficticio nuevo autorizado por el PO"
}
```

IDs ilustrativos: deben seleccionarse los creados para el ensayo. En FIFO se omite guiaId y se envía explícitamente modoDistribucion FIFO. No se envía aplicaciones, actorId, vendedorId, saldos o crédito previo. Referencia admite 100 caracteres y observaciones 1000; vacíos se normalizan a null. No se impone unicidad bancaria ficticia.

Monto positivo máximo 99999999999999999.99; se prepara como cadena canónica, hasta dos decimales, y se inserta como literal JSON numérico validado. Ningún importe de registro, recibo, crédito o guía pasa por Number. La lectura financiera usa responseType text y el parser exacto ya existente, extraído a shared/json-exacto sin cambiar su comportamiento. Number solo se usa para IDs/versiones/fechas técnicas. BigInt verifica que los totales redundantes del recibo sean coherentes; no calcula distribuciones ni saldos ni reemplaza lo informado por el backend.

Métodos: EFECTIVO, YAPE, PLIN, TRANSFERENCIA_BCP. FechaPago es LocalDate no futura respecto de America/Lima; fechaAplicacion la fija el servidor al día del registro en Lima, incluso en pagos con fecha anterior.

### Distribuciones

- FIFO: el servidor distribuye por fechaEntrega/ID, sin selección local de destinos. El excedente genera crédito.
- GUIA: **prioridad a una guía**, no exclusividad. Si el monto supera su saldo, el backend atiende otras pendientes por FIFO y después genera crédito. Se explica antes de confirmar; no se construye una alternativa en Angular. No se rechaza un pago solo porque supere el saldo mostrado.
- MANUAL existe en el contrato, exige una distribución explícita cuya suma coincide con el monto y usa recibo v3; queda fuera de este formulario y no se envía ni se acepta como recibo de FIFO/GUIA.

La guía se selecciona de la página GET del cliente (20 filas con hasNext), con número textual, importe y saldo exactos. Se verifica pertenencia, vigencia y entrega no futura; guías anuladas no son seleccionables. No hay una consulta por fila ni recorrido automático de páginas. El servidor vuelve a comprobar todo bajo sus locks; el listado no garantiza disponibilidad al guardar.

### Roles y clientes inactivos

ADMINISTRADOR y VENDEDOR registran; LECTOR conserva solo consulta. La acción Nueva cobranza se oculta al lector, la ruta muestra denegación y el servicio no emite POST para él. No se cambia la política del backend ni se inventa restricción a guías propias para registrar pagos.

Se pueden seleccionar clientes activos e inactivos. El inactivo puede cancelar deuda. Si la distribución no aplica nada y solo crea crédito, PagoServiceImpl exige ADMINISTRADOR; VENDEDOR recibe 403. Si cancela deuda y también deja excedente, la regla vigente no prohíbe automáticamente al vendedor. No se infiere el permiso final a partir del saldo de una página.

## Recibos y consultas

| Versión contractual | Caso vigente | Datos específicos |
|---|---|---|
| 1 | GUIA, pago cubierto por su saldo | aplicacionId, importeAplicado, saldoPendiente; guiaId procede del comando, no de un campo inexistente del recibo |
| 2 | FIFO sin crédito sobrante | aplicaciones con aplicacionId, guiaId, importeAplicado, saldoPendiente |
| 4 | FIFO con crédito o GUIA que excede el saldo objetivo | aplicaciones, modoDistribucion, importeTotalAplicado, creditoGenerado, actorId, registradoEn |

Comunes: versionContrato, operacionId, cobranzaId, pagoId, codigoPago, monto, metodoPago, fechaPago y fechaAplicacion. Se verifican HTTP 201, versión/modalidad compatible, IDs, fechas, método/monto coincidentes con el intento, aplicaciones sin identificadores repetidos y coherencia de totales exactos. Para v4 se comprueban actor y modalidad. Para v1/v2 el contrato implica ausencia de excedente; no se resta nada en Angular. La versión contractual no se trata como versión de guía.

El recibo muestra dinero recibido una sola vez, aplicaciones confirmadas en el orden recibido, total aplicado y crédito nuevo. El crédito consultado antes del intento y el total de la última consulta GET se muestran separados. Son snapshots: la concurrencia puede modificar el crédito entre consultas y registro. No se aplica crédito previo ni se confunde con ingreso adicional.

Tras confirmar se ejecutan GET de la cobranza identificada, crédito del cliente y una página de guías. Un replay se presenta como recibo del registro original y el estado vigente se consulta de nuevo (puede estar REVERTIDO). Si falla un GET, se conserva el recibo confirmado, se informa del fallo y se ofrece reconsulta. Los enlaces de aplicaciones usan IDs porque el recibo no incluye el número físico; no se añaden GET por guía para completarlo.

## Sesión, CSRF y recuperación

Se añade un interceptor limitado a POST /api/cobranzas que reutiliza escrituraConCsrf; obtiene JSON vigente de GET /api/auth/csrf en cada intento explícito, verifica su contrato y establece X-XSRF-TOKEN. Cookies/HttpOnly y limpieza 401 siguen a cargo de la infraestructura existente.

Al confirmar se congela el comando y se crea UUID. Se bloquean los campos y envíos simultáneos desde antes de pedir CSRF. No hay retry automático. La clave y cuerpo solo viven en el componente; no se escriben en almacenamiento ni logs. Logout cancela peticiones y borra selección, borrador, recibo, crédito y clave; salir/destruir el componente también elimina el estado local.

- 400/404: se conserva el borrador editable, se descarta el intento rechazado y se exige confirmar nuevamente.
- 403: permiso/cliente inactivo o CSRF; este último permite replay explícito con token renovado.
- 409: puede ser estado, cliente/guía, distribución, idempotencia u otra regla. Conserva cuerpo/clave, ofrece GET y reintento del mismo intento. Edición tras rechazo exige confirmar que se descarta la clave y preparar otra nueva; no se modifica silenciosamente el intento anterior.
- 401: sesión expirada; el interceptor existente limpia y redirige.
- Desconexión, 5xx, respuesta inválida o HTTP inesperado: resultado incierto. No anuncia éxito; inmoviliza el intento y ofrece reintento explícito idéntico.

Consultar sin reenviar usa la primera página de cobranzas del cliente, crédito y guías cuando procede. Encontrar un pago parecido no confirma el intento, ni su ausencia lo descarta: no hay un GET de recibo por Idempotency-Key. El replay exacto mediante el contrato es el mecanismo disponible para recuperar una respuesta. No se ofrece editar un intento incierto. Salir de él exige advertir/confirmar la pérdida de la clave local; no revierte un pago que pudo persistir. Recargar/cerrar navegador tiene la misma limitación y se muestra el aviso nativo.

## Archivos

Nuevos: cobranzas/registro-cobranza.ts, .html, .css, .spec.ts, registro-cobranza.model.ts, registro-cobranza.service.ts, cobranzas-csrf.interceptor.ts; shared/json-exacto.ts; dev/cobranzas-registro-chrome.mjs; este informe.

Modificados para 05.2: cobranzas/cobranzas.ts y .html (acción), app.routes.ts (ruta diferida/guard), app.config.ts (interceptor acotado), layout/layout.ts (título), guias/operacion-guia.model.ts (extracción de parser sin cambio funcional) y dev/clientes-chrome.tests.mjs (nuevo modo). Se conservan los demás archivos pendientes de 05.1. No hay traslados de archivos ni eliminaciones; no se añaden dependencias.

## Verificación

Se ejecutan build, suite Angular completa y Chrome con HTTP simulado. El modo `node dev/clientes-chrome.tests.mjs --registro-cobranzas` reutiliza la infraestructura existente, intercepta todas las rutas /api/ y simula tres cobranzas en memoria: FIFO con respuesta perdida/replay, GUIA parcial v1 y FIFO con excedente v4. Comprueba CSRF nuevo, no duplicación, consulta que no adopta, roles, teclado, logout y anchos 1280/375/320. No llega al backend/SQL. Los fixtures son respuestas fijas, no una nueva implementación financiera.

Resultados finales del 27/11/2026:

- `npm.cmd run build`: aprobado, 40,194 s, paquete inicial 497,56 kB y registro de cobranza diferido 31,19 kB, sin advertencias de presupuesto.
- `npm.cmd test`: **483/483**, 14 archivos, **63 pruebas nuevas de registro**. Compilación de pruebas 41,311 s y ejecución 76,97 s; sin fallos en la ejecución final. Incluye rechazo de recibos incompatibles, totales incoherentes y 401 durante el GET de CSRF además del POST.
- Chrome final: `--registro-cobranzas`, `--cobranzas`, `--gestion`, `--detalle-guias` y `--finanzas-guias`: todos OK con HTTP simulado. Anchos 1280/375/320, teclado, sesión, separación ingreso/aplicación/crédito y recuperación idempotente. Los tres pagos y cuatro POST del ensayo nuevo solo existen en memoria del simulador.
- `node --check` de ambos archivos de ensayo y `git diff --check`: aprobados; Git avisa únicamente su conversión habitual LF/CRLF.
- Sin modificaciones de src/main, src/test, configuración SQL/Docker, autenticación o dependencias. dist, node_modules y .local continúan ignorados por Git.

Pruebas Java/SQL no se ejecutan porque no cambió backend y este incremento requiere verificación frontend. No se realizan escrituras persistentes ni se presentan las simulaciones como validación real. Incidencias de preparación: se corrigieron dos errores de tipado; el compilador requirió ejecución fuera del sandbox por acceso de lectura denegado y Chrome requirió el mismo permiso. Se encontró Angular ya ocupando 4200 y no se reinició. No se aumentaron timeouts ni se debilitaron assertions. Se añadió manejo local de 401 al renovar CSRF (el interceptor global excluye /api/auth/*), reutilizando limpiar/redirección existentes, sin modificar autenticación.

## Validación real personal del PO

Esta sección es un procedimiento, no un registro de operaciones ejecutadas por Codex. No reutilizar UX021-01, la guía de S/ 1.50 ni los casos anteriores. Iniciar servicios solo si no están saludables; abrir Chrome en localhost:4200 e iniciar sesión con un usuario autorizado. Nunca ejecutar generadores/migraciones para preparar estos casos.

Desde la raíz, consultar primero `.\dev\local.ps1 estado`. Si SQL está detenido, usar `.\dev\local.ps1 sql`; si backend está detenido, `.\dev\local.ps1 backend`. Para Angular detenido, en otra terminal `cd frontend` y `npm.cmd start`. No duplicar procesos que ya estén escuchando ni reiniciar los saludables. Codex no inició ni reinició backend/SQL en este incremento.

1. Crear personalmente clientes ficticios nuevos con nombres distinguibles, por ejemplo `UX052-PO-AAAAMMDD-A/B/C`. Crear guías nuevas por S/ 100 con números físicos de ensayo autorizados, disponibles y de seis dígitos. No usar números arbitrarios que puedan corresponder al talonario real. Conservar IDs/números para el ensayo.
2. Cobranzas → Nueva cobranza → buscar y seleccionar A → elegir Priorizar una guía → seleccionar su guía de S/ 100 → registrar **S/ 80**, EFECTIVO, fecha de Lima actual y referencia `UX052-A`. Confirmar cliente/monto/guía antes de Guardar.
3. Esperar 201/recibo v1: recibido 80, aplicado 80, saldo tras registro 20, crédito nuevo 0. Revisar los GET posteriores y el listado por cliente. No registrar otro pago para comprobar Actualizar. La guía debe tener aplicado neto 80 y pendiente 20.
4. Con ADMINISTRADOR, volver a la guía A y corregir su importe de **100 a 50**, con versión actual y motivo de ensayo. Resultado esperado de 04.3B: importe 50, aplicado neto 50, saldo 0 y **30 liberados** como crédito del mismo cliente. El pago original sigue siendo 80; no hay otro ingreso ni aplicación automática del crédito.
5. En el cliente B, independiente y con una única guía nueva de 100, registrar **S/ 60** dirigidos a su guía. Recibo: recibido/aplicado 60, saldo 40, crédito nuevo 0. Después, con ADMINISTRADOR, anular la guía con motivo. Esperado: ANULADA, obligación neutralizada, aplicaciones netas compensadas, crédito **60**, pago original conservado e historial/numeración preservados. No revertir el pago.
6. Para FIFO/excedente, usar C separado, con una sola guía nueva de 100 y sin crédito previo: registrar **S/ 130** mediante FIFO explícito. Esperado: recibo v4, recibido 130, aplicado 100, crédito generado 30, saldo de guía 0. Cobranzas debe mostrar un único pago de 130, nunca otro ingreso de 30. Opcionalmente usar otro cliente aislado y monto parcial para comprobar v2; no reutilizar A/B después de sus correcciones.
7. Revisar Network: solo un POST por pulsación válida precedido por CSRF, Idempotency-Key presente y GET posteriores. No copiar cookies/tokens en informes. No provocar desconexiones reales para probar idempotencia: ese caso se verifica mediante simulación. Probar Cancelar sin enviar, menú/Tab/Escape a 375/320 y logout.

Si se modifica el contexto (otra deuda, pagos o crédito previo), no forzar que los números coincidan: comprobar el contrato/estado y detener ese escenario ante diferencias. Las dos pruebas financieras de 04.3B permanecen pendientes hasta que el PO confirme sus recibos y GET reales.

## Pendientes para 05.3

No se comienza 05.3. Primero, validación real de registro FIFO/GUIA/excedente y cierre manual de los dos escenarios 04.3B. El PO debe aprobar el alcance siguiente; no se presume que incluya MANUAL, reversión o aplicación de crédito existente. Persisten conciliación integral B–F, investigación SQL 701 y rediseño visual aplazado. El parser exacto cubre este registro; las consultas antiguas de 05.1 mantienen su modelo numérico preexistente, documentado en su informe.
