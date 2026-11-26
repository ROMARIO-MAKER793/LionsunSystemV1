# DEV-SQL-04 — Localización de latencia y preparación A–B–A

25/11/2026, feature/frontend-angular. No se aplicó afinidad ni se reinició SQL o Spring Boot. No se cambiaron RAM, cuota, timeouts, seguridad, contratos, cálculos o Angular. Todas las peticiones al entorno real fueron GET sin credenciales y con 401 esperado; las consultas SQL fueron de solo lectura. No hubo commit/push ni inicio de Angular 03.

## Conclusión y límites

El costo común dominante identificado en controles es **BCrypt coste 12**. Es una explicación fuertemente apoyada del segundo recurrente con Basic stateless, no una medición correlacionada de cada etapa de una misma petición. No se identificó un sleep de un segundo en PowerShell ni consultas F6 de un segundo en los planes disponibles. La adquisición Hikari y el total de procesamiento Spring Boot de los reportes **no se midieron directamente**; no se declaran cero ni se calculan por resta de muestras independientes.

El PO aportó resultados parciales: HTTP 200, directo y proxy habitualmente 1,1–1,2 s y primer resumen 2,89 s. No se dispone aquí del archivo completo ni se reconstruyen medias/p95 de rondas no visibles. El primer resumen no puede atribuirse a una causa concreta sin perfil del acceso frío.

Afinidad SQL 0,2 es viable como **ensayo separado de estabilidad del 701**, sujeto a autorización y baseline instrumentado. No se recomienda como solución del segundo de autenticación: BCrypt se ejecuta en la JVM Windows del backend, fuera del contenedor SQL. No se propone reducir coste BCrypt ni cambiar Basic.

## Qué mide PowerShell

Inspección de dev/medir-inicio-http.ps1:

- Get-Credential, codificación Basic, creación de WebRequestSession, identidad inicial y cálculo de rangos ocurren antes de iniciar el cronómetro de cada reporte.
- No hay Start-Sleep, backoff, refresco CSRF ni reintento dentro de la medición. Son GET; no se requiere CSRF.
- El reloj abarca Invoke-WebRequest: obtención/reutilización de conexión HTTP, resolución de host si corresponde, transporte, procesamiento servidor, transferencia/lectura y construcción del objeto de respuesta. UseBasicParsing evita el motor de Internet Explorer.
- El reloj se detiene antes de crear el registro JSONL y escribirlo. El diálogo y la salida JSON no explican el tiempo por reporte.
- Se conservan las mismas opciones y timeout existente de 45 s. No se modificó el medidor en DEV-SQL-04.

## Controles realmente ejecutados

### Cliente y transporte

Fixture TCP loopback sin Spring/SQL/autenticación, con una respuesta JSON mínima y el mismo Invoke-WebRequest/WebSession. Un acceso de calentamiento excluido y ocho muestras, en ms:

`38,0; 28,5; 14,5; 12,6; 14,0; 11,4; 10,4; 10,3` — mediana **13,3 ms**.

Control real GET /api/auth/me **sin Authorization**, seis peticiones por origen; se excluyó la primera y las cinco restantes dieron 401, sin credenciales ni acceso a reportes:

| Origen | Muestras ms | Mediana ms |
| --- | --- | ---: |
| localhost:8484 | 5,6; 4,5; 3,9; 4,1; 5,2 | 4,5 |
| 127.0.0.1:8484 | 4,4; 4,9; 4,0; 3,3; 5,6 | 4,4 |
| localhost:4200 | 11,7; 14,3; 31,7; 40,7; 11,4 | 14,3 |

Esto controla cliente, localhost/IPv4 y la ruta real del proxy sin BCrypt. No es el tiempo de un reporte autenticado ni permite calcular el costo exacto del proxy por resta.

### BCrypt

ConfiguracionSeguridad declara BCryptPasswordEncoder(12). Mediante una consulta CASE de solo lectura se confirmó únicamente la etiqueta BCRYPT_COSTE_12_CONFIRMADO para el administrador activo ID 1; no se imprimió hash ni fragmento de hash.

