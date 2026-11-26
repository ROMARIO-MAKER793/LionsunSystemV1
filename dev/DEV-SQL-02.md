# DEV-SQL-02 — Diagnostico y recuperacion provisional, 25/11/2026

## Alcance y estado final

Se preservaron contenedor `cc258b32cf9c502f78e810a5743850b47e7616359f498c9d93a0e2053626ff76`, imagen SQL Server 2022 CU20 y volumen `lionsun_dev_sqlserver_data`. Se realizo **un solo docker restart**, sin cambiar configuracion. Recuperacion completada a las 20:42:12 UTC / 15:42:12 Lima. SQL quedo healthy. Esto restaura el servicio, pero no demuestra solucion de la causa recurrente.

No se modificaron backend, Angular, credenciales, Flyway, indices, reglas financieras ni limites. No se ejecuto bootstrap ni generador. Las comprobaciones SQL fueron de solo lectura. Sin commit ni push.

Compose falla por interpolacion si falta LIONSUN_SQL_PASSWORD en la terminal: esto es distinto del fallo ODBC. Se utilizo Docker directamente y la credencial DPAPI existente exclusivamente en memoria; no se mostraron secretos.

## Evidencia previa al reinicio

- Inicio del contenedor anterior: 16:50:38 UTC. Al diagnosticar estaba running/healthy, pero el log contenia error 701 en el pool internal a las 19:30:53 UTC / 14:30:53 Lima. El healthcheck SELECT 1 no certificaba disponibilidad de nuevas conexiones comerciales.
- Docker: limite 3 GiB, cuota 2 CPU, sin limite especifico de PIDs. Muestra inicial CPU 38,08%, memoria docker stats 1,144 GiB, PIDs 212.
- cgroup v2: memory.current 1.882.308.608 bytes, memory.max 3.221.225.472; sin eventos max/oom/oom_kill ni limite de procesos alcanzado. anon ~717 MB y file ~1.152 MB en la lectura posterior. No confundir memoria total cgroup con la cifra depurada de cache de docker stats.
- Docker/WSL: 3.928.633.344 bytes, 12 CPU visibles; MemAvailable Linux 2.398.972 KiB. Windows: 794.624 KiB fisicos libres sobre 8.041.336 KiB. No se demostro agotamiento de RAM fisica.
- No habia procesos Java ni listener 8484; Angular si seguia en ::1:4200. La muestra SQL previa mostro solo el cliente SQLCMD de diagnostico, sin conexiones de aplicacion.
- SQL administrativo por el puerto local 1434 respondio en 30.893 ms incluyendo arranque de cliente, conexion y consultas; no es una medida aislada de consulta. La opcion -A no existe en el sqlcmd Linux instalado; ese intento fue rechazado localmente y no se conto como timeout SQL.
- SQL veia 2.097.152 KiB de RAM y 253.996 KiB disponibles. Memoria comprometida del motor 159.488 KiB, objetivo 159.536 KiB. Principales clerks: SOSNODE 56.872 KiB, SQLSTORENG 11.200 KiB, SQLGENERAL 8.024 KiB, XTP 2.744 KiB. No se encontro un clerk desproporcionado.
- La DMV de proceso devolvio 4.194.304 KiB mientras ps/docker mostraban un consumo muy inferior. Esa cifra aislada no se utilizo para concluir consumo fisico ni fuga. Las banderas low estaban a cero en esta muestra, aunque el log conservaba el 701 previo.
- SQL tenia 12 schedulers visibles para cuota Docker de 2 CPU. No habia cola de trabajo en los schedulers en la muestra; dos mostraban una tarea runnable. MEMORY_ALLOCATION_EXT acumulaba 3.392.003 esperas / 13.534.690 ms. Es acumulado, no una espera actual ni prueba de una causa especifica.

## Conexion frente a consulta

