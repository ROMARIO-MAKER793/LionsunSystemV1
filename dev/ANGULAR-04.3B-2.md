# Angular 04.3B-2 — Corrección de importe y anulación de guías

27/11/2026, `feature/frontend-angular`, HEAD base `7b3a90936005069d0eaac0c2131cfbcb2b188959`. Se preservan los cambios pendientes de 04.3B-1, cuya validación manual fue confirmada por el Product Owner en la instrucción de este incremento. Sin commit/push, cambios backend, migraciones, SQL o escrituras reales.

## Contratos reales inspeccionados

Se revisaron GuiaController, AnulacionGuiaController, CorregirImporteGuiaRequest, AnularGuiaRequest, GuiaServiceImpl.corregirImporte, AnulacionGuiaServiceImpl, PlanCompensacionGuia, GuiaMapper, EjecutorOperacion, ComandoCanonico y ConfiguracionSeguridad, además del detalle, corrección básica, CSRF y pruebas existentes.

| Operación | HTTP | Request y respuesta |
|---|---|---|
| Corregir importe | `PATCH /api/guias/{id}/importe` → **200** | `{version,motivo,nuevoImporte}`; ReciboGuiaResponse v1 o ReciboCorreccionImporteResponse v2 |
| Anular | `POST /api/admin/guias/{id}/anulacion` → **201** | `{version,motivo}`; ReciboAnulacionGuiaResponse v1, sin objeto guia |

Ambas requieren sesión, CSRF e Idempotency-Key. Motivo obligatorio normalizado, hasta 1000 caracteres; versión no negativa vigente. Nuevo importe positivo representable en decimal(19,2), hasta 17 dígitos enteros, sin redondeo de fracciones inválidas, distinto del importe reconocido. Las fechas efectivas de estas operaciones son fijadas por el servidor en Lima; el cliente no las envía.

| Perfil | Importe | Anulación |
|---|---|---|
| ADMINISTRADOR | Guía vigente propia o ajena; con/sin antecedentes, sujeto al servicio | Guía vigente, sujeto al servicio |
| VENDEDOR | Solo propia, sin ninguna aplicación histórica, aunque el neto actual sea cero | No |
| LECTOR | No | No |

No se infieren antecedentes ni permisos a partir del saldo o de páginas de cobranzas. La interfaz puede ofrecer al vendedor su guía vigente y recibir 409 por antecedentes; el backend conserva la decisión final. Guías anuladas no ofrecen nuevas acciones. No se cambia la corrección básica ni se permite modificar otros campos desde estas operaciones.

## Recibos y dinero

Corrección sin antecedentes: `{version:1,operacionId,guia}`. Con antecedentes: v2, con guia, clienteId, actorId, motivo, importeAnterior, nuevoImporte, diferencia, ajusteId, aplicadoAnterior, aplicadoFinal, saldoPendienteFinal, compensaciones, creditoLiberado, fechaEfectiva, registradoEn y versionGuia. Cada compensación identifica compensacionId, aplicacionId, pagoId y monto.

Anulación v1: operacionId, guiaId, clienteId, numeroGuia, actorId, motivo, registradoEn, fechaEfectiva, versionAnterior, versionFinal, obligacionAnterior, ajusteId, importeAjuste, compensaciones, creditoLiberado, obligacionFinal y saldoFinal. No se trata como ReciboGuiaResponse aunque ambos tengan version 1.

Se verifican código HTTP, versión contractual, identidad de guía/cliente, versión de guía y campos del resultado esperado. V2 y anulación validan también actor, motivo, metadatos e importes devueltos. Una respuesta incompleta, incompatible o con tipos monetarios incorrectos no confirma éxito y conserva el intento como incierto. La versión contractual no se utiliza como versión de guía.

Los formularios y recibos nuevos usan GET/respuestas textuales y tokenización JSON para conservar los literales decimales antes de JSON.parse. Los importes quedan como texto decimal: precarga, comparación de igualdad, validación, serialización y formato PEN no pasan por Number. Los identificadores y versiones sí se convierten a enteros seguros; una versión fuera del rango seguro se rechaza en lectura. Los tokens internos del lector no pueden aceptarse como objetos monetarios recibidos. Sin dependencias nuevas ni cambios de contrato JSON: nuevoImporte se envía como literal numérico exacto.

Angular no calcula diferencias, saldos, compensaciones, sumas de aplicaciones ni crédito. Presenta los valores y el orden de la API. En el backend, la reducción libera solo el excedente neto y ordena por instante técnico/operación/secuencia/aplicación descendentes. Anular libera todos los netos vigentes y neutraliza la obligación. Originales y pagos permanecen; no hay una cobranza nueva ni aplicación automática del crédito.

