# F5-CREDITO / C5 — Conciliación financiera integral

Base: auditoria-lionsun, HEAD d37325422729fafdfb6bd8352983bd5989043d6b,
árbol inicial limpio. Estado final: APTO PARA COMMIT. Corrección temporal,
ciclo principal, variantes y carrera aprobados mediante pruebas dirigidas.
Se autorizó una corrección productiva temporal durante C5; sin cambios
financieros, migraciones, commit o push.

## Alcance e independencia

ConciliacionFinanciera vive solo en testsupport. No importa servicios, entidades,
repositories o DTO productivos. Recibe ajustes, pagos, aplicaciones y compensaciones
originales; calcula con BigDecimal exacto a dos decimales, sin redondear.
Valida identidades, inicial único, tipos de ajuste, referencias, secuencias,
positivos, sobreaplicación/sobrecompensación y reversión completamente neutralizada.

Invariantes:

- Guía: inicial + cargos − abonos = vigente; vigente − aplicado neto = saldo.
- Aplicación: original − suma de compensaciones = neto no negativo.
- Pago: vigente − aplicado neto = disponible no negativo; revertido exige neto0
  y disponible0, no solo exclusión de la suma.
- Cliente: sumas por guía/pago y conservación originales − revertidos = aplicado
  neto + crédito; obligaciones − aplicado neto = deuda.

Los resultados se contrastan con importes literales fijados previamente por etapa.
SQL del fixture lee las tablas originales por separado, sin JOIN aplicación/
compensación que multiplique importes. Los GET no se usan como oráculo de sí mismos.
No hay escritores concurrentes durante las comparaciones ordinarias de consultas.

## Ciclo preparado y valores esperados

Todos los movimientos comerciales se crean por HTTP. Bootstrap de identidad y
habilitación SNAPSHOT exclusivamente en base efímera usan el fixture existente.
Fechas de entrega deterministas válidas: G1 2026-01-01,G2 2026-01-02,G3 2026-01-03.
Cliente propio y numeración930001–930003; ninguna escritura SQL crea pagos,
aplicaciones, compensaciones o ajustes artificiales del escenario.

| Etapa | Deuda | Crédito | Ingresos originales | Revertido |
|---|---:|---:|---:|---:|
| G1 100.01 y G2 50.00 | 150.01 | 0.00 | 0.00 | 0.00 |
| P1 40.00 a G1 | 110.01 | 0.00 | 40.00 | 0.00 |
| P2 200.02 a G1→G2 | 0.00 | 90.01 | 240.02 | 0.00 |
| Crear G3 120.00 | 120.00 | 90.01 | 240.02 | 0.00 |
| C4-A 30.00 a G3 | 90.00 | 60.01 | 240.02 | 0.00 |
| C4-B 20.01 a G3 | 69.99 | 40.00 | 240.02 | 0.00 |
| P3 10.00 a G3 | 59.99 | 40.00 | 250.02 | 0.00 |
| Revertir P2 | 220.01 | 0.00 | 250.02 | 200.02 |

Resultado final esperado: saldosG1=60.01,G2=50.00,G3=110.00; aplicado neto50.00.
ReversiónP2 compensa cuatro aplicaciones60.01/50.00/30.00/20.01: total160.02;
invalida además40.00 disponible. No se exige que compensaciones nuevas igualen
el monto original200.02. Todos estos pasos aprobaron después de la corrección
temporal autorizada; se conserva más abajo la evidencia del primer fallo.

En cada etapa se preparó comparación con guías, fuentesC1, estado de cuenta,
historial listado/detalle, movimientos paginados y deudores. Eventos se comprueban
por identidad(tipo,referenciaId), importe y metadatos; nunca se suman como deltas.
Se respeta último pago vigente; P3 tiene fecha efectiva2026-01-04 para distinguirlo.

Replays preparados: P1,P2,P3,C4-A,C4-B y reversión, cada uno con mismo actor,
clave y body y CSRF vigente del helper existente. Comparación exacta de recibo,
conteos, filas financieras/auditoría, versiones y conciliación; operación/actor/
clave/recibo y una auditoría por comando. Los seis replays aprobaron en el
ciclo principal corregido.

## Matriz de variantes

