# Angular 02.1 — Datos ficticios integrados de desarrollo

## Estado real de esta entrega

Generador preparado; **no se cargaron datos financieros**. Se preparó y validó localmente el plan `UX021-01` con fecha base `2026-11-25`, en `.local/datos-inicio/UX021-01.plan.json` (excluido de Git). Los nombres llevan `PRUEBA UX021-01` y los números reservados en el plan son 970001 a 970008; su disponibilidad se comprueba antes de cargar, no se presume.

Se inspeccionaron DTO, controllers, validaciones de servicios, EjecutorOperacion y migraciones V1–V11. La configuración de `dev/local.ps1` apunta exclusivamente a `LionsunSystemV1_Dev`, en 127.0.0.1:11433; `application.properties` exige URL externa y no tiene fallback de base. No se modificó backend ni migraciones.

La inspección real confirmó el contenedor `lionsun-dev-sqlserver`, su imagen SQL 2022-CU20 y el proceso Java escuchando en 127.0.0.1:8484. La consulta de acreditación SQL falló con **login timeout / demora de respuesta de prelogin** de ODBC 18. Por ello **no se acreditó todavía la base efectiva del backend**. No se atribuye una causa a ese error, no se aumentaron timeouts, no se reiniciaron servicios ni volúmenes y no se ejecutó carga. El generador cancela ante esta situación.

## Comandos para el usuario

Desde la raíz del repositorio, en PowerShell:

```powershell
# Sin HTTP ni SQL: preparar/ver el plan y validar su estructura.
.\dev\datos-inicio.ps1 -Accion plan
.\dev\datos-inicio.ps1 -Accion validar

# Pruebas seguras: transporte, Docker y SQL simulados; no conectan a la base.
.\dev\datos-inicio.tests.ps1

# Una vez disponible SQL: acreditación de entorno, login y preflight de lecturas.
# Pide credenciales del administrador; no escribe registros de negocio.
.\dev\datos-inicio.ps1 -Accion comprobar

# SOLO tras revisar el plan y decidir cargar los escenarios:
.\dev\datos-inicio.ps1 -Accion cargar -ConfirmarBase LionsunSystemV1_Dev
```

Si aún no se ha iniciado una carga y se necesita otra numeración, preparar **otro lote** para revisión, por ejemplo:

```powershell
.\dev\datos-inicio.ps1 -Accion plan -Lote UX021-02 -NumeroInicial 980001
.\dev\datos-inicio.ps1 -Accion comprobar -Lote UX021-02
# Tras revisión explícita:
.\dev\datos-inicio.ps1 -Accion cargar -Lote UX021-02 -ConfirmarBase LionsunSystemV1_Dev
```

No usar otro lote para recuperar una carga parcial: eso generaría otro conjunto. Conservar el plan y el diario originales y repetir con el mismo administrador. Un plan ya existente se reutiliza tal como está; `-NumeroInicial` solo se usa al crearlo. La fecha base también queda congelada al crear el plan, incluso si se ejecuta otro día.

## Barreras y repetición