Control en Java 21.0.8, spring-security-crypto 7.0.5 existente, con contraseña/hash ficticios generados en memoria: tres calentamientos y ocho verificaciones. No usó usuarios reales ni base de datos.

`400,7; 444,7; 805,4; 776,4; 821,7; 830,9; 794,8; 884,9 ms` — mediana **800,1 ms**, mínimo 400,7, máximo 884,9.

Es duración de verificación en una JVM de diagnóstico independiente, no tiempo de CPU exacto ni medida directa de los filtros del backend. Incluye la planificación de Windows; la variación impide presentarlo como una constante universal. El algoritmo y coste son los usados por la configuración real. Con Basic stateless la verificación se repite al autenticar cada petición; no se cambia esa política.

### SQL real: planes en caché de Dev

Se consultaron sys.dm_exec_query_stats y metadatos, restringidos al DB_ID de LionsunSystemV1_Dev. Se clasificaron las sentencias por firmas de los repositorios, sin imprimir texto, parámetros, identidades o resultados. Son tiempos de ejecución del motor, **no duración JDBC ni adquisición Hikari**; no incluyen todas las fases de compilación, transferencia o serialización.

| Sentencia | Ejecuciones conservadas | Media SQL ms | Máximo SQL ms |
| --- | ---: | ---: | ---: |
| Resumen | 24 | 6,826 | 84,676 |
| Deudores: totales | 23 | 2,609 | 9,839 |
| Deudores: página | 24 | 1,429 | 4,032 |
| Cobranzas: totales | 24 | 0,598 | 3,057 |
| Cobranzas: página | 24 | 1,075 | 6,370 |
| Identidad: usuario | 76 | 0,282 | 11,569 |

La última ejecución visible de estas sentencias era 21:42:40–42 UTC del 25/11. Los conteos SQL **no prueban rondas HTTP completas**. Totales/página tienen cohortes diferentes; no se suman sus medias para fabricar un tiempo exacto de endpoint. Una expulsión/recompilación de planes puede perder historia; una media de caché no identifica una petición individual.

### Lo que falta para un desglose completo

| Etapa | Estado de evidencia |
| --- | --- |
| Cliente HTTP | Medidor inspeccionado; controles fixture y 401 medidos |
| Spring Boot total por reporte | Solo total cliente aportado parcialmente por PO; falta tiempo servidor |
| Autenticación | BCrypt 12 medido en control; falta atribución en peticiones reales |
| Adquisición Hikari | Sin temporización directa; no convertir ausencia de cola en 0 ms |
| JDBC completo | Sin temporización directa por reporte |
| Motor SQL | Medias/máximos históricos de los planes leídos |

Las diez conexiones JDBC en reposo y colas vacías son muestras puntuales, no medición de espera durante la carga. El log conserva advertencias Hikari de 16:10 y 16:14 sobre thread starvation or clock leap, incluida una pausa larga. No demuestran falta de RAM o fuga; excluir suspensión del equipo, pausas de depurador y saltos de reloj de las comparaciones.

## Instrumentación preparada, no activada en el backend

### Total servidor: access log Tomcat sin datos sensibles

Opcional, **al próximo arranque controlado de Spring Boot**, no del contenedor. Usar una terminal nueva, sin estas variables previas, y mantener la misma instrumentación durante todo A–B–A. Si el backend actual ocupa 8484 no iniciar otra copia; detenerlo primero por el procedimiento habitual. No se hizo ese reinicio en esta tarea.

```powershell
New-Item -ItemType Directory -Path .local/devsql04-access -Force | Out-Null
$env:SERVER_TOMCAT_ACCESSLOG_ENABLED = 'true'
$env:SERVER_TOMCAT_ACCESSLOG_DIRECTORY = (Resolve-Path .local/devsql04-access).Path
$env:SERVER_TOMCAT_ACCESSLOG_PREFIX = 'devsql04'
$env:SERVER_TOMCAT_ACCESSLOG_PATTERN = 'end_ms=%{end:msec}t method=%m path=%U status=%s server_us=%D'
.\dev\local.ps1 backend
```