| Método | Cobertura / esperado |
|---|---|
| conciliacionC5VariasFuentes | Pagos100+150; C4 consume180; revertir solo100. Deuda120, crédito70, otra fuente aplicado80/disponible70 sin compensaciones. |
| conciliacionC5Inactivo | Pago180 sobre guía100 genera80; nueva guía120 no lo consume; baja por PATCH autorizado; C4 vendedor30 y administrador20 dejan deuda70/crédito30; nueva guía rechazada sin efectos. |
| conciliacionC5AjustesPrevios | Inicial100, cargo10, abono5 antes de pagos; vigente105; pago40 deja65. Replays de correcciones históricas y pago. |
| conciliacionC5CarreraMultiguia | Fuente200 usada por C4 en dos guías(40+30); reversión frente a consumo50 sobre tercera. Reversión201, consumo201 o409 según orden; final deuda300/crédito0 y fuente neutralizada. |

Una sola carrera prevista; reutiliza barreras fuera de transacciones del helper
C4 y CookieManager por contendiente. Sin nuevos locks, timeouts o reintentos.
El código de estas variantes se agregó después de la primera compilación del
ciclo principal. La compilación final y resultados dirigidos se registran al
final del informe; la matriz describe el alcance, no sustituye esa evidencia.

## Verificación real

Java21 explícito, MavenWrapper offline. Compilación inicial main/tests correcta.
ConciliacionFinancieraTest:6 aprobadas,0 fallos/errores/omitidas; Maven24.654s,
clase0.121s. Comprueba diferencia0.01, inicial/cargo/abono, varias compensaciones
sin multiplicación, revertido incompleto, sobreaplicación, referencias ajenas,
sobrecompensación y centavos no representables.

Después se ejecutó únicamente conciliacionC5CicloCompleto con SQLServer efímero
Testcontainers/ContainerOnlyDriver, V1–V9 y JPAvalidate. BUILD FAILURE:
1 método,1 fallo,0 errores/omitidos; Maven10min32s, clase592.2s,método38.09s.
El arranque Spring registró518.797s; no se atribuye esa duración a una causa
de recursos específica. No se aumentaron esperas ni conexiones.

Primer fallo en c5Conciliar después de P1, al contrastar registradoEn de un
movimiento con dbo.operacion.registrado_en mediante lectura JDBC:

```text
esperado desde JDBC: 2026-11-17T21:12:54.236510Z
HTTP movimientos:   2026-11-17T16:12:54.236510Z
JVM user.timezone:  America/Lima
```

Estado inicial150.01/0 y cálculo/consultas monetarias de P1 (deuda110.01,
crédito0,un pago40) se comprobaron antes de esa assertion. El ciclo no avanzó
a P2, C4, reversión o replays; no existe conciliación final aprobada.

Evidencias conservadas: target/c5-unitarias.log,target/c5-principal.log y
target/c5-principal-primera.xml. No se repitió el ciclo ni se lanzaron variantes.

## Diagnóstico temporal previo: causa identificada por inspección estática

Clasificación: defecto de proyección temporal productiva (caso 3), no una
corrección demostrada del fixture. La evidencia ejecutada sigue siendo el fallo
conservado; el recorrido responsable se identifica leyendo código y fuentes
locales de las versiones presentes en el classpath de ese reporte. No se ha
instrumentado nuevamente la extracción ni ejecutado otra prueba.

Campo: dbo.operacion.registrado_en, datetime2(6) definido en V2. SQL no almacena
offset; la convención vigente es UTC, no hora local comercial. Operacion declara
Instant con @JdbcTypeCode(TIMESTAMP) y no hereda de BaseEntity. EjecutorOperacion
asigna clock.instant() truncado a microsegundos; ConfiguracionReloj usa
Clock.systemUTC(). Hibernate configura jdbc.time_zone=UTC. El informe C1 exige
registradoEn como instante técnico UTC con sufijo Z; las fechas efectivas de
negocio en America/Lima son otro campo. No interviene OffsetDateTime.

Recorrido que explica el desplazamiento completo:

1. El Instant se enlaza como Timestamp con Calendar UTC: las componentes SQL
   del ejemplo son 2026-11-17 21:12:54.236510.
2. PagoRepository.movimientosCredito selecciona directamente esa columna en
   una consulta nativa. Su proyección MovimientoCredito pide LocalDateTime.
3. Hibernate 7.2.12.Final, AbstractResultSetAccess y TimestampJdbcType, resuelve
   el tipo temporal nativo a LocalDateTime por defecto (preferJdbcDatetimeTypes
   es false; no existe una sobrescritura en el proyecto). TimestampJdbcType
   extrae getTimestamp(..., Calendar UTC).
4. LocalDateTimeJavaType.wrap convierte ese Timestamp con toLocalDateTime().
   Esa conversión muestra el instante en la zona predeterminada de la JVM,
   America/Lima según el XML conservado: queda 2026-11-17T16:12:54.236510,
   sin offset. Aquí se pierde la referencia UTC de la extracción.