- Origen fijo `http://localhost:8484`, sin redirects ni destino configurable; escucha solo loopback, PID Java, rama `feature/frontend-angular`.
- Comprueba proyecto Docker, imagen y binding 127.0.0.1:11433. Solo SQL de lectura para metadatos: vincula sesiones `sys.dm_exec_sessions.host_process_id` con el PID que escucha en 8484, exige base `LionsunSystemV1_Dev`, SNAPSHOT y V1–V11 correctas. Si SQL no publica ese PID, hay otra base o no se puede acreditar, **se cancela**, sin bypass manual.
- La identidad de la base incorpora su fecha de creación y queda vinculada al diario junto al ID del administrador. Se vuelve a acreditar inmediatamente antes de la fase de escritura.
- Credencial solicitada con Get-Credential; desde SEC-PERF-02 se usa `sesion-api.ps1`: GET CSRF, POST `/api/auth/login` form-urlencoded y renovación del token JSON enmascarado. Cookies conservadas en WebRequestSession, sin Basic ni contraseñas por petición. No se guardan contraseñas, cookies ni cabeceras en el plan/diario; al terminar se intenta logout del servidor.
- Cada escritura lleva `Idempotency-Key` ASCII estable `<lote>:<operacion>`; se guarda el cuerpo exacto **antes** de enviarlo. Ante respuesta perdida, repetir conserva clave, cuerpo y actor, y el backend devuelve su recibo original.
- Revisa todos los nombres y números antes del primer POST. Sin diario, un registro preexistente bloquea: no se adopta ni se duplica. No sobrescribe registros ni cambia guías ajenas; el backend conserva además su unicidad transaccional de número de guía.
- Un cerrojo de archivo impide dos ejecuciones simultáneas del mismo lote desde este checkout. No constituye un bloqueo distribuido entre equipos; no ejecutar dos cargas paralelas ni copiar un lote a otro equipo para cargarlo.
- No borrar ni editar `.local/datos-inicio/*.plan.json` o `*.estado.json` después de iniciar. Sin diario, detenerse si hay datos preexistentes; no generar claves nuevas para resolver un error.
- La carga tiene 19 operaciones atómicas independientes, **no una transacción global**. Puede quedar parcial si falla una API; se detiene sin reintentos automáticos. La recuperación usa el mismo comando/lote/actor. No hay borrado ni compensación automática.
- Al finalizar consulta el estado de cuenta real de los seis clientes y verifica deuda/crédito con `decimal`. Si alguien modificó esos clientes, reporta la diferencia; no la corrige automáticamente.

## Escenarios básicos y resultados esperados

Todos los importes son PEN. `D` es la fecha base congelada del plan; todos los pagos tienen fecha D. Cada cliente se crea con POST `/api/clientes`, cada guía con POST `/api/guias`, cada pago con POST `/api/cobranzas`, `modoDistribucion: FIFO` explícito y sin `guiaId` ni actor arbitrario. Las guías omiten `vendedorId`: el contrato admite al administrador autenticado como responsable propio. No se crean usuarios.

| Cliente | Guías: importe y entrega | Pagos: importe y método | Ventas vigentes | Cobranza neta | Deuda final | Crédito |
| --- | --- | --- | ---: | ---: | ---: | ---: |
| A — Deuda sin pagos | 100 en D | Ninguno | 100 | 0 | 100 | 0 |
| B — Pago parcial | 200 en D−10 | 80 EFECTIVO | 200 | 80 | 120 | 0 |
| C — Guía saldada | 150 en D−35 | 150 YAPE | 150 | 150 | 0 | 0 |
| D — Dos métodos | 300 en D−65 | 100 EFECTIVO + 200 YAPE | 300 | 300 | 0 | 0 |
| E — Crédito sobrante | 120 en D−95 | 170 TRANSFERENCIA_BCP | 120 | 170 | 0 | 50 |
| F — Antigüedades | 40 en D−20, 60 en D−45, 80 en D−110 | Ninguno | 180 | 0 | 180 | 0 |
| **Aporte del lote completo** | **8 guías / 6 clientes** | **5 pagos** | **1.050** | **700** | **400** | **50** |

El pago combinado son dos operaciones reales de cobranza sobre el mismo cliente; el DTO admite un método por operación, no una lista de métodos. El exceso del cliente E genera crédito mediante el servicio de cobranza; no se inserta crédito por SQL.

En el día D, los tramos pendientes aportan: 0–30 = 260, 31–60 = 60, 61–90 = 0, más de 90 = 80. Los principales deudores del lote son F (180), B (120) y A (100). Hay tres clientes deudores. Si la revisión se realiza días después, la antigüedad avanza y algunos importes cambian de tramo; los saldos se conservan si no hubo operaciones adicionales.

### Valores de Inicio para el plan preparado el 25/11/2026

Estos son **aportes del lote**, no totales garantizados de una base que ya tiene otros registros. Sin otros datos ni escrituras concurrentes:

| Filtro consultado el 25/11/2026 | Ventas | Cobranzas netas | Deuda actual | Clientes deudores actuales |
| --- | ---: | ---: | ---: | ---: |
| Hoy | 100 | 700 | 400 | 3 |
| Ayer | 0 | 0 | 400 | 3 |
| 7 días (19–25/11) | 100 | 700 | 400 | 3 |
| Este mes (01–25/11) | 340 | 700 | 400 | 3 |
| Fechas: 07/08–25/11 | 1.050 | 700 | 400 | 3 |

El crédito 50 no tiene tarjeta propia en Inicio: verificarlo en estado de cuenta o `saldosActuales.creditoDisponible` de F6-A. No confundir deuda 400 con ventas menos cobros (350); el crédito está separado de la deuda.

### Consultas de verificación

Los IDs reales quedan en los recibos del diario; no asumir IDs fijos:

- Por cliente: GET `/api/clientes/{id}/estado-cuenta`, comparar con su fila de la tabla; GET `/api/clientes/{id}/guias?page=0&size=20` y `/api/clientes/{id}/cobranzas?page=0&size=20` para trazabilidad.
- Resumen de todo el lote por fechas: GET `/api/admin/reportes/resumen?desde=2026-08-07&hasta=2026-11-25`.
- Deuda por cliente sin mezclar con otros datos: GET `/api/admin/reportes/deudores?clienteId={id}&orden=DEUDA&page=0&size=5`.
- Cobros por cliente: GET `/api/admin/reportes/cobranzas?desde=2026-08-07&hasta=2026-11-25&clienteId={id}&page=0&size=20`.
- Inicio consulta F6-A sin filtro por cliente; contrastar con el total real de la base. Para comparar incrementos globales, tomar una lectura previa del mismo rango y otra posterior, sin otras escrituras concurrentes. Las cuentas por cliente son la verificación aislada que ejecuta el generador.

## Escenarios avanzados pendientes

No incluidos en las 19 operaciones ni ejecutados. Los contratos existen, pero requieren un plan separado con IDs propios, estado/versiones revisados y cuerpos congelados para replay; no deben aplicarse sobre pagos o guías de los escenarios básicos, porque cambiarían sus resultados esperados.

| Escenario separado propuesto | Contrato real y operación | Resultado esperado, sin otros movimientos |
| --- | --- | --- |
| G — Reversión | Crear guía 90, cobrar 60, POST `/api/admin/pagos/{pagoId}/reversion` con únicamente `motivo` e Idempotency-Key. Solo ADMINISTRADOR. Fecha efectiva de reversión fijada por el servidor en Lima. | Ventas 90; bruto 60; reversiones 60; neto 0; deuda 90; crédito 0. |
| H — Corrección monetaria | Crear guía 200, cobrar 50, GET `/api/guias/{id}` para su versión; PATCH `/api/guias/{id}/importe` con `version`, `motivo`, `nuevoImporte:160` e Idempotency-Key. Congelar ese cuerpo antes del primer envío. | Venta vigente 160; cobranza 50; deuda 110; crédito 0. |

No se automatizaron para esta primera carga básica. Para una futura ejecución avanzada deben revisarse las fechas efectivas de servidor y los cuerpos con versión: reconstruir una corrección con una versión nueva usando la misma clave puede producir 409. No se crean endpoints ni se cambian reglas para simplificar estos casos.

## Pruebas y límites

`datos-inicio.tests.ps1` valida estructura exacta, montos, FIFO, referencias, claves/cuerpos estables, recuperación de respuesta perdida, replay completo, recibos inválidos, planes/diarios discordantes, base no autorizada, rol incorrecto y preflight sin escrituras. Usa comandos/transporte simulados; su aprobación no certifica conectividad SQL ni una carga real.

La identidad efectiva depende de permisos de metadatos SQL y de que JDBC informe `host_process_id`. No se debilita esa barrera si falla. El timeout real de prelogin debe investigarse antes de cargar, sin aumentar timeouts para ocultarlo.
