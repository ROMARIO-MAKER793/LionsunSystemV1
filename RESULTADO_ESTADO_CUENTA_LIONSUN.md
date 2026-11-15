# Estado de cuenta consolidado

Base: auditoria-lionsun, HEAD 2644c7f48c94415dafde51776fd4254687cc32cc.

## Endpoint

GET /api/clientes/{clienteId}/estado-cuenta. Lectura global para VENDEDOR y
ADMINISTRADOR activos mediante Basic; CSRF vigente para escrituras. Cliente activo
o inactivo permitido, inexistente 404. No expone entidades ni información sensible.

Ejemplo ilustrativo:

```json
{
  "cliente": {"id": 1, "nombre": "Cliente ejemplo"},
  "deudaPendienteTotal": 1000.00,
  "cantidadGuiasPendientes": 1,
  "importeVigenteTotal": 1500.00,
  "totalAplicado": 500.00,
  "ultimoPago": {
    "pagoId": 4, "codigoPago": "PAGO-EJEMPLO", "cobranzaId": 4,
    "monto": 500.00, "metodoPago": "EFECTIVO",
    "fechaPago": "2026-01-02", "operacionId": 10,
    "registradoEn": "2026-11-14T17:00:00Z"
  }
}
```

Nombre actual del maestro; código ilustrativo sustituido por el real al consultar.
PEN, BigDecimal con escala 2 sin redondeo. Sin guías ni pagos: importes 0.00,
cantidad cero, ultimoPago null. Sin pagos se mantiene null aunque exista deuda.
Al liquidar conserva importe vigente, total aplicado y último pago.

## Cálculo y consultas

Por guía: vigente = INICIAL + CORRECCION_CARGO − CORRECCION_ABONO;
pendiente = vigente − aplicaciones. Sumar vigentes, aplicaciones y pendientes de
TODAS las guías, contando solo saldos positivos. Exigir exactamente un INICIAL,
vigente positivo, aplicaciones no negativas y saldo no negativo; inconsistencias
producen 500 genérico, sin truncar ni inventar valores. Los totales consolidados
no se limitan al máximo de una guía individual.

Cinco consultas de negocio:

1. Cliente con puerta compartida existente.
2. Todas sus guías con PESSIMISTIC_READ, retenidas hasta terminar.
3. SUM de ajustes firmados y SUM de indicadores INICIAL, agrupados por guía.
4. SUM de aplicaciones agrupadas por guía.
5. Pago unido a Cobranza y Operacion, limitado a uno mediante Pageable.

Los dos agregados se ejecutan por separado en SQL Server, filtrados por cliente
mediante Venta. No hay productos entre movimientos, N+1, COUNT total ni listas IN.
Solo se cargan guías y agregados por guía, no colecciones completas de movimientos.

Último pago: fechaPago DESC, pagoId DESC; no se une AplicacionPago. Conserva monto,
método, código e identidad originales. LocalDate efectiva y Instant técnico UTC
de Operacion se devuelven separados; una recepción registrada después con fecha
efectiva anterior no desplaza al pago de fecha efectiva más reciente.

## Concurrencia y límites

EstadoCuentaServiceImpl usa transacción readOnly y autorización por rol. Primero
puerta S del cliente, después todas las guías S, después movimientos. La puerta
sola no basta porque F3 también usa puerta S: las guías retenidas impiden que una
corrección monetaria altere el cálculo entre consultas. Pagos siguen tomando X
del cliente. Sin cambios al aislamiento global, versiones ni rutas de escritura.
Los locks se liberan al finalizar. No se presume orden físico de locks por ORDER BY.

El número de consultas es constante, pero filas, memoria y duración de locks
crecen con las guías del cliente. No se certifica rendimiento para cuentas grandes
ni se añaden índices sin evidencia. Contención por cliente, avisos Hikari y timeouts
anteriores permanecen abiertos; no se les asigna una causa no demostrada.

## Verificación