El resultado mostrado distingue crédito liberado por esa operación del crédito disponible total del cliente. V1 monetario no informa compensaciones/crédito liberado: no se inventan esos datos. Los recibos se presentan como datos del momento de la operación y no como el estado actual de una cuenta.

## Navegación, seguridad y recuperación

Desde el detalle: Corregir importe → `/app/guias/:id/importe`; Anular guía → `/app/guias/:id/anular`. Formulario común de presentación/recuperación con contratos y permisos separados por operación. Precarga mediante GET exacto; nombre real del cliente con carga/error independiente y fallback identificado como ID. Motivo y confirmación explícita obligatorios, Guardar/Cancelar, sin campos ajenos al caso de uso.

Las dos rutas cargan el formulario al abrirlo mediante loadComponent. Evita añadir su plantilla al bundle inicial; no se cambian presupuestos ni dependencias. La guarda de salida bloquea navegación durante envío y pide confirmar descarte del borrador o pérdida de la clave ante un resultado incierto. Recarga forzada/cierre de pestaña pierde la recuperación local: no hay almacenamiento persistente.

El interceptor de Guías renueva CSRF JSON antes de cada intento expreso, incluidas ambas rutas nuevas exactas. Continúan sesión, cookies HttpOnly e interceptor de autenticación existentes. No se leen cookies ni se introduce Basic, credenciales persistidas o reintento automático.

Cuerpo, guía base y clave UUID se inmovilizan por intento. Un doble envío no duplica el preflight ni la escritura. Desconexión, 5xx o recibo inválido mantienen cuerpo/clave. Consultar guía actual sin reenviar hace GET y presenta estado separado, sin adoptar el resultado ni sobrescribir el borrador. Reintentar el mismo envío es explícito, conserva cuerpo/clave y renueva CSRF, incluso cuando una consulta posterior muestra la guía anulada: el intento conserva la guía base para recuperar su recibo.

400 permite corregir datos y preparar otro intento; 401 usa la limpieza existente; 403 distingue rechazo CSRF de permisos; 404 indica ausencia; 409 conserva borrador y no se interpreta exclusivamente como versión obsoleta. Recargar formulario con una consulta actual exige confirmación y descarta explícitamente el intento anterior. Una lectura no descarta una solicitud todavía en proceso.

Tras recibo válido se abre el detalle y se repiten GET de guía, cliente, crédito, página de cobranzas y movimientos administrativos cuando corresponda al rol. No se utiliza un replay histórico como estado actual. Un fallo del GET posterior no reenvía la escritura. Resultado temporal, comparación, formularios y peticiones se limpian al cerrar sesión, 401 o aviso de cierre de otra pestaña.

## Archivos propios de 04.3B-2

Nuevos:

- `frontend/src/app/guias/guia-operacion.ts`, `.html`, `.css`, `.spec.ts`.
- `frontend/src/app/guias/operacion-guia.model.ts`: contratos, lectura decimal y validación de recibos.
- `frontend/src/app/guias/operaciones-guia.service.ts`: transporte/permisos conocidos y resultado temporal.
- `dev/guias-financieras-chrome.mjs`: fixtures y escenario Chrome financiero.
- Este informe.

Modificados sobre el trabajo pendiente:

- `app.routes.ts`, `layout/layout.ts`: rutas, guardas y títulos.
- `guia-detalle.ts`, `.html`, `.css`: acciones y presentación de recibo separado de los GET actuales.
- `guias-csrf.interceptor.ts`: selección de las dos escrituras.
- `dev/clientes-chrome.tests.mjs`: modo `--finanzas-guias`, reutilizando el transporte CDP existente.

Sin traslados/eliminaciones. Los archivos propios del formulario básico y su modelo/pruebas, GuiasService y su informe se preservan. No se modifican fuentes de Clientes, Inicio, autenticación, Java, SQL, Flyway, package.json o package-lock.json.

## Verificación

Desde frontend: `npm.cmd run build` y `npm.cmd test`.

Desde la raíz, con la instancia Angular existente en 4200:

```powershell
node dev/clientes-chrome.tests.mjs --finanzas-guias
node dev/clientes-chrome.tests.mjs --correccion-guias
node dev/clientes-chrome.tests.mjs --gestion
node dev/clientes-chrome.tests.mjs --detalle-guias
node dev/clientes-chrome.tests.mjs --registro-guias
node --check dev/clientes-chrome.tests.mjs
node --check dev/guias-financieras-chrome.mjs
git diff --check
```

