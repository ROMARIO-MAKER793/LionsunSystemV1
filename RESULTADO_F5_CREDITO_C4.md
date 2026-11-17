# F5-CREDITO / C4 — Aplicación explícita del crédito

Base: auditoria-lionsun, HEAD f47a4b5b4124ef2afcc777bb066c0de76ac4bc57,
árbol inicial limpio. Estado: IMPLEMENTADO Y VERIFICADO mediante pruebas dirigidas.
Sin commit/push; pendiente de revisión del responsable. No se inicia C5.

## Reglas y contrato

POST /api/clientes/{clienteId}/credito/aplicaciones, HTTP201 JSON,
Idempotency-Key obligatoria. Basic y CSRF existentes; VENDEDOR y ADMINISTRADOR
en HTTP y servicio, actor activo derivado de autenticación. Request:

```json
{"guiaId":123,"monto":300.00,"motivo":"Aplicar saldo"}
```

Solo una guía; sin MANUAL ni distribución entre guías. No recibe fuentes, actor,
saldo o fecha efectiva. Motivo obligatorio normalizado, máximo1000; monto positivo,
decimal(19,2) representable sin redondeo. Fecha efectiva del servidor derivada del
instante de operación en America/Lima. Cliente/guía inexistentes404, pertenencia
incompatible409, crédito/saldo insuficiente o guía saldada409; datos inválidos400,
autenticación inválida401 y rol/CSRF403. Inconsistencia financiera500 genérico.

Ambos roles aplican crédito existente a deuda antigua de inactivos. No cambia
la prohibición de nuevas guías ni la política C3 para ingresar dinero nuevo.

Recibo específico versión1: operacionId,clienteId,guiaId,actorId,registradoEnUTC,
fechaEfectiva,motivo,importeTotalAplicado, aplicaciones con aplicacionId/pagoId/
codigoPago/secuencia/importeAplicado, creditoRestante y saldoGuia al confirmar.
Resultado original inmutable; replay no reconstruye saldos.

## Modelo y responsabilidades

AplicacionCreditoServiceImpl valida entrada, deriva actor y utiliza EjecutorOperacion.
Dentro de su callback adquiere puertaX, valida todos los pagos con C1, bloquea
la guía, selecciona fuentes y persiste AplicacionPago contra originales.
No crea Pago,Cobranza,Ajuste,tabla de crédito ni otro ingreso. No altera monto,
método o fecha de pagos originales ni último ingreso real.

CreditoConsultaService.disponibilidad expone internamente la misma validación
financiera antes privada de C1, con total y fuentes completas inmutables. C1 conserva
su JSON paginado y sus cálculos. Se consume fechaPagoASC/pagoIdASC, sin límite de
página. Se usan secuencias consecutivas globales de la operación, todas sobre la
misma guía. Cualquier insuficiencia rechaza el comando entero.

## V9

V9__aplicar_credito.sql amplía exclusivamente ck_operacion_tipo para admitir
APLICAR_CREDITO conservando los ocho tipos previos. ck_operacion_motivo vigente
ya exige motivo para ese tipo: no se modifica. Sin cambiosV1–V8, entidades,
restricciones de aplicación, compensación o reversión.

## Transacción, idempotencia y auditoría

Ejecutor resuelve replay/reserva operación antes de puertaX. La guía se bloquea
mediante servicio vigente y FORCE_INCREMENT antes de insertar hijos. Sin locks
exclusivos adicionales sobre pagos ni transacción exterior/REQUIRES_NEW.
Validación final relee crédito y saldo y exige reducción exacta por el importe
solicitado. Operación, aplicaciones, versión de guía, historial y recibo son atómicos.

Tipo/huella nuevos APLICAR_CREDITO, esquema canónico existente versión1 con
clienteId,guiaId,monto en dos decimales y motivo normalizado. No se incluyen
fuentes o saldos mutables. Replay original antes de evaluar saldos, conflicto409
si cambia contenido. Huellas históricas intactas.

Auditoría: una fila con objetivo clienteId (ningún otro objetivo simultáneo),
antes con crédito/saldo, después con recibo completo que identifica guía, fuentes,
actor,motivo,importe,operación e instante. C4 no se audita como cobranza nueva.

