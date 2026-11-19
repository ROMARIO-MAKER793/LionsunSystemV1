# Anulación administrativa de guías

Base: auditoria-lionsun, c870548d8251c8180436de06c2cd63f26037609d; árbol inicial limpio.
Estado actual: APTO PARA COMMIT; limpieza y validación estricta V10 completadas.
Compilación y cinco unitarias de guarda aprobadas en la intervención de limpieza.
Sin commit ni push. Los estados anteriores se conservan como evidencia histórica.
No se demostró un defecto financiero. Sin commit ni push.

## Validación final V10 y auditoría pre-commit (19/11/2026)

APTO PARA COMMIT, sin efectuar staging, commit ni push. Únicamente se ejecutó
flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice sobre SQL Server efímero,
mediante Maven Wrapper offline y Java21, perfil integration y selección exacta
del método. Resultado Failsafe:1 prueba,0 fallos,0 errores,0 omitidas; BUILD SUCCESS.
Método0.695s; clase con arranque/cierre72.69s; Maven1min19s. No se ejecutaron
carreras, unitarias ni otros métodos de la suite.

Flyway validó10 migraciones y aplicó1..10 en orden desde esquema vacío, terminó
en v10. El test comprobó cada fila/success, última versión exactamente10 y ausencia
de filas posteriores, ddl-auto=validate, entidades, repositories y tablas esperados.
Hibernate inicializó correctamente; no quedaron migraciones pendientes al arrancar.
V1–V9 no tienen cambios frente a HEAD; V10 es la única migración nueva. Ninguna
migración fue editada para esta validación. Evidencias ignoradas:
target/anu-validacion-v10.log y target/anu-validacion-v10.xml.

No se registraron eventos System/Kernel-Power506/507 entre11:39:30 y11:41:30 Lima.
No hubo demora extraordinaria ni repetición. Contexto y Hikari cerraron normalmente;
comprobación posterior sin procesos Maven/Failsafe ni contenedores activos.

Auditoría final: referencia anuladora única, ANULACION por obligación completa,
compensaciones de netos positivos, crédito por fuente y conservación de originales
corresponden al código revisado y a las evidencias funcionales anteriores. Recibo
independiente v1 y replay persistido; solo ADMINISTRADOR en ruta y servicio,
Basic/CSRF/denyAll conservados. Se mantienen rechazo C3 GUIA/MANUAL, exclusión FIFO,
bloqueo C4/correcciones, lectura histórica C2 y consultas coherentes C1–C5.
Hashes src/main coinciden con la auditoría previa:0 cambios en producción o SQL
durante esta intervención. Seguridad y SNAPSHOT sin cambios adicionales.

No hay referencias a DiagnosticoJdbcTemporal ni a sus hooks/cabeceras/propiedad en
src/main o src/test. Las menciones del informe son historia conservada. GuardaEsperas
permanece mínima, sin observadores, métricas, logging o conexiones propios; se
conservan helpers históricos de pruebas C2/C3 fuera de aquella investigación.
El inventario incluye todos los archivos nuevos, no solo git diff --stat.
No incluye target, logs, dumps, scripts auxiliares o secretos reales. No se
identificaron cambios ajenos al alcance. git diff --check correcto.

### Inventario final exacto:26 archivos

| Estado | Grupo | Ruta relativa |
| --- | --- | --- |
| Modificado | Producción | src/main/java/com/lionsun/LionsunSystemV1Application.java |
| Modificado | Producción | src/main/java/com/lionsun/clientes/repository/ClienteRepository.java |
| Modificado | Producción | src/main/java/com/lionsun/clientes/service/impl/EstadoCuentaServiceImpl.java |
| Modificado | Producción | src/main/java/com/lionsun/cobranzas/service/impl/AplicacionCreditoServiceImpl.java |
| Modificado | Producción | src/main/java/com/lionsun/cobranzas/service/impl/PagoServiceImpl.java |
| Modificado | Producción | src/main/java/com/lionsun/configuracion/ConfiguracionSeguridad.java |
| Modificado | Producción | src/main/java/com/lionsun/guias/dto/GuiaResponse.java |
| Modificado | Producción | src/main/java/com/lionsun/guias/entity/TipoAjuste.java |
| Modificado | Producción | src/main/java/com/lionsun/guias/entity/Venta.java |
| Modificado | Producción | src/main/java/com/lionsun/guias/repository/AjusteRepository.java |
| Modificado | Producción | src/main/java/com/lionsun/guias/service/impl/GuiaServiceImpl.java |
| Modificado | Pruebas | src/test/java/com/lionsun/integration/LionsunSystemV1ApplicationIT.java |
| Modificado | Pruebas | src/test/java/com/lionsun/testsupport/ConciliacionFinanciera.java |
| Modificado | Pruebas | src/test/java/com/lionsun/unit/ConciliacionFinancieraTest.java |
| Modificado | Pruebas | src/test/java/com/lionsun/unit/GuiaListadoTest.java |
| Nuevo | Documentación | RESULTADO_ANULACION_GUIAS.md |
| Nuevo | Producción | src/main/java/com/lionsun/guias/controller/AnulacionGuiaController.java |
| Nuevo | Producción | src/main/java/com/lionsun/guias/dto/AnularGuiaRequest.java |
| Nuevo | Producción | src/main/java/com/lionsun/guias/dto/ReciboAnulacionGuiaResponse.java |
| Nuevo | Producción | src/main/java/com/lionsun/guias/service/AnulacionGuiaService.java |
| Nuevo | Producción | src/main/java/com/lionsun/guias/service/impl/AnulacionGuiaServiceImpl.java |
| Nuevo | Producción | src/main/java/com/lionsun/guias/service/impl/ValidacionCierreGuia.java |
| Nuevo | Migración | src/main/resources/db/migration/V10__anulacion_guias.sql |
| Nuevo | Pruebas | src/test/java/com/lionsun/testsupport/GuardaEsperas.java |
| Nuevo | Pruebas | src/test/java/com/lionsun/unit/AnulacionGuiaTest.java |
| Nuevo | Pruebas | src/test/java/com/lionsun/unit/GuardaEsperasTest.java |

Git: auditoria-lionsun, HEADc870548d8251c8180436de06c2cd63f26037609d intacto,
15 modificados/11 nuevos; staging vacío. Riesgos abiertos: causa completa de las
esperas JDBC no demostrada, eventos Modern Standby históricos, benchmark pendiente
y cobertura concurrente limitada a órdenes observados. La aprobación de este
incremento no significa que todos los problemas históricos JDBC estén resueltos.

## Limpieza controlada completada (19/11/2026)

Se continuó desde GuardaEsperas.java y GuardaEsperasTest.java ya existentes, sin
recrearlos. Se integró la guarda en el fixture, se retiró observabilidad temporal
y se actualizó únicamente la expectativa de migraciones. No se ejecutaron Docker,
SQL Server, integraciones, carreras ni suites históricas. No se modificó src/main:
comparación SHA256 de todos sus archivos antes/después confirmó0 diferencias,
incluidas V1–V10, seguridad y configuración SNAPSHOT/Hikari.

### Guarda final y observabilidad retirada

GuardaEsperas es exclusivamente testsupport: System.nanoTime por defecto,
LongSupplier en unitarias, umbral >=10.000ms, marca atómica permanente de primera
incidencia al cerrar cada etapa y exigencia explícita antes/después de carreras.
No depende de SQL, red, Docker, Hikari, ficheros, monitores ni ejecutores. close
cierra su ciclo de uso y no borra la primera incidencia. No hay ejecutores propios
que liberar. Finalmente el fixture conserva cierre de contexto y contenedor en
finally; las excepciones previas de una etapa se propagan con su identidad.

Eliminados (ambos eran nuevos sin seguimiento):
- src/test/java/com/lionsun/testsupport/DiagnosticoJdbcTemporal.java.
- src/test/java/com/lionsun/unit/DiagnosticoJdbcTemporalTest.java.

Retirados del incremento: observador DMV periódico, seguimiento @@SPID, proxies
de conexión, etiquetas applicationName diagnósticas, métricas periódicas, dumps
automáticos, filtro servlet, ThreadLocal, advisors de trazado de repositorios,
cabecera de correlación y logs de etapas/recursos. No quedan referencias a la
clase temporal ni a lionsun.diagnostico.jdbc en src/test. Las ayudas históricas
de otros fixtures C2/C3 para verificar locks/CSRF y las assertions de pool se
conservaron: no son el observador general de esta investigación.

### Recorridos y cobertura conservados

customer conserva el envío síncrono que recorrieron las verificaciones aprobadas
con diagnóstico activo. Usa exactamente customerRequest para Basic, JSON, clave y
CSRF; espera la misma respuesta. Se eliminó el segundo recorrido sendAsync/get
en bucle que solo consultaba DMV y escribía f41-sql-waits mientras esperaba; no
tenía assertions funcionales exclusivas. GET y clientes concurrentes conservan
su preparación; cada futuro concurrente mantiene su etapa de guarda. Advisor de
barrera, espera previa a transacción y su assertFalse permanecen intactos.

Los escenarios funcionales antes habilitados por propiedad diagnóstica son ahora
pruebas normales de integración (siguen fuera de las unitarias). Historial conserva
status200, pago/aplicación/compensación, snapshot y conciliación sin filtro/advisors
de observabilidad. Nombres permanentes: anulacionHistorialInmutable,
anulacionRechazosSinEfectos y anulacionPagoParcialConcilia. Se conserva su cobertura.
El wrapper por etapas se convierte en anulacionReversionPosteriorYReplay y deja de
llamar de nuevo rollback/carreras, que ya tienen sus métodos propios. El wrapper
de cuatro carreras se convierte en anulacionPendienteC4; C2/corrección/doble siguen
independientes. No se duplican desde esos wrappers escenarios ya independientes.

Comparación automatizada de expresiones assert del fixture antes/después: ninguna
assertion financiera retirada. Solo se retiró assertNotNull de la herramienta
diagnóstica opcional, sustituida por campo final GuardaEsperas siempre presente.
Se añadieron tres assertions de migración: siguiente fila, versión10 y success.
No se cambiaron importes, actores, claves, JSON funcionales, destinos o resultados
esperados. La cabecera retirada era exclusivamente correlación diagnóstica.

### Test histórico V10 y verificación

flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice conserva enumeración
estricta y orden1..9; ahora exige también10 con success=true y después ninguna
fila adicional. Mantiene ddl-auto=validate y comprobaciones de entidades/esquema.
No se admite >=10 ni se modificó SQL. Solo compilado: NO se declara aprobado este
método actualizado, porque requiere SQL Server efímero y no se ejecutó aquí.

Maven Wrapper offline, Java21, -Dtest=GuardaEsperasTest test: BUILD SUCCESS,
compilación de los35 archivos de pruebas y5 casos aprobados,0 fallos/errores/
omitidos; unitarias0.201s y Maven24.020s. Se preservan casos de10.001ms sin monitor,
primera incidencia tras nuevas etapas, no iniciar carrera siguiente, finally,
identidad de excepción previa, controles0/9.999ms y límite exacto10.000ms.
No hay otros auxiliares modificados en esta limpieza que necesiten nuevas unitarias.
Evidencia ignorada: target/anu-limpieza-unitarias.log y reporte Surefire de GuardaEsperasTest.

La revisión estática conserva el flujo financiero probado: no hay assertion
monetaria o barrera cambiada que justifique repetir automáticamente integraciones
costosas. La expectativa nueva del test histórico de migraciones sí requiere
posteriormente una ejecución dirigida de ese método con SQL Server efímero, previa
autorización; las pruebas V10 anteriores no se presentan como ejecución de esa
expectativa nueva. La habilitación normal y los nombres nuevos de los tests se
documentan para selección futura; no se ejecutó la suite completa.

### Inventario actualizado y estado

26 archivos finales:17 de producción funcional,1 V10,7 archivos de pruebas
permanentes y este informe. Respecto al inventario histórico de26 de la auditoría,
las únicas sustituciones de rutas son:

| Retirado | Conservado en su lugar |
| --- | --- |
| src/test/java/com/lionsun/testsupport/DiagnosticoJdbcTemporal.java | src/test/java/com/lionsun/testsupport/GuardaEsperas.java |
| src/test/java/com/lionsun/unit/DiagnosticoJdbcTemporalTest.java | src/test/java/com/lionsun/unit/GuardaEsperasTest.java |