Mediciones de .NET System.Data.SqlClient contra 127.0.0.1:11433, cifrado y certificado confiado, sin pooling; misma base y credencial. No se aumentaron timeouts. Cada consulta fue SELECT DB_NAME(). Los valores no son tiempos de endpoints ni de F6.

| Momento | Muestra | Apertura ms | Consulta ms |
| --- | --- | ---: | ---: |
| Antes | 1 | 13988,9 | 16,9 |
| Antes | 2 | 5141,7 | 2,5 |
| Antes | 3 | 5319,2 | 14,7 |
| Despues | 1 | 119,0 | 14,3 |
| Despues | 2 | 26,7 | 3,8 |
| Despues | 3 | 41,8 | 5,5 |
| 16:11:08 Lima, con backend | 1 | 191,3 | 20,1 |
| 16:11:30 Lima, con backend | 2 | 40,5 | 4,3 |
| 16:11:52 Lima, con backend | 3 | 31,9 | 3,1 |

Ademas, un intento ODBC normal previo fallo durante login en 11.627 ms, sin ejecutar la consulta. Es evidencia directa del problema que impedia el preflight de local.ps1. La mejoria tras el reinicio no identifica por si misma el mecanismo que degrada el motor con el tiempo.

El primer intento de medir con SqlConnectionStringBuilder fallo localmente por un nombre de propiedad PowerShell; se corrigio el auxiliar y no se uso esa ejecucion como medicion. El acceso de lectura a smaps_rollup fue denegado; no se escalaron privilegios dentro del contenedor para leerlo.

## Integridad posterior

Base confirmada LionsunSystemV1_Dev. V1-V11 con success=true; 19 operaciones UX021-01, 8 guias y 5 pagos por 700. Los seis clientes conservan:

| Caso | Deuda | Credito |
| --- | ---: | ---: |
| A | 100 | 0 |
| B | 120 | 0 |
| C | 0 | 0 |
| D | 0 | 0 |
| E | 0 | 50 |
| F | 180 | 0 |

Total deuda 400, credito 50. No se realizaron operaciones de correccion ni recarga.

SQL posterior: max server memory 2147483647 MB (valor por defecto), min 16 MB, max worker threads y user connections en 0 (automatico). 12 schedulers. Comprometida 195.768 KiB y objetivo 1.316.608 KiB; disponible 1.232.724 KiB. No se atribuye el incidente al buffer pool: antes solo comprometia unos 156 MiB.

## Backend, Hikari y estabilidad observada

Se inicio con dev/local.ps1 backend, que fija Flyway false, no ejecuta bootstrap y obtiene el secreto existente por DPAPI. PID 11464, Java 21.0.8, puerto 8484. Hikari inicio a las 15:45:40 y completo a las 15:45:41; Spring Boot quedo listo a las 15:46:08, arranque de aplicacion 46,916 s (no es tiempo de endpoint).

No hay ajustes Hikari explicitos en application.properties ni local.ps1. Los valores por defecto de la biblioteca son maximo 10, minimo igual al maximo y espera de prestamo de conexion 30 s; no se expuso el MXBean de configuracion y se distinguen defaults de lectura runtime. La observacion final encontro 10 conexiones JDBC del PID 11464 en sleeping, una conexion SQLServerCEIP y SQLCMD; ninguna solicitud activa del backend. No se encontro crecimiento no acotado de conexiones.

La URL JDBC efectiva del log usa Driver 13.2, encrypt=true, trustServerCertificate=true, loginTimeout=30, socketTimeout=0, queryTimeout=-1, connectRetryCount=1 y connectRetryInterval=10. No se cambiaron. La espera Hikari por una conexion no equivale a un limite total de lectura de socket JDBC: un socket sin limite puede prolongar la recuperacion cuando SQL no responde. No es prueba de que Hikari cause el 701.

Tras recuperacion, una muestra sin backend mostro 854,7 MiB / CPU 3,59%. La serie de las 16:11 Lima, con backend, mostro 959,7-972,1 MiB, CPU 4,88-17,71%, 222-226 PIDs, healthy/OOMKilled=false. Observacion hasta unos 30 minutos despues de recuperar, con baja carga; **no certifica estabilidad bajo navegacion ni por horas**.