5. CreditoConsultaServiceImpl.movimientos hace toInstant(ZoneOffset.UTC) sobre
   esas componentes locales: produce 16:12:54.236510Z, cinco horas antes.
   MovimientosCreditoResponse usa Instant; Jackson serializa el valor ya
   desplazado. No se encontró un conversor temporal propio ni configuración
   Jackson de zona que explique una transformación adicional.

El classpath conservado contiene Hibernate 7.2.12.Final, Spring Data 4.0.5 y
Microsoft JDBC 13.2.1.jre11; se revisaron sus fuentes locales. El driver distingue
getTimestamp con y sin Calendar. Sin Calendar usa la zona JVM: el fixture hace
getTimestamp(3).toLocalDateTime().toInstant(UTC), recuperando primero las
componentes SQL y asignándoles la convención UTC. Aunque esa lectura sería más
explícita mediante getTimestamp(..., Calendar UTC).toInstant(), no se demuestra
que cause la discrepancia observada y no se modifica para aceptar el HTTP.
ContainerOnlyDriver delega al driver, sin conversión propia.

El contenedor no configura TZ explícitamente; su zona efectiva no quedó medida
en esta evidencia y no se presume. Este instante lo genera Java y su escritura
usa Calendar UTC; no depende del reloj SQL ni de un default de la columna.

Impacto demostrado: discrepancia de instante técnico en movimientos C1 después
de P1. El recorrido afecta a la columna común de los eventos de esa consulta;
no demuestra un defecto monetario ni autoriza generalizarlo a todos los DTO.

Propuesta mínima presentada antes de la autorización posterior: corregir únicamente la extracción
temporal de movimientos para preservar Instant UTC de extremo a extremo, con
un mapeo temporal explícito acorde a datetime2(6). No basta con cambiar el tipo
del getter a Instant sin verificar cómo se convierte el resultado nativo.
Conservar escritura, esquema, zonas globales, fechas comerciales y recibos;
comprobar igualdad exacta SQL/entidad/recibo/HTTP con JVM America/Lima y UTC,
incluidos microsegundos, antes de repetir el ciclo C5.

Durante ese diagnóstico no se ejecutó Maven, Docker ni ninguna prueba y no se
cambió la assertion, el fixture o producción. La autorización posterior y su
verificación se registran a continuación.

## Riesgos y pendientes

### Corrección temporal autorizada durante C5

PagoRepository.movimientosCredito selecciona ahora
CONVERT(varchar(27),o.registrado_en,126) como registradoEnUtc. La proyección
interna devuelve String: conserva las componentes UTC de datetime2(6), incluidos
microsegundos, sin pasar por Timestamp/LocalDateTime de Hibernate.
CreditoConsultaServiceImpl.movimientos interpreta ese ISO con
LocalDateTime.parse(...).toInstant(ZoneOffset.UTC). El DTO HTTP mantiene Instant;
no se alteran escritura, orden, paginación, importes, fuentes o fechas efectivas.
No hay desplazamientos horarios manuales ni cambios globales de configuración.

Prueba nueva movimientosCreditoC5PreservanInstanteUtc: exige JVM America/Lima,
crea una cobranza por HTTP y contrasta exactamente el instante del recibo con
JDBC Calendar UTC, JDBC LocalDateTime interpretado explícitamente como UTC y
movimientos HTTP. Comprueba precisión de microsegundos y fecha efectiva igual
a fechaPago. Añade lectura con Calendar Lima sin cambiar la zona JVM. Esta
última no equivale a una segunda ejecución de la aplicación con JVM UTC.
La assertion temporal original del ciclo principal permanece intacta.

Compilación Java21/MavenWrapper offline: BUILD SUCCESS, 35.642s.
Evidencia: target/c5-temporal-compilacion.log. Integración temporal dirigida:
BUILD SUCCESS, 1 método aprobado, 0 fallos/errores/omitidos. Maven 7min57s;
clase 470.6s, método 12.835s. Evidencias: target/c5-temporal-dirigida.log y
target/c5-temporal-aprobada.xml (user.timezone=America/Lima). Recibo, SQL/JDBC
y movimientos HTTP representan el mismo instante, precisión y fecha efectiva.
La aplicación inició en 427.422s; hubo advertencia de pausa Hikari, sin causa
demostrada. Pool cerrado y sin procesos Maven ni contenedores al terminar.
Una interrupción del monitor de herramientas no interrumpió la prueba: se
consultó el log y el estado de procesos, sin relanzarla.

