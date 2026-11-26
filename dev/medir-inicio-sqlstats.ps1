$ErrorActionPreference='Stop'
# Estadisticas historicas de planes: no incluye textos, parametros ni resultados.
$consulta=@'
SET NOCOUNT ON;
IF DB_NAME()<>N'LionsunSystemV1_Dev' THROW 51000,'Base no permitida',1;
WITH filas AS (
SELECT CASE
 WHEN t.text LIKE '%guiasNoAnuladas%' AND t.text LIKE '%dineroVigente%' THEN 'resumen'
 WHEN t.text LIKE '%cuentas WHERE deuda>0 ORDER BY%' THEN 'deudores.pagina'
 WHEN t.text LIKE '%totales AS (SELECT%' AND t.text LIKE '%cuentas WHERE deuda>0%' THEN 'deudores.totales'
 WHEN t.text LIKE '%FROM eventos ORDER BY fecha DESC%' THEN 'cobranzas.pagina'
 WHEN t.text LIKE '%FROM eventos%' AND t.text LIKE '%ingresos%' AND t.text LIKE '%reversos%' THEN 'cobranzas.totales'
 WHEN t.text LIKE '%password_hash%' AND t.text LIKE '%username%' AND t.text LIKE '%usuario%' THEN 'identidad.usuario'
 ELSE NULL END etiqueta,
 q.execution_count,q.total_elapsed_time,q.max_elapsed_time,q.total_worker_time,q.last_execution_time
FROM sys.dm_exec_query_stats q CROSS APPLY sys.dm_exec_sql_text(q.sql_handle) t
OUTER APPLY(SELECT TOP(1) CONVERT(int,value) dbid FROM sys.dm_exec_plan_attributes(q.plan_handle) WHERE attribute='dbid') p
WHERE COALESCE(t.dbid,p.dbid)=DB_ID() AND t.text NOT LIKE '%dm_exec_query_stats%'
)
SELECT etiqueta,SUM(execution_count) ejecuciones,
 SUM(total_elapsed_time) total_sql_us,SUM(total_worker_time) total_cpu_us,
 CONVERT(decimal(18,3),SUM(total_elapsed_time)*1.0/NULLIF(SUM(execution_count),0)/1000) media_sql_ms,
 CONVERT(decimal(18,3),MAX(max_elapsed_time)/1000.0) max_sql_ms,
 MAX(last_execution_time) ultima_ejecucion_servidor
FROM filas WHERE etiqueta IS NOT NULL GROUP BY etiqueta;
'@
$consulta | & docker exec -i lionsun-dev-sqlserver bash -c 'export SQLCMDPASSWORD=$MSSQL_SA_PASSWORD; exec /opt/mssql-tools18/bin/sqlcmd -S tcp:127.0.0.1,1433 -U sa -C -b -W -d LionsunSystemV1_Dev'
if($LASTEXITCODE -ne 0){throw 'No se obtuvieron estadisticas SQL; no se reintenta'}
