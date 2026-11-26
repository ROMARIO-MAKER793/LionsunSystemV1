param(
    [ValidateSet('plan','validar','comprobar','cargar')][string]$Accion = 'plan',
    [ValidatePattern('^UX021-[A-Z0-9-]{1,20}$')][string]$Lote = 'UX021-01',
    [ValidateRange(100000,999992)][int]$NumeroInicial = 970001,
    [string]$ConfirmarBase
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/datos-inicio-lib.ps1"
$raiz = Split-Path $PSScriptRoot -Parent
$carpeta = Join-Path $raiz '.local/datos-inicio'
$rutaPlan = Join-Path $carpeta "$Lote.plan.json"
$rutaEstado = Join-Path $carpeta "$Lote.estado.json"
$origen = 'http://localhost:8484'
$headers = @{}; $sesion = $null; $cerrojo = $null; $credencial = $null

function Guardar-Json($Objeto, [string]$Ruta) {
    $temporal = "$Ruta.tmp"
    [IO.File]::WriteAllText($temporal, ($Objeto | ConvertTo-Json -Depth 30), (New-Object Text.UTF8Encoding($false)))
    Move-Item -LiteralPath $temporal -Destination $Ruta -Force
}
function Leer-Mapa($Objeto) {
    $mapa = [ordered]@{}
    if ($Objeto) { foreach ($p in $Objeto.psobject.Properties) { $mapa[$p.Name] = $p.Value } }
    return ,$mapa
}
function Comprobar-Entorno {
    $rama = & git -C $raiz branch --show-current
    if ($LASTEXITCODE -ne 0 -or $rama -ne 'feature/frontend-angular') { throw 'Rama no autorizada.' }
    # Nunca volcar docker inspect completo: contiene el secreto SQL del contenedor.
    $etiquetas = & docker inspect --format '{{json .Config.Labels}}' lionsun-dev-sqlserver | ConvertFrom-Json
    if ($LASTEXITCODE -ne 0 -or $etiquetas.'com.docker.compose.project' -ne 'lionsun-dev') { throw 'Contenedor de desarrollo no verificado.' }
    $imagen = & docker inspect --format '{{.Config.Image}}' lionsun-dev-sqlserver
    if ($LASTEXITCODE -ne 0 -or $imagen -ne 'mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04') { throw 'Imagen inesperada.' }
    $puertos = & docker inspect --format '{{json .NetworkSettings.Ports}}' lionsun-dev-sqlserver | ConvertFrom-Json
    $bindings = @($puertos.'1433/tcp')
    if ($LASTEXITCODE -ne 0 -or $bindings.Count -ne 1 -or $bindings[0].HostIp -ne '127.0.0.1' -or $bindings[0].HostPort -ne '11433') { throw 'Binding SQL inesperado.' }
    $escuchas = @(Get-NetTCPConnection -State Listen -LocalPort 8484)
    $procesos = @($escuchas.OwningProcess | Select-Object -Unique)
    if ($procesos.Count -ne 1 -or @($escuchas | Where-Object LocalAddress -notin @('127.0.0.1','::1')).Count -gt 0) { throw 'Backend no limitado a loopback o PID ambiguo.' }
    $procesoBackend = [int]$procesos[0]
    if ((Get-Process -Id $procesoBackend).ProcessName -ne 'java') { throw 'El puerto no pertenece al backend Java local.' }
    # Identidad efectiva: vincular las sesiones JDBC al PID del listener HTTP.
    # Si SQL Server no informa host_process_id, se cancela; no hay bypass por confirmacion textual.
    $consulta = @"
SET NOCOUNT ON;
IF DB_NAME() <> N'LionsunSystemV1_Dev' THROW 51000, 'Base no permitida', 1;
IF NOT EXISTS(SELECT 1 FROM sys.dm_exec_sessions WHERE host_process_id=$procesoBackend AND is_user_process=1) THROW 51000, 'No hay sesiones del backend', 1;
IF EXISTS(SELECT 1 FROM sys.dm_exec_sessions WHERE host_process_id=$procesoBackend AND is_user_process=1 AND database_id<>DB_ID()) THROW 51000, 'Backend conectado a otra base', 1;
IF (SELECT snapshot_isolation_state FROM sys.databases WHERE database_id=DB_ID())<>1 THROW 51000, 'SNAPSHOT no disponible', 1;
IF (SELECT COUNT(*) FROM dbo.flyway_schema_history WHERE success=1 AND TRY_CONVERT(int,version) BETWEEN 1 AND 11)<>11 THROW 51000, 'Faltan migraciones', 1;
IF EXISTS(SELECT 1 FROM dbo.flyway_schema_history WHERE success=0 OR TRY_CONVERT(int,version) IS NULL OR TRY_CONVERT(int,version) NOT BETWEEN 1 AND 11) THROW 51000, 'Historia inesperada', 1;
SELECT 'DEV-OK|' + CONVERT(varchar(33),create_date,126) FROM sys.databases WHERE database_id=DB_ID();
"@
    $salida = $consulta | & docker exec -i lionsun-dev-sqlserver bash -c 'export SQLCMDPASSWORD="$MSSQL_SA_PASSWORD"; exec /opt/mssql-tools18/bin/sqlcmd -S localhost -U sa -C -b -h -1 -W -m 1 -d LionsunSystemV1_Dev'
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo acreditar la base efectiva del backend.' }
    $identidad = @($salida | ForEach-Object { $_.Trim() } | Where-Object { $_ -match '^DEV-OK\|[0-9T:.\-]+$' })
    if ($identidad.Count -ne 1) { throw 'Identidad SQL no verificable.' }
    return $identidad[0]
}
function Api([string]$Metodo, [string]$Ruta, [string]$Json = '', [string]$Clave = '', [switch]$Ausente) {
    if (!$Ruta.StartsWith('/api/') -or $Ruta.Contains('\')) { throw 'Ruta API no permitida.' }
    $tokenEscritura = $null
    if ($Metodo -ne 'GET') {
        # Obtener un par CSRF vigente antes del primer envio de la escritura.
        # Es preparacion del primer envio, nunca replay automatico tras un error.
        $tokenEscritura = Api GET '/api/auth/csrf'
        if ($tokenEscritura.headerName -cne 'X-XSRF-TOKEN' -or $tokenEscritura.parameterName -cne '_csrf' -or !$tokenEscritura.token -or
            !$sesion.Cookies.GetCookies([uri]"$origen$Ruta")['XSRF-TOKEN']) { throw 'No se obtuvo un par CSRF valido; no se envia la escritura.' }
    }
    $cabeceras = @{}; foreach ($k in $headers.Keys) { $cabeceras[$k] = $headers[$k] }
    if ($Metodo -ne 'GET') { $cabeceras['Idempotency-Key'] = $Clave; $cabeceras[$tokenEscritura.headerName] = $tokenEscritura.token }
    $opciones = @{Uri="$origen$Ruta"; Method=$Metodo; Headers=$cabeceras; WebSession=$sesion; TimeoutSec=45; MaximumRedirection=0; ErrorAction='Stop'}
    if ($Json) { $opciones.ContentType='application/json; charset=utf-8'; $opciones.Body=[Text.Encoding]::UTF8.GetBytes($Json) }
    try { $sesion.Headers.Clear(); return Invoke-RestMethod @opciones }
    catch {
        $codigo = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
        if ($Ausente -and $Metodo -eq 'GET' -and $codigo -eq 404) { return $null }
        $detalle = if ($codigo -eq 401) { 'Autenticacion rechazada.' } elseif ($codigo -eq 403) {
            # Un 403 no distingue CSRF de permisos. Solo informar presencia,
            # nunca valores de Authorization, cookies, token ni cuerpo HTTP.
            $cookiePresente = $false
            try { $cookiePresente = $null -ne $sesion.Cookies.GetCookies([uri]$origen)['XSRF-TOKEN'] } catch { }
            "Denegacion CSRF o permisos; TokenCsrfPresente=$($cabeceras.ContainsKey('X-XSRF-TOKEN')); CookieCsrfPresente=$cookiePresente."
        } elseif ($codigo -eq 409) { 'Conflicto; revisar clave, cuerpo y diario antes de continuar.' } else { 'Revisar respuesta y disponibilidad del servicio.' }
        $rutaSegura = $Ruta.Split('?')[0]
        throw "API detenida (HTTP $codigo). Metodo=$Metodo; ruta=$rutaSegura. $detalle No se reintenta automaticamente; conservar plan/diario y usar el mismo administrador."
    } finally { $cabeceras.Clear(); $sesion.Headers.Clear() }
}
try {
    New-Item -ItemType Directory -Path $carpeta -Force | Out-Null
    # Un solo proceso por lote, incluido plan/validacion. No borra archivos previos.
    $cerrojo = [IO.File]::Open((Join-Path $carpeta "$Lote.lock"), 'OpenOrCreate', 'ReadWrite', 'None')
    if (!(Test-Path -LiteralPath $rutaPlan)) {
        if ($Accion -ne 'plan') { throw 'Primero prepara y revisa el plan con -Accion plan.' }
        $zona = [TimeZoneInfo]::FindSystemTimeZoneById('SA Pacific Standard Time')
        $hoy = [TimeZoneInfo]::ConvertTimeFromUtc([datetime]::UtcNow, $zona).Date
        $plan = Nueva-PlanInicio $Lote $hoy $NumeroInicial
        Guardar-Json $plan $rutaPlan
    }
    $plan = Get-Content -LiteralPath $rutaPlan -Raw -Encoding UTF8 | ConvertFrom-Json
    Validar-PlanInicio $plan
    if ($plan.lote -cne $Lote) { throw 'El lote del archivo no coincide.' }
    if ($Accion -in @('plan','validar')) {
        $plan | ConvertTo-Json -Depth 20
        Write-Host 'Plan validado sin solicitudes HTTP ni SQL. Datos NO cargados.'
        return
    }
    if ($Accion -eq 'cargar' -and $ConfirmarBase -cne 'LionsunSystemV1_Dev') { throw 'Carga requiere -ConfirmarBase LionsunSystemV1_Dev.' }
    $identidadBase = Comprobar-Entorno
    $credencial = Get-Credential -Message 'Administrador activo DE DESARROLLO (no se guarda la clave)'
    if (!$credencial -or $credencial.UserName.Contains(':')) { throw 'Credencial invalida.' }
    . (Join-Path $PSScriptRoot 'sesion-api.ps1')
    $headers['X-Requested-With'] = 'XMLHttpRequest'
    $sesion = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $csrf = Iniciar-SesionApi $origen $sesion $credencial
    $credencial=$null
    $me = Api GET '/api/auth/me'
    if (!$me.activo -or $me.rol -cne 'ADMINISTRADOR' -or $me.id -le 0) { throw 'Se requiere administrador activo.' }
    $csrf = Api GET '/api/auth/csrf'
    if ($csrf.headerName -cne 'X-XSRF-TOKEN' -or $csrf.parameterName -cne '_csrf' -or !$csrf.token) { throw 'CSRF inesperado.' }
    $headers[$csrf.headerName] = $csrf.token
    $estado = @{ actorId=$me.id; identidadBase=$identidadBase; pendientes=[ordered]@{}; recibos=[ordered]@{} }
    if (Test-Path -LiteralPath $rutaEstado) {
        $anterior = Get-Content -LiteralPath $rutaEstado -Raw -Encoding UTF8 | ConvertFrom-Json
        if ($anterior.actorId -ne $me.id -or $anterior.identidadBase -cne $identidadBase) { throw 'Actor o base distintos del diario. No continuar.' }
        $estado.pendientes = Leer-Mapa $anterior.pendientes; $estado.recibos = Leer-Mapa $anterior.recibos
    }
    # Revisar TODOS los nombres/numeros antes del primer POST. Nunca adoptar registros ajenos.
    foreach ($op in $plan.operaciones) {
        if ($op.ruta -eq '/api/clientes') {
            $nombre = [Uri]::EscapeDataString($op.cuerpo.nombre)
            # Invoke-RestMethod puede emitir [] como UN objeto Object[]. Capturar
            # primero y enumerar sus elementos evita contar el contenedor vacio.
            $respuestaClientes = Api GET "/api/clientes?nombre=$nombre&page=0&size=100"
            $existentes = @($respuestaClientes | Where-Object { $null -ne $_ })
            if ($existentes.Count -gt 0 -and !$estado.pendientes.Contains($op.id)) { throw 'Nombre de prueba preexistente sin diario. No se duplicara ni se adoptara.' }
            if ($existentes.Count -gt 1) { throw 'Nombre de prueba ambiguo. Revisar manualmente.' }
        } elseif ($op.ruta -eq '/api/guias') {
            $existente = Api GET "/api/guias?numero=$($op.cuerpo.numeroGuia)" -Ausente
            if ($existente -and (!$estado.pendientes.Contains($op.id) -or $existente.observaciones -cne "PRUEBA $Lote")) { throw 'Numero de guia ocupado. Preparar otro lote/numeracion; no modificar este plan iniciado.' }
        }
    }
    # Acreditar nuevamente inmediatamente antes de cualquier escritura.
    if ((Comprobar-Entorno) -cne $identidadBase) { throw 'Cambio de identidad SQL durante preflight.' }
    if ($Accion -eq 'comprobar') { Write-Host 'Preflight aprobado. No se enviaron escrituras.'; return }
    $guardar = { param($actual) Guardar-Json $actual $rutaEstado }
    Guardar-Json $estado $rutaEstado
    $recibos = Invocar-PlanInicio $plan $estado { param($metodo,$ruta,$json,$clave) Api $metodo $ruta $json $clave } $guardar
    # Verificacion real por cliente: no deducir saldos actuales de recibos historicos.
    $esperados = @{ A=@(100,0); B=@(120,0); C=@(0,0); D=@(0,0); E=@(0,50); F=@(180,0) }
    foreach ($codigo in @('A','B','C','D','E','F')) {
        $id = $recibos["$codigo-cliente"].cliente.id
        $cuenta = Api GET "/api/clientes/$id/estado-cuenta"
        if ([decimal]$cuenta.deudaPendienteTotal -ne $esperados[$codigo][0] -or [decimal]$cuenta.creditoDisponible -ne $esperados[$codigo][1]) { throw 'Saldo distinto al escenario. No se corrige automaticamente.' }
    }
    Write-Host 'Carga/replay terminado y seis estados de cuenta verificados. No se borraron registros. Ver dev/DATOS_INICIO.md para contrastar Inicio.'
} finally {
    if ($sesion -and $sesion.Cookies.GetCookies([uri]$origen)['JSESSIONID']) {
        if (!(Cerrar-SesionApi $origen $sesion)) { Write-Warning 'No se confirmo el cierre de sesion del servidor; expirara por inactividad.' }
    }
    $headers.Clear(); if ($sesion) { $sesion.Headers.Clear(); $sesion.Cookies = New-Object Net.CookieContainer }
    $credencial=$null; $texto=$null; $csrf=$null; $sesion=$null
    if ($cerrojo) { $cerrojo.Dispose() }
}