## Compatibilidad y concurrencia

C1 deriva crédito de aplicaciones netas; movimientos ya expone operación creadora.
C2 muestra aplicaciones POSTERIOR y permite revertir cada pago fuente, compensando
únicamente sus netos y reabriendo deuda sin borrar aplicaciones. RecibosC3 intactos.
Listado de deudores conserva su estrategiaSNAPSHOT; solo el fixture habilita
SNAPSHOT en su base efímera propia.

El camino de escritura solo consulta proyecciones financieras, sin JOIN a
metadatosOperacion. Se conserva la precaución del deadlockC2 demostrado.
Carreras preparadas: C4/C4, C4/C3, C4/reversiónC2; dos clientesHTTP/cookies
independientes y barreras antes de transacciones. Replay renueva CSRF con el
mismo clienteHTTP. No se aumentan timeouts ni se añaden reintentos.

## Verificación por etapas

1. Compilación main/tests y15unitarias aprobadas: AplicacionCreditoTest4,
   CreditoConsultaTest5,EstadoCuentaTest3,HistorialCobranzaTest3; cero fallos,
   errores u omitidos; Maven42.405s. Cubre dinero inválido, motivo, rechazo sin
   consumo parcial, huella normalizada/replay sin saldos,101fuentes de centavos,
   secuencia global y fecha efectiva Lima.
2. V9/preparación: BUILD SUCCESS,1 método creditoC4Migracion aprobado,
   cero fallos/errores/omitidos; Maven1min50s, clase83.55s. Se comprueba V9,
   inserción APLICAR_CREDITO con motivo válida y sin motivo rechazada por SQL;
   esas inserciones se revierten. Cliente/guía de preparación y pool también
   correctos. Evidencias target/c4-migracion.log y c4-migracion.xml.
3. Consumo/consultas/reversión y validaciones/rollback: BUILD SUCCESS,2 métodos
   aprobados,0 fallos/errores/omitidos; Maven2min55s. Método de fuentes40.774s,
   validaciones48.287s. Evidencias target/c4-funcional.log y c4-funcional.xml.
   Ejemplos comprobados:
   fuentes250/50/100 por fecha eID; consumo300.25 deja99.75 de crédito y499.75
   de deuda sobre guía800; consumo exacto restante deja deuda400; revertir fuente250
   reabre a650 sin alterar los otros pagos. Se confirmó ausencia de nuevos Pago/
   Cobranza y últimoPago idéntico; aplicaciones POSTERIOR con APLICAR_CREDITO,
   movimientosC1,estado de cuenta,deudores y replay exacto tras revertir fuente.
   También400/404/409,CSRF403, fuente revertida sin crédito, cliente inactivo,
   tres inyeccionesCHECK (aplicación/auditoría/recibo) con rollback de todas las
   filas, saldo y crédito original intactos; misma clave luego confirma201.
4. Carreras: BUILD SUCCESS,1 método aprobado con3escenarios,0 fallos/errores/
   omitidos; Maven2min52s, clase148.0s, método58.030s. La primera
   solicitud al host de herramientas no inició Maven ni generó log; se confirmó
   ausencia de JVM/contendor antes del inicio efectivo. No fue repetición de prueba.
   C4/C4 dio201/409: aplicado80, deuda120, crédito20,1pago original; operación
   perdedora ausente. C4/C3 dio201/201: deuda70, crédito20,2pagos reales (solo
   el segundo corresponde al ingreso nuevo C3). C4/reversión dio201/201:
   aplicaciones compensadas, deuda200 y crédito0,1pago original. ReplaysC4
   idénticos, incluso tras reversión; pool sin conexiones prestadas/esperas.
   Evidencias target/c4-carreras.log,c4-carreras.xml,c4-carrera-0/1/2.txt.