El patrón registra fecha, método, **path sin query**, status y duración. No registrar %r/%q, usuario, headers, cookies, Authorization ni cuerpos. En Tomcat 11 **%D son microsegundos**: dividir entre 1000 para ms. Ese tiempo incluye filtros/controlador y procesamiento de respuesta; no separa Hikari ni mide render Angular. Correlacionar solicitudes secuenciales por orden, path, status y tiempo; evitar tráfico concurrente ajeno. Los logs pueden estar bufferizados y tardar en aparecer.

Para desactivar, finalizar esa terminal o retirar únicamente estas variables y arrancar normalmente. No modificar application.properties, seguridad, SQL ni flags. Hacer el calentamiento después de cualquier arranque de JVM y antes de la comparación útil.

### CPU y esperas: JFR mínimo de Java 21

Archivo preparado `dev/devsql04-minimo.jfc`: todos los eventos JDK conocidos están deshabilitados salvo ExecutionSample, CPULoad, ThreadCPULoad, ThreadPark, ThreadSleep, SocketRead y GarbageCollection. No registra variables de entorno, propiedades, información JVM con argumentos, excepciones, contenido HTTP o valores SQL. SocketRead registra espera/tamaño/metadatos de conexión, no sus bytes. Los archivos deben mantenerse locales, no enviar un JFR completo por chat.

XML validado y aceptado por `jfr configure`; se comprobó que solo esos siete eventos estuvieran habilitados y que los eventos sensibles estén deshabilitados. **No se inició una grabación del backend** durante DEV-SQL-04.

Ejemplo para la fase A1, después del calentamiento:

```powershell
$jdk04 = 'C:/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.7.1/jbr'
$procesos04 = @(Get-NetTCPConnection -State Listen -LocalPort 8484 |
    Select-Object -ExpandProperty OwningProcess -Unique)
if ($procesos04.Count -ne 1) { throw 'PID backend ambiguo' }
$procesoBackend04 = $procesos04[0]
if ((Get-Process -Id $procesoBackend04).ProcessName -ne 'java') { throw 'No es Java' }
$jfc04 = (Resolve-Path dev/devsql04-minimo.jfc).Path
$archivo04 = Join-Path (Get-Location) '.local/devsql04-A1.jfr'
& "$jdk04/bin/jcmd.exe" $procesoBackend04 JFR.start name=devsql04-A1 "settings=$jfc04" duration=180s maxsize=32m "filename=$archivo04"
# Ejecutar ahora las mediciones HTTP autenticadas, sin otras cargas.
& "$jdk04/bin/jcmd.exe" $procesoBackend04 JFR.check
# Si aún está activa al terminar, detenerla explícitamente:
& "$jdk04/bin/jcmd.exe" $procesoBackend04 JFR.stop name=devsql04-A1
```

Si ya finalizó por los 180 s, no repetir JFR.stop: conservar el archivo generado. Para B y A2 usar nombres/archivos nuevos y la misma configuración. No sobrescribir evidencia. Esta instrumentación tiene overhead; usarla simétricamente y no comparar A sin JFR contra B con JFR.

Análisis con herramientas ya instaladas:

```powershell
& "$jdk04/bin/jfr.exe" summary .local/devsql04-A1.jfr
& "$jdk04/bin/jfr.exe" print --events jdk.ExecutionSample .local/devsql04-A1.jfr |
    Select-String -Pattern 'BCrypt|HikariPool|SQLServer' -Context 0,3
& "$jdk04/bin/jfr.exe" print --events jdk.ThreadPark,jdk.SocketRead .local/devsql04-A1.jfr |
    Select-String -Pattern 'duration|HikariPool|SQLServer|socket' -Context 0,3
```