## Pendiente: endpoints y proxy

El medidor HTTP quedo esperando la credencial local del administrador/lector y se cancelo unicamente ese cliente propio. No se obtuvieron tiempos autenticados de resumen/deudores/cobranzas, ni prueba de cambios de periodo en navegador. No se atribuye el total de la latencia de Inicio al SQL a partir de SELECT DB_NAME(). Si Hikari necesita reponer conexiones durante la degradacion, las aperturas lentas pueden afectar login/reportes; falta medir su contribucion real.

Auxiliares locales excluidos de Git, sin secretos guardados:

```powershell
# Conexion y consulta por separado; -Verificar repite comprobaciones de solo lectura.
.\.local\devsql02-lectura.ps1 -Muestras 3 -Verificar
# GET de los tres reportes: Hoy, Ayer, 7 dias, Hoy repetido; pide credencial local.
.\.local\devsql02-http.ps1
# Misma serie por proxy Angular; no copiar cabeceras ni respuestas.
.\.local\devsql02-http.ps1 -ViaFrontend
```

El total HTTP es tiempo de cliente e incluye transporte y lectura de respuesta; no equivale a CPU SQL ni render Angular. El medidor consulta deliberadamente deudores en cada rango para compararlo: no reproduce el conteo optimizado de Angular. Nunca hace POST. Sintaxis del auxiliar HTTP validada; su ejecucion autenticada sigue pendiente.

## Hipotesis y propuesta para revision

Confirmado: presion interna reportada por SQL y degradacion de admision de conexiones, independiente de Angular y presente sin backend. No confirmado: la causa raiz del agotamiento o la fraccion de latencia HTTP que explica.

Candidato concreto: SQL crea 12 schedulers mientras Docker solo permite 2 CPU. Microsoft documenta esta diferencia en cgroup v2 y recomienda alinear afinidad. Esto puede generar trabajo/overhead innecesario, pero no se demostro que produzca el 701 en esta instalacion.

Ensayo minimo propuesto, **no ejecutado; pendiente decision del responsable**:

```sql
ALTER SERVER CONFIGURATION SET PROCESS AFFINITY CPU = 0 TO 1;
-- Reversion al modo automatico actual:
ALTER SERVER CONFIGURATION SET PROCESS AFFINITY CPU = AUTO;
```

Es un cambio global, no una ampliacion de CPU/RAM ni un cambio de datos. Verificar despues dos schedulers y comparar las mismas mediciones/esperas durante carga de solo lectura. No garantiza resolver memoria; no combinarlo con otros cambios para poder atribuir resultados. No se ejecuto un segundo reinicio ni se cambiaron timeouts. Si persiste, capturar muestras de memoria/cache/schedulers antes de plantear un ajuste de presupuesto o actualizacion de imagen; no aumentar RAM por conjetura.

Fuentes oficiales consultadas:
- [Memoria y CPU en cgroup v2, Microsoft](https://learn.microsoft.com/en-us/sql/linux/configure/performance-best-practices-sql-server-memory?view=sql-server-ver17).
- [Clasificacion y diagnostico de presion de memoria](https://learn.microsoft.com/en-us/troubleshoot/sql/database-engine/performance/troubleshoot-memory-issues).
- [Configuracion HikariCP](https://github.com/brettwooldridge/HikariCP).

## Como retomar

El backend iniciado durante el incidente queda funcionando (log .local/devsql02-backend.log); Angular ya estaba en 4200. No lanzar otra copia sobre 8484. Si se detiene posteriormente, el comando de arranque sigue siendo:

```powershell
.\dev\local.ps1 backend
```

No iniciar migraciones/bootstrap/generador. No continuar Angular 03 hasta completar medicion HTTP con credencial local y decidir/validar el ensayo de configuracion. La recuperacion actual es provisional.
