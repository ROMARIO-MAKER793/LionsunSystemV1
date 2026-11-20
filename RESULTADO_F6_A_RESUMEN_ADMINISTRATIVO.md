# F6-A — Resumen administrativo

Base: auditoria-lionsun, e7b852b156ea066c01c6d6adc577a08d98f920a4; árbol inicial limpio.
Estado vigente: implementación F6-A y verificaciones funcionales principal y
complementaria APROBADAS en sus ejecuciones dirigidas conservadas. Se preservan
los cinco estados conciliados con C5 y deudores. Verificador opt-in corregido:
sonda pública habilitada y omisión real por defecto aprobadas. Aislamiento
financiero revisado estáticamente por construcción; selección conjunta de los
escenarios reorganizados no ejecutada. Pendiente revisión final del diff.
No se declara resuelta la causa histórica JDBC/HY008 ni la latencia de estado de
cuenta. Las secciones cronológicas siguientes conservan los intentos fallidos y
sus conclusiones de aquel momento; no sustituyen este estado vigente.
Sin staging/commit/push.

## Condiciones operativas antes de usar datos reales

- SQL Server del entorno aprobado con ALLOW_SNAPSHOT_ISOLATION habilitado;
  comprobar disponibilidad SNAPSHOT. No existe fallback a READ COMMITTED.
- Configuración de conexión y credenciales suministradas de forma segura según
  el despliegue aprobado; sin secretos en Git/logs, permisos mínimos y transporte
  seguro para HTTP Basic. No usar credenciales aleatorias de fixtures.
- Verificar migraciones V1–V10, despliegue y lectura del endpoint con un
  ADMINISTRADOR activo; comprobar rechazo de vendedor, inactivo y anónimo.
- Validar integridad y comportamiento con datos representativos del volumen y
  movimientos reales, con conciliación independiente antes de confiar en totales.
- Monitorear latencia, errores de integridad/indisponibilidad y esperas JDBC.
  Conservar evidencia ante incidentes sin elevar timeouts ni degradar aislamiento.
- Benchmark pendiente y cobertura concurrente limitada: los fixtures pequeños
  aprobados no constituyen benchmark, SLA ni certificación de carga productiva.
  Los riesgos históricos requieren seguimiento y decisión operativa explícita.

## Alcance y contrato

