# DIAG-SQL-03 — Segunda medición de solo lectura

28/11/2026, 14:39–14:41 UTC / 09:39–09:41 America/Lima. Nueva evaluación autorizada después de que el PO redujera manualmente carga de Windows. No se reinician servicios, no se cambian límites/configuración, no se ejecutan KILL, migraciones, pruebas de carga, reintentos financieros ni instrucciones de modificación de datos. Sin commit/push; cambios 05.3/05.4 conservados.

## Medición y comparación

| Métrica | DIAG-SQL-02 | DIAG-SQL-03 |
|---|---|---|
| RAM Windows disponible | ~656–782 MiB | 783 MiB |
| Memoria comprometida Windows | 24817881088 bytes | 23169105920 bytes |
| PagesInputPersec / PageReadsPersec | 897 / 135 | 3233 / 585 |
| Docker CPU | 47.43% y 46.65% | 33.12% |
| Docker memoria | ~1.13 GiB / 3 GiB | 1.148 GiB / 3 GiB, 38.25% |
| Estado SQL | running/healthy | running/healthy |
| Inicio contenedor | 14:07:49.591 UTC | Mismo inicio; sin reinicio |
| Reinicios / OOMKilled | 0 / false | 0 / false |
| Límites efectivos contenedor | 3 GiB, 2 CPU | Sin cambios: 3221225472 bytes, NanoCpus=2000000000 |
| Apertura SQL .NET | 848 ms y 99 ms | **27499 ms** |
| Consulta mínima | 682 ms | **Timeout -2 tras 8149 ms**, sin resultado |
| SELECT acotado cliente | Timeout | No se ejecutó: falló antes la consulta mínima |

Las muestras de paginación/CPU son instantáneas, no una prueba de saturación sostenida ni causalidad. La memoria comprometida bajó unos 1.65 GB, pero la RAM disponible no aumentó materialmente. Los contadores de entrada de páginas desde disco aumentaron en la muestra; no equivalen exclusivamente a actividad del pagefile.

No se demuestra mejoría de latencia SQL en esta evaluación: la apertura fue más lenta y la consulta mínima falló. La duración medida incluye transporte, TLS y planificación del proceso/host; no se puede atribuir toda al motor SQL sin información adicional. Healthy no garantiza respuesta de las consultas normales.

## Consulta y detención

Se creó el auxiliar ignorado `.local/diag-sql03-read.ps1`. Usa credencial DPAPI local en memoria sin imprimirla, pooling desactivado, Connect Timeout=5 s, CommandTimeout=3 s y LOCK_TIMEOUT=1000 ms de sesión. Preparó SELECT acotados; ningún ALTER, UPDATE, INSERT, DELETE, KILL o cambio persistente. No se aumentaron timeouts. La cancelación/transporte/planificación puede prolongar el tiempo de pared más allá del timeout configurado.

Una sola conexión abrió tras 27499 ms a las 14:40:43.701 UTC. El primer SELECT de UTC/base/SPID falló con código SQL -2 tras 8149 ms, excepción interna Win32Exception. Se detuvo el proceso consultivo sin repetir ese SELECT ni abrir otra conexión. No se ejecutó el SELECT acotado del cliente ni se insistió con las DMV.

## Bloqueos y transacciones

No se obtuvieron muestras nuevas de dm_exec_requests, dm_exec_sessions, dm_tran_locks, dm_os_waiting_tasks, dm_tran_active_transactions o dm_tran_session_transactions. Sus consultas estaban condicionadas a que SQL respondiera suficientemente rápido.

**No hay evidencia nueva que permita afirmar o descartar un bloqueo**, esperas LCK_M_*, una sesión sleeping con transacción abierta, una transacción antigua o locks sobre dbo.cobranza. Un timeout no prueba por sí solo que exista una cadena de bloqueo. No se liberaron transacciones ni sesiones.

## Cobranza incierta

PRUEBA UX054-REV, guía 980014, importe esperado 60 PEN. Las consultas preparadas de cliente/guía/pago/cobranza/operación/aplicaciones no llegaron a ejecutarse. **Persistencia del intento: desconocida**, no equivale a pago ausente.

Falta una lectura fiable de las filas y, para identificar el intento exacto, correlación con operación/recibo originales o actor/tipo/clave idempotente conservados de forma privada. Coincidencia de nombre, fecha, guía o importe sería solo evidencia relacionada. No se solicitó ni publicó una clave real, no se reenviaron POST ni se creó/revirtió/aplicó dinero.

## Acción recomendada y riesgos

1. Pausar la validación financiera y conservar la pestaña/clave en memoria del intento incierto. No cerrar ese formulario ni reenviar el pago: existe riesgo de duplicación con una operación nueva, y cerrar la pestaña pierde la clave local sin deshacer un posible pago confirmado.
2. Antes de autorizar otra prueba SQL, comprobar con el PO qué sigue consumiendo memoria y conseguir una reducción efectiva y estable de carga del host; la acción anterior bajó compromiso, pero no recuperó RAM disponible en esta muestra. Cualquier cierre adicional debe ser voluntario y con trabajo guardado. No cerrar automáticamente procesos ni cambiar memoria de WSL/Docker/SQL a ciegas.
3. Una vez estabilizado el host, autorizar una única captura consultiva de transacciones/locks y de la operación/pago. Esta evaluación no la repite.
4. Si se plantea recuperar disponibilidad mediante reinicio controlado, requiere autorización separada. Reiniciar backend pierde sesiones HTTP; reiniciar SQL puede abortar transacciones en curso, altera la evidencia y no aclara por sí mismo si el pago llegó a confirmarse. No es una corrección aplicada ni una causa raíz demostrada.

Resultado: sin mejoría observada en SQL, bloqueos/transacciones no verificables y cobranza aún desconocida. Diagnóstico detenido conforme a la instrucción del PO, sin modificar el entorno.