Java 21 explícito, Maven Wrapper offline, perfil integration y SQL Server
Testcontainers con base aleatoria efímera. Una ejecución de integración a la vez.
No se ejecutó la suite histórica completa ni se accedió a bases persistentes.

Primera ejecución: BUILD SUCCESS, 3 unitarias y 3 métodos de integración (dos
nuevos más bootstrap), sin fallos, errores u omitidas; 3 min 32 s totales.
EstadoCuentaTest: 1.642 s; clase de integración: 167.9 s.

- bootstrapCreatesOneAdministratorAndStoresOnlyBcrypt: 3.494 s.
- estadoCuentaTotalesYUltimoPago: 60.206 s.
- estadoCuentaBloqueosPagoYCorreccion: 13.910 s.

Cobertura: vacío/404/inactivo, autenticación ausente e inactiva, ambos roles,
cargo y abono F3 reales, abono parcial, liquidación, Directo/FIFO/MANUAL,
22 guías (fuera de una página predeterminada), desempate por ID, pago retroactivo,
fechas efectiva/técnica separadas, aplicaciones sin duplicar monto de pago,
ausencia de campos sensibles y texto de recibos JSON intacto. Hibernate
Statistics verifica exactamente cinco consultas de negocio, excluyendo autenticación.
Unitarias rechazan INICIAL ausente/duplicado, vigente cero, aplicación negativa y
sobreaplicación con 500, además del vacío y 404.

Espera determinista: sesiones JDBC retienen puerta X de cliente (pago) o puerta
S de cliente más X de guía (corrección). Se comprueba mediante esperas SQL que
GET permanece bloqueado; después del rollback devuelve la respuesta confirmada.

Segunda ejecución dirigida: BUILD SUCCESS, 3 unitarias repetidas y dos métodos de
integración (bootstrap más la nueva prueba), sin fallos, errores u omitidas.
Duración total 2 min 21 s; clase de integración 106.4 s.
estadoCuentaRetieneLecturaContraComandosReales: 22.383 s; bootstrap: 3.574 s.
Una transacción readOnly ejecuta el servicio y conserva sus locks; una corrección
monetaria HTTP real espera. La lectura repetida permanece idéntica. Al terminar,
la corrección confirma; se repite con un pago HTTP real y se comprueba el saldo
posterior 130 − 10 = 120. Las esperas se verifican con sesiones SQL, sin depender
solo de lanzar hilos simultáneamente.

En total: 3 unitarias distintas y 3 integraciones nuevas distintas aprobadas, más
bootstrap. Comandos: Maven Wrapper con -o -B -ntp -Pintegration,
-Dtest=EstadoCuentaTest y -Dit.test=LionsunSystemV1ApplicationIT# seguido de los
métodos enumerados en cada ejecución, objetivo verify. La segunda ejecución solo
añade la prueba de comandos reales; el código de producción no cambió entre ambas.
Evidencias locales ignoradas: target/cuenta.log, target/cuenta-comandos.log y
reportes Surefire/Failsafe. Hubo advertencias de prelogin antes de que SQL Server
estuviera listo; ambas ejecuciones aprobaron. No se observaron avisos Hikari de
starvation/validación ni deadlocks en estos logs. Esto no cierra observaciones previas.
V1–V7 aplicaron correctamente en las bases efímeras. git diff --check satisfactorio.

## Archivos y alcance

Nuevos: EstadoCuentaResponse, EstadoCuentaService, EstadoCuentaServiceImpl,
EstadoCuentaTest y este informe. Modificados: ClienteController, importación
explícita en LionsunSystemV1Application, VentaRepository, AjusteRepository,
AplicacionPagoRepository, PagoRepository y LionsunSystemV1ApplicationIT.
Sin traslados ni eliminaciones.

Sin migraciones ni cambios V1–V7, entidades, registro de pagos, huellas o recibos.
No incluye deudores, reportes, crédito, reversiones ni frontend. Sin commit ni push.
