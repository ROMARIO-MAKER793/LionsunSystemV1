# Angular 05.3 — Aplicación explícita de crédito existente

Actualización del PO al autorizar 05.4: validación funcional principal completada personalmente contra Angular/backend/SQL Server reales. PRUEBA UX052-A, guía 980013 por S/ 20.00: crédito aplicado 10.00, crédito restante 20.00, deuda 10.00, sin nueva cobranza. Las menciones a validación pendiente más abajo describen el estado anterior; no repetir esa operación.

Base 57cc8ef8a5482ff770192d4d52e46eedc32534e6, rama feature/frontend-angular, inicialmente limpia. Solo frontend y ensayos simulados. Sin commits/push, cambios Java, SQL, Flyway, Docker o autenticación; sin consumir crédito persistente ni crear cobranzas.

## Contrato comprobado

CreditoController: POST `/api/clientes/{clienteId}/credito/aplicaciones`, HTTP 201 application/json, Idempotency-Key, sesión y CSRF. AplicarCreditoRequest contiene exclusivamente `guiaId`, `monto`, `motivo`. Motivo obligatorio, normalizado y máximo 1000 caracteres. Monto positivo, máximo 99999999999999999.99 y dos decimales sin redondear. JSON numérico construido desde cadena validada, nunca Number para dinero.

Solo **una guía por operación**. No hay FIFO de guías ni distribución entre varias en este endpoint. No recibe versión de guía; revalida bajo bloqueo. No se envía actor ni fecha efectiva; los fija el backend, fecha derivada de la operación en America/Lima.

AplicacionCreditoServiceImpl exige ADMINISTRADOR/VENDEDOR; LECTOR solo consulta. No excluye clientes inactivos. Comprueba cliente, guía del mismo cliente (409 si pertenece a otro; 404 si no existe), vigencia, fecha de entrega, deuda y crédito suficientes. Operación atómica: no aplica parcialmente si falta crédito/deuda (409). El frontend no limita importes por sumar una página ni reconstruye distribución; decide el backend con datos bloqueados.

CreditoConsultaServiceImpl obtiene todas las fuentes disponibles, excluye disponibilidad de pagos revertidos y valida sus netos. PagoRepository las ordena por fechaPago/ID. El servicio consume las más antiguas y crea AplicacionPago contra los pagos originales; no crea Pago/Cobranza, no cambia dinero recibido ni aplica automáticamente crédito al crear guías. Audita antes/después en HistorialCambio dentro del ejecutor transaccional. EjecutorOperacion conserva huella y recibo para replay idéntico; conflicto de clave/cuerpo produce 409. Pruebas Java existentes inspeccionadas: AplicacionCreditoTest (incluye 101 fuentes, normalización, insuficiencia y replay). No se ejecutan Java/SQL en este cambio frontend.

ReciboAplicacionCreditoResponse v1: versionContrato, operacionId, clienteId, guiaId, actorId, registradoEn, fechaEfectiva, motivo, importeTotalAplicado, aplicaciones (aplicacionId, pagoId, codigoPago, secuencia, importeAplicado), creditoRestante, saldoGuia. Se valida HTTP 201, identidad/motivo/importe/actor, fechas, IDs únicos, secuencia y coherencia de importe mediante BigInt; no se calculan destinos/saldos. Versión contractual no es versión de guía. Se conserva el orden recibido de fuentes.

## Pantalla y recuperación

Acción visible Aplicar crédito existente en Cobranzas para ADMINISTRADOR/VENDEDOR; ruta `/app/cobranzas/aplicar-credito`, formulario denegado a LECTOR, también denegación en servicio. Búsqueda de cliente por nombre, paginación manual de clientes y guías, sin N+1. Reutiliza ClientesService y lecturas exactas de RegistroCobranzaService (solo GET). Incluye inactivos. Botones de guía muestran Seleccionar/Seleccionada con aria-pressed y foco visible. Guías anuladas, de otro cliente, sin saldo o futuras no son seleccionables. Si no se elige guía, mensaje específico. Confirmación muestra cliente, número físico e importe.

Cada intento congela cuerpo/clave antes de CSRF y bloquea campos y doble envío. El interceptor existente se amplía únicamente al endpoint de crédito, reutilizando escrituraConCsrf para token nuevo por intento. No retry automático. 400/404 conserva borrador y permite corregir/confirmar nuevo intento; 403/409 conserva intento con consulta y reintento explícitos. 5xx/desconexión/recibo inválido deja resultado incierto; campos inmovilizados, misma clave y cuerpo para replay. No se ofrece editar silenciosamente un intento incierto o conflictivo. Cancelar/salir pide confirmar pérdida de clave; durante envío se impide salir. Clave solo en memoria: cerrar página pierde recuperación local, no revierte lo que procesó servidor.

