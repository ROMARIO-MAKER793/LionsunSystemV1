# F4.1 — Cobranza simple

Base: auditoria-lionsun, HEAD 902ec4e39644d5b80b0027d917826d32f740e46d, árbol inicial limpio.
Sin commit ni push. Esta entrega no inicia F4.2.

## Contrato

POST /api/cobranzas, HTTP Basic, CSRF e Idempotency-Key obligatoria.
VENDEDOR y ADMINISTRADOR pueden registrar; el responsable y actor son el usuario autenticado activo.
Permite cobrar clientes activos e inactivos con deuda. La propiedad de la guía no restringe el cobro.
201 tanto en alta como replay, siguiendo la convención de altas existente.

```json
{
  "clienteId": 1,
  "guiaId": 10,
  "monto": 500.00,
  "metodoPago": "YAPE",
  "fechaPago": "2026-11-14",
  "referencia": "Referencia bancaria opcional",
  "observaciones": "Abono"
}
```

Ejemplo de recibo, con identificadores ilustrativos y deuda previa 1500:

```json
{
  "versionContrato": 1,
  "operacionId": 25,
  "cobranzaId": 3,
  "pagoId": 3,
  "aplicacionId": 3,
  "codigoPago": "PAGO-25-1",
  "monto": 500.00,
  "metodoPago": "YAPE",
  "fechaPago": "2026-11-14",
  "fechaAplicacion": "2026-11-14",
  "importeAplicado": 500.00,
  "saldoPendiente": 1000.00
}
```

400: datos inválidos, falta de cabecera, centavos inexactos o fecha futura.
401: autenticación ausente/inválida/inactiva; 403: CSRF o rol no autorizado.
404: cliente o guía inexistente. 409: guía de otro cliente, sobrepago,
clave reutilizada con otro contenido, versión antigua o corrección con antecedentes.
Errores de integridad internos: 500 sin SQL ni parámetros en el cuerpo.
Métodos: EFECTIVO, YAPE, PLIN, TRANSFERENCIA_BCP.
No se acepta un responsable de negocio desde el request; referencia no es código de pago.

## Modelo y migraciones

Se activan explícitamente Cobranza, Pago y AplicacionPago con sus tres repositories.
El total activo pasa a nueve entidades/repositories, sin ampliar el component scan raíz.
Cobranza conserva cliente, responsable, operación y observaciones; Pago conserva
cobranza, posición, código backend, monto, método, fecha y referencia; AplicacionPago
conserva pago, guía, operación, secuencia, monto y fecha. Originales @Immutable,
columnas updatable=false y sin cascadas de eliminación ni API de edición financiera.

V6 crea cobranza/pago, sus FK, CHECK y UQ; habilita REGISTRAR_COBRANZA y lo exime
del motivo obligatorio de correcciones. Añade pago_id al historial, su FK e índice,
y amplía el CHECK de objetivo único. V7 crea aplicaciones y sus restricciones/índices.
No cambia V1–V5, POM, configuración de datasource ni aislamiento global.
No existen columnas de saldo, crédito o total aplicado persistido.

## Atomicidad, idempotencia y concurrencia

PagoServiceImpl reemplaza el CRUD antiguo y coordina el caso de uso; el controller
depende de PagoService. EjecutorOperacion conserva su algoritmo y frontera:
reserva + cobranza + pago + aplicación + historial + recibo, todos juntos.
Sin transacción exterior ni REQUIRES_NEW. Un fallo revierte también la clave.
La huella incluye cliente, guía, monto normalizado, método, fecha y textos normalizados.
No incluye código generado ni fecha de aplicación calculada por servidor.
UQ actor/tipo/clave y replay del recibo original evitan ejecutar nuevamente efectos.
El código PAGO-<operacionId>-1 separa identidad interna de referencia externa y
queda protegido por UQ; es estable para el único ítem del comando.
Una nueva clave representa otro cobro: no se promete deduplicar referencias bancarias.