Chrome financiero intercepta toda solicitud API y utiliza únicamente dos guías en memoria, ajenas a cualquier ID persistente. Cuatro operaciones confirmadas simuladas: corrección v2 con liberación, corrección v1, anulación con aplicaciones y anulación sin aplicaciones; siete intentos incluyen rechazo del vendedor y replays tras respuestas perdidas de ambas operaciones. Verifica orden de compensaciones, crédito separado, CSRF renovado, ausencia de envíos dobles, GET sin adopción, perfiles, conservación de número, estado ANULADA y acciones ocultas, logout, teclado y 1280/375/320 px. Los fixtures fijan resultados acordes al backend; no implementan un cálculo financiero alternativo.

Las pruebas frontend no acreditan internamente el algoritmo de locks/compensación o la atomicidad SQL. Se inspeccionaron sus reglas en los servicios reales y se conservaron las pruebas Java existentes, sin ejecutarlas porque no se cambió backend. No se efectuaron escrituras persistentes, generadores, migraciones o reinicios de SQL/backend. Se detectó Angular activo en ::1:4200 y se reutilizó sin iniciar/detener otra instancia.

Incidencias corregidas: la compilación inicial de pruebas detectó NodeList sin iterador en el lib DOM configurado; se usó Array.from. El primer build informó 510.34 kB iniciales frente al umbral de advertencia de 500 kB; la carga del formulario al abrir sus rutas eliminó esa advertencia sin aumentar límites. No se debilitaron aserciones ni se aumentaron timeouts.

Los resultados finales y duraciones se registran al cierre de este informe.

## Validación real separada en Chrome — Product Owner

Plan futuro, no ejecutado. No utilizar ni alterar UX021-01, la guía anterior de S/ 1.50 o la guía usada en 04.3B-1. Crear cada escenario en clientes/guías ficticios exclusivos y claramente nombrados `PRUEBA UX043B2-M1`, `M2`, `A1`, `A2`, con fecha/hora. Registrar IDs/números y evitar suposiciones sobre IDs fijos o números de los fixtures automatizados.

1. Revisar estado/puertos antes de iniciar servicios; conservar los saludables. Entrar en Chrome, localhost:4200. No ejecutar generadores, migraciones ni bootstrap.
2. El PO debe autorizar y realizar la creación de las cuatro guías nuevas, con números disponibles elegidos manualmente y fechas no futuras en Lima. Para probar al vendedor, crear M1 autenticado como ese vendedor; actor y responsable no se eligen libremente desde estos formularios.
3. Los escenarios con aplicaciones requieren preparación manual autorizada mediante los contratos backend existentes; no existe una nueva pantalla de pagos en este incremento. No crear pagos automáticamente ni tomar aplicaciones de los datos protegidos. Si el PO no autoriza esa preparación, registrar M2/A2 como pendientes.

| Escenario exclusivo | Preparación manual autorizada | Operación desde Angular | Resultado esperado sin otros movimientos |
|---|---|---|---|
| M1 | Guía 100, sin pagos | Aumentar a 120 y después reducir a 80, cada vez con versión leída y motivo nuevo | Recibos v1; saldo 120 y luego 80; sin crédito generado |
| M2 | Guía 100; pago/aplicación inicial de 90 y otro de 10 registrado después | ADMINISTRADOR reduce a 80 | Recibo v2; libera primero 10 de aplicación más reciente y 10 de anterior; aplicado final 80, saldo 0, crédito liberado 20 |
| A1 | Guía 100, sin pagos | ADMINISTRADOR anula | HTTP 201, recibo propio v1; obligación/saldo 0; crédito liberado 0; número reservado |
| A2 | Guía 100, pago/aplicación de 40 | ADMINISTRADOR anula | Crédito liberado 40, obligación/saldo 0; pago original 40 conservado, sin reversión |

Para preparar M2/A2, el contrato existente es POST `/api/cobranzas`, con clienteId y guiaId exclusivos, monto, metodoPago, fechaPago válida, y modoDistribucion GUIA, sesión/CSRF/Idempotency-Key. Por ejemplo, A2 requiere un ingreso de 40 a su guía de 100; M2 dos ingresos distintos de 90 y 10, en ese orden de registro. Esa preparación es una escritura financiera adicional que debe decidir y ejecutar el PO; no se entrega ni ejecuta un script de carga. Revalidar estado e IDs antes de cualquier envío.

