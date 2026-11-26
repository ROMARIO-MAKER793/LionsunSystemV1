# DEV-SQL-03 — Medición HTTP y ensayo de afinidad preparado

Fecha: 25/11/2026. Rama: feature/frontend-angular. **No se aplicó afinidad, trace flags, CPU, memoria ni reinicios.** No se alteraron datos, migraciones, backend o Angular. No hubo commit/push ni inicio de Angular 03.

## Resultado y decisión

Hay fundamento técnico para solicitar un **ensayo reversible**, por la diferencia demostrada entre cuota de 2 CPU y 12 schedulers. No hay evidencia para declarar que la afinidad resolverá el error 701. La ejecución queda condicionada a autorización expresa, captura de baseline HTTP y comprobación de los mismos CPU antes de cambiar nada.

No se obtuvieron latencias HTTP autenticadas en esta tarea: la credencial interactiva no está disponible al agente. No se abrió otro diálogo ni se enviaron POST. No se puede clasificar resumen/deudores/cobranzas por coste ni atribuir demoras al proxy con los datos actuales. Los tiempos de conexión de DEV-SQL-02 no son tiempos de endpoints.

## Configuración efectiva leída

Muestra del colector: 16:26:24 Lima / 21:26:24 UTC.

| Elemento | Valor observado |
| --- | --- |
| SQL | 16.0.4205.1, SQL Server 2022 CU20 |
| Base consultada | LionsunSystemV1_Dev |
| Estado | running / healthy; OOMKilled=false |
| cgroup | cgroup2fs |
| cpu.max | 200000 100000: presupuesto equivalente a 2 CPU |
| Docker NanoCpus | 2000000000 |
| cpuset explícito | vacío |
| cpuset efectivo | 0-11 |
| Proceso SQL, CPU permitidos | 0-11, leído con los PID internos actuales 10 y 21 |
| Afinidad SQL | AUTO |
| CPU / schedulers visibles activos | 12 / 12, CPU 0-11 |
| schedulers totales | 20; incluye otros schedulers, no es el objetivo del ensayo |
| Máscaras CPU configurada/en uso | 0 / 0; affinity64 también 0 / 0 |
| Máscaras I/O configurada/en uso | 0 / 0; affinity64 I/O también 0 / 0 |
| Cambio CPU dinámico | is_dynamic=1 |
| Trace flag 8002 | deshabilitada, sin cambiarla |
| Docker stats | CPU 3,95%, memoria 1,014 GiB / 3 GiB, PIDs 212 |
| Memoria cgroup | 1.095.651.328 bytes; eventos max/oom/oom_kill=0 |
| Conexiones backend | diez sleeping del PID 11464 |
| Errores 701/17803 en la última hora revisada | cero; no invalida el antecedente DEV-SQL-02 |

Los valores cpu.stat son acumulados: nr_periods=12674, nr_throttled=98, throttled_usec=37173760. No equivalen a consumo instantáneo ni prueban saturación actual. Las colas runnable/work_queue estaban a cero en la muestra.

## Procesadores válidos y selección propuesta

`lscpu -e` mostró un socket y un nodo NUMA, seis núcleos visibles, dos hilos por núcleo:

| Núcleo visible | CPU lógicos |
| --- | --- |
| 0 | 0, 1 |
| 1 | 2, 3 |
| 2 | 4, 5 |
| 3 | 6, 7 |
| 4 | 8, 9 |
| 5 | 10, 11 |

Se propone **CPU 0 y 2**, ambos online y permitidos, pertenecientes a núcleos distintos según la topología expuesta por WSL. La propuesta anterior `0 TO 1` de DEV-SQL-02 usaba dos hilos del mismo núcleo y queda sustituida por esta selección. No se promete asignación de dos núcleos físicos exclusivos del host: sigue siendo una VM compartida y una cuota de tiempo de CPU.

No usar NUMANODE=0 para este objetivo: seleccionaría los doce CPU del nodo. No cambiar cpuset Docker, cuota, memoria, MAXDOP, Hikari o flags en el mismo ensayo.

## Documentación oficial y alcance