Orden: reservar operación, bloquear cliente, bloquear guía, revalidar pertenencia
y saldo, adquirir PESSIMISTIC_FORCE_INCREMENT antes de insertar hijos y guardar efectos.
Correcciones bloquean la misma guía antes de comprobar antecedentes y versión.
La versión aumenta con cada pago; el request de cobranza no recibe versión y se
valida contra saldo confirmado bajo lock. Las correcciones conservan sus versiones.
Los GET conservan PESSIMISTIC_READ hasta terminar movimientos y aplicaciones;
la página consulta aplicaciones en un lote agregado independiente de ajustes.
No se mezclan colecciones mediante joins multiplicativos ni se agrega una query por guía.

## Regla temporal y fechas

BarreraFaseSinPagos y sus pruebas de composición se sustituyen por existsByVentaId
bajo bloqueo de guía. Cualquier aplicación histórica bloquea correcciones básicas
y monetarias para ambos roles, incluso aunque en fases futuras su neto llegue a cero.
No se filtra por saldo positivo ni por estado. Sin antecedentes se conservan reglas F3.
No se implementan compensaciones para habilitar correcciones administrativas ahora.

FechaPago no futura según Clock del servidor en America/Lima. FechaAplicacion es
el día de registro en Lima: no precede al pago ni a la entrega de guía; se comprueba
entrega no futura. Se acepta pago retroactivo sin límite fijo. Instante técnico y
actor se obtienen de la operación. El replay conserva las fechas y el saldo originales.
El saldo actual se consulta por GET y puede diferir del recibo histórico.
No se modifica inicial, ajustes, importe vigente o docenas al cobrar.

## Verificación

Java 21 explícito: JetBrains Runtime 21.0.8; Maven Wrapper offline y ejecuciones
secuenciales. SQL Server 2022 CU20 en Testcontainers, bases aleatorias nuevas,
ContainerOnlyDriver, Flyway V1–V7 y Hibernate validate. Nunca bases persistentes.

- Unitarias vigentes: 13 aprobadas, 0 fallos/errores/omisiones:
  CorreccionImporteGuiaTest 3, GuiaConsultaTest 4, GuiaListadoTest 4 y
  SaldoCobranzaTest 2. Primer conjunto de 11: Maven 49.416 s; las dos nuevas
  unitarias se incorporaron y aprobaron en la segunda ejecución integrada.
- Integración segunda ejecución: 5 aprobadas, 0 fallos/errores/omisiones;
  Maven 6 min 18 s, clase JUnit 335.0 s. Casos: composición/migraciones,
  bootstrap, rutas antiguas ausentes, cobranzaSimpleAtomica (50.124 s) y
  carrerasCobranzaYCorrecciones (40.908 s).
- Integración tercera ejecución: 4 aprobadas, 0 fallos/errores/omisiones;
  Maven 2 min 35 s, clase JUnit 129.336 s. Bootstrap (4.249 s),
  correccionMonetariaGuias (54.174 s), lectores frente a corrección (7.884 s)
  y lectores frente a pagos (9.634 s). También repite las 2 unitarias de saldo.
- Son ocho métodos de integración distintos entre los conjuntos aprobados;
  bootstrap repetido y unitarias repetidas no se cuentan como casos nuevos.

Se verifica abono parcial, liquidación, cliente distinto/inactivo, métodos,
fechas futuras, centavos/rango, CSRF, autenticación inactiva, falta de clave,
replay normalizado y posterior a otros pagos, conflicto de huella, actor auditado,
originales/docenas preservados y saldos/versiones en los tres GET.
Los fallos inducidos en aplicación, historial y recibo revierten operación,
cobranza, pago, aplicación, historial y versión; la clave fallida puede reutilizarse.
SQL comprueba CHECK, FK, unicidad del código y composición exacta de nueve tipos/repos.
Carreras con sesiones independientes observadas bloqueadas: dos pagos por encima
del saldo, misma clave simultánea, pago contra corrección monetaria y básica.
Si la corrección básica confirma primero, el pago puede confirmar después;
si el pago confirma primero, la corrección se rechaza. La monetaria que reduce
por debajo del abono y el pago no pueden confirmar ambos. Versiones antiguas se rechazan.
Las lecturas retienen locks mientras consultan movimientos y aplicaciones, antes
de permitir al escritor confirmar; no se aumentaron timeouts ni se cambió aislamiento.