Las otras24 rutas del inventario histórico no cambiaron; el fixture ya no es mixto
con la observabilidad nueva retirada. Producción y migración permanecen exactamente
como antes de la limpieza. Git auditoria-lionsun, HEADbase
c870548d8251c8180436de06c2cd63f26037609d,15 modificados/11 nuevos, sin staging,
commit ni push. git diff --check correcto. Logs, backups de comparación y scripts
auxiliares bajo target ignorado; no forman parte del incremento.

Las evidencias históricas Modern Standby, Hikari y JDBC se conservan sin borrar
resultados previos. La causa completa de todos los incidentes JDBC no se considera
resuelta. Persisten límites de cobertura de órdenes concurrentes y benchmark de
cuentas grandes. Limpieza finalizada para revisión, sin publicar ni declarar que
la integración histórica V10 actualizada ya pasó.

## Auditoría de preparación de commit (19/11/2026)

Resultado: REQUIERE REVISIÓN. Se inspeccionaron los26 archivos pendientes y sus
diferencias. No se modificó código, migraciones ni tests en esta intervención;
solo este informe. No se eliminó ningún archivo ni evidencia. Rama/base correctas,
15 modificados/11 nuevos, sin staging. No se ejecutaron Docker, SQL ni integración.

Se aplica la condición expresa del encargo: "Si retirar instrumentación exige una
modificación amplia o afecta significativamente los tests, detenerse para revisión".
La herramienta temporal está entrelazada con la guarda y con la selección/ejecución
de tests: activa una rama síncrona de customer distinta de la rama asíncrona original,
habilita varios métodos por propiedad y añade filtros/advisors/proxies de conexión.
Borrar clase y referencias sin separar esos comportamientos retiraría la guarda,
deshabilitaría pruebas o cambiaría el recorrido efectivamente verificado. No se
realizó esa sustitución amplia durante esta auditoría ni se declaró aptitud por
el mero resultado de compilación.

### Inventario exacto actual

M=modificado respecto a HEAD; N=nuevo sin seguimiento. A=producción funcional,
B=migración, C=prueba permanente, D=diagnóstico temporal, E=documentación.
No se identificaron archivos ajenos al alcance (F) entre los pendientes.

| Estado | Clase | Ruta relativa exacta |
| --- | --- | --- |
| M | A | src/main/java/com/lionsun/LionsunSystemV1Application.java |
| M | A | src/main/java/com/lionsun/clientes/repository/ClienteRepository.java |
| M | A | src/main/java/com/lionsun/clientes/service/impl/EstadoCuentaServiceImpl.java |
| M | A | src/main/java/com/lionsun/cobranzas/service/impl/AplicacionCreditoServiceImpl.java |
| M | A | src/main/java/com/lionsun/cobranzas/service/impl/PagoServiceImpl.java |
| M | A | src/main/java/com/lionsun/configuracion/ConfiguracionSeguridad.java |
| M | A | src/main/java/com/lionsun/guias/dto/GuiaResponse.java |
| M | A | src/main/java/com/lionsun/guias/entity/TipoAjuste.java |
| M | A | src/main/java/com/lionsun/guias/entity/Venta.java |
| M | A | src/main/java/com/lionsun/guias/repository/AjusteRepository.java |
| M | A | src/main/java/com/lionsun/guias/service/impl/GuiaServiceImpl.java |
| N | A | src/main/java/com/lionsun/guias/controller/AnulacionGuiaController.java |
| N | A | src/main/java/com/lionsun/guias/dto/AnularGuiaRequest.java |
| N | A | src/main/java/com/lionsun/guias/dto/ReciboAnulacionGuiaResponse.java |
| N | A | src/main/java/com/lionsun/guias/service/AnulacionGuiaService.java |
| N | A | src/main/java/com/lionsun/guias/service/impl/AnulacionGuiaServiceImpl.java |
| N | A | src/main/java/com/lionsun/guias/service/impl/ValidacionCierreGuia.java |
| N | B | src/main/resources/db/migration/V10__anulacion_guias.sql |
| M | C+D | src/test/java/com/lionsun/integration/LionsunSystemV1ApplicationIT.java |
| M | C | src/test/java/com/lionsun/testsupport/ConciliacionFinanciera.java |
| M | C | src/test/java/com/lionsun/unit/ConciliacionFinancieraTest.java |
| M | C | src/test/java/com/lionsun/unit/GuiaListadoTest.java |
| N | C | src/test/java/com/lionsun/unit/AnulacionGuiaTest.java |
| N | C+D | src/test/java/com/lionsun/testsupport/DiagnosticoJdbcTemporal.java |
| N | C+D | src/test/java/com/lionsun/unit/DiagnosticoJdbcTemporalTest.java |
| N | E | RESULTADO_ANULACION_GUIAS.md |

Totales:17 producción,1 migración,5 archivos de pruebas funcionales (fixture mixto),
2 archivos que mezclan guarda útil y diagnóstico temporal,1 informe. Los logs,
XML y dumps bajo target están ignorados y no forman parte de este inventario.

### Auditoría financiera, migración y seguridad

El servicio conserva originales, representa la obligación completa por ajuste
ANULACION y compensa únicamente netos positivos. Exige obligación/saldo/aplicado0
y verifica disponibilidad final por pago fuente. No crea Pago/Cobranza ni devolución.
Referencia de anulación en Venta, puerta X y bloqueo de guía mantienen cierre
terminal/versionado. C3 GUIA/MANUAL y C4 validan elegibilidad bajo bloqueo; FIFO
excluye anuladas. Correcciones rechazan anuladas. C2 mantiene lectura histórica.
No se detectó un defecto financiero nuevo mediante esta inspección.

V10 revisada: columna nullable operacion_anulacion_id, FK fk_venta_anulacion,
tipo ANULAR_GUIA conservando los9 anteriores, ANULACION conservando ajustes
anteriores e índice único filtrado uq_ajuste_anulacion por venta_id. Motivo sigue
obligatorio mediante ck_operacion_motivo de V6. V1–V9 sin diferencias; no V11.

Seguridad: solo matcher POST administrativo localizado y @PreAuthorize de servicio;
actor de autenticación, Basic/CSRF/denyAll preservados. Recibo independiente v1,
huella ANULAR_GUIA y replay persistido mediante EjecutorOperacion; no se reescriben
recibos/huellas anteriores. Consultas admiten cero solo con cierre coherente,
conservan historial y crédito derivado; listado de deudores mantiene SNAPSHOT.
No hay secretos reales, logs ni target añadidos entre los26 archivos inspeccionados.

### Separación mínima propuesta para revisión, no ejecutada

Conservar una guarda de pruebas independiente con nanoTime/LongSupplier,
umbral10.000ms, marca permanente de primera incidencia y exigencia entre etapas
y carreras. Conservar sus comprobaciones deterministas y propagación de excepciones.
Retirar de ella DMV, observador/executores, métricas Hikari, ficheros de log, proxies
JDBC, filtros servlet, advisors de trazado, cabeceras diagnósticas y ThreadLocal.
La barrera AOP de concurrencia previa a transacción tiene otro propósito y se conserva.

Conservar TODOS los asserts financieros de los escenarios de historial, rechazos,
reversión, rollback y carreras. La propiedad lionsun.diagnostico.jdbc actualmente
condiciona ejecución y ruta HTTP: resolver explícitamente qué recorrido permanente
se conserva antes de eliminarla. No volver a activar accidentalmente la consulta
DMV antigua de customer al retirar su rama diagnóstica. Esa consulta ya existía
en HEAD y también debe distinguirse de las trazas añadidas en este incremento.
La eliminación afecta al helper y numerosos puntos del fixture; por ello se dejó
para revisión conforme a la condición del encargo, sin borrar pruebas como atajo.

Hallazgo estático adicional de test: flywayMigratesV1AndV2AndHibernateValidatesOnlyActiveSlice
todavía enumera1..9 y termina con assertFalse(result.next()). En un esquema V10
esa expectativa es incompatible con la migración nueva. La integración dirigida
anulacionV10SinPagosYSeguridad verificó V10, pero no corrige aquella expectativa.
No se ejecutó ni cambió ese test histórico en este turno. Propuesta: incluir10
con success=true y mantener la comprobación estricta de fin; requiere revisión
junto con el fixture, sin modificar migraciones o assertions monetarias.

### Verificación de esta auditoría y pendientes

Maven Wrapper/Java21: -DskipTests test-compile, BUILD SUCCESS en28.105s, evidencia
target/anu-auditoria-final-compile.log ignorada. git diff --check correcto, staging
vacío. No se repitieron unitarias: no hubo utilitarios limpiados/cambiados. Las
cinco unitarias previas de guarda y resultados financieros anteriores conservan
su evidencia. No hay una verificación post-limpieza porque esta no se ejecutó.

Funcionalidad dirigida aprobada, incluyendo los tres últimos métodos sin incidentes
de guarda/Modern Standby, se mantiene separada de preparación de commit incompleta.
No se eliminan evidencias históricas de energía/Hikari/JDBC. Siguen abiertos causa
completa de esperas anteriores, benchmark de cuentas grandes y cobertura concurrente
limitada a órdenes observados. No se declara apto para commit mientras la mezcla
diagnóstica siga presente y el fixture pendiente de revisión.

## Reglas y API

POST /api/admin/guias/{guiaId}/anulacion, Idempotency-Key obligatoria,
request {version,motivo}. Administrador exclusivamente, Basic y CSRF, autorización
HTTP localizada y @PreAuthorize en servicio. Actor autenticado y activo; motivo
normalizado obligatorio hasta1000 caracteres, versión vigente. No se aceptan
fuentes, saldos, fechas, permisos o referencia anuladora enviados por HTTP.
JSON desconocido conserva rechazo existente. Éxito/replay201, entrada400,
autenticación401, permiso/CSRF403, inexistencia404, versión/segunda anulación/
clave conflictiva409. Sin solicitudes de vendedor, reactivación ni devoluciones.

## V10

V10__anulacion_guias.sql añade venta.operacion_anulacion_id nullable con FK a
operacion. Amplía ck_operacion_tipo con ANULAR_GUIA y ck_ajuste_tipo con ANULACION,
conservando valores anteriores. Índice filtrado único uq_ajuste_anulacion por
venta_id cuando tipo=ANULACION. ck_operacion_motivo ya exige motivo. Sin fecha
redundante, estado duplicado, tablas de crédito, saldos editables o nuevos pagos.
V1–V9 no se modifican. Fecha efectiva del ajuste actual en America/Lima, instante
técnico UTC en Operacion; no se admite fecha efectiva desde el request.

## Algoritmo y atomicidad

EjecutorOperacion resuelve replay/reserva, descubre cliente, toma puerta X y lock
de guía, revalida pertenencia/versión y ausencia de anulación. Lee obligación y
netos completos, valida todas las fuentes mediante C1. Registra ANULACION por
la obligación vigente completa, no solo por su pendiente. Compensa cada neto
positivo en orden estable de aplicaciónID, descontando liberaciones anteriores.
No modifica originales ni crea Pago/Cobranza, ingreso o devolución.

La referencia en Venta ensucia la entidad: se guarda antes de hijos para obtener
la versión definitiva una sola vez. Se conserva el orden de adquisición de locks;
puerta X y lock de guía impiden publicar este estado transitorio. No se consulta
el saldo común entre ese flush y completar ajuste/compensaciones. El orden de
persistencia de la referencia es anterior al descrito conceptualmente en el plan;
la atomicidad conserva el mismo resultado observable y evita doble incremento
por combinar FORCE_INCREMENT con actualización de una propiedad versionada.

Después de todos los efectos se exige obligación/aplicado/saldo0, crédito total
anterior+liberado y aumento por cada pago fuente exactamente igual a su neto
liberado. Fallo revierte referencia, versión, ajuste, compensaciones, recibo y
auditoría. Pagos revertidos no pueden recuperar disponibilidad positiva.

## Consultas y elegibilidad

Estado derivado ANULADA solo desde referencia; EstadoVenta legacy no se activa.
GuiaResponse añade estado, operacionAnulacionId y fechaAnulacion. Conserva inicial,
número y antecedentes; no se reescriben recibos almacenados. Motivo/actor están
disponibles en el recibo de la operación. La fecha deriva del ajuste de cierre.