5. Regresión limitada C3/MANUAL y seguridadC4: BUILD SUCCESS,4 métodos aprobados,
   cero fallos/errores/omitidos; Maven3min11s, clase163.8s. Bootstrap4.240s,
   MANUAL50.803s, distribuciónC3/consultas47.804s, seguridadC4 7.065s.
   Confirmados401 sin autenticación o con usuario inactivo,400 sin clave,
   autorización de servicio denegada sin rol, sin operacionesC4 indebidas.
   C3 volvió a verificar GUIA→FIFO, excedentes, pago sin deuda, crédito previo
   intacto, recibo4, replay, C1, historial/reversiónC2 y deudores; MANUAL mantiene
   recibo3/selección/replay. Evidencias target/c4-regresion.log y c4-regresion.xml.

Se usa exclusivamente Java21 explícito, MavenWrapper offline, SQLServer efímero
Testcontainers y ContainerOnlyDriver; JPAvalidate. Sin procesos Maven paralelos
ni suite histórica completa. La expectativa del test de esquema se actualiza a9,
sin cambiar tablas esperadas. No se repiten integraciones largas automáticamente.

## Riesgos y alcance

Observaciones históricas Hikari/JDBC y pausas siguen sin causa completamente
demostrada. Sin cambios de pool,timeouts,aislamiento o seguridad global.
Validación/memoria proporcional a todos los pagos del cliente, sin benchmark
para cuentas grandes. No se certifica ausencia universal de deadlocks.
No MANUAL C4, solicitudes, nuevas ventas a inactivos,C5,Angular o bases persistentes.

Archivos nuevos: V9,AplicarCreditoRequest,ReciboAplicacionCreditoResponse,
AplicacionCreditoService,AplicacionCreditoServiceImpl,AplicacionCreditoTest y este informe.
Modificados: CreditoConsultaService/Impl,CreditoController,LionsunSystemV1Application
y LionsunSystemV1ApplicationIT. Sin traslados/eliminaciones ni commit/push.

## Cierre de verificación

Balance:15 unitarias y8 métodosIT distintos aprobados, sin fallos, errores u
omitidos en las ejecuciones dirigidas. Una sola ejecución de cada grupo; no se
repitieron pruebas largas ni se ejecutó la suite histórica completa.
Comandos: Wrapper -o -B -ntp; unitarias con -Dtest=AplicacionCreditoTest,
CreditoConsultaTest,EstadoCuentaTest,HistorialCobranzaTest y objetivo test.
Integración con -Pintegration y -Dit.test=LionsunSystemV1ApplicationIT# seguido
de los métodos de cada etapa unidos por +; objetivos test-compile
failsafe:integration-test failsafe:verify. En grupos de varios métodos se usa
-Dfailsafe.skipAfterFailureCount=1. No se modifica el POM.

Revisión financiera: aplicaciones positivas y completas, crédito/saldo disminuyen
exactamente lo solicitado, múltiples fuentes conservan trazabilidad, revertir
una fuente neutraliza solo su dinero, reintentos no agregan aplicaciones o ingresos.
La consultaC1 comparte un único cálculo validado con C4; su paginación HTTP
permanece intacta. Operación y recibo C4 usan tipo propio y motivo obligatorio.
El recibo1 nuevo es independiente de versiones1–4 de cobranzas históricas.

No se observaron1205,HY008,starvation o invalidaciones de conexiones en los
cuatro logs de integración de este incremento. Se conservan avisos prelogin,
Mockito/JVM y CHECK deliberados; no se atribuye causalidad no demostrada.
No hay garantía universal de ausencia de deadlocks ni benchmark de cuentas grandes.
Las observaciones históricas Hikari/JDBC permanecen abiertas.

Git: auditoria-lionsun, HEAD originalf47a4b5b4124ef2afcc777bb066c0de76ac4bc57;
5 archivos modificados y7 nuevos (incluido este informe), sin staging/commit/push.
git diff --check correcto; solo avisosLF/CRLF. Sin modificacionesV1–V8,
seguridad global,SNAPSHOT,entidades o recibos/huellas anteriores. Sin secretos
o temporales incorporados; evidencias ignoradas en target. Docker ps vacío y
sin procesos Maven/Surefire/Failsafe al cierre. No quedan pruebas esenciales
pendientes del alcance dirigido aprobado; implementación detenida para revisión.