4. En M1, comprobar Cancelar antes de editar, importe sin cambios, motivo vacío y confirmación sin marcar: ninguno debe escribir. Probar importe positivo, dos decimales y ausencia de redondeos; no guardar valores extremos en Dev solo para probar precisión (cubierta por HTTP simulado).
5. En Network revisar GET CSRF → PATCH importe 200 o POST anulación 201 con Idempotency-Key → GET de detalle/crédito/movimientos. No copiar cookies, tokens ni credenciales al chat. Comprobar que el cuerpo no incluye datos de otras operaciones y distinguir version del recibo de version de guía.
6. En M2, comparar cada compensación con el recibo y los pagos fuente sin sumar sus importes como nuevos ingresos. Comprobar crédito disponible separado; no aplicarlo a otras guías. El resultado confirmado debe identificarse como el momento de la operación y la ficha debe consultar el estado actual.
7. En A1/A2, leer la advertencia y confirmar expresamente. Recargar el detalle: ANULADA, mismo ID/número, historial y pagos conservados, sin acciones de nueva anulación/corrección. No intentar reutilizar el número ni revertir los pagos para limpiar las pruebas.
8. Si se autoriza el ensayo de conflicto, abrir M1 en dos pestañas antes de cambiarlo; guardar una corrección y enviar el borrador anterior en la otra. Esperar 409, conservar datos y consultar antes de descartar/recargar expresamente. No asumir una causa única para 409 ni preparar otra clave a ciegas tras una respuesta incierta.
9. Probar LECTOR sin acciones y VENDEDOR sin anulación, sin guías ajenas y con rechazo para M2 por antecedentes. Un aplicado neto cero no elimina el antecedente. No crear liberaciones adicionales solo para reproducir ese caso: se cubre por simulación y reglas backend inspeccionadas.
10. Revisar 1280/375/320 px, Tab, checkbox, botones y menú/Escape; cerrar sesión durante un borrador y comprobar limpieza. No forzar desconexiones con escrituras persistentes para imitar el ensayo automatizado.

## Límites y pendientes de Angular 04

- Pendiente aceptación real de 04.3B-2 por el PO. Este informe no la sustituye.
- DTO actuales sin indicador completo de antecedentes: el servidor decide el rechazo del vendedor. No se añade un contrato nuevo.
- Las lecturas preexistentes del listado/detalle siguen usando números JavaScript y conservan su limitación de precisión para cantidades extremas. Formularios y recibos nuevos sí conservan literales exactos. No se recalculan saldos para corregir una lectura.
- Recibos v1 monetarios sin desglose de liberación; no se completa con supuestos. El historial de aplicaciones por guía continúa parcial por página y los movimientos de ajustes no son una auditoría completa antes/después.
- Una recarga forzada pierde la clave en memoria; reconciliar antes de otro intento. Los GET de distintas secciones no son una instantánea transaccional conjunta.
- Conciliación B–F y SQL 701/17803 sin causa raíz definitiva siguen abiertos. No se alteran recursos, locks, pool o timeouts.
- Para cerrar el alcance autorizado de Guías: revisión/aceptación manual, revisión final de los cambios acumulados y commit/push solo cuando se autoricen. Cambio de cliente, reversión de pagos, Cobranzas, Reportes y rediseño continúan fuera de este incremento; no se inician.

## Resultados finales

| Verificación | Resultado |
|---|---|
| Build final | Aprobado, **21.342 s**, sin errores ni advertencia de presupuesto; inicial **496.57 kB**, formulario diferido 15.84 kB |
| Suite Angular final | **397/397 aprobadas**, 12 archivos, cero fallos/omisiones; Vitest **40.60 s**, compilación 25.399 s |
| Casos nuevos | 76 de importe/anulación, adicionales a las 321 pruebas anteriores |
| Chrome `--finanzas-guias`, ejecución final | Aprobado, código 0, **6.65 s**; cuatro operaciones confirmadas simuladas, siete intentos |
| Chrome regresión | `--gestion`, `--correccion-guias`, `--detalle-guias`, `--registro-guias`: aprobados, códigos 0, 1280/375/320 px; detalle 6.50 s, otros comandos superaron el primer retorno de 10 s y terminaron correctamente |
| Sintaxis de ambos módulos Node y diff --check | Aprobados; únicamente avisos Git de normalización LF/CRLF |
| Java/integraciones SQL/validación real | No ejecutadas: backend sin cambios y datos persistentes protegidos |

No quedan fallos de las comprobaciones ejecutadas. Las ejecuciones previas de 388 y 395 casos fueron aprobadas; el resultado vigente es 397 tras completar los controles de recibos y lectura decimal. Los escenarios del PO permanecen pendientes.

Git final: rama/HEAD originales conservados. Acumulado de B-1 y B-2: ocho archivos rastreados modificados y catorce nuevos, sin staging, traslados, eliminaciones, commit ni push. B-2 agrega ocho archivos y modifica siete de la lista anterior; preserva el trabajo previo. No se inició/detuvo ningún servicio: Angular ya estaba activo y queda disponible para la revisión manual.