ValidacionCierreGuia exige cierre único con misma operación que la referencia,
tipo ANULAR_GUIA, fecha presente, obligación0 y aplicado0. Activas exigen importe
positivo y ausencia de cierre. GuiaService y estado de cuenta aplican esta regla.
AjusteRepository resta ANULACION; consulta global de deudores hace lo mismo y
valida marcadores/cierre/tipo/netos sin ocultar inconsistencias mediante filtros.
Se conserva la transacción SNAPSHOT localizada del listado global.

C3 GUIA rechaza anulada explícita; MANUAL rechaza toda la solicitud; FIFO excluye
anuladas y conserva política de pagos sin deuda/inactivos. C4 rechaza anuladas.
Correcciones básicas y monetarias quedan bloqueadas. bloquearSeleccionParaCobro
conserva acceso histórico para C2; no contiene un rechazo comercial indiscriminado.
Revertir un pago después no reabre deuda anulada: sus aplicaciones ya son neto0,
solo se compensan los netos restantes de otras guías. Número permanece reservado.

## Recibo e idempotencia

ReciboAnulacionGuiaResponse v1 incluye operacionId,guiaId,clienteId,numeroGuia,
actorId,motivo,registradoEn,fechaEfectiva,versionAnterior,versionFinal,
obligacionAnterior,ajusteId,importeAjuste,compensaciones,creditoLiberado,
obligacionFinal,saldoFinal. Cada compensación contiene su ID, aplicación, pago
fuente y monto. El crédito liberado es de esta operación, no el total del cliente.
Huella independiente ComandoCanonico ANULAR_GUIA con guía/versión/motivo;
recibo persistido inmutable y replay antes de efectos. Otra clave no vuelve a
anular aunque el primer recibo pueda reproducirse después de nuevos movimientos.
Una fila de auditoría con objetivo venta_id; cliente/actor/fechas y movimientos
trazables por recibo, operación y relaciones financieras.

## Concurrencia y compatibilidad

No locks de pagos nuevos, aislamiento global ni ajustes Hikari. Proyecciones
financieras existentes por guía y pago, sin historial enriquecido. La validación
de cierre usa búsquedas de operación por referencias de ajustes ANULACION y
FORCESEEK sobre la clave existente, evitando escanear reservas ajenas esperando
la puerta X (antecedente C2). Los metadatos requeridos son tipo y fecha de cierre,
no actores/motivos de historial en el camino de escritura.
C1 obtiene crédito de aplicaciones netas; movimientos identifican compensaciones
ANULAR_GUIA. C2 conserva originales/compensaciones. C3/C4 conservan dinero real
y uso explícito. C5 extiende su cálculo independiente con ANULACION y conjunto
de guías con referencia, sin permitir cero en activas ni netos en anuladas.

## Pruebas

Compilación Java21 correcta. Primera ejecución dirigida:26 unitarias,25 aprobadas
y1 fallo de expectativa de Mockito en GuiaListadoTest por la nueva consulta de
cierres en bloque (Maven1min53s). Evidencia target/anu-unitarias.log y
target/anu-unitaria-primer-fallo.xml. Se añadió verify de la consulta, conservando
verifyNoMoreInteractions. No se eliminaron assertions financieras.
Verificación localizada GuiaListadoTest+ConciliacionFinancieraTest:11 aprobadas,
incluye nueva prueba de cierre independiente C5; Maven1min01s,
target/anu-unitarias-ajuste.log. EstadoCuentaTest:3 aprobadas tras limitar la
consulta nueva a lotes500 IDs, Maven1min12s, target/anu-estado-cuenta.log.
Con las seis de AnulacionGuiaTest, tres de CorreccionImporteGuiaTest y cuatro de
GuiaConsultaTest aprobadas en la primera ejecución, quedan27 casos únicos aprobados.

anulacionV10SinPagosYSeguridad:1 método aprobado,0 fallos/errores/omitidos,
Maven5min03s, target/anu-basicas.log/.xml. V10 aplicada y Hibernate validate,
índice único filtrado comprobado en sys.indexes. Guía100 sin pagos cierra por100,
crédito liberado0, obligación0/aplicado0/saldo0, versión0→1, estadoANULADA y
fecha/referencia correctas. Se verificaron401/403, CSRF, motivo, campos ajenos,
clave ausente,404, versión obsoleta, segunda anulación y clave conflictiva409.
Número no reutilizable. Corrupción controlada de referencia (solo fixture)
produce500 en guía/estado de cuenta/deudores y se restaura en finally; no se
acepta un cero activo incoherente. FIFO sin deudas genera crédito5 con vendedor
activo; tras desactivar, vendedor403 sin efectos y administrador201 por1 dejan
crédito6/deuda0. Replay de anulación sigue exacto con créditoLiberado0 después
de esos ingresos, sin recalcular disponibilidad. Auditoría, versiones y pool
comprobados. No se atribuyen los500 inducidos a infraestructura.

## Incidente de integración financiera y punto de detención

anulacionCicloFuentesYReversion se ejecutó una sola vez. V1–V10 aplicadas y JPA
validate correctos en base lionsun_f1_a1d1d300a2d2481ea9e9a4b1b3388181 del SQL
Server efímero. Spring inició en132.707s. El método NO terminó ni certifica el
ciclo completo. No se repitió ni se lanzaron rollback/carreras.

Hechos alcanzados según posición del hilo y assertions precedentes:
fuente P0=200 disponible, guía G1=100 y G2=100, ingreso P1=40 a G1, aplicación
C4=30 a G1 y corrección a60 liberando10: deuda100/crédito180. Anulación G1
confirmada201: ajuste60 y dos compensaciones netas (P1=40, P0=20), crédito
liberado60. C5 y GET conciliaron deuda100/crédito240, obligación G1=0/aplicado0/
saldo0. C3 GUIA explícito sobre anulada devolvió409. La revisión posterior de
ambos dumps demuestra avance: también finalizaron con409 MANUAL, C4 y las
correcciones monetaria y básica sobre anulada. La igualdad del snapshot posterior
no terminó; no se certifica todavía ausencia de efectos de todos esos rechazos.

Dump13:18:09: main espera HttpClient.send preparando CSRF para la corrección
monetaria (línea1875). El trabajador HTTP exec-9 espera respuesta JDBC en
SQLServerPreparedStatement.executeQuery → UsuarioRepository.findByUsername →
UserDetailsService → BasicAuthenticationFilter. Dump13:20:41: main ya está en
c5Snapshot → c5Leer, línea1500, esperando otra respuesta JDBC al consultar
compensaciones mediante conexión directa del fixture. El trabajador exec-9 está
ocioso. Por tanto no hubo detención permanente en un único GET de CSRF. No se
identificó todavía la causa de las esperas JDBC observadas en distintos puntos.

13:16:07 Lima: Hikari indica conexión68 cerrada y JDBC informa Socket closed al
intentar temporizar un comando.13:19:11 aparece aviso equivalente para conexión69.
No se atribuye causalidad a Hikari. Contenedor seguía running, OOMKilled=false,
exitCode0. Log SQL contiene18456/state7 en arranque13:10; no demuestra relación
con la espera posterior. No se detectó1205 en la evidencia revisada; no equivale
a una verificación de concurrencia. No se cambian timeouts, conexiones o aislamiento.

Se preservaron target/anu-ciclo.log, anu-ciclo-hilos.txt,
anu-ciclo-hilos-final.txt y anu-sql-contenedor.log. Tras comprobar pertenencia
del JVM27804 mediante su stack y del contenedor8b44aaa89ba7 mediante etiqueta y
puerto52312 coincidente con el log, se detuvieron solo ambos recursos. Maven
terminó BUILD FAILURE en11min22s por terminación controlada del fork; no es una assertion
financiera fallida ni una ejecución completa. No hay informe JUnit final válido
del método interrumpido. La evidencia aprobada básica está separada en
target/anu-basicas.xml. Revisión posterior sin Maven/Failsafe ni contenedores
activos. Esto no certifica devolución normal del pool del ciclo interrumpido.

Pendientes: completar comparación de ausencia de efectos tras los rechazos,
FIFO sobre otra guía, reversiones C2 posteriores, reuso C4, replays financieros completos,
rollback por fallo intermedio y las cinco carreras escritas/compiladas.
Primero debe diagnosticarse la espera antes de otra ejecución larga.

## Diagnóstico posterior de espera JDBC (solo evidencias, 18/11/2026)

Resultado: DIAGNÓSTICO PENDIENTE. Se revisaron anu-ciclo.log, ambos dumps,
anu-sql-contenedor.log y f41-sql-waits.txt, además del fixture, autenticación,
repositorio de usuarios y EjecutorOperacion. Esta revisión corrige la descripción
anterior del punto de detención; no demuestra un defecto financiero ni del fixture.
No se ejecutaron Maven, Docker, nuevas pruebas ni consultas a bases de datos.
Únicamente se actualizó este informe; no se cambió código o configuración.

