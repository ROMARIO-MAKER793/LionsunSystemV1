# Corrección monetaria de guías con pagos

Base: auditoria-lionsun, 2374f2265dc51e9459d1fe3fcbfab57b306d7e8c; árbol inicial limpio.
Estado: IMPLEMENTADO Y VERIFICADO mediante pruebas dirigidas. Sin commit ni push.

## Alcance y reglas

PATCH /api/guias/{id}/importe conserva request {version,motivo,nuevoImporte},
Idempotency-Key obligatoria, Basic y CSRF. Nuevo importe positivo decimal(19,2),
sin redondeos, motivo normalizado obligatorio hasta1000 caracteres, versión
vigente, diferencia monetaria no nula. Vendedor solo guía propia sin ninguna
aplicación histórica; antecedente, aunque neto cero, continúa devolviendo409.
Administrador admite guías propias/ajenas con antecedentes. Corrección básica,
cliente de guía, fechas de entrega, anulaciones y retroactividad no se amplían.

## Algoritmo y transacción

EjecutorOperacion resuelve replay/reserva antes de efectos. Descubrimiento escalar
del cliente, puerta X existente, lock de guía, revalidación de pertenencia/rol/
versión, importe vigente y netos. Se valida crédito completo del cliente antes
de compensar. El incremento forzado de versión precede inserciones hijas.

A=aplicado neto válido, N=nuevo importe; liberar=max(0,A-N), aplicadoFinal=A-liberar,
saldoFinal=N-aplicadoFinal. Se calcula únicamente después de validar el saldo
anterior. Ajuste por diferencia absoluta como CORRECCION_CARGO/ABONO; ningún
Pago/Cobranza nuevo. Sin consulta de saldo durante sobreaplicación transitoria.
Se releen obligación/saldo y crédito después de todas las compensaciones;
inconsistencia hace rollback de ajuste, compensaciones, versión, auditoría y recibo.

PlanCompensacionGuia ordena por registradoEn DESC, operaciónID DESC, secuencia
DESC, aplicaciónID DESC. Descuenta compensaciones previas, omite netos cero y
permite liberar parcialmente la última aplicación necesaria. No usa fecha del
pago ni presupone que el orden técnico equivale a commit. La fecha efectiva se
deriva del instante de operación en America/Lima; instante técnico permanece UTC.

## Consultas y dependencias de locks

AplicacionPagoRepository.financierasPorGuia trae solo aplicación/fuente/cliente,
operación/secuencia/fecha/monto y compensado acumulado por aplicación; no combina
filas de hijos multiplicando importes. Los instantes originales se buscan por
ID y se cachean dentro del comando. instanteOriginal usa FORCESEEK sobre la
clave existente de Operacion para evitar un scan de reservas ajenas que esperan
la puerta X. No es un nuevo lock ni cambia aislamiento; las operaciones leídas
son las ya referenciadas por aplicaciones confirmadas antes de esta corrección.
Se extraen componentes UTC como texto ISO y se interpretan con offset UTC.
No se reutilizan proyecciones de historial enriquecido ni se agrega auditoría
al camino financiero. Esta revisión estática precedió a las carreras; su
evidencia real se registra más abajo. No se afirma que exista benchmark o prueba formal
de todos los planes/intercalados de SQL Server.

## Recibos, idempotencia y auditoría

Sin antecedentes se conserva ReciboGuiaResponse v1. Con antecedentes se emite
ReciboCorreccionImporteResponse v2: version,operacionId,guia,clienteId,actorId,
motivo,importeAnterior,nuevoImporte,diferencia,ajusteId,aplicadoAnterior,
aplicadoFinal,saldoPendienteFinal,compensaciones,creditoLiberado,fechaEfectiva,
registradoEn,versionGuia. Cada compensación identifica compensacionId,
aplicacionId,pagoId,monto. Crédito liberado es propio de la operación, no el
disponible total del cliente. El snapshot guia contiene la versión y saldo final.

