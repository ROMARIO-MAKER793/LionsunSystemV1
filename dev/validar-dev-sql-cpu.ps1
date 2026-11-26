param([datetime]$DesdeUtc=[datetime]::MinValue)
$ErrorActionPreference='Stop'
Get-Date -Format o
$imagen=& docker inspect --format '{{.Config.Image}}' lionsun-dev-sqlserver
if($LASTEXITCODE -ne 0 -or $imagen -ne 'mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04'){throw 'Contenedor/imagen no verificados'}
& docker inspect --format 'status={{.State.Status}} health={{.State.Health.Status}} started={{.State.StartedAt}} quotaNano={{.HostConfig.NanoCpus}} cpuset={{.HostConfig.CpusetCpus}} memory={{.HostConfig.Memory}} oom={{.State.OOMKilled}}' lionsun-dev-sqlserver
& docker stats --no-stream --format 'CPU={{.CPUPerc}} MEM={{.MemUsage}} PIDS={{.PIDs}}' lionsun-dev-sqlserver
& docker exec lionsun-dev-sqlserver bash -c 'stat -fc %T /sys/fs/cgroup; for f in cpu.max cpuset.cpus.effective cpu.stat memory.current memory.events pids.current pids.events; do echo $f; cat /sys/fs/cgroup/$f; done; lscpu -e=CPU,CORE,SOCKET,NODE,ONLINE'
$consulta=@'
SET NOCOUNT ON;
IF DB_NAME()<>N'LionsunSystemV1_Dev' THROW 51000,'Base no permitida',1;
SELECT DB_NAME() AS base_actual,CONVERT(varchar(50),SERVERPROPERTY('ProductVersion')) AS version;
SELECT cpu_count,scheduler_count,scheduler_total_count,CONVERT(varchar(20),affinity_type_desc) AS afinidad FROM sys.dm_os_sys_info;
SELECT scheduler_id,cpu_id,status,is_online,runnable_tasks_count,work_queue_count FROM sys.dm_os_schedulers WHERE status IN ('VISIBLE ONLINE','VISIBLE OFFLINE') ORDER BY cpu_id;
SELECT name,CONVERT(bigint,value) configurado,CONVERT(bigint,value_in_use) en_uso,is_dynamic FROM sys.configurations WHERE name IN ('affinity mask','affinity64 mask','affinity I/O mask','affinity64 I/O mask');
SELECT wait_type,waiting_tasks_count,wait_time_ms FROM sys.dm_os_wait_stats WHERE wait_type IN ('MEMORY_ALLOCATION_EXT','THREADPOOL','SOS_SCHEDULER_YIELD','RESOURCE_SEMAPHORE');
SELECT total_physical_memory_kb,available_physical_memory_kb,system_low_memory_signal_state FROM sys.dm_os_sys_memory;
SELECT status,host_process_id,COUNT(*) AS conexiones FROM sys.dm_exec_sessions WHERE is_user_process=1 GROUP BY status,host_process_id;
DBCC TRACESTATUS(8002,-1) WITH NO_INFOMSGS;
'@
$consulta | & docker exec -i lionsun-dev-sqlserver bash -c 'export SQLCMDPASSWORD=$MSSQL_SA_PASSWORD; exec /opt/mssql-tools18/bin/sqlcmd -S tcp:127.0.0.1,1433 -U sa -C -b -W -d LionsunSystemV1_Dev'
if($LASTEXITCODE -ne 0){throw 'Diagnostico SQL no completado; no se reintenta'}
$desde=if($DesdeUtc -eq [datetime]::MinValue){'1h'}else{$DesdeUtc.ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ssZ')}
$errores=@(& docker logs --since $desde lionsun-dev-sqlserver 2>&1 | Select-String -Pattern 'Error: 701,|Error: 17803')
"ERRORES_701_17803_DESDE=$desde CANTIDAD=$($errores.Count)"
$errores | Select-Object -Last 20