En el dump13:18:09, hilo http-nio-127.0.0.1-auto-1-exec-9 (#84, nid12120),
la cadena pasa por HikariProxyPreparedStatement.executeQuery y termina en lectura
SSL/TDS del socket (Net.poll, TDSChannel.read, TDSCommand.startResponse). Ya tenía
una conexión prestada. No aparece adquisición de conexión en HikariPool.getConnection
ni ConcurrentBag.borrow en los dumps. RUNNABLE en esa lectura nativa no demuestra
consumo de CPU ni identifica la espera interna de SQL Server.

En el dump final, main espera el SELECT de compensacion_aplicacion enlazado con
aplicacion_pago, pago y cobranza para el cliente del escenario. Es una conexión
directa ContainerOnlyDriver, fuera de Hikari. No hay otro hilo ejecutando una
operación financiera visible en esas capturas. No se conservaron métricas del pool
active/idle/awaiting ni una asociación hilo–conexión–session_id; no se puede enumerar
con certeza todas las conexiones prestadas ni certificar su devolución normal.

La muestra SQL con fecha de esta ejecución,18:16:53Z (13:16:53 Lima), pertenece
a POST /api/cobranzas. Sesión72: blocking_session_id0, wait_type nulo,
open_transaction_count1, consulta de búsqueda idempotente en operacion. Eso prueba
una transacción abierta en esa muestra, no una fuga ni bloqueo de autenticación.
Sesión54: PAGEIOLATCH_SH de1ms en consulta de contadores de memoria, sin bloqueador;
no corresponde a findByUsername. No hay muestra SQL correlacionada con los dumps.
El archivo es acumulativo: contiene registros de días anteriores y errores HY008
sin timestamp propio; no se asignan todos a esta ejecución ni a una petición concreta.

Inspección estática: customerRequest obtiene CSRF mediante GET síncrono antes
del sendAsync del comando. El diagnóstico periódico de customer comienza después
de ese GET: no observa sus esperas. El CookieManager conserva cookies; en la pila
observada ya se está autenticando contra JDBC, no bloqueado en gestión de cookies.
El método afectado no tiene transacción externa ni barreras. Los recursos de
c5Snapshot y c5Leer están en try-with-resources; el primer bloque de c5Snapshot
cierra antes de llamar c5Leer. No se observó una conexión o transacción del fixture
retenida mientras se obtiene CSRF en ese recorrido.

EjecutorOperacion establece la transacción completa mediante TransactionTemplate,
rechaza una transacción externa y confirma/revierte antes de devolver el control
HTTP. Los409 de negocio revierten dentro de ese límite. Esto describe el contrato
del código; no sustituye medición de transacciones SQL en el incidente. La búsqueda
de usuario no toma puerta X de cliente y no declara un lock especial. Las tablas
objetivo de esa búsqueda y de la puerta X son distintas; no demuestra ausencia de
bloqueos indirectos o de esperas de recursos en SQL Server.

| Hipótesis | Evidencia y límite |
| --- | --- |
| A: adquisición del pool | No explica la pila de autenticación capturada: ya ejecuta JDBC con conexión prestada. No descarta otros instantes no capturados. |
| B: bloqueo SQL por transacción | No demostrado. La única muestra fechada no tiene bloqueador y corresponde a otra petición; faltan sesiones/locks en el instante de espera. |
| C: espera JDBC de respuesta | Demostrada en dos puntos distintos, autenticación y consulta directa. No distingue servidor lento, bloqueo interno o transporte. |
| D: fixture retiene recursos mientras emite HTTP | No se encontró ese patrón en el recorrido afectado. El diagnóstico periódico sí usa conexiones directas adicionales, después de enviar el comando. |
| E: transacción abierta indebidamente en test | No demostrada; no hay envoltura transaccional del método ni setAutoCommit(false) en este recorrido. La sesión72 con una transacción no prueba fuga. |
| F: ciclo de vida de Testcontainers | Sin evidencia de reinicio o parada previa a las capturas; running/OOM/exit y cierre controlado ya documentados. No descarta problemas internos del servidor. |
| G: evidencia insuficiente | Sí, para causa raíz: faltan correlación SQL contemporánea, métricas de conexiones y cadena de bloqueadores. |

Los avisos de conexiones68/69 cerradas y Socket closed son hechos, pero no se
pueden vincular a exec-9 o a un SPID concreto con los datos disponibles. No se
atribuye la causa a Hikari ni se aplica su sugerencia genérica sobre maxLifetime.

Próximo paso mínimo propuesto, sin implementarlo ni ejecutarlo aquí: instrumentar
solo el fixture para observar también el GET CSRF, con fases antes/después y
duraciones; tomar active/idle/awaiting del pool y pilas correlacionadas; registrar
apertura/cierre y autoCommit de conexiones directas. En un tramo mínimo autorizado,
capturar desde un observador independiente las sesiones/requests/esperas y cadena
de bloqueadores, incluyendo sesiones dormidas con transacciones abiertas y recurso
esperado. Correlacionar por identificadores técnicos seguros, sin tokens, cookies,
Authorization, credenciales ni parámetros SQL sensibles. La toma de evidencias no
debe depender de que retorne el propio GET. Mantener timeouts, pool, aislamiento y
seguridad; no repetir el ciclo completo ni las carreras para investigar este punto.

No hay corrección de fixture suficientemente demostrada que habilite todavía la
prueba mínima condicional autorizada. Las27 unitarias y la integración básica
conservan su evidencia previa; no se ejecutaron verificaciones adicionales.

## Ejecución mínima instrumentada autorizada (18/11/2026,14:16–14:18 Lima)

Resultado del diagnóstico: DIAGNÓSTICO PENDIENTE. Resultado del tramo mínimo:
APROBADO. No se reprodujo la espera prolongada; esta ejecución no permite asignar
una causa a las esperas del ciclo anterior ni certifica el ciclo completo.

Instrumentación temporal exclusivamente en pruebas, activada con
-Dlionsun.diagnostico.jdbc=true. Se añadió DiagnosticoJdbcTemporal y se integró
en LionsunSystemV1ApplicationIT. La prueba diagnóstica queda habilitada solo con
esa propiedad; los auxiliares conservan el recorrido anterior cuando está apagada.
Estos cambios temporales requieren revisión y retirada o aceptación explícita
antes de un commit final. No se modificó src/main ni V1–V10 en esta intervención.

Se registran inicio/fin, identificador de etapa, hilo, Instant técnico y duración
con System.nanoTime de GET (incluido CSRF), comandos HTTP y cada lectura c5Leer.
El mismo envoltorio cubre POST/PATCH rechazados si se ejecutan, pero esos caminos
no se incluyeron en este mínimo. No se registran payload, usuario, clave idempotente,
cabeceras, cookies, tokens, contraseñas ni valores SQL comerciales.

La preparación conserva HttpClient/CookieManager, Basic y CSRF. Solo en modo
diagnóstico se envía el comando con send síncrono y se evita el observador anterior
de customer, que imprimía SQL y comenzaba después del GET CSRF. El resultado HTTP,
payload y assertions permanecen; este cambio de recorrido del fixture limita la
comparabilidad exacta con el ciclo anterior y no constituye una corrección de causa.

Un monitor daemon independiente observa etapas que superen10s (umbral de captura,
no timeout). Puede tomar HikariPoolMXBean y pilas Java locales. Otro único hilo usa
una conexión directa fuera del pool para DMV: sesiones, requests, comandos, esperas,
bloqueadores, conexiones, locks y transacciones, incluidas sesiones dormidas. No
imprime texto SQL; la categoría de consulta es una heurística. Si el observador no
responde en10s o falla, no acumula nuevas consultas. No se cambia ningún timeout,
aislamiento, tamaño de pool o ajuste global. El tramo no llama c5Iniciar ni habilita
SNAPSHOT; no ejecuta ALTER DATABASE.

Las conexiones se distinguen por applicationName de prueba: LionsunDiagApp,
LionsunDiagFixture y LionsunDiagObservador. Cada conexión directa del fixture
registra ID local, @@SPID, autoCommit y cierre. La aplicación conserva su pool3;
solo se añade su etiqueta de diagnóstico en el DataSource del fixture.
La identificación añade una consulta @@SPID por conexión directa: sobrecarga conocida.

### Escenario y duraciones observadas

Una sola ejecución de anulacionDiagnosticoJdbcMinimo: bootstrap de identidad,
cliente y guía100 por HTTP, cobranza40 por HTTP, lectura independiente c5Leer,
anulación administrativa por HTTP y otra lectura independiente c5Leer.

| Etapa | Resultado | Duración monotónica |
| --- | --- | --- |
| GET CSRF, cuatro solicitudes | HTTP200 | 2733,762,743,771ms |
| POST cliente | HTTP201 | 1681ms |
| POST guía | HTTP201 | 1031ms |
| POST cobranza40 | HTTP201 | 1180ms |
| c5Leer ajustes, antes/después | Lectura completada | 9/7ms |
| c5Leer pagos, antes/después | Lectura completada | 36/8ms |
| c5Leer aplicaciones, antes/después | Lectura completada | 26/11ms |
| c5Leer compensaciones, antes/después | Lectura completada | 14/24ms |
| POST anulación | HTTP201 | 1762ms |
| GET guía final | HTTP200, ANULADA | 1591ms |

Antes: obligación100, aplicado40, deuda60, crédito0. Después: ajuste ANULACION100,
una compensación, crédito liberado40, obligación/aplicado/deuda0. Un único pago
original40 permanece vigente y conserva disponible40; monto revertido0. Se verificó
con el calculador independiente, recibo y consulta HTTP de guía. No se originó otro
pago, devolución o consumo de crédito por la anulación.

No hubo etapas con duración suficiente para disparar captura por espera: cero
eventos ESPERA, cero fallos/sin-respuesta del observador. No se generaron nuevos
thread dumps de incidente; se conservan los dumps anteriores. No se observó1205
ni HY008 en este tramo. Hubo avisos de prelogin durante la espera de arranque del
contenedor; la prueba y el bootstrap terminaron correctamente, sin demostrar vínculo
con la espera JDBC previa. No se atribuye una causa por esos avisos.

### Hikari, SQL y correlación

Al finalizar la prueba y antes de cerrar contexto: activas0, inactivas3, total3,
hilos esperando0. Las siete conexiones directas rastreadas tienen cierre final
registrado y autoCommit=true al identificarse. Ninguna etapa quedó abierta. Spring
cerró normalmente y Hikari registró Shutdown completed. Esto certifica el cierre
del mínimo, no reconstruye las conexiones del ciclo anterior.

Muestra DMV baseline de14:17:59 Lima: sesiones de aplicación67,69,76 sleeping,
open_transaction_count0, sin request activo. Observador77 ejecuta su propio SELECT,
wait_type nulo, wait_time0 y blocking_session_id0. Los locks observados son S de
DATABASE en GRANT; no se registraron filas de transacciones abiertas en la consulta
de transacciones. No hubo muestra de una espera de negocio porque no se reprodujo.

Límite de correlación: la etiqueta agrupa sesiones de aplicación, pero no relaciona
de forma individual un request/hilo HTTP con su SPID. Para JDBC directo sí hay
etapa/hilo y conexión local–@@SPID. SQL reutilizó SPID77 tras cerrar el observador;
ese número repetido no implica una conexión retenida. La categoría USUARIO de la
fila del propio observador es un falso positivo de la clasificación por patrones
del texto de su consulta diagnóstica; no representa autenticación en esa sesión.
No se utiliza esa categoría para atribuir esperas ni causas.

### Ejecución y límites

Compilación inicial Java21/Maven Wrapper offline: BUILD SUCCESS en32.320s, sin
pruebas. Integración dirigida mediante failsafe:integration-test/failsafe:verify,
seleccionando únicamente el método mínimo y JVM America/Lima:1 prueba,0 fallos,
0 errores,0 omitidas; método19.713s, clase con arranque/cierre100.665s, Maven1min50s.
No se repitió el ciclo ni ninguna carrera. Después se añadió la condición de
habilitación del método temporal para no ejecutarlo en regresiones ordinarias;
compilación final BUILD SUCCESS en32.355s, sin una segunda ejecución de integración.
Comprobación posterior: sin procesos Maven/Failsafe ni contenedores activos.

Evidencias ignoradas por Git: target/anu-jdbc-compile-inicial.log,
target/anu-jdbc-compile.log, target/anu-jdbc-minimo.log,
target/anu-jdbc-minimo.xml y target/anu-jdbc-diagnostico.log. El XML del resultado
se preservó aparte del directorio mutable de Failsafe. Las evidencias previas no
se eliminaron. Los logs diagnósticos no contienen valores de autenticación/CSRF.

No se demuestra bloqueo SQL, saturación del pool, fuga de conexión/transacción,
defecto de seguridad o fallo del fixture como causa de la ejecución anterior.
Tampoco se descartan causas intermitentes de SQL/TDS o infraestructura. Permanece
pendiente una captura contemporánea del incidente real, con request, SPID, espera
y bloqueador/recurso, más métricas del pool.

Siguiente paso mínimo propuesto para revisión: conservar la instrumentación,
revisar el cambio síncrono del envío y el límite de correlación, y decidir un tramo
adicional acotado posterior a la anulación (rechazos409 y snapshot) si se necesita
reproducir el recorrido previo. No repetir automáticamente el mismo mínimo, el
ciclo completo ni carreras. No se propone cambiar producción o infraestructura
con la evidencia actual.

Git mantiene base c870548d8251c8180436de06c2cd63f26037609d y rama auditoria-lionsun.
Se conservan15 archivos modificados y ahora10 nuevos, incluyendo el auxiliar
temporal. Cambios de esta intervención: fixture, auxiliar temporal e informe.
Sin staging, commit ni push; las modificaciones productivas pendientes pertenecen
al borrador previo de anulación, no a este diagnóstico.

## Verificación acotada de rechazos y snapshot (18/11/2026)

PRUEBA APROBADA: una única ejecución de anulacionDiagnosticoRechazosSnapshot,
0 fallos/errores/omitidas. Método29.803s; Maven12min17s. Compilación previa
Java21 correcta en37.939s. No se ejecutaron ciclo completo, rollback ni carreras.

Revisión de instrumentación: no modifica fórmulas, transacciones, aislamiento,
seguridad, migraciones ni parámetros Hikari. DMV solo SELECT; observador con
try-with-resources, autoCommit y conexión independiente. No hay barreras ni
transacción externa del fixture. Si una consulta observadora queda detenida,
su cierre normal no puede certificarse hasta que retorne o termine el proceso;
no se acumulan nuevos observadores. En esta ejecución terminó normalmente.
Se corrigió únicamente la clasificación heurística de la propia sesión observadora,
que ahora se identifica OBSERVADOR antes de evaluar patrones SQL. No se imprimen
tokens, credenciales, cookies, claves idempotentes ni payloads.

Se añadió una etapa para el snapshot completo. Instrumentación temporal y método
nuevo permanecen exclusivos de pruebas y habilitados mediante propiedad explícita;
deben revisarse antes del commit final. Producción y V1–V10 no se tocaron aquí.

Preparación comercial HTTP: dos guías100, pago40 sobre la primera y anulación
administrativa201. Cálculo independiente: guía anulada con obligación/aplicado/saldo0,
otra guía con deuda100, único pago fuente disponible40, aplicado total0. El crédito
queda en el pago original. No hay otra cobranza ni consumo como efecto de anular.

| Etapa | HTTP | Duración |
| --- | --- | --- |
| GET CSRF (nueve solicitudes) | 200 | 692–2330ms |
| Anulación | 201 | 1059ms |
| MANUAL con guía anulada y otra activa | 409 | 1309ms |
| C4 sobre anulada | 409 | 1094ms |
| Corrección monetaria | 409 | 1333ms |
| Corrección básica | 409 | 1162ms |
| Snapshot previo/posterior | Igualdad exacta | 1168/394ms |

El snapshot compara conteos de operación/cobranza/pago/ajuste/aplicación/
compensación/reversión/auditoría, filas financieras y de auditoría completas,
versiones de guías/cliente y resultado de conciliación independiente. Los cuatro
rechazos no añadieron efectos, filas de auditoría ni versiones. Lecturas de
compensaciones completadas en25,37 y11ms. No se debilitó ninguna assertion.

Hikari al terminar y al cerrar: activas0/inactivas3/total3/esperando0. Doce
conexiones directas identificadas, doce cierres finales, cero etapas pendientes.
Observador completó sus lecturas y cierre normal; sin procesos Maven/Failsafe ni
contenedores activos al revisar al final.

Muestra DMV inicial: sesión65 de aplicación en SELECT de usuario, suspendida con
PAGEIOLATCH_SH de3ms, blocking_session_id0 y open_transaction_count0. Sesiones66/67
inactivas sin transacciones abiertas. Observador69 sin bloqueador. Esta espera
breve de lectura de página no demuestra la causa de las esperas históricas TDS.
No hubo etapas superiores al umbral10s, errores de DMV ni observador sin respuesta;
no se generaron dumps nuevos de incidente. No se observó1205 ni HY008 en el tramo.
Se conserva el límite de correlación HTTP–conexión individual del pool.

Incidente operativo de esta ejecución: comunicación de herramientas interrumpida
durante el arranque; se inspeccionó la misma ejecución, sin relanzarla. El log
registra14:36:29→14:46:32 entre intento de detectar Docker y conexión a su API.
Después arrancaron SQL Server y Spring. Hubo avisos prelogin durante arranque;
no errores SQL funcionales en el método aprobado. No se demostró causa raíz de
esa demora ni relación con el incidente JDBC anterior. No se alteraron timeouts.

Evidencias ignoradas: target/anu-rechazos-compile.log, anu-rechazos.log,
anu-rechazos.xml y anu-rechazos-diagnostico.log. Log mínimo previo preservado en
target/anu-jdbc-diagnostico-minimo-previo.log; evidencias históricas conservadas.

Pendientes: cerrar ciclo financiero posterior (FIFO, reversiones C2 y reuso C4,
replays completos), rollback y cinco carreras, según autorización posterior.
La aprobación de este tramo no resuelve el incidente histórico ni certifica esos
escenarios. No se propone modificar producción o infraestructura por estos datos.
Git: auditoria-lionsun, basec870548d8251c8180436de06c2cd63f26037609d,
15 modificados/10 nuevos, sin staging/commit/push. Solo fixture, auxiliar temporal
e informe cambiaron en esta intervención; git diff --check correcto.

## Alcance y revisión Git

Modificados(15): LionsunSystemV1Application, ClienteRepository,
EstadoCuentaServiceImpl, AplicacionCreditoServiceImpl, PagoServiceImpl,
ConfiguracionSeguridad (solo matcher administrativo localizado), GuiaResponse,
TipoAjuste, Venta, AjusteRepository, GuiaServiceImpl, LionsunSystemV1ApplicationIT,
ConciliacionFinanciera (testsupport), ConciliacionFinancieraTest y GuiaListadoTest.
Creados(9): AnulacionGuiaController, AnularGuiaRequest,
ReciboAnulacionGuiaResponse, AnulacionGuiaService, AnulacionGuiaServiceImpl,
ValidacionCierreGuia, V10__anulacion_guias.sql, AnulacionGuiaTest y este informe.
No se eliminaron/trasladaron archivos. V1–V9 intactas; SNAPSHOT y configuración
global Hikari/JDBC/zonas/aislamiento sin cambios. Sin tablas financieras nuevas.
Git auditoria-lionsun, HEADc870548d8251c8180436de06c2cd63f26037609d;
git diff --check correcto, sin staging/commit/push. Evidencias en target ignorado,
sin secretos ni temporales añadidos al conjunto de cambios.

Solo SQL Server efímero Testcontainers;
sin suite histórica completa ni reintentos automáticos. Barreras fuera de
transacciones, CSRF válido por petición/cliente. No se declara verificado aún.

## Riesgos

### Verificación final con comprobación de energía,19/11/2026

VERIFICACIONES PENDIENTES COMPLETADAS. Tres métodos independientes, ejecutados
una sola vez cada uno y en orden, con revisión de aprobación antes del siguiente:
anulacionPendienteC2, anulacionPendienteCorreccion y anulacionPendienteDoble.
Compilación Java21 correcta en35.163s. No se repitieron unitarias, C3/C4, rollback,
GET aislado ni rechazos anteriores. Cada método usó su propio SQL Server efímero,
sin procesos Maven concurrentes. La identidad/esquema del contenedor se preparó
mediante el harness; no se seleccionaron tests históricos de bootstrap.

Preflight09:27: Git correcto, sin Maven ni contenedores anteriores, docker ps
respondió351ms. Windows respondía y último evento de energía507 era salida de
Modern Standby09:07:36; no se asumió vigilia futura. Recursos:696MiB disponibles,
63% de compromiso de memoria, CPU32%. Margen bajo documentado, sin evidencia de
agotamiento; no se modificaron configuraciones ni políticas de suspensión.

| Método / orden real observado | HTTP | Conciliación final C5 | Duración método / Maven |
| --- | --- | --- | --- |
| C2: anulación responde primero; ambas operaciones confirman | Anulación201/C2 201 | Obligación, aplicado y saldo0; fuente revertida, disponible0; dinero vigente0 | 45.102s / 3min00s |
| Corrección primero; petición original de anulación queda obsoleta | Corrección200/anulación409; cierre posterior con versión actual201 | Importe corregido70 neutralizado por ANULACION70; neto/saldo0; crédito150 | 46.194s / 2min14s |
| Doble anulación: gana petición B | A409/B201, claves distintas y versión inicial equivalente | Una referencia/ajuste ANULACION, obligación/neto/saldo0, crédito150 | 40.811s / 2min15s |

Duraciones monotónicas de los dos HTTP concurrentes A/B: C2 1415/1905ms,
corrección1428/1387ms, doble1993/1935ms. Esos tiempos no son tiempos exclusivos SQL
ni timestamps de commit. El orden de respuestas no permite reconstruir cada lock;
la compatibilidad serial se comprueba por resultados, versión y movimientos.

Cada escenario prepara pago original150 y aplicación previa C4 de60 a guía100.
En C2, anulación/reversión dejan aplicado0 y disponibilidad0 del pago revertido;
no hay doble compensación ni deuda reabierta. Conservación:150−150=0+0.
En corrección, CORRECCION_ABONO30 conserva neto60 sobre obligación70; el cierre
posterior registra ANULACION70 y compensa60, devolviendo disponibilidad150 al mismo
pago. Conservación:150−0=0+150. El409 original se trata como conflicto de versión,
no como prueba de que se alcanzó validación de estado anulada. La nueva anulación
es una operación secuencial explícita, no una repetición de la carrera.
En doble anulación se libera60 una sola vez; crédito150 y conservación150=0+150.

El verificador independiente C5 y las consultas HTTP comprueban obligación, netos,
compensaciones, crédito por fuente/cliente y pagos revertidos. Replays de las
operaciones exitosas propias de cada carrera retornan sus recibos exactos y no
modifican snapshots: conteos, filas financieras, auditoría ni versiones. Las claves
rechazadas no tienen operación confirmada. Se verifica único ajuste ANULACION,
referencia persistida válida y auditoría única del cierre. Número físico conserva
su fila original única; el rechazo de reutilización mantiene su evidencia de la
integración básica anterior, sin volver a ejecutarla.

Control de energía: consulta System/Kernel-Power506/507 desde09:33:30 hasta09:48:00
devuelve0 eventos. Las consultas individuales de los intervalos C2 y corrección
también dieron0. No se observó entrada/salida de Modern Standby durante estas tres
ejecuciones. Esto no prueba ausencia de toda posible pausa JVM, pero no hay
incidencias de guarda: primeraEspera=null y etapasPendientes0 en las tres.
No se observó1205 ni HY008 en los logs de estas ejecuciones. Los avisos prelogin
de readiness no causaron fallos del método ni se atribuyen a la lógica financiera.

Las barreras siguen fuera de transacciones (assertFalse de transacción activa).
Guarda10.000ms, puertas X, locks, aislamiento y timeouts sin cambios. Los nuevos
métodos delegan al helper financiero de pruebas existente, sin cambiar producción.
No se modificó política de energía, Java, Docker, Hikari, seguridad o SQL Server.

Cierre normal: C2 49 conexiones directas/49 cierres, corrección47/47, doble41/41.
Hikari0 activas/3 inactivas/3 total/0 esperando al cerrar cada contexto. Verificación
final09:50: sin Maven/Failsafe ni contenedores activos; memoria862MiB disponible,
compromiso71%, CPU19%. Son valores actuales, no explicación retrospectiva de
incidentes. Se conservan los antecedentes Hikari/JDBC y Modern Standby documentados.

Evidencias separadas en target ignorado: anu-control-compile.log y, para cada
caso c2/correccion/doble, anu-control-<caso>.log, anu-control-<caso>.xml y
anu-control-<caso>-diagnostico.log. Cada reporte Failsafe:1 prueba,0 fallos,0 errores,
0 omitidas; BUILD SUCCESS. Evidencias anteriores preservadas.

Límites: corrección observó corrección primero, no el otro orden; doble observó
victoria B; C2 observó ambas201 sin grafo completo de commits. No se declara
cobertura de todos los órdenes posibles. La causa histórica completa de las
esperas JDBC continúa sin demostrarse pese a los eventos de energía correlacionados.

Solo se añadieron tres métodos de entrada en LionsunSystemV1ApplicationIT y se
actualizó este informe. Producción, V1–V10 y configuración intactas en este turno.
Git auditoria-lionsun, basec870548d8251c8180436de06c2cd63f26037609d,15 modificados/
11 nuevos, sin staging, commit ni push; diff --check correcto. Instrumentación
temporal conservada para la revisión y limpieza final solicitada; no se declara
todavía listo un staging definitivo ni se publica nada.

### Inspección estática del entorno,19/11/2026,09:09–09:13 Lima

CONDICIÓN DEL ENTORNO DEMOSTRADA: Windows registra Modern Standby coincidente
con las demoras extraordinarias. Es evidencia histórica nueva, más fuerte que
inferir pausas por avisos Hikari. La atribución exclusiva de todos los incidentes
JDBC y del tiempo de cada componente sigue sin demostrarse. No se identifica un
defecto financiero ni se declara verificadas las carreras restantes.

Esta intervención solo leyó código, configuración, archivos de evidencia, métricas
actuales y registro System de Windows; únicamente modificó este informe. No se
ejecutaron Maven, Docker CLI, WSL CLI, SQL Server, pruebas ni benchmarks. Las lecturas
CIM requirieron permiso fuera del entorno restringido tras acceso denegado; no
iniciaron ni cambiaron servicios. No se modificó el fixture.

#### Cronología consolidada, sin mezclar ejecuciones

| Ejecución / archivo | Arranque y demoras distinguidas | Resultado |
| --- | --- | --- |
| 18/11 anu-ciclo | Detección Docker13:09:38.872→13:09:48.448; contenedor12.066s; Spring132.707s. Dumps13:18:09 en autenticación con conexión adquirida y13:20:41 en JDBC directo del fixture: dos instantes diferentes, con avance entre ambos | Interrumpida; Maven11min22s |
| 18/11 anu-rechazos | Detección Docker14:36:29.422→14:46:32.175,602.753s. Contenedor posterior13.696s; Spring70.101s. Método dirigido29.803s | Aprobada; Maven12min17s dominado por arranque |
| 18/11 anu-final-etapas | Detección Docker23.314s; contenedor12.963s; Spring85.445s. GET historial15:19:29.265→15:24:00.566 (resultado200); duración monotónica del envoltorio271301ms | Interrumpida; Maven12min21s |
| 18/11 anu-get-historial | Detección Docker30.264s; contenedor15.922s; Spring62.146s. GET correlacionado1379ms cliente/1365ms servidor; repositorio historial71ms | Aprobada; método24.179s, Maven2min38s |
| 19/11 anu-pendientes | Detección Docker9.399s; contenedor14.159s; Spring396.33s. C4 aprobada; ambas operaciones C2 201. GET deudores08:25:29.637→08:42:03.621,993863ms medidos | Guarda falla; método1102.274s, Maven25min41s |

Las duraciones HTTP se basan en nanoTime y abarcan el envoltorio de envío/recepción,
no solo SQL. Las duraciones de Testcontainers y Spring corresponden a sus propios
mensajes; no deben sumarse indiscriminadamente ni atribuirse al endpoint.

#### Evidencia histórica de energía Windows

Fuente: registro System, proveedor Microsoft-Windows-Kernel-Power. Eventos506
describen entrada en modo de espera moderno;507 salida. Timestamps locales Lima,
misma máquina, sin reinicio entre las ejecuciones (último arranque11/11/2026).

| Intervalo | Eventos y RecordId | Coincidencia observada |
| --- | --- | --- |
| 18/11 14:36:30.2962248→14:46:19.6486197 | 506/70497 entrada por Lid;507/70501 salida por Lid | Durante detección Docker602.753s; intervalo Modern Standby589.352s. Docker se detecta12.527s después de salir |
| 18/11 15:18:47.8623108→15:23:55.3489630 | 506/70554 por Idle Timeout;507/70558 por Input Keyboard | El GET historial comienza dentro de ese intervalo;200 a15:24:00.5657315,5.217s después de salida |
| 19/11 08:18:57.6443881→08:23:31.5535789 | 506/70825 por Idle Timeout;507/70829 por Input Keyboard | Durante arranque JPA; intervalo273.909s, antes de finalizar Spring08:24:24.586 |
| 19/11 08:25:30.3365153→08:42:02.6195925 | 506/70832 por Idle Timeout;507/70836 por Input Keyboard | Intervalo992.283s dentro del GET deudores993.863s; primera observación del monitor08:42:02.696,unos76ms después de salida |

Esto demuestra transiciones de energía durante los intervalos sin captura y da
fundamento concreto a investigar pausas compartidas del host, no solo una consulta
lenta. Modern Standby puede permitir actividad de fondo: de hecho hay logs después
de entrar; no equivale a demostrar congelación total de cada hilo durante todo el
intervalo. No se transforma la resta de timestamps en tiempo CPU, GC o espera SQL.
La intervención que motivó la entrada/salida no se atribuye a una persona.

El registro Kernel-General1 recuperado en este rango fue18/11 18:38:38, ajuste
de reloj1ms; no explica los minutos anteriores. Las demoras de herramientas de
289.822s y1004.479s ya documentadas son compatibles temporalmente con estas
transiciones. No se encontraron eventos2004 de Resource-Exhaustion-Detector en
la consulta del rango; eso no descarta presión de recursos sin ese evento.

#### Recursos actuales, no históricos

Muestra19/11 09:10:30: Windows11 Home,10.0.26200/build26200; Intel i5-13420H,
12 procesadores lógicos; carga instantánea informada41%. RAM utilizable8041336KiB
(7.67GiB), disponible824704KiB (0.79GiB). Memory Compression tenía1.24GiB de
working set e IntelliJ0.97GiB; Chrome y Docker Desktop/backend presentes. CPU
acumulada por proceso no se interpretó como porcentaje actual.

Otra muestra de memoria de esta inspección:804MiB disponibles,61% de memoria
comprometida,78 páginas de entrada/s y0 de salida/s. Son muestras puntuales:
justifican revisar margen de memoria, no demuestran saturación continua ni explican
retroactivamente una corrida. Disco C de510.817GB,225.399GB libres: sin evidencia
actual de disco lleno. No hay métricas históricas de latencia de disco o paginación
coincidentes con los GET que permitan cuantificar esa hipótesis.

WSLService y WinDefend en estado Running; Docker Desktop/backend y MsMpEng presentes.
No se consultó el motor Docker ni se arrancó una distribución WSL. No se certifica
por esos procesos el estado de una VM/contenedor concreto. El archivo local de
Docker Desktop tiene opciones de inicio/onboarding, sin límites explícitos de
CPU/memoria en las claves disponibles; no se encontró .wslconfig. No se infieren
valores efectivos predeterminados. Un log histórico de conexión a Docker reportaba
3746MB al motor: capacidad reportada en esa corrida, no uso actual o pico medido.

Límites del fixture comprobados en código: contenedor3GiB, límite SQL2048MB,
2 CPU, swap total igual al límite de memoria. Combinarlos con Java/IDE/navegadores
en un equipo de8GB deja un riesgo de margen limitado, no una prueba de OOM. No se
cambian límites ni se propone culpar al antivirus por estar ejecutándose: no hay
eventos de escaneo/bloqueo de archivos correlacionados con los incidentes.

#### JVM y configuración de ejecución

XML archivado de Failsafe confirma Java21.0.8+9-b1163.69 JetBrains, OpenJDK64-Bit
Server VM, java.home del JBR de IntelliJ2024.3.7.1 y America/Lima. Configuración
de integración: forkCount1, reuseForks=true, paralelismo JUnit desactivado y
@Isolated en el fixture. Hikari del fixture tiene máximo3 conexiones; no se altera.
No hay Xmx/Xms explícitos en pom/.mvn ni en argLine archivado, que solo establece
user.timezone. JAVA_TOOL_OPTIONS/JDK_JAVA_OPTIONS/MAVEN_OPTS actuales no definidos.
Eso no permite reconstruir heap máximo ergonómico ni presión de memoria JVM pasada.

No hay logs dedicados GC/safepoints/JFR de los incidentes ni registro de pausas GC
que los cuantifique. No se encontró OutOfMemoryError en las evidencias examinadas.
Un dump puntual muestra dónde estaba un hilo en ese instante; no demuestra que
permaneciera allí todos los minutos. El aviso housekeeper es indicio de intervalo
sin ejecución normal de ese mantenimiento, no prueba de fuga o defecto Hikari.
Los eventos de energía aportan ahora una explicación del entorno corroborada;
otras causas JVM o SQL no quedan universalmente excluidas.

#### JDBC/SQL y estado real de carreras

En los dumps iniciales de anulación había conexión adquirida y lectura SSL/TDS,
primero en findByUsername y luego en conexión directa c5Leer. No son pruebas de
esperar adquisición del pool ni de bloqueo SQL. En los GET de271/994s, métricas
0 activas/3 inactivas/0 esperando y DMV sin bloqueador se obtuvieron al final o
después de recuperar respuesta; no representan todo el intervalo. Falta enlace
request–SPID individual y una muestra durante la parte central de la demora.
El1205 histórico C2 sí fue demostrado y corregido en su fase: no se traslada esa
causa a estos nuevos incidentes, sin grafo/espera LCK contemporáneos.

- C3:409/201 y conciliación observadas previamente; no repetir.
- C4: aprobada en el orden observado C4 primero, anulación obsoleta409 y cierre
  posterior con nueva versión; no repetir.
- C2: ambas201, assertions/replays completos, invalidada por guarda; requiere
  un único método C2 con conciliación limpia para certificar ese caso.
- Corrección: pendiente; un método que acepte conflicto optimista y complete
  anulación con versión vigente si corresponde, comprobando ambos ajustes.
- Doble anulación: pendiente; un método con claves diferentes y misma versión,
  exactamente una201/otra409, un cierre/referencia/auditoría y compensaciones únicas.

#### Recomendación y plan mínimo propuesto, NO ejecutado

No continuar integraciones largas todavía. Primero asegurar un intervalo de
equipo despierto, tapa abierta y sin entrada en Modern Standby mediante una
política de energía aprobada por el responsable; esta inspección no la modifica.
Revisar también margen de memoria y aplicaciones activas antes de pruebas, sin
inventar mínimos de RAM o ampliar timeouts. No hay autorización aquí para cambiar
Windows, Docker, WSL, antivirus o parámetros JVM.

Comprobación ligera posterior autorizada: revisar recursos y eventos de energía,
estado del motor ya disponible; después un solo contenedor efímero con SELECT1
y un GET autenticado/CSRF sin movimiento financiero. Medir por separado detección
Docker, readiness SQL, arranque Spring y request. Ante fallo de disponibilidad o
incidencia, preservar evidencia y no iniciar carreras. No es benchmark ni repetición
del historial/ciclo ya aprobado.

Luego C2, corrección y doble anulación, un método por caso y una ejecución cada
uno, guardas de10.000ms antes/después, sin C3/C4 ni rollback/unitarias anteriores.
Preferir compartir contenedor solo si el harness garantiza estado independiente
y no iniciar el siguiente método después del primer fallo/guarda; si no puede
garantizarse, seleccionar cada método por separado tras revisar el resultado.
Conservar logs, primera incidencia, nanoTime, eventos System de energía, pool,
pilas/DMV durante espera y resultado completo de Failsafe. Si Modern Standby
interrumpe la corrida, clasificarla como inválida por entorno; si aparece una
inconsistencia monetaria, conservarla como posible defecto financiero y detenerse
sin modificar producción automáticamente. Un método verde solo cubre el orden
concurrente observado.

Git sin cambios de estado de código: auditoria-lionsun,
c870548d8251c8180436de06c2cd63f26037609d;15 modificados/11 nuevos, sin staging,
commit ni push. Solo este informe se actualizó en la inspección; evidencias
anteriores y fixture conservados. No se certifica cierre de anulaciones todavía.

### Cuatro carreras pendientes: intento único del19/11/2026

VERIFICACIÓN INCOMPLETA. Base y rama comprobadas; sin Maven ni contenedores previos.
Compilación Java21 correcta en33.221s. Se seleccionó únicamente
anulacionCuatroCarrerasPendientes: C4, C2, corrección y doble anulación, en ese orden,
con un solo SQL Server efímero y cuentas independientes. No se seleccionaron C3,
unitarias, GET aislado, ciclo anterior o rollback. Identidad y esquema se preparan
por el harness del contenedor nuevo, no como ejecuciones separadas de esos tests.

Cambios exclusivos del fixture: helper de caso pendiente y método secuencial con
guarda antes/después de cada caso. ownCsrf y los dos futuros de creditoC4Competir
ahora registran etapas diagnósticas. Los clientes concurrentes tienen CookieManager
independientes. Barrier sigue antes de inv.proceed y assertFalse de transacción
activa; no se alteran locks, EjecutorOperacion, aislamiento ni timeouts.

Se contemplan conflictos optimistas: si la operación competidora cambia versión
y la anulación recibe409, se verifica que siga activa y con versión mayor y se
completa la anulación con nueva clave/versión. Es otra operación posterior, no otra
carrera ni un reintento automático del test. No se interpreta409 como evidencia
de haber recorrido validación de estado. Se aceptan resultados seriales coherentes;
no se fuerza arbitrariamente qué petición debe ganar.

| Caso | Resultado observado | Estado |
| --- | --- | --- |
| C4 vs anulación | Anulación409/C4 201; cierre posterior201 con versión vigente | APROBADA, marcador propio y assertions completas |
| C2 vs anulación | Ambas201; conciliación y replays completados, después falla guarda por espera | NO APROBADA por incidencia diagnóstica |
| Corrección vs anulación | No comenzó | OMITIDA por parada |
| Doble anulación | No comenzó | OMITIDA por parada |

C4: pago150, aplicación previa60 y concurrente20. C4 confirmó primero; la solicitud
original de anulación quedó obsoleta y no persistió operación confirmada. Cierre
posterior libera80 por su fuente: obligación/aplicado/deuda0, crédito150, dinero
vigente150. Único ajuste ANULACION, referencia válida, número físico conservado,
auditoría única de cierre. C5 valida netos/compensaciones, fuente y un único pago;
replays de las operaciones exitosas del caso producen recibos exactos y snapshots
inmutables. El marcador PENDIENTE APROBADA C4 consta a08:25:11.155 Lima.

C2: ambas respuestas201 a08:25:26.446. Las assertions financieras posteriores y
replays llegaron a completarse: fuente revertida disponible0, dinero vigente0,
obligación/aplicado/deuda/crédito0, guía anulada, cierre y auditoría únicos, sin
sobrecompensación. Esto es evidencia parcial, no una carrera aprobada: la guarda
invalidó el método. No se capturó un timestamp por commit que permita asegurar
el orden individual solo por las dos respuestas201. No se perdió acceso histórico
C2 por la anulación.

Primera incidencia: GET /api/clientes/deudores?size=100, durante c5Conciliar de C2.
Inicio08:25:29.6372577 Lima; primera observación08:42:02.6962604,992900ms;
close registró ESPERA RECUPERADA de993863ms a08:42:03.5519897. El evento FIN posterior
mantiene esa duración monotónica. El monitor se demoró también; no hay capturas de
todo el intervalo. Pool al observar:0 activas/3 inactivas/3 total/0 esperando.
Muestra SQL a08:42:04.329, posterior a la recuperación: sesiones de aplicación
68/73/79 sleeping,0 transacciones; observador80 sin bloqueador. Se preservaron pilas
internas, pero no hay correlación request–SPID que identifique causa de los minutos
sin muestras. No se atribuye esta espera a JDBC, SNAPSHOT, consulta o Hikari.

Hikari informó delta16min53s del housekeeper. La herramienta de espera solicitada
por15s devolvió1004.4788s transcurridos en ese mismo tramo; otra de20s había devuelto
289.8218s durante arranque JPA, acompañado de delta5min2s. Son observaciones de
demora compartida y motivan revisar pausas/planificación del entorno, pero no prueban
una causa concreta ni fuga. Los avisos prelogin de readiness son de arranque y no
demuestran relación causal con la espera posterior. No se observaron1205/HY008
en el log examinado. Arranque Spring396.33s, separado del método de pruebas.

La guarda conservó primeraEspera=etapa250 y lanzó AssertionError
"Verificacion detenida: espera diagnosticada; revisar evidencias antes de otra etapa"
en anulacionCarreraPendiente. Se permitió terminar las comprobaciones del caso
en curso, pero NO se inició corrección ni doble anulación. Failsafe:1 método,
1 fallo de guarda,0 errores/omitidos a nivel JUnit;1102.274s de método y Maven25min41s.
No se repitió el intento. No es una assertion de dinero fallida ni una ejecución
aprobada por haber terminado HTTP200.

Cierre normal de contexto/pool/contenedor:99 conexiones directas identificadas y
99 cierres registrados, etapas pendientes0, Hikari0/3/3/0. Comprobación posterior
sin procesos Maven/Failsafe ni contenedores activos. No fue necesario matar JVM.

Evidencias ignoradas: target/anu-pendientes-compile.log, anu-pendientes.log,
anu-pendientes.xml y anu-pendientes-diagnostico.log (incluye pilas/DMV); log previo
preservado en anu-previo-pendientes.log. La instrumentación sigue temporal.
Solo se modificaron fixture e informe en este turno. Producción y V1–V10 intactas
en esta intervención; sin cambios de seguridad, Hikari o estrategia SNAPSHOT.
Git conserva auditoria-lionsun, HEADc870548d8251c8180436de06c2cd63f26037609d,
15 modificados/11 nuevos, sin staging, commit ni push; diff --check correcto.

Recomendación: no cerrar ni publicar todavía. Revisar la demora compartida del
entorno y las evidencias antes de autorizar otro intento. C4 no necesita repetirse;
C2 requiere una ejecución limpia para certificarse y corrección/doble anulación
siguen pendientes. No modificar producción automáticamente ni ampliar timeouts.
Los resultados observados no demuestran todos los órdenes concurrentes posibles.

### GET único de historial con correlación (18/11/2026,18:26–18:28 Lima)

GET APROBADO en una única ejecución dirigida de anulacionGetHistorialDiagnostico.
Compilación Java21 correcta en1min07s. Integración:1 método,0 fallos/errores/omitidas;
método24.179s, clase con arranque/cierre145.6s, Maven2min38s. Detectar Docker
transcurrió entre18:26:07.496 y18:26:37.760; SQL Server Testcontainers arrancó en
15.922s; Spring en62.146s. Estos tiempos no son duración del GET.

Escenario HTTP mínimo: cliente, guía100, pago40 y anulación. Un único GET de
historial, después snapshot/conciliación de solo lectura. Se obtuvo200, una cobranza
histórica con el pago original vigente, una aplicación original con neto0 y una
compensación. Snapshot exacto antes/después: sin movimientos, operaciones, cambios
de versiones o auditoría por el GET. Obligación/aplicado/deuda0, crédito40.

Instrumentación añadida solo en pruebas: filtro servlet de máxima precedencia
en el contexto efímero, activo únicamente para cabecera diagnóstica literal
X-Lionsun-Diagnostico=anu-historial-1. ThreadLocal identifica el request; finally
lo elimina. Advisors temporales sobre repositorios existentes y servicio de
consulta, retirados mediante try-with-resources. No registran parámetros, SQL,
usuario, contraseñas, Authorization, cookies, tokens ni contenido comercial.
No se cambia la cadena de seguridad ni se registra un filtro productivo.

| Medición monotónica | Resultado |
| --- | --- |
| Cliente: envío y recepción completa | 1379ms |
| Filtro servidor: cadena completa | 1365ms |
| UsuarioRepository.findByUsername | 18ms |
| CobranzaConsultaServiceImpl.listar (incluye transacción) | 341ms |
| bloquearCuentaLectura, dos llamadas | 59/4ms |
| CobranzaRepository.historial | 71ms |
| PagoRepository.creditoPorCliente | 63ms |
| PagoRepository.consultarPorCobranzas | 12ms |
| AplicacionPagoRepository.consultarPorPagos | 19ms |
| ReversionPagoRepository.consultarPorPagos | 12ms |
| CompensacionAplicacionRepository.consultarPorPagos | 29ms |

Correlación demostrada: ID anu-historial-1 y servidor hilo86,
http-nio-127.0.0.1-auto-1-exec-10, presentes en filtro e invocaciones. El cliente
inició18:28:23.8419419; resultado servidor200 a18:28:25.2202722, final cliente
18:28:25.2272331. Las duraciones son nanoTime; timestamps de pared solo cronología.
Mediciones anidadas: no sumarlas como tiempos exclusivos.

Límites explícitos:18ms mide búsqueda de usuario, no autenticación completa ni
BCrypt. Invocaciones de repositorio incluyen JPA, posible adquisición de conexión,
SQL y materialización; no son medidas puras JDBC/TDS. No se envolvió el DataSource
ni conexiones por considerarlo mayor intrusión innecesaria para este intento.
Serialización está incluida en filtro, no aislada. No se asigna a BCrypt/Jackson
el resto del tiempo por diferencia. No hay correlación request–SPID individual.

Hikari antes/después y cierre: activas0/inactivas3/total3/esperando0. Doce conexiones
directas rastreadas y doce cierres finales; observador finalizado y cierre normal
Hikari/Spring. No quedan procesos Maven/Failsafe ni contenedores activos.
Baseline SQL a18:28:02, ANTES del GET: sesiones64/67/73 inactivas,0 transacciones,
observador74 sin bloqueador. No representa el estado de cada milisegundo del GET.
No se disparó otra muestra DMV ni dump porque ninguna etapa superó el umbral.
No se atribuye la ausencia de captura a ausencia universal de bloqueos.

Guarda: primeraEspera=null, cero etapas pendientes al cierre; exigirSinEsperas
se comprobó después de preparar datos, después del GET y al finalizar. Una demora
medida de10.000ms o más invalida el método aun si se recupera; monitor disponible
para métricas/pilas/DMV durante la espera. No hubo repetición ni carreras.

Evidencias ignoradas: target/anu-get-compile.log, anu-get-historial.log,
anu-get-historial.xml, anu-get-diagnostico.log. Log previo conservado en
anu-previo-get.log. Archivos del turno: auxiliar temporal, fixture e informe;
15 modificados/11 nuevos, sin staging/commit/push. Producción, V1–V10, Hikari,
seguridad e aislamiento productivos intactos en esta intervención.

La causa histórica de271.301s sigue sin demostrarse. Este GET acotado no reprodujo
el incidente. Recomendación para revisión: retomar únicamente las carreras
pendientes, con la guarda verificada y parada al primer incidente, mediante nueva
autorización; no repetir el ciclo completo ni interpretar este éxito como garantía
de todos los órdenes concurrentes. La instrumentación sigue siendo temporal y no
debe incluirse en un commit final sin revisión.

### Validación aislada de guarda de esperas (18/11/2026)

GUARDA VERIFICADA en el alcance unitario aislado. Se añadió un constructor del
auxiliar temporal con Path propio y LongSupplier monotónico inyectable. El
constructor utilizado por integración conserva System::nanoTime y el destino
previo. Toda medición de duración del auxiliar utiliza la misma fuente monotónica;
Instant sigue siendo solo timestamp de pared del log. Umbral10.000ms sin cambios.
Se exponen primeraIncidencia y recursosCerrados para comprobar marca y shutdown
de ambos ejecutores, sin acceso a datos financieros.

DiagnosticoJdbcTemporalTest:5 casos aprobados,0 fallos/errores/omitidos,
0.287s. Maven Wrapper offline con Java21, -Dtest=DiagnosticoJdbcTemporalTest test:
BUILD SUCCESS en49.310s, incluida compilación de pruebas. Única ejecución dirigida;
sin Docker, SQL Server, JDBC, red, Testcontainers ni integración. No Thread.sleep.

Caso principal: sin invocar iniciar ni ejecutar monitor, etapa que avanza10.001ms
simulados y termina normalmente. close marca la incidencia; una segunda etapa
lenta20.000ms y una rápida no reemplazan la primera. exigirSinEsperas lanza
AssertionError antes de la acción que representa la siguiente carrera. finally
se ejecuta, ambos ejecutores quedan shutdown y el log confirma cero etapas
pendientes y primera incidencia intacta. La marca también persiste después de
cerrar el auxiliar. Salida en @TempDir; no se sobrescriben evidencias de integración.

Controles:0ms y9.999ms no marcan y permiten pasar la guarda;10.000ms sí marca,
preservando la comparación >= vigente. Caso adicional: excepción previa dentro
de una etapa10.001ms se propaga con la misma identidad mientras close registra
la espera y ejecuta limpieza. No se ignoran excepciones ni se convierten errores
en aprobaciones. Las assertions financieras permanecen intactas.

Archivos de esta intervención: DiagnosticoJdbcTemporal.java, nuevo
src/test/java/com/lionsun/unit/DiagnosticoJdbcTemporalTest.java y este informe.
Evidencias: target/anu-guarda-unitaria.log y XML Surefire de esa clase, ignorados.
No se modificaron producción, migraciones, seguridad, aislamiento ni Hikari.
Git conserva auditoria-lionsun y basec870548d8251c8180436de06c2cd63f26037609d;
15 modificados/11 nuevos, sin staging/commit/push; git diff --check correcto.

Límites: esto verifica la guarda y cierre de ejecutores sin tareas iniciadas,
no cancelación de JDBC bloqueado ni comportamiento concurrente real del monitor.
Tampoco ejecuta de nuevo el runner HTTP o sus carreras. La causa de los271.301s
sigue sin demostrarse; integración financiera completa y carreras faltantes
continúan pendientes de revisión/autorización.

### Revisión estática del GET de271s y guarda (sin ejecución)

DIAGNÓSTICO PENDIENTE, RUTA C para la causa del GET. Esta intervención no ejecutó
Maven, Docker, SQL, integración ni pruebas. Solo se modificaron pruebas e informe;
las correcciones de guarda descritas aquí no están compiladas ni verificadas por
ejecución. No confundirlas con la guarda anterior que sí había compilado.

Cronología disponible,18/11/2026, horas Lima (los eventos del archivo usan UTC):

| Hora Lima | Evidencia |
| --- | --- |
| 15:18:34.5414012 | FINAL ETAPA1 INICIO; no había marcador de etapa aprobada. |
| 15:19:20.1202397 | Anulación201 completada; comienza conciliación previa a reversión. |
| 15:19:29.2406990 | Termina GET deudores,1678ms. |
| 15:19:29.2653039 | Etapa47, main/hilo1: inicia envoltorio de HttpClient.send para historial; nano658356731932900. |
| 15:23:58.060 | Housekeeper informa delta4min47s; no es una medición del tiempo SQL del GET. |
| 15:23:59.9940481 | Primera observación de etapa47 prolongada:270621ms monotónicos. |
| 15:24:00.2390084 | Pool0 activas/3 inactivas/3 total/0 esperando. |
| 15:24:00.5657315 | Cliente registra resultado HTTP200. |
| 15:24:00.5865744 | Se escribe dump interno; toma de pilas y estados no es atómica. |
| 15:24:00.6129098 | Comienza observación DMV, aún sin conexión observadora establecida. |
| 15:24:00.6155648 | FIN etapa47,271301ms monotónicos; incluye send, recepción del cuerpo y registro de resultado. |
| 15:24:01.6721551 | Conexión observadora establecida. |
| 15:24:01.7353686–01.7886630 | DMV: aplicación78/84/85 sleeping,0 transacciones; locks S DATABASE GRANT; muestra ya posterior al GET. |
| 15:24:45.9343306 | Comienza etapa2; assertions/replays etapa1 habían terminado. |
| 15:26:16.0299609 | Comienza etapa3 tras assertions rollback. |
| 15:27:36 | Dump jcmd: main está en otra consulta JDBC del snapshot/replay de carrera C3. |
| 15:28:15 | Últimos eventos diagnósticos antes de terminar fork y contenedor propios. |
| 15:28:21 | Maven termina BUILD FAILURE por fork detenido; duración12min21s. |

Los timestamps de pared no sustituyen System.nanoTime: FIN declara271301ms;
restar paredes produce un valor cercano, pero no exactamente idéntico. No se
conservó un timestamp explícito del acto Stop-Process: queda acotado entre los
últimos eventos y el fallo Maven. El nombre de la etapa registra inicio del envío
desde el fixture, no recepción en Tomcat. No hay timestamps de entrada/salida del
controlador, autenticación, adquisición de conexión o cada query para este GET.

En el dump interno, exec-1/hilo76 tiene frames de serialización Jackson y escritura
HTTP; los demás workers capturados están ociosos. No hay prueba de que exec-1
atendiera exactamente etapa47: falta identificador de request correlacionado en
servidor. El evento HTTP200 precede la escritura del dump; no se puede asignar a
Jackson el intervalo anterior por aparecer en esa captura. Tampoco hay una pila
JDBC/auth/pool de ese GET tomada durante sus271s. La captura jcmd15:27:36 pertenece
a otra operación: no debe usarse como pila del GET lento.

Conclusiones por hipótesis: adquisición Hikari no observada (pool libre al final,
sin demostrar su estado durante todo el intervalo); SQL/bloqueo/TDS/autenticación
no demostrados ni descartados para los minutos sin muestras. No hay bloqueo SQL
en la muestra posterior ni grafo1205. El fixture registra el tiempo dentro del
envoltorio de send, no una espera intencional entre dos requests; ese envoltorio
incluye logging antes/después de la llamada. No hay barrera ni transacción externa
en ese recorrido secuencial. El monitor y housekeeper demorados favorecen investigar
pausa/planificación/host, pero no prueban suspensión del equipo ni una causa concreta.
No se pueden repartir los271s entre componentes con los datos actuales.

Inspección del endpoint: CobranzaController.listar → CobranzaConsultaServiceImpl,
@Transactional(readOnly=true), aislamiento predeterminado, puerta S mediante
ClienteRepository.bloquearCuentaLectura; no reserva Operacion ni toma puerta X o
locks explícitos de guías/pagos. Cabecera paginada Slice de CobranzaRepository.historial
une Operacion y datos de cliente/responsable. completar valida crédito total por
cliente distinto (CreditoConsultaServiceImpl.total/disponibilidad: repite puerta S
y lee creditoPorCliente sobre todos sus pagos). Después realiza cuatro consultas
en lote: pagos.consultarPorCobranzas, aplicaciones.consultarPorPagos,
reversiones.consultarPorPagos y compensaciones.consultarPorPagos. Estas últimas
proyecciones enriquecen con Operacion; reversión une también Usuario. No consultan
HistorialCambio. Los DTO se construyen explícitamente: no hay navegación entidad
por aplicación que demuestre N+1. El cálculo de disponibilidad recorre la cuenta
completa y sigue sin benchmark; eso no prueba lentitud para el caso de una fuente.

Comparación con C2: allí el problema demostrado implicaba reserva de una operación,
puerta X y lectura enriquecida posterior durante escritura. Este GET no reserva una
operación; conserva enriquecimiento de historial en lectura. Bajo READ_COMMITTED
puede esperar por escritores, pero no hay evidencia para atribuirle aquel ciclo
de deadlock ni para cambiar consultas o aislamiento. No se modifica producción.

Defectos demostrados adicionales de la guarda y correcciones exclusivamente test:
1. La guarda previa dependía de capturadas, actualizado solo por monitor periódico.
Una etapa podía superar10s y cerrar/eliminarse antes de un monitor retrasado.
Ahora close mide con nanoTime y fija invalidez permanente antes de quitar la etapa.
El monitor también fija la marca antes de intentar logging/métricas.
2. Se conserva primeraEspera mediante AtomicReference (primera detección, no se
reescribe con esperas posteriores); el cierre normal la registra. exigirSinEsperas
consulta esa marca aunque la petición ya haya respondido. No cambia importes/asserts.
3. Había una ventana en preparación de requests de carrera después de la última
guarda. Se añade comprobación después de preparar ambos requests y antes de llamar
al helper concurrente. Se mantienen guardas entre etapas y al terminar cada carrera.
4. Un error escribiendo el log de cierre podía impedir detener ejecutores y también
cerrar el contexto Spring. Se usan finally para shutdownNow y para que el fixture
intente cerrar contexto/contenedor aunque falle el diagnóstico.

Límites: la guarda no cancela una llamada síncrona que no retorna; detiene avance
en puntos de control. Solo cubre etapas instrumentadas, no toda la actividad Java
ni Docker startup. El helper concurrente tiene además su propio CSRF y futuros;
su cobertura no equivale a temporizar individualmente cada petición concurrente.
No se promete cierre inmediato de un observador bloqueado en JDBC: try-with-resources
cierra cuando retorna y shutdownNow solo solicita interrupción. Si el proceso es
forzado, no se ejecutan necesariamente finally ni @AfterAll; se conserva evidencia,
el método queda incompleto y se requiere cierre externo de recursos propios.
No se declara una prueba aprobada a partir de marcadores de etapas aislados.

Prueba unitaria propuesta, NO creada ni ejecutada: reloj monotónico controlable
como dependencia de test y sin iniciar monitor, conexión ni Hikari. Simular etapa
que llega a10001ms y termina antes del monitor; exigir que la guarda lance
AssertionError y no se invoque un contador que representa la siguiente carrera.
Cubrir9999ms, límite10000ms, marca permanente tras nuevas etapas rápidas, conservación
de primera detección y cierre aun si falla el escritor de diagnóstico. Usar salida
temporal propia, nunca sobrescribir logs de integración; no dormir10s reales.

Para la causa del GET, RUTA C: una sola prueba acotada posterior, si se autoriza,
con una cuenta pequeña ya preparada y un único GET de historial. Registrar ID
técnico seguro de request en un filtro exclusivamente de test, entrada/salida de
filtro/controlador/servicio, duración de adquisición JDBC y ejecución/lectura, y
vincular préstamo de conexión a SPID sin alterar producción. Registrar duración
monotónica y latido del observador para detectar si también deja de ejecutarse.
Disparar DMV/pilas con esa correlación durante la espera, no después del resultado;
si el observador de la misma JVM también se detiene, se necesitará captura externa
del estado JVM/host contemporánea. Sin tokens, parámetros SQL ni configuración
global nueva. No repetir ciclo completo/carreras para responder esa pregunta.

RUTA A corresponde únicamente a los defectos del fixture descritos, no a causa
demostrada del GET. No hay fundamento actual para RUTA B. Cambios sin compilar ni
ejecutar en esta intervención por restricción expresa; quedan para revisión.

### Verificación final por etapas: ejecución interrumpida (18/11/2026)

REQUIERE CORRECCIÓN / verificación incompleta. Compilación inicial correcta
en36.794s. Una única ejecución de anulacionVerificacionFinalPorEtapas, compartiendo
el contenedor del harness. Maven BUILD FAILURE en12min21s por parada controlada
del fork, no por una assertion financiera fallida. No se repitió la integración.

Etapa1: las assertions y dos replays terminaron (marcador ETAPA1 APROBADA).
Fuente150, aplicaciones C4 de60 y30 sobre dos guías100; anular la primera libera60,
deuda70/crédito120. Revertir después la fuente compensa únicamente la aplicación30
de la otra guía: deuda100/crédito0, dinero vigente0, anulación permanece con
obligación/aplicado/saldo0. Recibos de anulación y reversión reproducidos exactamente;
snapshots sin incremento de ajustes, aplicaciones, compensaciones, versiones ni
auditoría. Es evidencia parcial de assertions completadas dentro de una ejecución
interrumpida, no una certificación normal del método completo.

Incidente durante esa etapa: GET /api/clientes/1/cobranzas?size=100 registró
271301ms. A15:24:00, pool activas0/inactivas3/total3/esperando0. La muestra SQL
posterior tenía sesiones de aplicación inactivas, sin transacciones abiertas;
no reconstruye los minutos previos. El monitor también se demoró en capturar la
espera. Hikari advirtió housekeeper delta4min47s y la comunicación con herramientas
se interrumpió. Estos hechos son compatibles con problemas de planificación o
pausas externas, pero NO demuestran causa raíz ni responsabilidad de Hikari.

El runner inicialmente detenía errores/assertions, pero no una espera recuperada.
Por eso avanzó mientras las herramientas no respondían. Defecto demostrado del
fixture de control de etapas: no equivale a defecto financiero productivo. Se añadió
exigirSinEsperas en el auxiliar temporal y una guarda antes de pasar de etapa y
tras cada carrera. No se vuelve a ejecutar para verificarla en este turno.

Etapa2: marcador ETAPA2 APROBADA, después de completar las assertions existentes
de cuatro fallos SQL controlados mediante CHECK temporales en base efímera
(ajuste, compensación, auditoría y persistencia del recibo). En cada caso HTTP500
inducido, snapshot idéntico, referencia nula; posterior reintento con misma clave201
y replay exacto. Esos500 esperados no se clasifican como fallos de infraestructura.
El defecto de control anterior permitió que esta etapa comenzara pese al incidente.

Etapa3 incompleta: anulación frente a C3 llegó a409/201 y avanzó a preparación
del caso C4 tras conciliación/replays. No se certifican las cinco carreras. C4
quedó incompleta; C2, corrección monetaria y doble anulación no se ejecutaron.
Se observaron esperas adicionales: estado de cuenta de11947ms con pool1/2/3/0,
consulta COMPENSACIONES sin bloqueador en muestra; posterior POST C4 de preparación
superó13s antes de la parada. Una muestra previa mostró sesión de aplicación
dormida con transacción abierta1; sin correlación causal suficiente para atribuir
fuga. No se observó1205 en el log revisado. Cobertura limitada a órdenes observados.

Dump preservado: main en c5Leer:pagos, lectura SSL/TDS, desde c5Snapshot/c5Replays
de la carrera C3; esa captura precede al avance posterior. No era adquisición de
conexión Hikari. El diagnóstico no demuestra bloqueo SQL ni causa del transporte.
El fork21252 se verificó por identidad Surefire y fecha de creación antes de
detenerlo. SQL Server efímero se verificó por etiqueta f1-integration y puerto
coincidente56946; running=true/OOMKilled=false antes de parada. No se tocaron otros
contenedores. No puede certificarse devolución normal del pool del proceso abortado.

Evidencias en target ignorado: anu-final-etapas.log, anu-final-etapas.txt,
anu-final-compile.log, anu-final-diagnostico.log, anu-final-hilos.txt,
anu-final-sql.log y anu-final-guarda-compile.log. Se preservaron los logs previos.
No se considera válido un XML de una ejecución anterior como resultado de esta.

Instrumentación temporal conservada: necesaria para investigar las esperas y
porque el cierre no está aprobado. Ninguna afecta producción. No se retiraron
tests ni assertions. Pendientes: causa de espera/pausa, verificación de la guarda,
finalización limpia de integración y carreras faltantes. No modificar producción,
timeouts, Hikari o aislamiento a partir de esta evidencia. Git conserva rama/base,
15 modificados/10 nuevos sin staging, commit ni push; cambios del turno solo en
fixture, auxiliar temporal e informe. V1–V9 intactas y V10 sigue siendo la única
migración nueva del borrador; seguridad y SNAPSHOT productivos sin cambios aquí.

Persisten antecedentes Hikari/JDBC sin causa completa demostrada, ausencia de
benchmark y cobertura concurrente limitada a órdenes observados. Se conservan
corrección temporal C1, barrera y replay CSRF C3. No se atribuyen causas nuevas
sin evidencia. No se modifican bases persistentes, solicitudes, reportes,
Angular ni otros módulos fuera del alcance.