- Microsoft documenta soporte de cgroup v2 desde SQL Server 2022 CU20 y recomienda alinear la afinidad cuando SQL ve el total de CPU del host en lugar de la cuota: [guía de memoria/CPU para Linux](https://learn.microsoft.com/en-us/sql/linux/configure/performance-best-practices-sql-server-memory?view=sql-server-ver17).
- [ALTER SERVER CONFIGURATION, versión SQL Server 2022](https://learn.microsoft.com/en-us/sql/t-sql/statements/alter-server-configuration-transact-sql?view=sql-server-ver16) documenta CPU_ID y listas de CPU, AUTO, permiso ALTER SETTINGS y aplicación sin reinicio salvo excepciones explícitas.
- [Opciones de configuración](https://learn.microsoft.com/en-us/sql/database-engine/configure-windows/server-configuration-options-sql-server?view=sql-server-ver16) distingue valor configurado, valor en uso y opciones dinámicas.
- [Afinidad y transición de schedulers](https://learn.microsoft.com/en-us/sql/database-engine/configure-windows/affinity-mask-server-configuration-option?view=sql-server-ver16): las tareas existentes pueden terminar en schedulers que pasan a offline; no confundir el total de schedulers con los visibles online. Usar ALTER SERVER CONFIGURATION, no las opciones antiguas de sp_configure para cambiar máscaras.

**Persistencia:** es configuración global de instancia, no un SET de sesión ni una afinidad temporal de Task Manager. Debe tratarse como configuración persistente que requiere reversión explícita; no confiar en cerrar la conexión o reiniciar para volver a AUTO. No se verificó experimentalmente su supervivencia al reinicio en esta instalación CU20: hacerlo requiere una ejecución y un reinicio futuros autorizados. Registrar value/value_in_use después de aplicar y comprobarlos si posteriormente se autoriza un reinicio. No añadir reaplicación automática al arranque.

**Reinicio:** no se requiere para el primer ensayo de afinidad dinámica. Dar tiempo a terminar consultas en curso y validar VISIBLE ONLINE. La guía Linux recomienda además TF 8002, pero activarla y reiniciar sería otro cambio y otro ensayo; queda expresamente excluida. Si la transición dinámica no produce el estado esperado, no añadir flags ni reiniciar por iniciativa propia.

## Herramientas preparadas y comprobadas

- `dev/medir-inicio-http.ps1`: versión mantenida del auxiliar .local/devsql02-http.ps1. Solo GET, origen fijo localhost:8484 o localhost:4200, sin redirects. Cuenta únicamente los reportes; hace antes un GET de identidad para validar ADMINISTRADOR/LECTOR. Solicita Get-Credential localmente, conserva cookie jar en memoria y no guarda credenciales, cuerpos, cookies ni cabeceras. No necesita CSRF para estos GET.
- Parámetros FechaReferencia y Fase fijan fechas y etiquetan muestras; **Fase no ejecuta ninguna configuración**. Rondas tiene límite 1-10. Cada ronda son 12 GET secuenciales: tres endpoints para Hoy, Ayer, 7 días y Hoy repetido. Deudores se mide deliberadamente cuatro veces aunque no dependa del período: es un benchmark por endpoint, no el tráfico optimizado de Angular.
- JSONL de salida: fase, ronda, instante UTC, paso, origen, ruta con fechas, status y total_cliente_ms. Este tiempo incluye transporte y lectura de respuesta; no es CPU SQL ni render de Angular. Se registra el primer fallo y se detiene sin reintento.
- `dev/validar-dev-sql-cpu.ps1`: Docker y SQL de solo lectura, base acotada a Dev; versión, schedulers/afinidad, estado de TF 8002, memoria, sesiones, esperas y errores desde una fecha. Usa la clave SA dentro del contenedor, sin mostrarla ni requerir interpolación Compose. Se ejecutó correctamente contra el entorno.
- `dev/medir-inicio-http.tests.ps1`: 16 comprobaciones aprobadas con transporte simulado: número de GET, fechas, proxy/directo, etiquetas, salida sin secretos/cuerpos, rol vendedor bloqueado y detención sin reintento para 401/403/503. No son mediciones reales de API.

## Baseline: comandos seguros que puede ejecutar el PO ahora

Desde la raíz del proyecto, con backend 8484 y Angular 4200 activos. Elegir una FechaReferencia y conservarla en todas las fases, aunque pase medianoche. El ejemplo usa la fecha del lote; cambiarla solo antes de iniciar toda la comparación.

```powershell
$inicio = [datetime]::UtcNow
$fecha = '2026-11-25'
.\dev\validar-dev-sql-cpu.ps1 -DesdeUtc $inicio |
    Tee-Object -FilePath .local/devsql03-auto-inicio.txt
.\.local\devsql02-lectura.ps1 -Muestras 3 |
    Tee-Object -FilePath .local/devsql03-auto-conexion.txt
.\dev\medir-inicio-http.ps1 -FechaReferencia $fecha -Rondas 3 -Fase baseline-auto |
    Tee-Object -FilePath .local/devsql03-auto-directo.jsonl
.\dev\medir-inicio-http.ps1 -ViaFrontend -FechaReferencia $fecha -Rondas 3 -Fase baseline-auto |
    Tee-Object -FilePath .local/devsql03-auto-proxy.jsonl
.\dev\validar-dev-sql-cpu.ps1 -DesdeUtc $inicio |
    Tee-Object -FilePath .local/devsql03-auto-fin.txt
```

Introducir credenciales únicamente en el diálogo local. Los JSONL guardan metadatos de medición, no datos financieros. No habilitar transcripciones, trazas HTTP o captura de cabeceras. Si aparece 401/403, no insistir ni cambiar permisos: comprobar usuario y rol. Si falla SQL o aparecen 701/17803, detener el ensayo, conservar evidencia y no reiniciar sin autorización.

Para ver el detalle y la variación, sin abrir datos sensibles:

```powershell
$directo = Get-Content .local/devsql03-auto-directo.jsonl | ForEach-Object { $_ | ConvertFrom-Json }
$directo | Select-Object fase,ronda,paso,ruta,status,total_cliente_ms | Format-Table -AutoSize
$directo | Group-Object ruta | ForEach-Object {
    $estadistica = $_.Group | Measure-Object total_cliente_ms -Minimum -Maximum -Average
    [pscustomobject]@{ruta=$_.Name;n=$estadistica.Count;min_ms=$estadistica.Minimum;max_ms=$estadistica.Maximum;media_ms=$estadistica.Average}
}
```

Comparar proxy/directo por misma ruta, rango y rol. No restar una muestra aislada para atribuir un coste exacto al proxy: hay calentamiento de JVM/SQL, BCrypt por Basic, conexión HTTP y orden de ejecución. Repetir otra pareja en orden proxy/directo para detectar sesgo de orden, sin borrar caches ni reiniciar. Registrar primer acceso y accesos posteriores separados. Las muestras de una ruta sin fechas como deudores permiten ver variación entre pasos; para resumen/cobranzas no mezclar rangos en una misma comparación.

## Ensayo posterior: solo después de autorización

### Condiciones de entrada

1. Baseline HTTP y de conexión guardado; todos los status 200. Sin datos de HTTP aún no se puede cuantificar beneficio esperado ni escoger el endpoint lento.
2. Repetir colector: misma imagen/base/cuota/CPU permitidos, AUTO y 12 visibles online. Revalidar topología: WSL podría cambiarla al reiniciar.
3. Estado healthy, sin trabajos financieros o pruebas simultáneas; no tocar UX021-01. Mantener mismo usuario, rutas, volumen de consultas, versiones y aplicaciones abiertas en ambas fases.
4. Responsable aprueba un cambio global de afinidad; administrador SQL con ALTER SETTINGS y reversión disponible.

Comando SQL **preparado, no ejecutado en DEV-SQL-03**:

```sql
-- En la instancia Dev verificada. No ejecutar sin autorización del ensayo.
ALTER SERVER CONFIGURATION SET PROCESS AFFINITY CPU = 0, 2;
```

Validar mediante el colector: afinidad MANUAL y dos schedulers `VISIBLE ONLINE`/is_online=1, CPU 0 y 2. No exigir cpu_count=2 ni scheduler_total_count=2: la topología y otros schedulers pueden permanecer visibles. Máscara baja esperada 5 (bits 0 y 2), alta 0, I/O sin cambios. Si no converge el estado tras finalizar las consultas en curso, parar y revisar/revertir; no forzar otro mecanismo.

Repetir los comandos de baseline con Fase `afinidad-0-2` y archivos nuevos `.local/devsql03-afinidad-*`; esa etiqueta por sí sola NO aplica el cambio. Abrir una nueva marca $inicio para contar solo errores de esta fase. No sobreescribir la evidencia AUTO.

### Reversión exacta

Tras comprobar que el estado sigue siendo el del ensayo (y no otro cambio manual ajeno):

```sql
ALTER SERVER CONFIGURATION SET PROCESS AFFINITY CPU = AUTO;
```

Validar AUTO, doce VISIBLE ONLINE, máscaras CPU 0, I/O intactas. No se requiere RECONFIGURE ni reinicio para estos comandos ALTER SERVER CONFIGURATION. Repetir medición con Fase `reversion-auto` en archivos nuevos: la comparación A-B-A ayuda a separar afinidad de calentamiento o variaciones externas. Si no hay conexión SQL para revertir, detener nuevas peticiones y solicitar recuperación; no usar taskset, actualizar Compose, flags ni recrear contenedor como atajo.

## Criterios propuestos de evaluación

| Métrica | Cómo comparar | Interpretación |
| --- | --- | --- |
| Apertura | tres muestras sin pooling por fase, luego serie mayor si hay variación | separar de SELECT DB_NAME; no es duración F6 |
| HTTP | misma ruta/rango/rol, 3 rondas iniciales por origen | min/max/media y mediana si se calcula; muestra pequeña, sin prometer SLA |
| Respuestas | todos 200; sin errores ni reintentos | un fallo detiene la carga de diagnóstico |
| CPU/cuota | docker stats y delta cpu.stat, misma duración | CPU Docker puede llegar a 200% con cuota 2; no normalizar contra los 12 del host |
| Memoria | docker stats + memory.current/events + memoria SQL | no deducir fuga de una sola DMV |
| Schedulers | AUTO 12 frente a MANUAL 2 visibles online | evidencia de aplicación, no de mejora de rendimiento |
| Esperas | deltas de contadores, misma ventana | no comparar acumulados desde arranques distintos; no borrar estadísticas |
| Estabilidad | nuevas entradas 701/17803, salud y login | cero errores nuevos durante el ensayo es necesario, no prueba de causa raíz |

Ensayo inicial: 15-30 minutos de consultas espaciadas y repetibles, sin concurrencia sintética. Como criterio práctico propuesto, investigar/revertir si hay errores nuevos, colas sostenidas o regresión repetida superior a 20% en latencia central comparable. Ese 20% es un umbral del ensayo, no un SLA ni un hecho medido; confirmar con varias rondas antes de atribuir variaciones pequeñas al cambio.

Si el inicial pasa, observar al menos **4 horas**, más que las aproximadamente 2 h 40 min entre el arranque y el 701 anterior, repitiendo una ronda de lecturas cada 5-10 minutos bajo uso representativo. Recoger muestras en otra terminal sin sleeps largos ni bucles agresivos. Conservar ventanas quietas también. No certificar estabilidad prolongada por diez minutos sin carga. No adjudicar una mejora a afinidad salvo que se repita frente a AUTO y, de ser seguro, se contraste con la reversión.

Riesgos: menor paralelismo puede aumentar latencia/colas; fijación a CPU compartidas puede empeorar disponibilidad; topología WSL puede variar; trabajos internos pueden quedar en schedulers offline; el 701 puede tener otra causa. No se aumentan cuotas ni memoria ni se añade infraestructura. Si no mejora, restaurar AUTO y continuar diagnóstico de memoria/versiones como cambio separado.

## Estado al cerrar DEV-SQL-03

Propuesta lista para revisión y procedimiento reversible preparado. Baseline de CPU/afinidad confirmado. Medición HTTP autenticada pendiente de ejecución por el PO; por eso no se presenta ranking de endpoints lentos ni cifras inventadas. No se aplicó ninguna configuración. Angular 03 no iniciado.