Tras aprobar, se ejecutó una sola vez conciliacionC5CicloCompleto con las
clases compiladas y JVM America/Lima: BUILD SUCCESS, 1 método aprobado,
0 fallos/errores/omitidos. Maven 4min17s; clase 242.1s, método 162.676s.
Evidencias: target/c5-principal-corregido.log, target/c5-principal-corregido.xml
y target/c5-principal-resumen.txt. El intento posterior de inspeccionar la pila
del proceso 28644 devolvió no such process porque la prueba ya había terminado;
el log y Failsafe confirman cierre correcto y aprobación, no interrupción.

Se comprobaron todos los cortes de deuda/crédito previstos: inicial150.01/0;
P1 110.01/0; P2 0/90.01; nuevaG3 120/90.01; C4-A 90/60.01;
C4-B 69.99/40; P3 59.99/40; reversiónP2 220.01/0. En cada corte el verificador
independiente y los GET financieros conciliaron, incluidos movimientos con la
assertion temporal original. No se consumió crédito al crear G3.

Resultado final por guía: G1 saldo60.01, G2 saldo50.00, G3 saldo110.00.
P2 tuvo cuatro aplicaciones compensadas por 60.01+50+30+20.01=160.02 y sus
40.00 disponibles quedaron invalidados por la reversión de 200.02.
P2 aplicado neto0/disponible0; P1 aplicado40 y P3 aplicado10. Conservación:
250.02 originales - 200.02 revertidos = 50.00 aplicados netos + 0.00 crédito.

Los seis replays P1/P2/P3/C4-A/C4-B/reversión devolvieron exactamente sus
recibos y códigos originales, incluido el recibo original de P2 ya revertido.
Snapshots antes/después de cada replay confirmaron que no hubo nuevas filas
financieras/auditoría/operaciones ni cambios de versiones del cliente o guías.
Se verificaron actor, clave, recibo persistido y una fila de auditoría por
operación. La comprobación del pool aprobó; cierre Hikari correcto y revisión
posterior sin procesos Maven/Failsafe ni contenedores activos.

En el paso de corrección temporal no se ejecutaron variantes ni carrera.
Su ejecución posterior se registra en el cierre de variantes de este informe.
Tampoco se ejecutó otra JVM
UTC: la evidencia real usa JVM Lima y lecturas JDBC explícitas UTC/Lima. Queda
como cobertura adicional; no se cambia la zona global durante una prueba.

El ciclo principal, sus replays/auditorías y la corrección temporal aprobaron
antes de las variantes finales. Incidentes históricos Hikari/JDBC permanecen
sin causa completa demostrada; tampoco existe benchmark para cuentas grandes.
Se conservan los antecedentes corregidos de deadlockC2, barrera transaccional y
replayCSRF. No se modifican infraestructura,aislamiento,SNAPSHOT o seguridad.

Archivos: nuevo ConciliacionFinanciera.java en testsupport, nuevo
ConciliacionFinancieraTest.java, integración existente ampliada y este informe;
corrección productiva temporal localizada en PagoRepository y
CreditoConsultaServiceImpl expresamente autorizada durante C5.
Sin cambios financieros, migracionesV1–V9,V10,correcciones nuevas con pagos,
anulaciones, Angular,commit o push.

## Cierre de variantes dirigidas

Se conservaron los seis archivos pendientes y el HEAD base. Revisión de fixtures:
movimientos comerciales por HTTP, CSRF vigente en replays y clientes HTTP
independientes en la carrera. El advisor de coordinación se instala antes del
interceptor transaccional y exige isActualTransactionActive()==false antes de
esperar la barrera. No conserva conexión/lock financiero mientras espera.
Los servicios existentes adquieren puerta X del cliente antes de guías; no se
añadieron locks ni se modificó producción en esta continuación.

Compilación test-compile Java21/MavenWrapper offline aprobada en 32.083s:
target/c5-variantes-compilacion.log. Se ejecuta cada método una sola vez,
secuencialmente, con SQL Server efímero Testcontainers y JVM America/Lima.
El ciclo principal y la prueba temporal ya aprobados no se repitieron.

| Método | Resultado | Maven total | Método |
|---|---|---|---|
| conciliacionC5VariasFuentes | Aprobado, 0 fallos/errores/omitidos | 2min28s | 60.517s |
| conciliacionC5Inactivo | Aprobado, 0 fallos/errores/omitidos | 2min33s | 72.686s |
| conciliacionC5AjustesPrevios | Aprobado, 0 fallos/errores/omitidos | 8min43s | 56.800s |
| conciliacionC5CarreraMultiguia | Aprobado, 0 fallos/errores/omitidos | 2min21s | 57.775s |