Los stacks pueden confirmar predominio de BCrypt en CPU o esperas de getConnection/socket. JFR usa muestreo de ejecución a 20 ms y umbral de esperas de 20 ms: **no cronometra exactamente cada préstamo Hikari ni cada método JDBC**. La ausencia de muestras no demuestra 0 ms. No instalar agentes ni activar trazas JDBC que incluyan consultas/valores para rellenar ese vacío. Si aún es necesario medir exactamente la adquisición por petición, plantear una instrumentación de método acotada como cambio separado, con revisión de privacidad y sin modificar el comportamiento financiero.

## Secuencia A–B–A comparable

Sigue vigente DEV-SQL-03, con afinidad propuesta **0,2**, no 0 TO 1. Configuración revalidada a 16:52:41 Lima: CU20, cgroup v2, cpu.max 200000/100000, permitidos 0-11, AUTO y doce VISIBLE ONLINE. CPU 0/2 son válidos en núcleos visibles distintos. Estado healthy, 833,7 MiB/3 GiB, diez conexiones JDBC sleeping, sin 701/17803 nuevos en la última hora revisada. No se extrapola a horas futuras.

1. Preparar instrumentación igual para todas las fases. Guardar versión, fecha, rol, rutas, cuota, memoria y estado. Mantener el equipo activo, mismo plan de energía, sin suspensión, compilaciones ni otras pruebas. No cambiar Basic, coste BCrypt, Hikari, MAXDOP o caches.
2. **A1 AUTO:** guardar colector, estadísticas SQL y aperturas; ejecutar rondas completas directo/proxy con la misma FechaReferencia. Guardar también la primera ronda, pero analizar calentamiento separado de las siguientes. Repetir el orden proxy/directo en otra pareja si es necesario detectar sesgo de orden.
3. Solo si el PO autoriza, aplicar B, validar dos VISIBLE ONLINE (CPU 0 y 2) y mantener las mismas consultas/carga/instrumentación. No exigir cpu_count=2 ni scheduler_total_count=2.
4. Revertir explícitamente a AUTO, validar doce VISIBLE ONLINE y repetir A2. No reiniciar para intentar deshacer afinidad. La configuración es global, no de sesión; debe tratarse como persistente y requiere reversión explícita. No se ensayó su supervivencia a reinicio en este CU20.

Comandos SQL preparados; **no ejecutados**:

```sql
-- B: únicamente después de autorización, identidad y CPU revalidados.
ALTER SERVER CONFIGURATION SET PROCESS AFFINITY CPU = 0, 2;
-- A2: reversión exacta al estado AUTO capturado.
ALTER SERVER CONFIGURATION SET PROCESS AFFINITY CPU = AUTO;
```

Son dinámicos; no requieren RECONFIGURE ni reinicio para el cambio de afinidad. No activar TF 8002 ni modificar recursos en este ensayo. Si no converge el estado después de terminar consultas en curso, parar y revisar/revertir, sin añadir otra intervención.

Comandos de medición, sustituyendo etiquetas y archivos para B/A2:

```powershell
$inicio04 = [datetime]::UtcNow
$fase04 = 'baseline-auto'   # B: afinidad-0-2; A2: reversion-auto. Solo etiqueta.
$archivoFase04 = 'A1'       # Luego B y A2, sin sobrescribir.
.\dev\validar-dev-sql-cpu.ps1 -DesdeUtc $inicio04 |
    Tee-Object ".local/devsql04-$archivoFase04-inicio.txt"
.\dev\medir-inicio-sqlstats.ps1 |
    Tee-Object ".local/devsql04-$archivoFase04-sql-inicio.txt"
.\.local\devsql02-lectura.ps1 -Muestras 3 |
    Tee-Object ".local/devsql04-$archivoFase04-conexion.txt"
.\dev\medir-inicio-http.ps1 -FechaReferencia '2026-11-25' -Rondas 3 -Fase $fase04 |
    Tee-Object ".local/devsql04-$archivoFase04-directo.jsonl"
.\dev\medir-inicio-http.ps1 -ViaFrontend -FechaReferencia '2026-11-25' -Rondas 3 -Fase $fase04 |
    Tee-Object ".local/devsql04-$archivoFase04-proxy.jsonl"
.\dev\medir-inicio-sqlstats.ps1 |
    Tee-Object ".local/devsql04-$archivoFase04-sql-fin.txt"
.\dev\validar-dev-sql-cpu.ps1 -DesdeUtc $inicio04 |
    Tee-Object ".local/devsql04-$archivoFase04-fin.txt"
```