### Incidencias conservadas

Primera integración: 7 métodos, 4 aprobados, 2 fallos y 1 error; Maven 12 min 39 s.
Un fallo era una expectativa incorrecta en la carrera contra corrección básica
(esperaba siempre 409, pero el orden básico→pago permite 200/201). Se corrigió la
expectativa para exigir resultados seriales válidos; se mantiene el rechazo de
versiones antiguas. El test modificado aprobó en el segundo conjunto.
El error de F3 fue TimeoutException esperando un GET después de rollback (20 s).
El otro fallo fue un 500 en el reintento posterior a rollback; el log contiene
HY008 y TransactionTimedOutException en consultas de Venta/aplicaciones.
La causa de esos timeouts sigue sin confirmarse. No se atribuye automáticamente
a memoria ni se los declara regresión funcional demostrada.

Se capturó un stack con autenticación esperando consulta SQL. Los intentos de
consultar DMV desde shell tuvieron errores de sintaxis y el contenedor ya había
cerrado al completarse el último intento; no hay una captura SQL válida que pruebe
el bloqueante original. Se añadió diagnóstico de esperas para peticiones de
escritura que superan 10 s, sin aumentar el límite de ninguna transacción.
En el segundo arranque se observó lentitud incluso antes de la aplicación:
V3 en base vacía tardó más de un minuto; memoria libre del host ~814 MiB sobre
~7.67 GiB visibles y SQL Server ~1.045 GiB de su límite 3 GiB. Son observaciones,
no prueba de causalidad. Los dos conjuntos posteriores aprobaron sin cambios de
producción respecto del primero; no reaparecen HY008, TransactionTimedOutException,
SQL 1205 o avisos Thread starvation en esos dos logs.

Hubo avisos prelogin durante arranques, avisos Mockito sobre agente dinámico y
CHECK/UQ rechazados intencionalmente por las pruebas negativas.
Omitidas: suite histórica completa C8, smoke y fases fuera de alcance.
No se ejecutaron benchmarks ni se certifica comportamiento bajo carga productiva.
Un solo SQL Server por vez. Al cierre docker ps vacío y sin procesos Maven/Failsafe.

Evidencias ignoradas en target: f41-unit.log, f41-integration.log (primer intento),
f41-integration-second.log y f41-integration-third.log; XML first/second/third,
f41-concurrency-first/second.txt y f41-threads.txt. Solo los conjuntos seleccionados
se contabilizan; XML históricos restantes no son evidencia de esta entrega.

Estado Git: auditoria-lionsun, HEAD original conservado, cambios sin staging,
commit ni push. git diff --check correcto; V1–V5 y ejecutor/huella sin cambios.

## Archivos

Nuevos: Cobranza, CobranzaRepository, RegistrarCobranzaRequest,
ReciboCobranzaResponse, CobranzaController, ManejadorErroresCobranza,
V6, V7, SaldoCobranzaTest y este informe.
Adaptados: Pago/AplicacionPago/MetodoPago, PagoService/PagoServiceImpl,
PagoRepository/AplicacionPagoRepository, HistorialCambio, composición de arranque,
persistencia/seguridad, GuiaServiceImpl/GuiaMapper, tres unitarias existentes y
LionsunSystemV1ApplicationIT.
Retirados: AplicacionPagoService/Impl, PagoMapper/AplicacionPagoMapper y
BarreraFaseSinPagos/Test; no se mantienen servicios CRUD paralelos para dinero.
Los DTO antiguos sin consumidores permanecen inactivos; no son contratos HTTP F4.1.
Sin traslados ni cambios a módulos ajenos al flujo y su soporte necesario.

## Límites

Una cobranza, un pago y aplicación íntegra a una sola guía. Sin excedentes ni
crédito, FIFO, métodos mixtos, reversiones, compensaciones, solicitudes o reportes.
F4.2 y F5 requieren autorizaciones separadas; no se ejecutan por esta entrega.
Las garantías SQL de saldo entre filas dependen del protocolo transaccional del
servicio, no de CHECK con sumas externas. No se accedió a bases persistentes.