Evidencias por método en target/c5-var-fuentes.log/.xml,
target/c5-var-inactivo.log/.xml, target/c5-var-ajustes.log/.xml y
target/c5-var-carrera.log/.xml; resultado HTTP en target/c5-carrera.txt.

Varias fuentes: pagos A100 y B150 generan250. C4 aplica100 de A y80 de B a
guía200; no crea Pago/Cobranza y deja deuda20/crédito70. Revertir solo A compensa
su aplicación100: deuda120, crédito70; B conserva aplicado80/disponible70 y
cero compensaciones. A queda vigente0/aplicado0/disponible0. Conservación final:
250-100=80+70. Los cuatro replays originales y trazas/auditoría/pool aprobaron.

Inactivo: pago180 cancela guía100 y genera80. Nueva guía120 mantiene crédito80.
Tras desactivar por PATCH permitido, vendedor aplica30 y administrador20:
deuda70/crédito30; original180=aplicado150+disponible30. Nueva guía rechazada409
sin filas financieras/operaciones/auditoría o versiones adicionales; cliente
permanece inactivo. Replays de pago y ambas aplicaciones, auditoría y pool
aprobados. La política comercial no se modificó.

Ajustes: guía100, cargo10 y abono5 por PATCH antes de aplicaciones: vigente105.
La cobranza40 deja aplicado40/saldo65/crédito0, con estado de cuenta y deudores
conciliados. SQL confirma exactamente cargo10 y abono5. Replays de ambas
correcciones y cobranza conservan sus recibos y no generan efectos adicionales.

Incidencias de ejecución: el monitor se reinició antes de iniciar compilación
y volvió a fallar antes de iniciar ajustes; se comprobó ausencia de log/proceso/
contenedor antes de lanzar esas acciones. No se repitieron pruebas ejecutadas.
En ajustes hubo pausa de aproximadamente seis minutos y advertencia Hikari de
6m6s; Spring inició en417.994s. La causa no está demostrada; el método y Maven
terminaron aprobados, sin aumentar timeouts/conexiones ni cambiar infraestructura.

Carrera transversal: un único intento coordinado, reversión201 y consumo201.
La cuenta tenía tres guías100, fuente200 y aplicaciones previas40+30.
El consumo50 se confirmó antes de la reversión, que compensó las tres
aplicaciones (40+30+50=120) e invalidó80 de disponibilidad restante.
Final: deuda300, crédito0, fuente vigente0/aplicado neto0/disponible0.
Conservación: 200-200=0+0. Los dos resultados son compatibles con ese orden
serial; no se impuso un ganador. El advisor verificó que ambas peticiones
llegaron a la barrera sin transacción activa. El protocolo de puerta X se
conservó; no se obtuvo una traza SQL adicional del orden de locks.
Replays exactos de consumo/reversión, filas y versiones estables, auditoría
por operación y pool sin conexiones activas/en espera: aprobados.
No se observaron deadlock1205 ni HY008 en los cuatro logs dirigidos.

Revisión final: 6 unitarias previas del verificador, prueba temporal, ciclo
principal y estas 4 variantes aprobados. En esta continuación solo se ejecutaron
las 4 variantes; no se repitió la suite histórica ni pruebas ya aprobadas.
Todos los movimientos comerciales surgieron por endpoints reales; las lecturas
SQL complementaron identidades, fuentes, compensaciones, auditoría y recibos.
No se detectó defecto financiero adicional. La única modificación productiva
de C5 sigue siendo la extracción temporal C1 expresamente autorizada.

Git auditoria-lionsun, HEAD d37325422729fafdfb6bd8352983bd5989043d6b:
3 modificados y 3 nuevos, sin staging, commit ni push. git diff --check correcto.
V1–V9, seguridad global, configuración de zonas/aislamiento y SNAPSHOT intactos.
Sin secretos incorporados ni logs/target/temporales entre los archivos pendientes;
las evidencias locales de target están ignoradas por Git. Cierre de pools
registrado y comprobación posterior sin procesos Maven/Failsafe ni contenedores.

Límites: una carrera demuestra el orden observado, no todos los intercalados
posibles; el orden alternativo sigue permitido por sus asserts y por el protocolo
inspeccionado. No hubo benchmark para cuentas grandes ni otra JVM UTC. Persisten
observaciones históricas Hikari/JDBC sin causa completa demostrada, incluida la
pausa de esta ejecución de ajustes. No se hicieron cambios preventivos de
infraestructura ni se atribuye causalidad a la advertencia de Hikari.