Se conserva el tipo CORREGIR_IMPORTE_GUIA y su huella histórica sin añadir
campos ni cambiar normalización. Replay devuelve el JSON guardado antes de
calcular saldos, incluso tras nuevas cobranzas/reversiones. Misma clave con
contenido diferente devuelve409. Una auditoría con objetivo venta_id; actor,
motivo e instante en operación, cliente y fuentes en recibo/snapshot posterior.
No se mezclan varios objetivos en una fila. Registros históricos no se reescriben.

## Compatibilidad

C1 deriva mayor disponible del menor aplicado neto de los pagos originales.
C2 descuenta compensaciones anteriores antes de revertir remanentes. C3 conserva
dinero real/distribución/recibos. C4 puede consumir crédito liberado expresamente;
ninguna creación de guía lo consume. C5 se reutiliza como oráculo independiente
por guía/pago/cliente, contrastado con GET de guías, crédito, movimientos,
historial, estado de cuenta y deudores. Migraciones V1–V9 intactas, sin V10.

## Verificación

Java21 explícito, Maven Wrapper offline. PlanCompensacionGuiaTest(4),
CorreccionImporteGuiaTest(3), SaldoCobranzaTest(2), GuiaConsultaTest(4),
GuiaListadoTest(4):17 aprobadas,0 fallos/errores/omitidas, Maven50.093s.
Evidencia local ignorada: target/cor-unitarias.log.
Integración básica sin pagos (bootstrap y correccionMonetariaGuias):2 métodos
aprobados,0 fallos/errores/omitidos, Maven2min50s. Conserva v1, validaciones,
versiones, replay y rollback históricos. Evidencia target/cor-basicas.log/.xml.

correccionConPagosCicloFinanciero:1 método aprobado,0 fallos/errores/omitidos,
Maven3min26s. Evidencia target/cor-ciclo.log/.xml. Pago fuente300 disponible,
guías100+100, cobranza10 inicial y C4 de40+30 sobre la primera: deuda120/crédito230.
Aumento120: deuda140/crédito230. Reducción100: deuda120/crédito230, sin liberar.
Reducción50 compensa30 de C4 más reciente: deuda100/crédito260. Reducción40
omite esa aplicación ya neutralizada y compensa10 de la anterior: deuda100/
crédito270. C4 aplica20 a la otra guía: deuda80/crédito250. Reversión del pago300
compensa solo sus netos restantes50, no lo previamente liberado40: deuda130,
crédito0, dinero vigente10/aplicado neto10. Originales310-revertidos300=10+0.
Diez replays exactos tras reversión, historial, eventos C1, estado de cuenta,
deudores, versiones, auditoría y pool aprobados. Rechazo del vendedor y clave
conflictiva no dejan efectos.

correccionConPagosRollback:1 método aprobado,0 fallos/errores/omitidos,
Maven2min10s. Evidencia target/cor-rollback.log/.xml. Guía100 íntegramente pagada:
fallos controlados por CHECK temporal del fixture efímero en compensación,
auditoría y recibo causan500 esperado y restauran filas financieras, versiones y
operaciones. La misma clave puede reintentarse: reducción80 deja saldo0/crédito20.
Reversión posterior deja deuda80/crédito0 y todas las aplicaciones neutralizadas;
vendedor sigue rechazado409 sin efectos. Administrador aumenta a90 con v2 y
compensaciones vacías. Replays de corrección previa/reversión/nueva corrección
inmutables, auditoría y pool aprobados. Las restricciones inducidas se retiraron
en finally exclusivamente en la base efímera.

correccionConPagosCarreras:1 método con4 carreras aprobado,0 fallos/errores/
omitidos; Maven3min45s, método157.405s. Evidencia target/cor-carreras.log/.xml y
target/cor-carrera-0.txt hasta cor-carrera-3.txt. Resultado observado:

| Contendiente | Corrección | Otra operación | Deuda final | Crédito final |
|---|---|---|---|---|
| Cobranza C3 por20 | 409 | 201 | 20 | 90 |
| Aplicación C4 por20 | 409 | 201 | 20 | 70 |
| Reversión C2 | 200 | 201 | 50 | 0 |
| Otra corrección a70 | 409 | 200 | 10 | 90 |