Get-Credential es local; no compartir claves ni HAR/cabeceras. Si una ronda se interrumpe, no inventar filas: registrar el fallo y conservar los resultados parciales. No mezclar rutas/rangos/orígenes al calcular estadísticas.

Las estadísticas de planes son acumuladas. Sus deltas solo son interpretables si la misma cohorte de planes se conserva: afinidad/recompilación/expulsión pueden cambiarla. Si bajan conteos o desaparecen planes, no calcular deltas como si fueran una fase íntegra; usar access log/JFR y anotarlo. No limpiar planes o esperas para facilitar la comparación.

### Criterios

- Comparar mediana/rango de HTTP por ruta/rango y origen; total servidor del access log; predominio de CPU/esperas JFR; conexión sin pooling; SQL por su propia cohorte; CPU/memoria/cgroup y schedulers.
- No atribuir diferencias pequeñas a afinidad sin repetición A–B–A. La memoria Docker del PO 1,145 GiB y CPU 55,96% son una muestra, no una tendencia ni evidencia de RAM insuficiente.
- Detener ante 401/403/5xx, timeouts, colas sostenidas, nuevos 701/17803 o regresión repetida de latencia. No aumentar timeouts, cuota o RAM. Revertir si es seguro; si no hay conexión para hacerlo, detener la carga y solicitar recuperación controlada, no cambios improvisados.
- Una prueba corta de 15–30 minutos no resuelve el antecedente. Para estabilidad observar al menos cuatro horas con lecturas espaciadas cada 5–10 minutos y uso representativo, más que la ventana de aparición previa. La comparación prolongada debe incluir AUTO con carga comparable; no declarar éxito porque B tuvo menos trabajo o menos tiempo de observación.

## Archivos y verificaciones

- Nuevos: este informe, dev/medir-inicio-sqlstats.ps1, dev/devsql04-minimo.jfc y controles reproducibles en dev/latencia/.
- Colector SQL ejecutado correctamente; sin textos/parametrización ni secretos en salida.
- Configuración JFC validada como XML y por la herramienta JFR de Java 21, con lista permitida de siete eventos y eventos sensibles deshabilitados. No activada en el backend.
- Controles HTTP/BCrypt realizados; no se envió POST ni se inició sesión con credenciales reales durante la investigación.
- No es necesario compilar Angular: no se modificó. No se reejecutaron pruebas financieras ni generador.

Reproducir los controles independientes (no medirán una petición de producción):

```powershell
.\dev\latencia\medir-cliente-fixture.ps1
& 'C:/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.7.1/jbr/bin/java.exe' -Xmx128m --class-path 'C:/Users/LIONSUN/.m2/repository/org/springframework/security/spring-security-crypto/7.0.5/spring-security-crypto-7.0.5.jar' dev/latencia/DevSql04Crypto.java
```

## Fuentes oficiales

- [Spring Security: almacenamiento de contraseñas](https://docs.spring.io/spring-security/reference/7.0/features/authentication/password-storage.html): coste deliberado de funciones adaptativas y efecto de verificar contraseñas por petición.
- [Tomcat 11: access log](https://tomcat.apache.org/tomcat-11.0-doc/config/valve.html): %U y unidades de %D.
- [Microsoft: cgroup v2 y afinidad](https://learn.microsoft.com/en-us/sql/linux/configure/performance-best-practices-sql-server-memory?view=sql-server-ver17).
- [Microsoft: ALTER SERVER CONFIGURATION](https://learn.microsoft.com/en-us/sql/t-sql/statements/alter-server-configuration-transact-sql?view=sql-server-ver16).