GET de crédito (`/api/clientes/{id}/credito?page=0&size=20`), página de guías y detalle de guía consultan estado actual sin adoptar resultados como recibo del intento. Tras confirmar se conservan snapshots del recibo y se consultan otra vez crédito y saldo vigente. Una coincidencia o cambio de saldo no confirma el intento; no existe consulta de recibo por Idempotency-Key. Errores GET no borran un recibo confirmado. Cambio de cliente cancela peticiones; logout/destrucción cancelan y limpian memoria, incluido intento y borrador. 401 durante CSRF también reutiliza limpieza/redirección existente.

Crédito aplicado ≠ pago nuevo ≠ ingreso nuevo. No se llama POST /api/cobranzas. No se suman aplicaciones como ingresos ni se altera el registro de cobranzas 05.2. El recibo muestra IDs/fuentes tal como los devuelve API; no se buscan por separado los pagos originales.

## Archivos

Nuevos: frontend/src/app/cobranzas/aplicacion-credito.ts, .html, .css, .spec.ts, aplicacion-credito.service.ts; dev/credito-chrome.mjs; este informe. Modificados: app.routes.ts, cobranzas.html/.css (acción), cobranzas-csrf.interceptor.ts y dev/clientes-chrome.tests.mjs (modo --credito-existente). Reutiliza estilos de registro-cobranza más estilos locales de selección. Sin dependencias nuevas ni rediseño de otras pantallas.

## Verificación

Build de producción aprobado: 26,104 s, inicial 498,10 kB, formulario diferido 18,70 kB. Primera suite 521/521; se amplían pruebas de cancelación de consultas, recibo inválido, fuentes y deuda inferior al crédito para la suite final. Resultados finales se registran al terminar. Ensayo Chrome --credito-existente aprobado con HTTP íntegramente interceptado, 1280/375/320, selección mediante teclado, mensaje sin guía, respuesta perdida después de aplicar en memoria, GET sin adoptar, replay idéntico con CSRF renovado y sin almacenamiento persistente. Un primer intento del ensayo omitió text CR del evento CDP Enter y no activó el botón; se corrigió el evento del simulador, sin modificar el comportamiento del botón ni aumentar timeout.

## Validación manual posterior por el PO

Resultado final: suite completa **525/525** en 15 archivos, ejecución 51,05 s y compilación de pruebas 22,031 s; incluye **42 pruebas nuevas**. Chrome --credito-existente, --registro-cobranzas, --cobranzas, --gestion, --detalle-guias y --finanzas-guias aprobados. git diff --check y sintaxis de ensayos aprobados. Se precisaron posteriormente solo los fixtures de deuda menor al crédito y los GET de saldos para que representen el mismo estado; se repite la suite dirigida de crédito. No se altera código productivo después del build citado.

Repetición dirigida con los fixtures precisados: **42/42 aprobadas**, 17,30 s de ejecución y 23,093 s de compilación. Sin pruebas fallidas pendientes.

No realizada por Codex. No tocar UX021-01 ni volver a ejecutar pagos A/B/C. Los créditos conocidos son snapshots declarados por el PO: UX052-A 30, B 60, C 30; consultar su estado actual antes de actuar.

1. Con servicios saludables e inicio de sesión autorizado, seleccionar PRUEBA UX052-A (o B/C elegidos voluntariamente). Crear personalmente una guía **nueva**, con número físico ficticio autorizado disponible de seis dígitos, por S/ 20. Registrar su ID/número. No registrar una cobranza nueva.
2. Consultar crédito actual del cliente. Si A conserva S/ 30 y la guía nueva tiene deuda S/ 20, abrir Cobranzas → Aplicar crédito existente → buscar/seleccionar A → seleccionar esa guía → importe 10.00, motivo identificable del ensayo y confirmación con su número. Guardar una vez.
3. Esperar 201 y recibo v1: crédito utilizado 10, aplicaciones desde los pagos originales, operación identificada. Para ese estado inicial aislado se espera crédito restante 20 y saldo de la guía 10. Verificar GET posteriores. El pago original de 80 sigue sin cambiar y no se crea otro ingreso/cobranza. El backend decide fuentes, incluso si proceden de varios pagos.
4. Si el PO desea cerrar el saldo, otra operación explícita de 10 sobre esa misma guía llevaría saldo a 0 y crédito a 10, siempre que no haya movimientos concurrentes. No ejecutarla automáticamente ni confundirla con un replay del primer intento.
5. Probar Cancelar sin enviar, Tab/Enter, selección visible a 375/320 y logout. No provocar pérdida de conexión contra SQL real para ensayar recuperación: se comprueba simulada. Si cambian los saldos, revisar antes de confirmar; no modificar datos para igualar el ejemplo.

## Limitaciones y preparación para 05.4

Una guía por envío y sin selección manual de fuentes. Lecturas GET son snapshots y no aseguran el resultado de un intento; solo recibo compatible/replay lo confirma. Conflictos conservan intento: consultar o reintentar explícitamente; para abandonarlo se advierte pérdida de clave. La validación real sigue pendiente del PO. Angular 05.4 (reversión de pagos) requiere aprobación e inspección separada de contratos/permisos, efectos sobre aplicaciones reutilizadas, recibos y trazabilidad. No se inicia. Continúan reportes, conciliación B–F, SQL 701 y rediseño integral aplazados.