GET /api/admin/reportes/resumen?desde=YYYY-MM-DD&hasta=YYYY-MM-DD.
Fechas LocalDate ISO obligatorias e inclusivas; desde<=hasta, sin límite artificial
de período. ADMINISTRADOR activo con Basic, GET sin CSRF ni Idempotency-Key.
La protección CSRF de escrituras y permisos previos no cambian. Autorización HTTP
limitada a GET y ruta exacta, más @PreAuthorize en servicio. Sin apertura admin/**.

ResumenAdministrativoResponse conserva exactamente la estructura aprobada:
periodo(desde,hasta), ventasPorEntrega(importeInicial,correccionesNetasAcumuladas,
anulacionesAcumuladas,importeVigenteActual,cantidadGuiasEntregadas),
movimientosVentasPeriodo(iniciales,cargosCorreccion,abonosCorreccion,anulaciones,neto),
cobranzasPeriodo(bruto,reversiones,neto), saldosActuales(deudaTotal,creditoDisponible,
guiasNoAnuladas,clientesConDeuda), anulacionesPeriodo(cantidad), consultadoEn y
zonaNegocio. Dinero BigDecimal escala 2 sin redondeo; cantidades long; moneda PEN;
consultadoEn Instant UTC informativo, zonaNegocio America/Lima.

Vacío: 200 con montos 0.00 y cantidades cero. Fechas inválidas/ausentes o rango
invertido:400; autenticación ausente/inactiva:401; vendedor:403; integridad:500
genérico; indisponibilidad transitoria/SNAPSHOT deshabilitado:503 seguro.
No se exponen claves, recibos, actores arbitrarios ni secretos.

## Fórmulas y fechas

Ventas por entrega selecciona Venta.fechaEntrega ACTUAL dentro del período.
Incluye guías anuladas y completamente pagadas. Suma todos sus ajustes, aunque
sean posteriores al período: inicial; correcciones=cargos-abonos; anulaciones;
vigente=inicial+cargos-abonos-anulaciones. La cantidad incluye anuladas.
Cambiar fecha de entrega mueve esta selección; no reescribe INICIAL histórico.
No representa lo conocido originalmente durante el período.

Movimientos de ventas filtra exclusivamente Ajuste.fechaEfectiva. Separa los
cuatro tipos y calcula inicial+cargos-abonos-anulaciones. Admite neto negativo.

Bruto: todos los Pago.monto por fechaPago, incluidos originales hoy revertidos.
Reversiones: monto del pago original por ReversionPago.fechaEfectiva propia.
Neto=bruto-reversiones, puede ser negativo. Aplicaciones, C4, compensaciones,
crédito, correcciones y anulaciones no producen ingresos.

Saldos actuales: obligación por guía=inicial+cargos-abonos-anulaciones;
neto por aplicación=original-SUM(compensaciones); saldo=obligación-aplicado neto.
Deuda global=SUM(saldos). Disponible por pago vigente=monto-aplicado neto;
revertido exige aplicado cero y tiene vigente/disponible cero. Crédito global
suma fuentes válidas, separado de deuda. Guías no anuladas incluye saldadas.
Clientes con deuda cuenta clientes cuyo saldo agregado es positivo, activos o no.

Las fechas efectivas son date/LocalDate sin transformación UTC. La fecha de
corrección/anulación/reversión conserva su origen vigente en servidor Lima.
No se modifican fechas o reglas de escritura ni se reconstruye un corte histórico.

## Arquitectura, proyección e integridad

Se utiliza operaciones, módulo existente, sin crear un módulo de reportes.
Controller depende de ResumenAdministrativoService; implementación en service.impl.
Repository de lectura expone únicamente una consulta nativa y proyección escalar.
Importación explícita de controller/servicio y selección exacta del repository
nuevo; no se amplía indiscriminadamente el escaneo ni el modelo de entidades.

Una sentencia con CTEs preagrega ajustes por guía, compensaciones por aplicación,
netos por guía/pago y deuda por cliente. Ingresos y reversiones se agregan por
separado. No une hijos crudos para sumar originales; no consulta por cliente ni
carga grafos/listas de todas las guías o pagos en Java. Devuelve una sola fila.

SUM de SQL Server produce decimal(38,s); antes de las restas se convierten
agregados a decimal(35,2), evitando que operar dos decimal(38,2) reduzca escala.
Java valida escala exacta, no redondea ni usa double/float. No limita agregados
globales al máximo permitido para una sola guía. Desbordamiento SQL falla seguro.

Valida globalmente, incluso fuera del período: exactamente un INICIAL por guía,
ajustes positivos/tipos conocidos/cliente coherente, compensaciones positivas y
no superiores al original, aplicaciones netas no negativas ni entre clientes
distintos, fuentes no sobreaplicadas y revertidas neutralizadas, obligación/saldo
no negativos, activas con obligación positiva y anuladas con obligación/aplicado
cero, un único cierre y referencia a operación ANULAR_GUIA coherente.
FKs y restricciones V1–V10 permanecen vigentes. No filtra inválidos para sumarlos
como cero ni utiliza max(0,saldo). Los errores de integridad invalidan el resumen.

Antes de responder contrasta obligación-aplicado=deuda, aplicado por guías=aplicado
por pagos y dinero vigente=aplicado+crédito. C1–C5 permanecen sin cambios; C5 se
utiliza exclusivamente desde pruebas como oráculo independiente sobre filas.

## Consistencia SNAPSHOT

Patrón local equivalente al de deudores: TransactionDefinition readOnly con
aislamiento JDBC SQL Server4096, PlatformTransactionManager existente, preparación
antes de ejecutar SQL y commit/rollback con limpieza a cargo de Spring/JPA.
Rechaza toda transacción exterior; no se une a una transacción más débil.
Todas las métricas y validación están en la misma instantánea transaccional.
Sin puertas S de clientes, locks exclusivos, NOLOCK, REQUIRES_NEW ni fallback.
No cambia aislamiento global, configuración SQL Server, pool o timeouts.
ALLOW_SNAPSHOT_ISOLATION sigue siendo requisito operativo por entorno aprobado.
La habilitación en integración está restringida a la base aleatoria efímera propia.

## Antecedentes históricos de verificación y conciliación (antes del cierre)

Java21 explícito, Maven Wrapper offline. Primer intento sandbox no inició wrapper.
Primera ejecución autorizada: compilación correcta,14 unitarias,3 aprobadas y11
errores del mock (promoción numérica Long donde se exigía Integer), sin fallos ni
omitidas; Maven53.272s. Corregido solo el default answer del fixture, sin debilitar
assertions. Segunda ejecución:14 aprobadas,0 fallos/errores/omitidas; Maven42.664s,
clase7.484s. Evidencia ignorada target/f6-unitarias-primer-fallo.log y f6-unitarias.log.

Unitarias cubren nueva/parcial/completa/sobrepago/C4, corrección/compensación,
anulación/liberación y reversión con oráculo C5, flujos negativos, bruto separado
de estado actual, entrega vs INICIAL, vacío, integridad, centavos, parámetros,
rechazo de transacción exterior y fallo SNAPSHOT sin fallback.

Primer grupo de integración: BUILD SUCCESS,3 métodos aprobados,0 fallos/errores/
omitidos; Maven2min20s, clase111.5s. Flyway/esquema1.035s, bootstrap8.154s,
resumenF6ContratoYSnapshotObligatorio16.235s. Migraciones exactamente1..10 desde
vacío, JPAvalidate y repository nuevo seleccionado explícitamente. Contrato
comprueba roles HTTP y servicio, GET sin CSRF, fechas, vacío con escala2, SQL3952
convertido en503 seguro sin fallback y restauración READ_COMMITTED de las tres
conexiones. Habilitación SNAPSHOT únicamente en base efímera identificada.
Evidencias ignoradas: target/f6-contrato.log y target/f6-contrato.xml.
Avisos prelogin al arrancar y SQL3952 deliberado; sin atribuirles causa adicional.

Ciclo financiero: primera y única ejecución, BUILD FAILURE,1 método,1 fallo,
0 errores/omitidos; Maven6min35s, clase327.5s, método165.732s. Falló al comenzar C4
con HTTP500: QueryTimeoutException/HY008 en la consulta existente de idempotencia
OperacionRepository.findByActorIdAndTipoAndClave, antes de los efectos financieros.
No falló una igualdad monetaria del resumen. Antes aprobaron guía nueva, pago
parcial, sobrepago, conciliaciones de saldos con C5/cuenta/deudores y distinción
de entrega actual frente a INICIAL histórico después de corregir la entrega.
El ciclo NO alcanzó correcciones monetarias, anulación ni reversión.
Evidencia: target/f6-ciclo-primer-fallo.log/.xml, conservada sin reemplazar.
No se repitió automáticamente el ciclo largo ni se alteraron timeouts/assertions.

El log muestra Spring iniciado en127.004s. Muestra posterior de contenedor:
CPU58.88%, memoria1.051GiB/3GiB; no prueba causa. Windows registró506 a12:50:11 y
507 a12:51:51; el proceso de integración inició después (primer log12:53:50).
No atribuir el HY008 de12:59:13 a esa suspensión anterior. La causa completa no
está demostrada. El intento de jcmd encontró proceso ya terminado, sin pila
válida. Contexto/Hikari cerrados y comprobación sin Java ni contenedores activos.

Integridad global fuera del período: BUILD SUCCESS,1 método aprobado,0 fallos/
errores/omitidos; Maven1min55s, clase87.41s, método27.720s. Cinco corrupciones DML
controladas exclusivamente en la base efímera: INICIAL ausente, sobrecompensación,
reversión sin neutralizar y con operación incoherente, referencia anuladora sin
cierre válido y obligación menor que aplicado. Todas produjeron500 seguro aun
consultando1900, y se restauraron en finally. Después de cada caso se obtuvo200
y el pool quedó READ_COMMITTED. Conciliación C5/cuenta/deudores aprobada.
Evidencias: target/f6-integridad.log/.xml. No se cambió DDL ni ninguna migración.

Concurrencia: BUILD SUCCESS,1 método aprobado,0 fallos/errores/omitidos;
Maven1min51s, clase82.99s, método21.652s. Advisor solo de pruebas establece lectura
de Pago dentro de la transacción real SNAPSHOT y comprueba nivel SQL5. Pausa antes
de ejecutar el agregado; un POST C3 real confirma40.01 mientras el lector sigue
abierto. El resumen conserva deuda/crédito e ingresos anteriores; el GET posterior
ve ingreso+40.01 y deuda-40.01. Guarda de esperas antes/después aprobada; advisor
retirado en finally, C5/cuenta/deudores conciliados y tres conexiones restauradas.
Evidencias: target/f6-snapshot.log/.xml. Una sola ejecución y orden observado,
sin certificar todos los intercalados ni comportamiento con cada tipo de escritor.

### Balance histórico de ejecuciones de aquella etapa

| Selección | Aprobadas | Fallidas | Errores | Omitidas | Maven |
|---|---:|---:|---:|---:|---|
| Unitarias iniciales, defecto del mock | 3 | 0 | 11 | 0 | 53.272s |
| Unitarias con mock corregido | 14 | 0 | 0 | 0 | 42.664s |
| Flyway + bootstrap + contrato | 3 | 0 | 0 | 0 | 2min20s |
| Ciclo financiero y fechas | 0 | 1 | 0 | 0 | 6min35s |
| Integridad global | 1 | 0 | 0 | 0 | 1min55s |
| Lectura/escritura SNAPSHOT | 1 | 0 | 0 | 0 | 1min51s |

Casos distintos:14 unitarias aprobadas y6 métodos IT ejecutados,5 aprobados y1
fallido. No sumar repeticiones unitarias como casos nuevos; bootstrap también se
invoca como preparación interna de los fixtures, sin contarlo como otro método IT.
No se repitió el ciclo largo fallido. Pendiente completar su recorrido C4,
correcciones, anulación y reversión, incluyendo bruto original revertido y flujos
negativos en SQL real. Sus ejemplos unitarios aprobados no sustituyen esa evidencia.
No se ejecutaron suite histórica completa, benchmarks ni bases persistentes.

## Rendimiento y riesgos conservados

Una fila de respuesta y una consulta de negocio no implican trabajo constante:
la integridad global explora movimientos; CTEs no garantizan materialización ni
una sola exploración física. No se certifican planes/latencias para cuentas grandes.
Sin índices anticipados, migraciones nuevas, tablas de totales ni saldos editables.

Persisten esperas JDBC históricas sin causa completa demostrada, correlación con
Modern Standby, benchmark pendiente, antecedente de deadlock C2 por joins de
historial y cobertura concurrente limitada a órdenes observados. Se conserva la
corrección UTC/Lima de movimientos C1; el resumen no extrae timestamps SQL nativos.
La solicitud temporal de vigilia de pruebas no cambia políticas de Windows ni
demuestra resueltos los incidentes anteriores.

## Archivos y Git

Creados: controller ResumenAdministrativoController, DTO ResumenAdministrativoResponse,
repository ResumenAdministrativoRepository, interfaz ResumenAdministrativoService,
implementación ResumenAdministrativoServiceImpl, ResumenAdministrativoTest y este informe.
Modificados: LionsunSystemV1Application, ConfiguracionPersistencia,
ConfiguracionSeguridad y LionsunSystemV1ApplicationIT. Sin traslados/eliminaciones.
V1–V10 y servicios financieros existentes intactos. Sin F6-B/C/D/E, Angular,
commit, push ni archivos target/logs incorporados. HEAD base conservado.

Revisión final19/11/2026:7 archivos creados y4 modificados; sin staging.
git diff --check correcto (solo avisos de conversión LF/CRLF). Diff frente a HEAD
vacío para V1–V10, application.properties, clientes, cobranzas, guías y ejecutor.
Deudores/SNAPSHOT existente intactos; sin cambios de pool/timeouts. Seguridad:
únicamente autorización localizada nueva. Evidencias target verificadas ignoradas.
Última comprobación13:08 Lima: sin procesos Java ni contenedores activos; cierres
Hikari/contexto y liberación de solicitud temporal de vigilia completados.

Se detiene para revisión antes de commit. Próximo trabajo pendiente: investigar
el timeout conservado y acordar la ejecución acotada que complete el ciclo, sin
alterar servicios financieros, timeouts ni assertions para obtener un resultado verde.

## Continuación autorizada — integración financiera mínima

Preparado resumenF6CierreFinancieroPendiente, único método nuevo seleccionado.
No repite el ciclo original ni los métodos unitarios, bootstrap, contrato,
integridad o concurrencia ya aprobados. Aprovisiona únicamente identidades para
la nueva base efímera sin invocar el método JUnit de bootstrap. Esquema V1–V10 y
SNAPSHOT se preparan mediante el harness aislado existente, sin bases persistentes.

P es el mes anterior a la fecha Lima al comenzar; Q es ese día actual. Se comprueba
el día antes/después de etapas y las fechas reales de los recibos. Una sola guía
G1 inicial100.01 recibe un pago200.02 con fecha en P, deja crédito100.01. G2 por50
se crea después del pago, entrega en P. Todos los movimientos se crean por HTTP.

| Corte esperado | Deuda | Crédito | Aplicado | Vigente entrega P | Neto ventas Q | Neto cobros Q |
|---|---:|---:|---:|---:|---:|---:|
| Preparación | 50.00 | 100.01 | 100.01 | 150.01 | 0.00 | 0.00 |
| C4 de30 a G2 | 20.00 | 70.01 | 130.01 | 150.01 | 0.00 | 0.00 |
| Corrección G1 a80.01 | 20.00 | 90.01 | 110.01 | 130.01 | -20.00 | 0.00 |
| Anulación G1 | 20.00 | 170.02 | 30.00 | 50.00 | -100.01 | 0.00 |
| Reversión pago200.02 | 50.00 | 0.00 | 0.00 | 50.00 | -100.01 | -200.02 |

En cada corte se contrastan constantes contra F6-A para P/Q, oráculo C5 sobre
filas originales, estado de cuenta y deudores. Iniciales/guías entregadas P:
150.01/2; bruto/neto P200.02 incluso después de revertir; bruto Q0, reversión Q
final200.02. Clientes con deuda1; guías no anuladas2 antes y1 después de anular;
anulaciones Q0 antes y1 después. Un solo Pago/Cobranza/ingreso real durante todo
el escenario. Compensaciones20+80.01 sobre la aplicación G1 y30 sobre C4 en G2.
Auditoría y versiones se comprueban: G1/G2=1/0,1/1,2/1,3/1,4/2. El incremento
final de G1 corresponde al comportamiento existente de C2, que bloquea/versiona
todas las guías históricamente referenciadas por el pago, incluso ya compensadas.

GuardaEsperas exigida entre etapas, sin barreras ni transacción exterior del test.
Peticiones HTTP síncronas, resultados String consumidos y conexiones JDBC del
verificador cerradas antes de las siguientes peticiones. Observador exclusivo de
pruebas programado a5s por etapa; si la etapa termina antes se cancela la muestra.
Captura hilos, Hikari y DMV de solicitudes/transacciones/locks solo de esta base,
con una conexión independiente/autocommit autorizada por ContainerOnlyDriver.
No intercala SQL en conexiones financieras, no instala advisors y no registra
parámetros, claves, recibos o secretos. Marca idempotencia por texto de consulta,
sin imprimir el texto ni valores, junto con session_id/wait_type/bloqueador.
No garantiza encontrar bloqueador: una muestra vacía no demuestra su ausencia.
El observador puede agregar un costo diagnóstico acotado, sin cambiar el protocolo
financiero, aislamiento, pool o límites de espera. Se cierra en finally.

### Resultado real de la única ejecución mínima (19/11/2026)

REQUIERE CORRECCIÓN. Java21.0.8 y Maven Wrapper offline; compilación correcta.
Solo resumenF6CierreFinancieroPendiente ejecutado:1 método,0 aprobados,1 fallo,
0 errores,0 omitidos; Maven2min52s, clase123.4s, método29.161s. Sin unitarias ni
otros métodos JUnit. No hubo reintento ni repetición del ciclo original.

| Etapa | Resultado observado | Duración |
|---|---|---:|
| Preparar identidades/base efímera | Terminó; muestra del hilo principal en BCrypt.encode | 11.515s |
| Crear cliente (incluye CSRF y POST) | POST de cliente completó201; al cerrar la etapa se detectó la guarda | 17.312s |
| GET /api/auth/csrf de esa etapa | Primera incidencia de GuardaEsperas, umbral existente10s | 14.517s |
| G1, pago original, G2 | NO EJECUTADOS | — |
| C4 y conciliación | NO EJECUTADOS | — |
| Corrección y conciliación | NO EJECUTADOS | — |
| Anulación y conciliación | NO EJECUTADOS | — |
| Reversión y conciliación | NO EJECUTADOS | — |

La guarda se exige al terminar cada etapa del nuevo método. customerRequest
obtiene CSRF y customer envía el POST dentro de la misma etapa; por eso se creó
el cliente antes de que la comprobación exterior detectara la incidencia del GET.
No se continuó con la siguiente etapa y no se generaron movimientos financieros.
El cliente solo existió en la base efímera, descartada al cerrar el contenedor.
Las cifras de la tabla anterior son EXPECTATIVAS, no resultados financieros de
esta ejecución. No hay recibos financieros para confirmar P/Q ni conciliación
C5 alcanzada; el escenario planeaba P2026-10 y Q2026-11-19.

### Evidencia contemporánea de la espera

Etapas UTC en f6-cierre-etapas.txt: preparar identidades19:52:24.400..35.927;
crear cliente19:52:35.929..53.243; incidencia registrada19:52:52.902.
Las muestras durante preparación/creación y al detenerse reportan Hikari
active0/idle3/total3/esperando0. Las DMV no muestran solicitudes activas ni
transacciones de aplicación en esas muestras; locks observados: S de DATABASE
concedidos. No se demuestra agotamiento del pool ni bloqueador SQL.

La captura de14:52:41 Lima muestra http-nio...exec-1 RUNNABLE en
ClassLoader.defineClass1 -> Connector.createResponse -> CoyoteAdapter.service;
DispatcherServlet registra inicialización14:52:41.862..41.935. Es evidencia de
carga/inicialización en el primer HTTP, no una medición de toda la demora ni
prueba de su causa completa. La captura anterior muestra al hilo principal
codificando una contraseña del fixture mediante BCrypt; no implica defecto del
coste12 vigente ni autoriza cambiarlo. No se imprimieron contraseñas/hashes.

No reaparecieron HY008, QueryTimeoutException o1205 en este log. C4 no fue
invocado; no existe SPID correlacionable con idempotencia de C4 en esta corrida.
Esto no explica ni resuelve el timeout histórico de C4.

Comprobación Windows del intervalo14:49:55..14:53:05 Lima:0 eventos Kernel-Power
506/507. La solicitud temporal de vigilia de sistema/pantalla se liberó en finally.
No se modificó el plan de energía. El diagnóstico externo agrega costo de
observación; no se demuestra que explique la demora ni se descarta toda influencia
de recursos. No se atribuye causa raíz a una muestra de hilos o a ausencia de DMV.

Evidencias ignoradas: target/f6-cierre.log, f6-cierre.xml, f6-cierre-etapas.txt,
f6-cierre-diagnostico.txt y f6-cierre-energia.txt. El observador terminó en finally;
Tomcat, contexto e Hikari cerraron normalmente14:52:53. Comprobación posterior
14:54:25 Lima: sin procesos Java ni contenedores activos.

### Cobertura y decisión de cierre

Permanecen aprobadas las14 unitarias y5 métodos IT anteriores. Acumulado de
métodos IT distintos:7 ejecutados,5 aprobados y2 fallidos (ciclo original y este
intento mínimo); no convertir los pendientes en omitidos JUnit. La verificación
financiera C4/corrección/anulación/reversión de F6-A sigue sin completar.

No se modifica producción para sortear la espera, ni timeouts, pool, seguridad,
SNAPSHOT o migraciones. Se detiene sin reintento para revisar la demora del primer
GET autenticado y decidir una siguiente intervención expresa, conservando la
guarda y sus límites. Los antecedentes JDBC/Modern Standby/deadlock C2/UTC-Lima,
benchmark pendiente y límites de concurrencia siguen abiertos como corresponda.

Revisión final de esta continuación: solo se editaron el fixture IT y este informe.
Comparación SHA256 inicial/final de141 archivos de src/main:0 diferencias,
incluidos implementación F6-A, V1–V10, seguridad, SNAPSHOT y configuración.
pom.xml y C1–C5 intactos. Rama auditoria-lionsun y HEAD base e7b852b156ea066c01c6d6adc577a08d98f920a4
conservados; siguen7 archivos nuevos y4 modificados, sin staging/commit/push.
git diff --check correcto, solo avisos LF/CRLF. Evidencias target ignoradas;
ningún secreto ni archivo temporal añadido al conjunto pendiente de Git.

## Separación aprobada del primer HTTP y guarda financiera

Nueva autorización: únicamente fixture y documentación, seguida de una sola
ejecución dirigida de resumenF6CierreFinancieroPendiente. No cambia src/main.
Se conservan las evidencias anteriores con sus nombres y resultados originales.
Esta continuación usa target/f6-calentamiento-*.log/.xml/.txt.

Fases explícitas: arranque/identidades; primer HTTP autenticado; comprobación de
preparación HTTP; preparación financiera; C4/corrección/anulación/C2 y consultas.
El primer HTTP es un único GET /api/auth/csrf con ADMINISTRADOR activo, Basic real
y el mismo HttpClient/CookieManager. Presupuesto provisional independiente20000ms,
no SLA productivo. System.nanoTime mide solicitud/cuerpo/validación; espera del
futuro limitada al presupuesto restante, y duración>=20000ms falla. Error HTTP,
respuesta inválida o cookie/token ausentes también fallan; no hay reintentos.
Un fallo cancela la petición pendiente, conserva evidencia y no permite crear
cliente/guías/pagos. No se usa el helper GET financiero para este único HTTP.

GuardaEsperas sigue en10000ms y no se reinicia ni limpia su primera incidencia.
El nuevo flujo F6 exige la guarda antes/después de cada GET y escritura y, de
forma inmediata, después de obtener CSRF antes de poder enviar POST/PATCH.
Las consultas escalares y auditoría del cierre tienen etapas JDBC instrumentadas.
Los cambios condicionales de helpers solo se activan durante este método y se
desactivan en finally; los otros métodos históricos mantienen su recorrido.

Antes del primer POST se comprueba que no haya clientes/movimientos/operaciones,
que las tres conexiones del pool estén en autocommit con @@TRANCOUNT=0 y que no
queden conexiones activas/en espera. No se mantiene JDBC abierto alrededor de HTTP.
La cookie XSRF-TOKEN se conserva en el contexto real. El token inicial solo se
reutiliza una vez para el primer POST de ADMINISTRADOR si la cookie no ha cambiado;
no se compara el token HTTP enmascarado con el valor bruto de cookie. Cambio de
usuario/contexto invalida la reutilización y exige un nuevo GET bajo guarda10s.
El primer cliente del escenario se registra por ADMINISTRADOR para aprovechar
ese token sin cruzar autenticaciones; las demás operaciones conservan sus actores.

No se cambian assertions/importes del escenario financiero. Se añade comprobación
de auditoría de cada operación junto con su checkpoint, conservando la comprobación
final de todos los comandos y versiones. Continúan los diagnósticos externos a5s,
sin advisors ni consultas intercaladas en las conexiones financieras.

Compilación inicial aprobada32.667s sin ejecutar pruebas. Se completaron después
las assertions de disponibilidad y auditoría por checkpoint; compilación final
aprobada37.790s. No se ejecutó Docker durante compilación.

### Resultado de la única ejecución con calentamiento aprobado

REQUIERE CORRECCIÓN. Solo resumenF6CierreFinancieroPendiente, sobre clases ya
compiladas:1 método,0 aprobados,1 fallo,0 errores/omitidos; BUILD FAILURE.
Maven6min04s, clase342.637s, método182.777s. Sin unitarias, otros métodos JUnit,
suite histórica o repetición automática. Comando: Wrapper offline, Java21 explícito,
perfil integration, JVM America/Lima, selección exacta mediante Dit.test y objetivos
failsafe:integration-test failsafe:verify. No se ejecutó de nuevo test-compile
dentro de esta integración.

Arranque Spring111.266s (Tomcat listo16:11:49.978 Lima). Este tiempo es distinto
del primer HTTP y del tiempo financiero. Primer GET CSRF administrativo:
7841ms, aprobado bajo presupuesto20000ms. HTTP200, JSON/token/cookie válidos,
mismo cliente real y Basic. Comprobación de preparación HTTP392ms aprobada:
sin clientes ni movimientos, tres conexiones autocommit/@@TRANCOUNT0, pool libre.
Token inicial reutilizado para el primer POST del mismo ADMINISTRADOR y cookie;
el POST del cliente completó201 sin otro GET de CSRF. Nuevos tokens posteriores
se obtuvieron con guarda10s, evaluada antes de permitir escrituras.

| Etapa real | Resultado | Duración monotónica |
|---|---|---:|
| Preparar identidades/base | Terminó | 8.117s |
| Primer HTTP autenticado | Aprobado | 7.841s |
| Validar preparación HTTP | Aprobado | 0.392s |
| Crear cliente | Aprobado | 3.080s |
| Crear G1 | Aprobado | 11.328s compuestos |
| Ingreso original C3 | Aprobado | 3.367s |
| Crear G2 | Aprobado | 2.737s |
| Comprobar preparación financiera | Detenido por guarda del GET de resumen Q | GET41.578s |
| C4/corrección/anulación/C2 | NO EJECUTADOS | — |

Las etapas compuestas pueden sumar GET CSRF y POST: crear G1 no tuvo un HTTP
individual registrado>=10s. No se elevó el umbral: se mantuvo para cada etapa
instrumentada. El observador a5s no define el umbral de invalidez.

El recibo de C3 confirmó100.01 aplicado y100.01 crédito generado. G2 se creó
después. No afirmar conciliación completa de deuda50/crédito100.01: la función
de comprobación consulta P y Q antes de evaluar sus constantes/C5, y falló al
volver del GET Q. El GET P terminó y superó su comprobación HTTP200; sus cifras
todavía no habían sido contrastadas. El helper GET evalúa la guarda antes de
devolver la respuesta, por lo que no se registró separadamente el estado HTTP
de la respuesta Q de esta demora. No atribuirle200 o500 sin evidencia.

### Incidente y alcance de los diagnósticos

Primera incidencia registrada16:13:11.779 Lima:
HTTP:GET:/api/admin/reportes/resumen?desde=2026-11-19&hasta=2026-11-19,
41578ms. GuardaEsperas quedó marcada permanentemente y lanzó AssertionError
dentro del helper GET; no se enviaron nuevas operaciones financieras.
Q=2026-11-19; P=2026-10. No se alcanzaron recibos C4/corrección/anulación/C2
ni sus conciliaciones F6-A/C5/cuenta/deudores/auditoría/versiones.

Captura16:12:32.147: main esperando HttpClient; hilo HTTP exec-10 en lectura
Socket/TDS y executeQuery JDBC, a través de ResumenAdministrativoServiceImpl
construir/obtener. Hikari active1/idle2/total3/esperando0; después de la respuesta,
active0/idle3/esperando0. No se demuestra agotamiento del pool.

Las consultas DMV del observador también tardaron. La muestra iniciada durante
la espera no completó sus resultados SQL hasta después; no es una fotografía
atómica ni prueba del bloqueador de ese GET. Se conservan session_id, wait_type,
blocking_session_id y transacciones disponibles. Una muestra anterior durante G1
observó PAGEIOLATCH_SH1ms, blocking_session_id0; otra de preparación observó
PREEMPTIVE_OS_FLUSHFILEBUFFERS2ms. No explican por sí solas la demora posterior.
No hay un SPID contemporáneo inequívocamente asociado al GET Q ni grafo de ciclo.
No se registraron HY008, QueryTimeoutException o1205 en este log; el fallo es
la guarda. Esto no explica ni resuelve el incidente histórico de idempotencia C4.

Costo diagnóstico separado: tras registrar el incidente, la captura síncrona
retornó cerca de16:14:08; la captura final terminó16:14:52. No confundir esos
tiempos adicionales con los41.578s del GET. La etapa compuesta terminó101.050s
incluyendo diagnóstico posterior. El método mantuvo detenidos los comandos de
negocio mientras conservaba evidencia. Las dos capturas provienen de los catch
anidados existentes; no son reintentos HTTP ni financieros. El costo observado
limita la utilidad de ese diagnóstico y debe revisarse antes de otra ejecución;
no se cambia instrumentación después del resultado para aparentar aprobación.

Observador terminado en finally, contexto/Tomcat/Hikari cerrados16:14:53;
Maven terminó16:14:56. Comprobación posterior: sin Java ni contenedores activos.
La consulta de energía desde16:08:44 hasta16:27 mostró506 a16:16:43 (Idle Timeout)
y507 a16:27:20 (Input Keyboard), ambos DESPUÉS de Maven. No hay506/507 en el
intervalo efectivo de la integración; esos eventos no explican el GET lento.
La solicitud temporal de vigilia fue liberada sin cambiar el plan de energía.

Evidencias ignoradas: target/f6-calentamiento-compilacion-inicial.log,
f6-calentamiento-compilacion.log, f6-calentamiento.log/.xml,
f6-calentamiento-etapas.txt, f6-calentamiento-diagnostico.txt y
f6-calentamiento-energia.txt. Los archivos f6-ciclo-primer-fallo y f6-cierre
históricos no se sobreescribieron. Preservadas las aprobaciones anteriores.

No se cierra F6-A: revisar la espera JDBC del resumen Q y el costo del diagnóstico
antes de autorizar otra ejecución. No cambiar producción, pool, aislamiento o
timeouts para obtener un resultado verde. El calentamiento20s no es un SLA y
su aprobación en este intento no demuestra la causa de la demora CSRF previa.

Revisión final de esta autorización: únicamente fixture IT e informe editados.
SHA256 inicial/final de141 archivos de src/main sin diferencias; implementación
F6-A y V1–V10 preservadas. GuardaEsperas.java, pom.xml, C1–C5, seguridad, SNAPSHOT,
pool y timeouts productivos intactos. Rama auditoria-lionsun, HEAD base
e7b852b156ea066c01c6d6adc577a08d98f920a4;7 archivos nuevos y4 modificados,
sin staging/commit/push. git diff --check correcto (avisos LF/CRLF únicamente).
Logs/XML/capturas en target verificados ignorados, sin nuevos archivos temporales
en el conjunto pendiente. Se detiene para revisión, sin iniciar F6-B/C/D/E.

## Diagnóstico controlado de un único GET — 2026-11-20

ÉXITO DIAGNÓSTICO para la separación de tiempos y comprobación del único GET.
La demora histórica de 41.578 s NO se reprodujo y su causa continúa pendiente.
Esta aprobación no completa el ciclo financiero pendiente ni cierra F6-A.

### Alcance e instrumentación exclusivamente de pruebas

Se añadió el método opt-in `resumenF6DiagnosticoUnGet`, activado mediante
`-Dlionsun.f6.get.diagnostico=true`. Solo modifica el fixture IT; producción,
consultas, transacciones, Spring Security, Hikari, timeouts financieros y
migraciones permanecen intactos. No se ejecutan los métodos anteriores.

Un advisor de pruebas mide la llamada completa a `ResumenAdministrativoRepository.consultar`
con System.nanoTime(), sin SQL adicional, barreras ni acceso a la conexión financiera.
Este intervalo incluye Spring Data/Hibernate, preparación JDBC, espera, obtención
y mapeo del resultado: NO es una medición aislada de ejecución/CPU SQL Server.

Un Clock delegado de pruebas conserva el reloj UTC original y devuelve su instante
real. Solo marca nanoTime cuando el mismo hilo llama a clock.instant() después del
retorno del repository. En construir(), ese punto sucede después de todas las
validaciones financieras y antes del commit. El intervalo Java posterior incluye
getters de proyección, cálculos, comprobaciones y DTO intermedios; no aísla cada
comparación ni incluye commit, serialización o transporte HTTP. No se modifica
la fecha efectiva de ninguna operación. Los advisors se retiran en finally.

El GET diagnóstico usa Basic real y el HttpClient/cookies del escenario, sin
Idempotency-Key. GuardaEsperas conserva 10000 ms y su incidencia permanente.
Se registra el estado HTTP antes de exigir la guarda; assertAll conserva tanto
la validación financiera como el fallo de rendimiento si la respuesta fuera lenta.
El primer GET CSRF conserva el presupuesto separado de preparación de 20000 ms,
que no representa un SLA. Su token se reutiliza una vez con el mismo administrador
y cookie. Los nuevos GET CSRF de preparación siguen sujetos a la guarda de 10 s.

El observador se programa una sola vez a los 10 s, solo si el HTTP sigue en curso.
Presupuesto de captura 3000 ms, independiente del umbral de rendimiento y de los
timeouts HTTP/JDBC financieros. Lee Hikari y hasta 48 frames del hilo del repository;
si corresponde, ejecuta una sola sentencia TOP(2) sobre peticiones activas, filtrada
por la base efímera y el texto característico de F6-A, excluyendo su propia sesión.
No enumera todas las sesiones ni consulta locks, transacciones históricas o planes.
Solicita session_id, request_id, status, wait_type, wait_time, blocking_session_id,
CPU, tiempo, lecturas/escrituras y estado transaccional básico disponible.

Usa ContainerOnlyDriver y una conexión independiente de Hikari, autocommit y
try-with-resources. Los límites loginTimeout=1 s, socketTimeout=1000 ms,
cancelQueryTimeout=1 s y Statement.queryTimeout=1 s pertenecen EXCLUSIVAMENTE a
esa conexión diagnóstica. No se cambian límites de la aplicación. Una espera o
fallo del observador conserva lo disponible; no hay capturas duplicadas en catch.
Una coincidencia de texto se rotula candidato, sin inventar correlación directa
con la conexión del endpoint. No se introduce SELECT @@SPID antes del resumen.
La rama de captura SQL no se activó en esta ejecución y no se declara verificada.

### Única ejecución autorizada y escenario

Primero se intentó compilar dentro del sandbox: Maven Wrapper no pudo iniciar
(`icm: No se puede indizar en una matriz nula`), sin arrancar Maven ni pruebas.
Tras habilitar la ejecución fuera del sandbox, Java 21 y Wrapper offline
`test -DskipTests` compilaron correctamente: BUILD SUCCESS, 22.724 s, pruebas omitidas.
Las solicitudes de ejecución que no devolvieron resultado se comprobaron antes de
continuar; no había procesos Java ni una compilación autorizada en curso.

Se ejecutó UNA vez exclusivamente el método nuevo con clases ya compiladas:
`-Pintegration -Dit.test=LionsunSystemV1ApplicationIT#resumenF6DiagnosticoUnGet
-Dlionsun.f6.get.diagnostico=true -Duser.timezone=America/Lima
failsafe:integration-test failsafe:verify`, Wrapper offline y Java 21 explícito.
El script comprueba que no haya SQL Server ni Maven concurrentes, impide repetirse
si ya existe su log y mantiene vigilia temporal mediante SetThreadExecutionState.
Se liberó la solicitud de vigilia en finally, sin cambiar el plan de energía.

Preparación: un ADMINISTRADOR activo, un cliente, G1 S/100.01, un pago C3 real
S/200.02 y G2 S/50.00, creada después del pago. Todas las escrituras fueron del
mismo administrador mediante Basic/CSRF reales; no se creó vendedor adicional.
El recibo C3 confirmó fechaPago=2026-10-01, fechaAplicacion=2026-11-20,
S/100.01 aplicado y S/100.01 crédito generado. Se comprueba la fecha de Lima y
se detiene ante cambio inesperado de día. Guías entregadas el 2026-10-01.

ÚNICA solicitud de resumen:
`GET /api/admin/reportes/resumen?desde=2026-10-01&hasta=2026-11-20`.
No se consultó antes P/Q por separado. No se ejecutaron C4, correcciones,
anulaciones, C2, C5, deudores ni estado de cuenta después. No se repitieron
unitarias, contrato, bootstrap, integridad global o SNAPSHOT como métodos de prueba;
Flyway/bootstrap necesarios para arrancar/preparar la base efímera sí se ejecutan.

### Mediciones y resultado

Todas las duraciones siguientes proceden de nanoTime, excepto las indicadas como
tiempo informado por Maven/JUnit. No son estimaciones de duración SQL.

| Etapa | Duración observada |
|---|---:|
| Arranque total del fixture, contenedor/base/contexto | 75.4198215 s |
| Llamada de arranque SpringApplicationBuilder | 56.1236110 s |
| Preparar administrador y habilitar SNAPSHOT efímero | 2.6766955 s |
| Primer HTTP CSRF, respuesta/token/cookie válidos | 3.1661017 s; HTTP 200 |
| Crear cliente | 1.7650969 s |
| Crear G1 | 2.1497676 s |
| Pago original | 3.0615204 s |
| Crear G2 | 2.2032408 s |
| HTTP resumen, llamada client.send | 2.2881198 s; HTTP 200 |
| Llamada completa al repository | 970.9879 ms |
| Java posterior al repository hasta marcador Clock | 23.6036 ms |
| Marcador Clock hasta retorno del servicio | 14.1949 ms |
| Retorno del servicio hasta fin HTTP cliente | 36.3284 ms |
| Cierre de contexto/capability/contenedor | 1.1502982 s |

El intervalo HTTP anterior al repository es 1243.0050 ms, calculado entre marcas
monotónicas. Incluye transporte, autenticación, framework y preparación transaccional;
no se asigna a una causa concreta. Los 14.1949 ms posteriores al Clock incluyen
retorno/commit y no son una medición exclusiva del commit. El tramo Java incluye
el pequeño coste de retornar del advisor y construir DTO, no solo validaciones.
La programación/cancelación del observador y el coste propio de la instrumentación
no se midieron aisladamente. No se convierten en tiempo SQL.

Resultado Failsafe: 1 método, 1 aprobado, 0 fallos, 0 errores, 0 omitidos.
JUnit: método 17.542 s, clase 94.757 s. Maven: 1 min 45 s. El control exterior
midió 110003 ms incluyendo lanzamiento/cierre del Wrapper y su pipeline de log.

HTTP 200 registrado antes de las assertions. Estructura y valores constantes
independientes del algoritmo productivo aprobados:

| Bloque | Resultado exacto |
|---|---|
| Ventas por entrega | Inicial 150.01; correcciones 0.00; anulaciones 0.00; vigente 150.01; 2 guías |
| Movimientos de ventas | Iniciales 150.01; cargos/abonos/anulaciones 0.00; neto 150.01 |
| Cobranzas | Bruto 200.02; reversiones 0.00; neto 200.02 |
| Saldos actuales | Deuda 50.00; crédito disponible 100.01; 2 guías no anuladas; 1 cliente con deuda |
| Anulaciones del período | 0 |

La aplicación inicial S/100.01 no se suma otra vez al ingreso S/200.02. Deuda y
crédito se validaron por separado. consultadoEn=2026-11-20T14:10:43.256512900Z,
zonaNegocio=America/Lima; ese instante informativo no constituye corte histórico.
GuardaEsperas: primeraIncidencia=null; umbral 10000 ms intacto.

Observador: NO ACTIVADO, 0 capturas y 0 consultas SQL diagnósticas. No hay duración
de captura que informar, SPID correlacionado, wait_type ni bloqueador de este GET.
No se obtuvo plan. La ejecución rápida no valida la rama de timeout del observador
ni descarta las hipótesis de compilación, I/O, recursos o bloqueo del intento anterior.

### Recursos, incidentes y evidencias preservadas

Durante la espera inicial de disponibilidad del contenedor se registraron avisos
prelogin `Unexpected end of prelogin response`; SQL Server quedó disponible y
Spring arrancó después. No son un error del GET ni prueban la causa histórica.
No se repitió el método: las comprobaciones de disponibilidad del contenedor
pertenecen a su estrategia existente de arranque.

No hubo HY008, QueryTimeoutException ni incidencia financiera en esta ejecución.
El observador y su executor JDBC terminaron en finally; advisors retirados,
contexto inactivo y guarda cerrada. Comprobación posterior: sin procesos Java ni
contenedores activos. Eventos Windows 506/507 durante la ejecución: 0.

Evidencias nuevas, ignoradas por Git, sin sobrescribir los intentos anteriores:

- target/f6-get-d62624e4-9dea-455c-922b-0626090c4462.txt: marcas y JSON del resumen.
- target/f6-get-controlado-20261120-01-ejecucion.log.
- target/f6-get-controlado-20261120-01-resultado.xml.
- target/f6-get-controlado-20261120-01-control.txt y -energia.txt.
- target/f6-get-controlado-20261120-01-compilacion.log: fallo previo del Wrapper.
- target/f6-get-controlado-20261120-01-compilacion-final.log: salida final de compilación aprobada.
- target/f6-get-controlado-20261120-01-hashes.xml y -ejecutar.ps1: revisión y control de ejecución.

144 archivos protegidos comparados por SHA256 antes/después de la ejecución:
141 de src/main, pom.xml, GuardaEsperas y ContainerOnlyDriver; 0 diferencias.
Cambios de esta intervención: únicamente fixture IT e informe. Rama y HEAD base
intactos, mismos 7 nuevos y 4 modificados, sin staging/commit/push; diff --check
correcto salvo avisos de normalización LF/CRLF. No se crearon migraciones ni índices.

Recomendación: no optimizar SQL ni atribuir la demora anterior al entorno con esta
única muestra. Mantener su diagnóstico pendiente y conservar estas mediciones como
referencia limitada. Preservados antecedentes JDBC, Modern Standby, deadlock C2,
UTC/Lima, benchmark pendiente y cobertura concurrente limitada. C4/corrección/
anulación/C2 siguen pendientes de verificación integrada F6-A; no se ejecutan sin
nueva revisión. Se detiene tras este informe, sin iniciar F6-B/C/D/E.

## Última verificación funcional dirigida — 2026-11-20

VERIFICACIÓN FUNCIONAL INCOMPLETA. Se ejecutó una sola vez el método existente
`resumenF6CierreFinancieroPendiente`. Se detuvo antes de C4, durante la consulta
inicial de deudores: HTTP 200, pero GuardaEsperas registró 12757 ms y lanzó
AssertionError. No se ejecutaron C4, corrección monetaria, anulación ni reversión
C2. No hubo segunda ejecución ni cambios productivos para eludir el resultado.

### Precondiciones y ajustes mínimos del fixture

Rama auditoria-lionsun y HEAD e7b852b156ea066c01c6d6adc577a08d98f920a4 correctos.
Antes de modificar el fixture se compararon los 144 archivos protegidos de la
última verificación (141 de src/main, POM, GuardaEsperas y ContainerOnlyDriver):
0 diferencias. V1–V10 intactas. Se conservaron todos los cambios F6-A pendientes.

Se reutilizó el escenario mínimo existente, sus importes, actores y helpers de
C5/cuenta/deudores. No se creó un fixture paralelo. El modo de evidencia
`-Dlionsun.f6.cierre.funcional=true` escribe archivos nuevos y permite conservar
las duraciones de arranque/cierre sin activar la instrumentación del GET diagnóstico.
El método diagnóstico independiente no se ejecutó.

Se conservan Basic/CSRF reales, presupuesto inicial HTTP de 20000 ms, reutilización
del primer token en el mismo administrador/cookie y GuardaEsperas de 10000 ms sin
reinicios. GET/POST/PATCH registran estado HTTP y tiempo monotónico antes de
propagar la incidencia. Se conservan los JSON de F6-A sin recibos ni secretos.
Se añadieron comprobaciones de fechas de entrega en las lecturas de guías ya
existentes y de obligación/aplicado cero de G1 anulada; no se relajaron assertions.
Esas nuevas comprobaciones no llegaron a ejecutarse por la detención anterior.

La captura anterior de DMV y todos los hilos se sustituyó por una única captura
ligera de Hikari, guardada mediante AtomicBoolean. No abre conexiones ni ejecuta
SQL de diagnóstico. No hay capturas adicionales efectivas en los catch anidados.
El contador de una captura es global a esta ejecución; la muestra obtenida durante
el calentamiento no se presenta como evidencia de la demora posterior de deudores.

### Compilación y ejecución única

Java 21 explícito, Maven Wrapper offline `test -DskipTests`: BUILD SUCCESS,
30.121 s, sin ejecutar pruebas. Después, sobre las clases compiladas:

`-Pintegration -Dit.test=LionsunSystemV1ApplicationIT#resumenF6CierreFinancieroPendiente
-Dlionsun.f6.cierre.funcional=true -Duser.timezone=America/Lima
failsafe:integration-test failsafe:verify`.

Resultado: 1 método, 1 fallo, 0 errores, 0 omitidos; BUILD FAILURE.
JUnit: método 56.670 s, clase 484.601 s. Maven: 8 min 27 s. Control exterior:
515590 ms. La duración prolongada fue principalmente del arranque, separado del
método funcional; no se ejecutó el ciclo histórico largo ni otros métodos.

| Etapa | Resultado y duración observada |
|---|---|
| Arranque completo del fixture | 424.9580838 s, nanoTime |
| Llamada SpringApplicationBuilder | 388.1964158 s, nanoTime; Spring informó 386.980 s |
| Preparar identidades/base | 9831 ms, etapa compuesta terminada |
| Primer HTTP autenticado | 12157 ms, aprobado bajo presupuesto independiente de 20000 ms |
| Disponibilidad inicial sin transacciones | 483 ms, aprobada |
| Crear cliente | HTTP 201; etapa 2185 ms |
| Crear G1 | HTTP 201; etapa compuesta 2919 ms |
| Pago real C3 | HTTP 201; etapa compuesta 2763 ms |
| Crear G2 | HTTP 201; etapa compuesta 3062 ms |
| Resumen P | HTTP 200; 1825.6085 ms, registro HTTP monotónico |
| Resumen Q | HTTP 200; 1576.7297 ms, registro HTTP monotónico |
| Estado de cuenta inicial | HTTP 200; 1932.0196 ms |
| Deudores inicial | HTTP 200; guarda 12757 ms; registro HTTP exterior 12768.4921 ms |
| Comprobar preparación completo | 22869 ms compuestos; detenido en deudores |
| C4/corrección/anulación/C2 | NO EJECUTADOS |

El tiempo exterior de HTTP y el medido por GuardaEsperas tienen límites de
instrumentación ligeramente diferentes; se conservan ambos, sin sustituir uno
por otro. Una etapa compuesta puede sumar varias lecturas y no es una única
espera. La guarda de deudores sí corresponde a una petición HTTP individual.
El primer HTTP de 12.157 s es preparación con presupuesto aprobado de 20 s;
no se considera un SLA ni se usa para elevar el umbral financiero de 10 s.

### Estado financiero conocido al detenerse

P=2026-10, Q=2026-11-20. Se crearon G1 por 100.01, el pago real por 200.02 y G2
por 50.00, en ese orden. Las guías solicitaron fechaEntrega=2026-10-01. El recibo
C3 confirmó fechaPago=2026-10-01, fechaAplicacion=2026-11-20, aplicado 100.01 y
crédito generado 100.01. La comprobación adicional de fechas de entrega/versiones
y el marcador FECHAS_VERIFICADAS_ANTES_C4 no se alcanzaron; C4 no se inició.

Las assertions anteriores a la llamada de deudores habían pasado, según el orden
secuencial del helper y el punto de fallo registrado en XML:

| Concepto inicial | Resultado contrastado |
|---|---|
| Ventas por entrega P | Inicial 150.01; correcciones 0.00; anulaciones 0.00; vigente 150.01; 2 guías |
| Movimientos P | Iniciales/neto 150.01; demás componentes 0.00 |
| Ventas por entrega Q y movimientos Q | Importes 0.00; ninguna guía entregada en Q |
| Cobranza P | Bruto/neto 200.02; reversiones 0.00 |
| Cobranza Q | Bruto, reversiones y neto 0.00 |
| Saldos actuales, iguales en P y Q | Deuda 50.00; crédito 100.01; 2 guías no anuladas; 1 cliente con deuda |
| Anulaciones P/Q | 0 |
| C5 inicial | Obligación 150.01; aplicado 100.01; deuda 50.00; crédito 100.01; original 200.02; revertido 0.00 |
| Conservación inicial | 200.02 = 100.01 aplicado + 100.01 crédito |
| Estado de cuenta inicial | Deuda/crédito/aplicado/vigente y una guía pendiente coincidentes |

El verificador C5 inicial sobre filas originales y las assertions de estado de
cuenta ya se habían ejecutado. No se declara completado el checkpoint: el helper
no llegó a validar el cuerpo de deudores, versiones de guías, comprobaciones finales
de unicidad ni a emitir CONCILIACION_APROBADA. El HTTP 200 de deudores se registró,
pero la guarda lanzó antes de devolver el resultado al helper de assertions.

No existen cifras posteriores a C4/corrección/anulación/C2 de esta ejecución.
Continúan pendientes todas esas operaciones, sus conciliaciones completas y
la auditoría/versiones finales. No se atribuye a esta corrida validación de
crédito aplicado C4, compensaciones, anulación o reversión que no se ejecutaron.

### Incidente, evidencia y limpieza

Primera incidencia: 2026-11-20 09:33:23.666 Lima, en
`GET /api/clientes/deudores?size=100`. HTTP 200, guarda 12757 ms; AssertionError
propagado por get -> c5Get -> cierreF6Comprobar -> comprobar-preparacion.
El escenario se detuvo y no envió operaciones financieras posteriores.

No hubo HY008, QueryTimeoutException, deadlock ni igualdad financiera fallida
en el log de esta ejecución. Se demuestra una demora HTTP; no se demuestra un
defecto financiero, una espera JDBC específica ni su causa. No hay SPID, plan,
wait_type o bloqueador correlacionado con este GET. No se investigó rendimiento
general ni se añadieron lecturas SQL diagnósticas.

Única captura auxiliar: durante primer-HTTP-admin-preparacion-20s, a las
09:32:47.181 Lima; Hikari active=0, idle=3, esperando=0, primeraIncidencia=null.
Duración 18.4391 ms. No corresponde a la petición posterior de deudores y no
demuestra el estado del pool durante aquella espera. Los catch posteriores no
duplicaron esa captura. No hubo otra consulta diagnóstica.

Observador terminado en finally; contexto/Tomcat/Hikari cerrados y capability
revocada, SQL Server efímero cerrado. Cierre medido: 2.1579971 s. Comprobación
posterior: sin Java ni contenedores activos. Vigilia temporal liberada; eventos
Windows 506/507 en el intervalo: 0. Avisos prelogin ocurrieron durante el arranque
del contenedor; no se usan para explicar el GET posterior.

Evidencias nuevas ignoradas, sin sobrescribir los intentos previos:

- target/f6-funcional-controlado-20261120-01-etapas.txt: estados HTTP, tiempos y resúmenes P/Q.
- target/f6-funcional-controlado-20261120-01-diagnostico.txt: captura local única.
- target/f6-funcional-controlado-20261120-01-ejecucion.log y -resultado.xml.
- target/f6-funcional-controlado-20261120-01-control.txt y -energia.txt.
- target/f6-funcional-controlado-20261120-01-compilacion.log: resumen explícito de la compilación.
- target/f6-funcional-controlado-20261120-01-ejecutar.ps1: control de una ejecución sin reintentos.
- target/f6-funcional-e1169780-f3f4-4e11-bb7c-e1cb99af4212.txt: arranque y cierre.

Revisión SHA256 posterior: los mismos 144 archivos protegidos, 0 diferencias.
Producción, V1–V10, C1–C5, seguridad, aislamiento, pool y timeouts intactos.
Solo se modificaron el fixture existente y este informe. Rama/HEAD conservados,
7 archivos nuevos y 4 modificados, sin staging/commit/push. diff --check correcto
con los avisos LF/CRLF preexistentes.

Recomendación: no realizar todavía el commit de cierre de F6-A como funcionalmente
verificado. La cobertura esencial C4/corrección/anulación/C2 continúa incompleta.
Detenerse para revisión de la evidencia; no ejecutar una segunda vez, relajar
GuardaEsperas ni modificar consultas o timeouts para obtener aprobación.
Persisten los antecedentes JDBC/HY008 sin causa demostrada, Modern Standby,
deadlock C2, corrección UTC/Lima, benchmark pendiente y concurrencia limitada.

## Separación de cobertura funcional y latencia — decisión de fixture

Reorganización exclusivamente estática autorizada después del fallo de deudores
de 12757 ms. No se ejecutaron Maven, Docker, integraciones ni benchmarks.
No se declara compilada ni verificada en ejecución esta reorganización.

Se conserva un único ejecutor de escenario, cierreF6EjecutarEscenario, con dos
entradas JUnit que deben seleccionarse individualmente en JVM/bases efímeras
distintas. Ninguna depende de que la otra haya ejecutado antes:

| Prueba | Cobertura |
|---|---|
| resumenF6CierreFinancieroPendiente | Preparación, C4, corrección, anulación, C2; F6-A P/Q, C5, estado de cuenta, detalles/fechas/versiones, unicidad y auditoría. No llama a deudores. |
| resumenF6ConciliacionComplementariaDeudores | Mismo ejecutor y constantes; añade deudores en preparación y después de cada una de las cuatro operaciones, conciliados con F6-A/C5/cuenta. Resultado independiente. |

La consulta deudores deja de ser prerrequisito del recorrido funcional. Sus
assertions se trasladan a cierreF6ConciliarDeudores y se conservan íntegramente:
HTTP 200, hasNext=false, exactamente un cliente, su identidad y deuda exacta.
Las pruebas preexistentes de deudores, fuera de este helper F6-A, no se modifican.
El escenario complementario reconstruye los cinco estados mediante las operaciones
reales compartidas: tiene coste adicional de preparación/operaciones, pero no
duplica su implementación ni necesita datos persistentes o pruebas anteriores.

El oráculo se separa en cierreF6ConciliarC5: mantiene las lecturas originales de
c5Leer, la comprobación de deuda y crédito, aplicado, obligación, dinero original
200.02, revertido, conservación y saldos por guía. Devuelve el mismo resultado
independiente para comprobar G1 anulada con obligación/aplicado cero. Se registra
C5_APROBADO cuando esas assertions terminan; no implica que las demás capas o la
prueba completa hayan aprobado.

Se conservan todos los importes por etapa (deuda/crédito: 50/100.01, 20/70.01,
20/90.01, 20/170.02, 50/0), las ventas vigentes P (150.01, 150.01, 130.01,
50, 50), los movimientos negativos Q y la cobranza neta Q de -200.02 tras C2.
También permanecen los recibos y sus fechas efectivas, las compensaciones,
conteos, versiones, auditoría, unicidad de pago/cobranza y separación de crédito.
No se suprime ninguna condición monetaria ni se cambia el algoritmo C5.

Criterios explícitos:

- Éxito funcional: terminan todas las operaciones y assertions del alcance
  seleccionado con los estados HTTP y constantes esperados. HTTP 500, excepciones
  o diferencias monetarias mantienen el fallo. Un recorrido interrumpido se
  registra INCOMPLETO; no se infiere aprobación de las etapas no ejecutadas.
- Éxito de latencia: ninguna etapa instrumentada alcanza los 10000 ms de
  GuardaEsperas; el calentamiento inicial conserva su presupuesto separado de
  20000 ms. El tiempo por sí solo no demuestra corrección financiera.
- La guarda conserva permanentemente la primera incidencia y sigue haciendo
  fallar el método. No se continúa tras una incidencia dentro de ese recorrido,
  no se ignoran excepciones y no se elevan timeouts o umbrales.
- Una respuesta lenta de deudores puede hacer fallar el escenario complementario;
  no puede bloquear el recorrido funcional, que se ejecuta por separado y no
  llama a ese endpoint. Un fallo lento de un endpoint esencial todavía puede
  dejar incompleto el recorrido funcional. Esta separación no oculta ese límite.

HTTP_FIN conserva estado y duración antes de propagar la guarda. Los registros
identifican cobertura FUNCIONAL_F6_C5_SIN_DEUDORES o CONCILIACION_COMPLEMENTARIA_DEUDORES,
deudoresVerificados y latenciaSinIncidencias. En fallo se registra
resultadoFuncional=INCOMPLETO e incidenciaLatencia, sin convertir latencia en una
igualdad financiera fallida. No se etiqueta como aprobada una latencia excedida.
Los archivos de cada escenario reciben un UUID; no se sobrescriben ni borran las
incidencias históricas. El estado de la guarda no se reinicia dentro de la prueba.

Propuesta mínima futura, NO ejecutada: compilar una vez con pruebas omitidas;
ejecutar después solo resumenF6CierreFinancieroPendiente; ejecutar por separado
solo resumenF6ConciliacionComplementariaDeudores, en otro proceso Maven, de manera
secuencial y con una sola instancia SQL Server cada vez. Conservar el modo
-Dlionsun.f6.cierre.funcional=true y selección exacta de método con Dit.test.
No seleccionar ambos métodos en el mismo proceso: el fixture PER_CLASS comparte
base y guarda, y no se borrarán datos ni incidencias para hacerlos coexistir.
No repetir unitarias, GET diagnóstico, suite histórica ni pruebas ya aprobadas.

La aprobación de la prueba funcional no reemplaza la conciliación complementaria
pendiente ni resuelve HY008, latencia histórica, benchmark o límites concurrentes.
La cobertura total debe informarse con ambos resultados separados.

Cambios de esta decisión: fixture IT e informe únicamente. Revisión estática:
144 archivos protegidos sin diferencias; producción, V1–V10, POM, C1–C5,
GuardaEsperas, seguridad, SNAPSHOT y timeouts intactos. Rama auditoria-lionsun y
HEAD e7b852b156ea066c01c6d6adc577a08d98f920a4 conservados; sin staging/commit/push.
Se detiene para revisión antes de compilar o ejecutar.

## Cierre financiero principal ejecutado — 2026-11-20

VERIFICACIÓN PRINCIPAL APROBADA. Se compiló el fixture reorganizado y se ejecutó
UNA vez exclusivamente resumenF6CierreFinancieroPendiente. Failsafe: 1 método,
1 aprobado, 0 fallos, 0 errores, 0 omitidos; BUILD SUCCESS. No se ejecutó
resumenF6ConciliacionComplementariaDeudores ni hubo llamadas a deudores.
No se ejecutaron unitarias, GET diagnóstico u otros métodos independientes.

Rama auditoria-lionsun y HEAD e7b852b156ea066c01c6d6adc577a08d98f920a4 verificados.
Comparación antes/después con los 144 archivos protegidos: 0 diferencias.
Producción, V1–V10, C1–C5, seguridad, SNAPSHOT, Hikari y timeouts intactos.
No se ajustó el fixture durante esta autorización; solo se actualiza este informe
y se conservan artefactos ignorados de ejecución, sin sobrescribir evidencia anterior.

Compilación: Java 21 explícito, Wrapper offline `test -DskipTests`, BUILD SUCCESS
en 27.837 s; todas las pruebas omitidas. Ejecución sobre clases compiladas:
`-Pintegration -Dit.test=LionsunSystemV1ApplicationIT#resumenF6CierreFinancieroPendiente
-Dlionsun.f6.cierre.funcional=true -Duser.timezone=America/Lima
failsafe:integration-test failsafe:verify`.

Se creó SQL Server efímero, verificando previamente ausencia de otro SQL/Maven.
Basic, CSRF, actores e idempotencia reales; calentamiento y guarda sin cambios.
P=2026-10 (guías y pago con fecha 2026-10-01); Q=2026-11-20 en America/Lima.
FECHAS_VERIFICADAS_ANTES_C4 quedó registrado antes de la primera operación C4.

### Resultados exactos aprobados

| Estado | Deuda | Crédito | Aplicado neto C5 | Ventas vigentes P | Movimiento ventas Q |
|---|---:|---:|---:|---:|---:|
| Inicial | 50.00 | 100.01 | 100.01 | 150.01 | 0.00 |
| Después de C4 por 30.00 | 20.00 | 70.01 | 130.01 | 150.01 | 0.00 |
| Después de corrección a 80.01 | 20.00 | 90.01 | 110.01 | 130.01 | -20.00 |
| Después de anulación G1 | 20.00 | 170.02 | 30.00 | 50.00 | -100.01 |
| Después de reversión C2 | 50.00 | 0.00 | 0.00 | 50.00 | -100.01 |

C4 respondió 201, corrección 200, anulación 201 y C2 201. Después de cada una
aprobaron F6-A P/Q, C5 independiente sobre filas originales, estado de cuenta,
versiones/fechas de guías y auditoría de la operación. No hay resultados inferidos
para etapas no ejecutadas: todas las etapas principales terminaron realmente.

Cobranza bruta/neto P: 200.02 en los cinco estados, incluso después de revertir.
Q: bruto siempre 0.00; reversiones/neto 0.00 hasta C2 y 200.02/-200.02 después.
Ventas iniciales P: 150.01; dos guías entregadas, incluida G1 anulada. Correcciones
acumuladas finales -20.00 y anulación acumulada 80.01 dejan vigente 50.00.
Final: una guía no anulada, un cliente con deuda y una anulación en Q (cero en P).

Conservación independiente C5: 200.02=130.01+70.01 después de C4;
200.02=110.01+90.01 después de corregir; 200.02=30.00+170.02 después de anular;
0.00=0.00+0.00 después de revertir. G1 anulada conserva obligación/aplicado/saldo
cero; G2 recupera deuda 50.00 tras C2. C4 y compensaciones no crean ingresos;
anular no devuelve dinero automáticamente. Deuda y crédito permanecen separados.

Auditoría/versiones/recursos finales aprobados: G1 versión 4, G2 versión 2;
un pago original, una cobranza, un cliente, dos aplicaciones, tres compensaciones
y una reversión. Se verificaron el abono 20.00, anulación 80.01 y G1 ANULADA sin
saldo. Las trazas de todas las operaciones se conciliaron con sus recibos.

### Duraciones y límites de la aprobación

| Etapa | Duración monotónica |
|---|---:|
| Arranque total del fixture | 59.6443616 s |
| Llamada SpringApplicationBuilder | 39.0867429 s; Spring informó 38.684 s |
| Primer HTTP autenticado | 2832 ms, aprobado bajo presupuesto 20000 ms |
| Preparación cliente/G1/pago/G2 | 1628 / 2376 / 2488 / 1835 ms, etapas compuestas |
| Conciliación inicial | 5959 ms compuestos |
| C4 / su conciliación | 2031 / 10141 ms compuestos |
| Corrección / su conciliación | 2239 / 10944 ms compuestos |
| Anulación / su conciliación | 2226 / 15396 ms compuestos |
| C2 / su conciliación | 4271 / 16981 ms compuestos |
| Auditoría/versiones/recursos final | 2720 ms |

JUnit informó método 86.871 s y clase 148.158 s. Maven: 2 min 39 s; control
exterior 164236 ms. Los checkpoints compuestos incluyen varios HTTP/JDBC y no
son esperas individuales. GuardaEsperas sigue evaluando cada etapa instrumentada
con 10000 ms: primeraIncidencia=null. No se reseteó, ignoró ni elevó su umbral.
El mayor HTTP registrado fue resumen Q después de anulación: 9426.1298 ms,
inferior a 10000 ms. Esta muestra no constituye benchmark ni SLA de producción.

Única captura ligera durante conciliar-C4, por la duración compuesta: Hikari
active=0, idle=3, esperando=0; primeraIncidencia=null; 2.1628 ms. No se ejecutaron
consultas SQL diagnósticas ni capturas globales de hilos. No hubo HY008,
QueryTimeoutException, deadlock o incidencia de la guarda en el log de esta corrida.
Los avisos prelogin del arranque del contenedor no se usan para explicar otros
incidentes. La causa de las esperas JDBC históricas permanece SIN DEMOSTRAR.

VERIFICACION_COMPLETADA registró cobertura FUNCIONAL_F6_C5_SIN_DEUDORES y
latenciaSinIncidencias=true. Observador cerrado, contexto/Hikari cerrados,
capability revocada y contenedor eliminado; cierre 1.071562 s. Comprobación
posterior: sin procesos Java ni contenedores activos. Vigilia temporal liberada,
sin cambio del plan de energía; eventos Windows 506/507 en este intervalo: 0.

Evidencias nuevas ignoradas por Git:

- target/f6-principal-controlado-20261120-01-compilacion.log.
- target/f6-principal-controlado-20261120-01-ejecucion.log y -resultado.xml.
- target/f6-principal-controlado-20261120-01-control.txt, -energia.txt y -ejecutar.ps1.
- target/f6-funcional-04c8b6ff-66a1-4234-84b4-35378a8d6ab2-etapas.txt: JSON F6-A, tiempos y conciliaciones.
- target/f6-funcional-04c8b6ff-66a1-4234-84b4-35378a8d6ab2-diagnostico.txt.
- target/f6-funcional-e76a9279-9cce-4191-9d32-0459584c6dab.txt: arranque/cierre.

Revisión final: rama/HEAD conservados, 7 archivos nuevos y 4 modificados en el
conjunto F6-A pendiente; sin staging/commit/push, diff --check correcto salvo
avisos LF/CRLF preexistentes. En esta autorización solo se modificó el informe.

Recomendación: conservar la aprobación principal y revisar antes de autorizar
la prueba complementaria de deudores, en otra JVM/base efímera y sin repetir
este método principal como prueba independiente. La complementaria reutiliza
el escenario financiero para comprobar deudores en sus cinco estados; aún no
se ejecutó ni está aprobada. No declarar toda esa cobertura completada.
Persisten HY008/JDBC históricos sin causa, antecedentes Modern Standby/deadlock C2,
corrección UTC/Lima, benchmark pendiente y cobertura concurrente limitada.
Se detiene para revisión antes del commit; no se inicia F6-B/C/D/E.

## Complementaria de deudores ejecutada — 2026-11-20

INCOMPLETA. Se conserva íntegramente la aprobación de la prueba principal anterior.
Se ejecutó UNA vez exclusivamente resumenF6ConciliacionComplementariaDeudores,
en otra JVM (PID 13104) y otra base efímera
lionsun_f1_230b81cce82c4e58b2becd3380ecda90. No se repitieron la principal,
unitarias, GET diagnóstico ni suite histórica. No hubo reintentos de la prueba.

Rama auditoria-lionsun y HEAD e7b852b156ea066c01c6d6adc577a08d98f920a4 verificados.
Se reutilizaron las clases del fixture reorganizado, ya compiladas antes de la
principal: fuente sin cambios posterior a esa compilación. Java 21 explícito,
Wrapper offline, selección exacta:
`-Pintegration -Dit.test=LionsunSystemV1ApplicationIT#resumenF6ConciliacionComplementariaDeudores
-Dlionsun.f6.cierre.funcional=true -Duser.timezone=America/Lima
failsafe:integration-test failsafe:verify`.

Resultado Maven: BUILD FAILURE; 1 método, 1 fallo, 0 errores, 0 omitidos.
JUnit: método 57.356 s, clase 154.897 s. Maven: 2 min 43 s. Control exterior:
167760 ms. Sin cambios de código, constantes, Basic/CSRF, idempotencia o timeouts.

### Cobertura realmente alcanzada

| Estado | F6-A y C5 | Deudores | Resultado de la complementaria |
|---|---|---|---|
| Inicial | Deuda 50.00; crédito 100.01; aplicado 100.01; obligación 150.01 | HTTP 200; deuda 50.00; cliente correcto, único, hasNext=false | Conciliación completa aprobada, con cuenta/fechas/versiones |
| Después de C4 | Deuda 20.00; crédito 70.01; aplicado 130.01; obligación 150.01 | No llegó a consultarse | C4 201 y F6-A/C5 aprobados; detenido en estado de cuenta |
| Después de corrección | No ejecutado en esta corrida | No consultado | Pendiente en la complementaria |
| Después de anulación | No ejecutado en esta corrida | No consultado | Pendiente en la complementaria |
| Después de C2 | No ejecutado en esta corrida | No consultado | Pendiente en la complementaria |

P=2026-10; Q=2026-11-20. El checkpoint inicial confirmó deuda global/cliente
50.00, crédito separado 100.01, dos guías no anuladas y un cliente con deuda.
Quedó registrado CONCILIACION_APROBADA con deudoresVerificados=true y el marcador
FECHAS_VERIFICADAS_ANTES_C4. La consulta inicial de deudores duró 956.4544 ms.

C4 aplicó 30.00 y respondió 201. Sus resúmenes P/Q y el oráculo C5 coincidieron:
200.02=130.01 aplicado+70.01 crédito; cobranza bruta P 200.02, Q sin ingreso nuevo,
ventas vigentes P 150.01 y movimiento Q 0.00. No se demuestra doble conteo en
ese estado contrastado. La lectura posterior de estado de cuenta no llegó a
validarse: su respuesta se recibió, pero la guarda lanzó antes de devolverla al
helper. Deudores después de C4, los tres estados posteriores y las comprobaciones
finales de la complementaria quedaron pendientes. No se trasladan resultados de
la principal para dar por aprobados esos estados de deudores.

### Primera incidencia y tiempos

La etapa conciliar-C4 se detuvo en GET /api/clientes/1/estado-cuenta:
HTTP 200, GuardaEsperas 30838 ms; registro HTTP exterior 30843.2740 ms.
Error exacto: AssertionError de exigirSinEsperas, con primera incidencia
`nombre=HTTP:GET:/api/clientes/1/estado-cuenta duracionMs=30838`.
No hubo HTTP 500, HY008, QueryTimeoutException ni igualdad monetaria fallida en
el log. No se convirtió la respuesta lenta en aprobación de rendimiento.

Se propagó el fallo al primer incidente y no se enviaron corrección, anulación
o C2. La guarda conserva 10000 ms, no se borró su incidencia ni se introdujeron
fallbacks/reintentos. La demora HTTP no demuestra una causa JDBC concreta,
bloqueador SQL o defecto financiero. No se capturaron SPID, wait_type ni plan.

| Etapa | Duración observada |
|---|---:|
| Arranque completo, nanoTime | 95.9155602 s |
| Llamada SpringApplicationBuilder | 75.3983620 s; Spring informó 74.816 s |
| Primer HTTP autenticado | 2636 ms, aprobado bajo presupuesto separado de 20000 ms |
| Preparación cliente/G1/pago/G2 | 1585 / 2217 / 2292 / 2114 ms compuestos |
| Conciliación inicial completa | 7315 ms compuestos |
| C4 | 2155 ms compuestos |
| Conciliar C4, interrumpido | 33801 ms compuestos |
| Estado de cuenta causante de la incidencia | guarda 30838 ms; HTTP exterior 30843.2740 ms |

Única captura auxiliar local: conciliar-C4 a las 10:27:43.798 Lima, Hikari
active=1, idle=2, esperando=0; primeraIncidencia=null en ese momento, antes de
cerrar la etapa HTTP. Duración 2.8410 ms. No demuestra agotamiento del pool ni
identifica la espera SQL. No se ejecutó SQL diagnóstico ni hubo capturas duplicadas.

Observador cerrado en finally; contexto/Hikari cerrados, capability revocada y
contenedor efímero eliminado. Cierre medido 0.8637051 s. Comprobación posterior:
sin Java ni contenedores activos. Vigilia temporal liberada; 0 eventos Windows
506/507 en el intervalo. Los avisos prelogin pertenecen al arranque del contenedor,
sin evidencia que los relacione causalmente con la demora posterior.

Evidencias nuevas ignoradas, sin sobrescribir la aprobación principal:

- target/f6-complementaria-controlado-20261120-01-ejecucion.log y -resultado.xml.
- target/f6-complementaria-controlado-20261120-01-control.txt, -energia.txt y -ejecutar.ps1.
- target/f6-conciliacion-deudores-eb680324-9f7a-4147-b4e8-bfcb7ea6972d-etapas.txt y -diagnostico.txt.
- target/f6-funcional-04482c43-339c-4532-965d-fce99bba357a.txt: arranque/cierre.

Único archivo del trabajo pendiente modificado en esta autorización: este informe.
144 archivos protegidos sin diferencias; producción, V1–V10, fixture, pruebas
preexistentes de deudores, C1–C5, seguridad, SNAPSHOT e Hikari preservados.
Rama/HEAD intactos, mismos 7 nuevos y 4 modificados; sin staging/commit/push.

Recomendación: conservar PRINCIPAL APROBADA y COMPLEMENTARIA INCOMPLETA como
resultados separados. No declarar F6-A completamente verificado ni recomendar
todavía un commit de cierre completo sin revisión de esta cobertura pendiente.
No lanzar otra ejecución ni modificar producción para conseguir un resultado verde.
Siguen abiertos JDBC/HY008 históricos sin causa demostrada, benchmark pendiente,
concurrencia limitada y los antecedentes Modern Standby, deadlock C2 y UTC/Lima.
Se detiene para revisión final; no se inicia F6-B ni Angular.

## Complementaria aislada de estado de cuenta — 2026-11-20

APROBADA. Se conserva la aprobación principal anterior, sin ejecutar de nuevo
resumenF6CierreFinancieroPendiente. El incidente previo de estado de cuenta
(HTTP 200, guarda 30838 ms) permanece documentado y no se declara resuelto.

### Ajuste mínimo del ejecutor compartido

Se inspeccionó cierreF6EjecutarEscenario y cierreF6Comprobar. La opción existente
cierreF6IncluirDeudores distingue las dos entradas: principal=false y
complementaria=true. Solo se condicionó la lectura de estado de cuenta a
!cierreF6IncluirDeudores; sus cinco assertions (deuda, crédito, aplicado, vigente
y número de guías pendientes) se conservan literalmente en la rama principal,
en el mismo punto del recorrido. No cambian el método principal, sus operaciones,
sus constantes ni las demás assertions de F6-A/C5/fechas/versiones/conteos/auditoría.

En la complementaria se omite exclusivamente esa lectura. Deudores, F6-A y C5
siguen siendo obligatorios, con los mismos valores esperados. El log ahora
identifica cuentaVerificada=false y deudoresVerificados=true; no se adjudica una
comprobación de cuenta que no se ejecutó. No se duplicaron reglas financieras
ni se alteraron las pruebas preexistentes del módulo de deudores.

Producción, C1–C5, V1–V10, seguridad, SNAPSHOT, Hikari y timeouts no se modifican.
GuardaEsperas conserva 10000 ms y la incidencia permanente; una respuesta lenta,
HTTP incorrecto, excepción o diferencia monetaria sigue haciendo fallar el método.

### Compilación y única ejecución aislada

Java 21 explícito, Wrapper offline test -DskipTests: BUILD SUCCESS, 37.354 s,
pruebas omitidas. Tras compilar se ejecutó una sola vez:
`-Pintegration -Dit.test=LionsunSystemV1ApplicationIT#resumenF6ConciliacionComplementariaDeudores
-Dlionsun.f6.cierre.funcional=true -Duser.timezone=America/Lima
failsafe:integration-test failsafe:verify`.

Resultado: 1 método aprobado, 0 fallos, 0 errores, 0 omitidos; BUILD SUCCESS.
JVM independiente PID 25676 y SQL Server efímero, base
lionsun_f1_9731eea98e124398901083fbd79781a8. No hubo reintentos, ni ejecución
principal, unitarias, pruebas históricas o diagnóstico GET independiente.
Basic, CSRF e idempotencia reales preservados. P=2026-10, Q=2026-11-20 Lima.

| Estado contrastado | Deuda F6-A/deudores/C5 | Crédito F6-A/C5 | Aplicado neto C5 | Venta vigente P | HTTP deudores |
|---|---:|---:|---:|---:|---:|
| Inicial | 50.00 | 100.01 | 100.01 | 150.01 | 200; 998.8583 ms |
| C4 | 20.00 | 70.01 | 130.01 | 150.01 | 200; 1355.2392 ms |
| Corrección | 20.00 | 90.01 | 110.01 | 130.01 | 200; 908.4594 ms |
| Anulación | 20.00 | 170.02 | 30.00 | 50.00 | 200; 2694.7213 ms |
| Reversión C2 | 50.00 | 0.00 | 0.00 | 50.00 | 200; 6014.8804 ms |

Los cinco checkpoints emitieron CONCILIACION_APROBADA con deudoresVerificados=true.
En todos: cliente correcto, una sola fila de deudores, hasNext=false y un cliente
con deuda en F6-A. Crédito separado, sin descontarlo de la deuda; C5 independiente
sobre movimientos originales. G1 anulada quedó con obligación/aplicado/saldo cero;
G2 recuperó deuda 50.00 tras C2. No hubo duplicaciones en los conteos/importes
contrastados. Se comprobaron fechas, versiones, auditoría y unicidad finales.

Bruto P 200.02 conservado, ingresos nuevos Q cero, reversión Q 200.02 y neto Q
-200.02 al final. Movimiento de ventas Q 0, 0, -20.00, -100.01, -100.01. C4 y las
compensaciones no generan nuevos ingresos; las cuatro igualdades C5 de conservación
se verificaron con los mismos importes constantes del escenario principal.

Conteo de llamadas HTTP a estado de cuenta en la evidencia de esta corrida: 0.
La corrección de cobertura complementaria no equivale a aprobar la latencia del
endpoint omitido ni elimina su fallo anterior. La principal mantiene su aprobación
con estado de cuenta y el resto de sus comprobaciones, sin repetirse.

### Tiempos, guarda y recursos

Arranque total nanoTime 73.4984945 s; llamada SpringApplicationBuilder 50.2386335 s
(Spring informó 49.410 s). Calentamiento HTTP 3019 ms bajo presupuesto separado
de 20000 ms. JUnit: método 65.524 s, clase 141.818 s; Maven 2 min 34 s; control
exterior 159498 ms. GuardaEsperas primeraIncidencia=null, umbral 10000 ms intacto.
Las conciliaciones compuestas duraron 6484/6751/5365/9190/11891 ms; suman varias
lecturas y no representan una petición individual. Ninguna guarda instrumentada
registró espera excesiva. Los cinco HTTP deudores quedaron bajo 10000 ms.

Captura auxiliar única durante conciliar-reversion: 2.4162 ms; Hikari active=1,
idle=2, esperando=0, primeraIncidencia=null. Sin SQL diagnóstico ni capturas
duplicadas. No se identifica causa de las latencias históricas con esa muestra.
Observador y contexto/Hikari cerrados, capability revocada, contenedor eliminado;
cierre 1.7825166 s. Comprobación posterior: sin Java ni contenedores activos.
Vigilia temporal liberada, 0 eventos Windows 506/507 en el intervalo.

Evidencias nuevas ignoradas por Git, preservando todos los intentos anteriores:

- target/f6-deudores-aislado-20261120-01-compilacion.log.
- target/f6-deudores-aislado-20261120-01-ejecucion.log y -resultado.xml.
- target/f6-deudores-aislado-20261120-01-control.txt, -energia.txt y -ejecutar.ps1.
- target/f6-conciliacion-deudores-567742b9-2ed4-4c0b-ad4b-3096282e0e1e-etapas.txt y -diagnostico.txt.
- target/f6-funcional-2e227f6d-3add-476f-8369-c8cef670562a.txt: arranque/cierre.

144 archivos protegidos sin diferencias antes/después. Cambios exclusivos de
esta autorización: fixture IT (condición de lectura y etiqueta de cobertura) e
informe. Rama auditoria-lionsun, HEAD e7b852b156ea066c01c6d6adc577a08d98f920a4,
7 nuevos y 4 modificados pendientes; sin staging/commit/push. diff --check correcto
salvo avisos LF/CRLF preexistentes.

Recomendación: principal aprobada y complementaria aislada aprobada permiten
pasar a revisión final del diff para autorizar el commit F6-A. No se hace commit
ni push. Esta conclusión es funcional para los escenarios verificados; no
resuelve las esperas JDBC/HY008 históricas ni la demora de estado de cuenta de
30.838 s, no constituye benchmark y no amplía la cobertura concurrente.
Se preservan los antecedentes Modern Standby, deadlock C2 y UTC/Lima. Se detiene
para revisión final, sin iniciar F6-B ni Angular.

## Ajustes pre-commit de opt-in y aislamiento: verificación interrumpida

REQUIERE CORRECCIÓN. Las aprobaciones financieras anteriores permanecen vigentes;
no se ejecutaron de nuevo las pruebas principal o complementaria en esta intervención.

Diagnóstico movido a ResumenAdministrativoDiagnosticoIT, con condición de clase
@EnabledIfSystemProperty(named="lionsun.f6.get.diagnostico", matches="(?i)true").
La propiedad procede de la JVM, no del Environment de Spring. La condición de
clase está diseñada para omitir el test antes de crear recursos si falta o es
false; el cuerpo conserva sus assertions, incluida la precondición original.
El método diagnóstico del fixture histórico deja de ser un @Test descubrible.
No se modificó el POM ni se añadió una dependencia.

Las entradas financieras se trasladaron a ResumenAdministrativoFinancieroIT:
cada método crea un delegado LionsunSystemV1ApplicationIT nuevo y ejecuta su
start/escenario/stop mediante try/finally. Por objeto nuevo se obtienen base UUID,
credencial, cookies/HttpClient, guarda, contexto, pool y campos mutables propios.
Cada escenario cierra su contexto, capability y contenedor antes del siguiente.
La clase es @Isolated, sin orden como sustituto de aislamiento y sin SQL paralelo.
El único campo compartido de la nueva clase registra un incidente para omitir
explícitamente escenarios posteriores si falla el primero, manteniendo el fallo
original y sin reintentos ni limpieza parcial de datos. No hay dependencia de
orden para las ejecuciones exitosas. Se agregan identificadores de base/contenedor/
fixture/guarda a la evidencia para comprobar independencia en una corrida conjunta.

Se reutiliza el ejecutor financiero completo sin duplicar reglas ni cambiar
importes/assertions: principal conserva cuenta, F6-A, C5, fechas/versiones/conteos/
auditoría; complementaria conserva los cinco estados y deudores sin cuenta.
Los @BeforeAll/@AfterAll del fixture histórico permanecen para las integraciones
preexistentes; los nuevos delegados se gestionan explícitamente desde sus clases.
La compilación de las 39 fuentes de pruebas fue correcta. No hubo ejecuciones SQL.

Verificación ligera intentada: Wrapper offline, Java 21, solo
`test -Dtest=OptInDiagnosticoF6Test`. Resultado BUILD FAILURE, 1 prueba, 0 fallos,
1 error, 0 omitidas; 24.072 s total, 0.978 s clase. Error:
ClassNotFoundException: org.junit.jupiter.engine.extension.EnabledIfSystemPropertyCondition.
El verificador introducido usa un nombre interno incorrecto; el fallo es suyo,
no una diferencia financiera ni un resultado de la condición de habilitación.
No se dio por verificado el opt-in ni se ocultó el error.

Por la instrucción de detenerse ante un defecto, no se reintentó ni se ejecutó
la selección conjunta financiera. Tampoco se ejecutaron el diagnóstico pesado,
las 14 unitarias F6-A ni la suite histórica. Pendiente corregir la referencia del
verificador (preferible obtener la extensión desde la metaanotación @ExtendWith
de @EnabledIfSystemProperty, sin suponer un paquete interno), verificar ausencia/
false/true y omisión real por Jupiter, y realizar una sola selección conjunta de
ResumenAdministrativoFinancieroIT para demostrar el aislamiento en ejecución.
Esas verificaciones no se declaran aprobadas por inspección estática.

Evidencia preservada: target/f6-precommit-optin-primer-fallo-20261120.xml y .txt.
Los resultados anteriores de principal/complementaria no se sobrescribieron.
No se modificaron producción, V1–V10, POM, C1–C5, seguridad, SNAPSHOT, Hikari,
timeouts ni GuardaEsperas. Revisión de 144 archivos protegidos: 0 diferencias.

Archivos de esta intervención: fixture histórico e informe modificados;
ResumenAdministrativoFinancieroIT, ResumenAdministrativoDiagnosticoIT y
OptInDiagnosticoF6Test creados. Conjunto pendiente: 10 nuevos y 4 modificados,
rama auditoria-lionsun y HEAD e7b852b156ea066c01c6d6adc577a08d98f920a4 intactos;
sin staging/commit/push. diff --check correcto salvo avisos LF/CRLF preexistentes.
El encabezado y balance histórico se aclararon y se añadieron condiciones previas
al uso real. No recomendar el commit hasta corregir/verificar estos ajustes.
Siguen abiertos los riesgos JDBC/HY008, latencia de cuenta, benchmark y concurrencia.
Se detiene para revisión sin otra ejecución.

## Verificador público JUnit corregido y organización revisada

CORREGIDO el defecto del verificador. La referencia supuesta
org.junit.jupiter.engine.extension.EnabledIfSystemPropertyCondition no existía
en el classpath utilizado y causaba ClassNotFoundException antes de evaluar la
condición. No faltaba una dependencia financiera ni era un fallo de F6-A.
El intento fallido anterior y sus evidencias se conservan como antecedentes.

Único cambio de código de esta autorización: OptInDiagnosticoF6Test. Se eliminaron
Mockito, carga de clases internas, setAccessible e invocación de métodos internos.
Se lee la anotación pública EnabledIfSystemProperty de nuestra clase diagnóstica
sin inicializarla. Se comprueban nombre y patrón frente a true/false/vacío.
Una clase @Nested ligera usa la misma anotación pública y contiene una sonda que
JUnit ejecuta con la propiedad JVM true; compara su configuración con la real y
lee System.getProperty, sin setters ni estado global modificado desde el test.
No se instancian fixtures SQL/HTTP en el verificador. Sin dependencias nuevas,
cambios de POM, versiones o mecanismos de descubrimiento inventados.

Verificaciones realmente ejecutadas, Java 21 y Wrapper offline:

1. `test -Dtest=OptInDiagnosticoF6Test -Dlionsun.f6.get.diagnostico=true`:
   compila 39 fuentes de tests; BUILD SUCCESS, 2 comprobaciones aprobadas,
   0 fallos/errores/omitidas, Maven 41.681 s. No se repiten las 14 unitarias F6-A.
   Comprueba habilitación real de la sonda Jupiter, con condición pública idéntica
   a la del diagnóstico. El cuerpo pesado del diagnóstico no se ejecutó.
2. `-Pintegration -Dit.test=ResumenAdministrativoDiagnosticoIT
   failsafe:integration-test failsafe:verify`, SIN propiedad habilitante:
   BUILD SUCCESS, 1 omitida, 0 fallos/errores, Maven 8.081 s, clase 0.029 s.
   XML: "System property [lionsun.f6.get.diagnostico] does not exist".
   Es la clase diagnóstica real, seleccionada por Failsafe/Jupiter; no arrancó
   contenedor, contexto ni ejecutó consultas. No es un fallo por configuración.

Opt-in: por defecto omitido, comprobado en ejecución real. Habilitación explícita
con JVM -Dlionsun.f6.get.diagnostico=true: configuración real y semántica Jupiter
comprobadas mediante la sonda ligera; no se reivindica una nueva ejecución del
diagnóstico HTTP/SQL. Sus assertions originales se conservan sin modificación.

Aislamiento revisado estáticamente: cada llamada de los dos métodos financieros
construye new LionsunSystemV1ApplicationIT y entra en start/escenario/stop con
finally. Cada delegado tiene database UUID, HttpClient/CookieManager, credencial,
GuardaEsperas, campos mutables, contenedor, ApplicationContext y pool propios.
El booleano PER_CLASS de la clase envolvente solo detiene la selección después
de un incidente; no almacena saldos, identificadores o recursos financieros.
No se depende de orden ni se reinicia parcialmente la base. @Isolated y la
configuración Failsafe existente evitan ejecutar SQL Server simultáneos.

ContainerOnlyDriver conserva un registro estático técnico con capabilities UUID
independientes, revocadas al cerrar cada delegado; no comparte el destino entre
fixtures. Su contador global de conexiones es informativo y no interviene en
las assertions monetarias de estos dos escenarios. No se cambió ese soporte.
La limpieza cierra la guarda, contexto/Hikari y contenedor en finally, incluso
si el arranque falla parcialmente. Las cookies pertenecen a clientes distintos.

La inspección basta para confirmar la separación estructural solicitada. No se
ejecutó la selección conjunta ni se repitieron los recorridos financieros para
reaprobarlos. Por tanto, el aislamiento está comprobado por construcción y la
ejecución conjunta del nuevo envoltorio permanece no observada. Las aprobaciones
principal y complementaria previas no se modifican ni se presentan como nuevas.

Evidencias nuevas ignoradas: target/f6-optin-publico-20261120.log,
target/f6-optin-omitido-20261120.log y .xml. El fallo previo permanece en
target/f6-precommit-optin-primer-fallo-20261120.xml/.txt. No hubo reintentos por
fallo en esta intervención: ambas verificaciones dirigidas aprobaron.

Sin cambios en producción, POM, V1–V10, C1–C5, seguridad, SNAPSHOT, Hikari,
timeouts ni GuardaEsperas. 144 archivos protegidos sin diferencias. Solo se
modificaron el verificador ligero y este informe. Estado Git: auditoria-lionsun,
HEAD e7b852b156ea066c01c6d6adc577a08d98f920a4; 10 nuevos y 4 modificados,
sin staging/commit/push. diff --check correcto salvo avisos LF/CRLF preexistentes.

Recomendación: revisión final del diff para decidir el commit, distinguiendo
las comprobaciones ejecutadas del aislamiento estático. No se certifica una
selección conjunta que no se ejecutó. Se conservan las condiciones previas al
uso real y los riesgos JDBC/HY008, estado de cuenta 30.838 s, Modern Standby,
benchmark pendiente y concurrencia limitada. Se detiene para revisión.