Las peticiones partían de guía100/aplicado60/fuente150 y la primera corrección
solicitaba50. El fixture admite los órdenes seriales válidos, sin forzar ganador.
Cada barrera comprueba ausencia de transacción; clientes HTTP con CSRF propio,
sin conexiones/locks retenidos por la coordinación. Los conflictos no dejan
operación confirmada; éxitos tienen replay exacto, auditoría única y snapshots
financieros/versiones estables. C5 y todos los GET conciliaron después de recibir
ambas respuestas. Pool activo0/en espera0. No se observaron 1205 o HY008.
No se obtuvo una traza SQL del orden de locks: se verifica protocolo en código
y consistencia de los resultados reales, no todos los intercalados posibles.

En revisión se añadió un caso dirigido de varias fuentes compensadas dentro de
la misma corrección. No repite las pruebas aprobadas. El monitor se reinició
antes de lanzarlo: se verificó ausencia de
log/proceso/contenedor, conservando código y evidencias previas, antes de iniciar
la única ejecución real.

correccionConPagosMultiplesFuentes:1 método aprobado,0 fallos/errores/omitidos,
Maven2min20s, target/cor-multiples.log/.xml. Guía100 pagada por P1=40 (fecha02/01)
y P2=60 registrado después (fecha01/01). Corrección a20 compensa primero60 de
P2 y después20 de P1: crédito80, saldo0, disponibles P1=20/P2=60. Demuestra orden
técnico frente a fecha efectiva del pago y liberación parcial entre varias fuentes
en un solo comando. Revertir P1 compensa solo sus20 netos restantes: deuda20,
crédito60 exclusivamente de P2. Conservación100-40=0+60. Cuatro replays exactos,
consultas, auditoría, versiones y pool aprobados.

## Revisión final

17 unitarias y6 métodos de integración aprobados (incluye bootstrap y4 carreras
en un método);0 fallos/errores/omitidos. Cada integración dirigida se ejecutó una
sola vez; no hubo repetición automática tras fallo. No se ejecutó suite histórica.
Se actualizaron solo expectativas antiguas de prohibición administrativa:
la prohibición monetaria histórica se comprueba para vendedor; las correcciones
básicas permanecen restringidas. Nuevas integraciones verifican permiso admin.

Archivos modificados: AplicacionPagoRepository.java, GuiaServiceImpl.java,
LionsunSystemV1ApplicationIT.java, CorreccionImporteGuiaTest.java,
GuiaConsultaTest.java, GuiaListadoTest.java, SaldoCobranzaTest.java. Los cuatro
últimos adaptan constructor y el test de prohibición histórica al nuevo permiso.
Creados: ReciboCorreccionImporteResponse.java, PlanCompensacionGuia.java,
PlanCompensacionGuiaTest.java y este informe. No se trasladaron/eliminaron archivos.

Rama auditoria-lionsun, HEAD2374f2265dc51e9459d1fe3fcbfab57b306d7e8c:
7 modificados y4 nuevos; sin staging, commit ni push. git diff --check correcto.
Sin cambios V1–V9, seguridad, SNAPSHOT, configuración de zona o aislamiento.
Sin secretos ni temporales añadidos; logs y XML están en target ignorado.
Revisión de procesos posterior: sin Maven/Failsafe ni contenedores activos.

## Riesgos y pendientes

Incidentes históricos Hikari/JDBC sin causa completa demostrada; cuentas grandes
sin benchmark. La consulta por instante añade una búsqueda por operación distinta;
la caché solo dura el comando. No se aumentan timeouts/conexiones ni se cambian
seguridad global, SNAPSHOT o aislamiento. No se ejecutó la suite histórica completa.
Los logs conservan avisos de prelogin durante arranque del contenedor; las
integraciones terminadas aprobaron, sin atribuir una causa a incidentes históricos.
