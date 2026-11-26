param(
    [Parameter(Mandatory=$true)]
    [ValidateSet('configurar','sql','inicializar','migrar','bootstrap','backend','estado','detener','entorno')]
    [string]$Accion,
    [string]$JavaHome = 'C:/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.7.1/jbr'
)
$ErrorActionPreference = 'Stop'
$raiz = Split-Path $PSScriptRoot -Parent
$secreto = Join-Path $raiz '.local/sqlserver.credential.xml'
$contenedor = 'lionsun-dev-sqlserver'
$base = 'LionsunSystemV1_Dev'
$compose = Join-Path $PSScriptRoot 'compose.yaml'

function Comprobar-Git {
    $rama = & git -C $raiz branch --show-current
    if ($LASTEXITCODE -ne 0 -or $rama -ne 'feature/frontend-angular') { throw 'Se requiere feature/frontend-angular.' }
}
function Backend-YaActivo {
    $escuchasBackend = @(Get-NetTCPConnection -State Listen -LocalPort 8484 -ErrorAction SilentlyContinue)
    if (!$escuchasBackend.Count) { return $false }
    $procesosBackend = @($escuchasBackend | Select-Object -ExpandProperty OwningProcess -Unique)
    if ($procesosBackend.Count -eq 1) {
        $procesoBackend = Get-CimInstance Win32_Process -Filter "ProcessId=$($procesosBackend[0])"
        $esProyectoBackend = $procesoBackend.CommandLine -match [regex]::Escape($raiz)
        # Maven puede pasar el classpath mediante @argfile en el directorio temporal.
        if (!$esProyectoBackend -and $procesoBackend.Name -eq 'java.exe' -and $procesoBackend.ParentProcessId) {
            $padreBackend = Get-CimInstance Win32_Process -Filter "ProcessId=$($procesoBackend.ParentProcessId)"
            $esProyectoBackend = $padreBackend.Name -eq 'java.exe' -and
                $padreBackend.CommandLine -match [regex]::Escape($raiz) -and
                $padreBackend.CommandLine -match 'spring-boot:run'
        }
        if ($procesoBackend.Name -eq 'java.exe' -and $esProyectoBackend) {
            Write-Host 'Spring Boot del proyecto ya esta activo en 8484. No se inicia otra instancia.'
            return $true
        }
    }
    throw 'El puerto 8484 esta ocupado por un proceso no verificado. No se inicia Spring Boot ni se detiene el proceso existente.'
}
function Cargar-Secreto {
    if (!(Test-Path -LiteralPath $secreto)) { throw 'Falta la clave SQL local. Ejecuta: .\dev\local.ps1 configurar' }
    $credencial = Import-Clixml -LiteralPath $secreto
    if ($credencial -isnot [System.Management.Automation.PSCredential] -or $credencial.UserName -ne 'sa') { throw 'Credencial local inesperada.' }
    $env:LIONSUN_SQL_PASSWORD = $credencial.GetNetworkCredential().Password
}
function Comprobar-Docker {
    & docker info --format '{{.ServerVersion}}'
    if ($LASTEXITCODE -ne 0) { throw 'Docker Desktop no responde.' }
}
function Comprobar-Contenedor {
    $etiquetas = & docker inspect --format '{{json .Config.Labels}}' $contenedor | ConvertFrom-Json
    if ($LASTEXITCODE -ne 0 -or $etiquetas.'com.docker.compose.project' -ne 'lionsun-dev') { throw 'No es el contenedor local esperado.' }
    $imagen = & docker inspect --format '{{.Config.Image}}' $contenedor
    if ($imagen -ne 'mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04') { throw 'Imagen SQL inesperada.' }
    $puertos = & docker inspect --format '{{json .NetworkSettings.Ports}}' $contenedor | ConvertFrom-Json
    $bindings = @($puertos.'1433/tcp')
    if ($bindings.Count -ne 1 -or $bindings[0].HostIp -ne '127.0.0.1' -or $bindings[0].HostPort -ne '11433') { throw 'Puerto SQL inesperado; se cancela.' }
    $salud = & docker inspect --format '{{.State.Health.Status}}' $contenedor
    if ($salud -ne 'healthy') { throw 'SQL Server aun no esta healthy. Consulta estado antes de continuar.' }
}
function Ejecutar-Sql([string]$Consulta, [string]$BaseDatos = 'master') {
    # Consulta constante por stdin; contraseña dentro del contenedor, nunca en argumentos.
    if ($BaseDatos -notin @('master', $base)) { throw 'Base SQL no autorizada.' }
    $resultado = $Consulta | & docker exec -i $contenedor bash -c 'export SQLCMDPASSWORD="$MSSQL_SA_PASSWORD"; exec /opt/mssql-tools18/bin/sqlcmd -S localhost -U sa -C -b -h -1 -W -m 1 -d "$1"' local-sql $BaseDatos
    if ($LASTEXITCODE -ne 0) { throw 'Fallo SQL local; no se continua.' }
    return $resultado
}
function Leer-CantidadUsuarios([string[]]$Salida) {
    # Solo se interpreta el resultado etiquetado; los mensajes informativos no son datos.
    $filas = @($Salida | ForEach-Object { $_.Trim() } | Where-Object { $_ -match '^USUARIOS=[0-9]+$' })
    $cantidad = 0
    if ($filas.Count -ne 1 -or ![int]::TryParse($filas[0].Substring(9), [ref]$cantidad)) {
        throw 'No se obtuvo un conteo unico y valido de usuarios; bootstrap cancelado.'
    }
    return $cantidad
}
function Comprobar-Base {
    Comprobar-Contenedor
    $nombre = Ejecutar-Sql "SET NOCOUNT ON; IF DB_ID(N'$base') IS NULL THROW 51000, 'Falta la base local', 1; SELECT name FROM sys.databases WHERE name=N'$base';"
    if (($nombre | Out-String).Trim() -ne $base) { throw 'Base local no verificada.' }
    $historia = Ejecutar-Sql "SET NOCOUNT ON; IF OBJECT_ID('dbo.flyway_schema_history') IS NOT NULL BEGIN IF EXISTS(SELECT 1 FROM dbo.flyway_schema_history WHERE success=0 OR TRY_CONVERT(int,version) IS NULL OR TRY_CONVERT(int,version) NOT BETWEEN 1 AND 11) THROW 51000, 'Historial Flyway inesperado', 1; SELECT version,success FROM dbo.flyway_schema_history ORDER BY installed_rank; END ELSE SELECT 'Sin migraciones';" $base
    $historia | Write-Host
}
function Configurar-Backend {
    # Evitar que una configuracion Spring externa redirija JDBC o Flyway.
    $externas = @(Get-ChildItem Env: | Where-Object { $_.Name -match '^SPRING_|^JAVA_TOOL_OPTIONS$|^JDK_JAVA_OPTIONS$|^_JAVA_OPTIONS$|^LIONSUN_BOOTSTRAP_ADMIN$' })
    if ($externas.Count -gt 0) { throw 'Hay overrides Spring/JVM/bootstrap en esta terminal. Usa una terminal sin esos overrides.' }
    if (!(Test-Path -LiteralPath (Join-Path $JavaHome 'bin/java.exe'))) { throw 'Selecciona Java 21 con -JavaHome.' }
    $version = (& (Join-Path $JavaHome 'bin/java.exe') --version | Out-String)
    if ($version -notmatch '(openjdk|java) 21\.') { throw 'Se requiere Java 21.' }
    $env:JAVA_HOME = $JavaHome
    $env:PATH = "$JavaHome/bin;$env:PATH"
    $env:LIONSUN_DB_URL = 'jdbc:sqlserver://127.0.0.1:11433;databaseName=LionsunSystemV1_Dev;encrypt=true;trustServerCertificate=true'
    $env:LIONSUN_DB_USERNAME = 'sa'
    $env:LIONSUN_DB_PASSWORD = $env:LIONSUN_SQL_PASSWORD
    $env:LIONSUN_PORT = '8484'
    $env:SERVER_ADDRESS = '127.0.0.1'
    $env:LIONSUN_COOKIE_SECURE = 'false' # Exclusivamente HTTP local en loopback.
    $env:LIONSUN_FLYWAY_ENABLED = 'false'
}
function Ejecutar-Aplicacion([string]$Argumentos) {
    Push-Location $raiz
    try {
        & .\mvnw.cmd -B -ntp spring-boot:run "-Dspring-boot.run.arguments=$Argumentos"
        if ($LASTEXITCODE -ne 0) { throw 'Spring Boot no termino correctamente.' }
    } finally { Pop-Location }
}

Comprobar-Git
if ($Accion -eq 'backend' -and (Backend-YaActivo)) { return }
if ($Accion -eq 'configurar') {
    if (Test-Path -LiteralPath $secreto) { throw 'Ya hay credencial local. No se sobrescribe ni se rota la clave del volumen.' }
    $clave = Read-Host 'Nueva clave SA de desarrollo (12+ caracteres, mayuscula, minuscula, numero y simbolo)' -AsSecureString
    $credencial = New-Object System.Management.Automation.PSCredential('sa', $clave)
    $texto = $credencial.GetNetworkCredential().Password
    if ($texto.Length -lt 12 -or $texto -cnotmatch '[A-Z]' -or $texto -cnotmatch '[a-z]' -or $texto -notmatch '[0-9]' -or $texto -notmatch '[^a-zA-Z0-9]') { throw 'Clave SQL demasiado debil.' }
    New-Item -ItemType Directory -Path (Split-Path $secreto) -Force | Out-Null
    $credencial | Export-Clixml -LiteralPath $secreto
    $texto = $null
    Write-Host 'Credencial protegida con DPAPI para tu usuario Windows; excluida de Git.'
    return
}
Comprobar-Docker
if ($Accion -eq 'estado') {
    & docker ps -a --filter "name=^/$contenedor$" --format '{{.Names}} {{.Status}} {{.Ports}}'
    return
}
if ($Accion -eq 'detener') {
    $etiquetas = & docker inspect --format '{{json .Config.Labels}}' $contenedor | ConvertFrom-Json
    if ($LASTEXITCODE -ne 0 -or $etiquetas.'com.docker.compose.project' -ne 'lionsun-dev') { throw 'Contenedor no verificado.' }
    & docker stop $contenedor
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo detener SQL Server.' }
    return
}
Cargar-Secreto
try {
    if ($Accion -eq 'sql') {
        $otros = @(& docker ps --format '{{.Image}} {{.Names}}' | Where-Object { $_ -match 'mssql/server' -and $_ -notmatch " $contenedor`$" })
        if ($LASTEXITCODE -ne 0) { throw 'No se pudieron consultar los contenedores activos.' }
        if ($otros.Count -gt 0) { throw 'Hay otro SQL Server activo. No se ejecutan SQL Server simultaneos.' }
        $volumenes = @(& docker volume ls --format '{{.Name}}')
        if ($LASTEXITCODE -ne 0) { throw 'No se pudieron consultar los volumenes.' }
        if ($volumenes -contains 'lionsun_dev_sqlserver_data') {
            $etiquetas = & docker volume inspect --format '{{json .Labels}}' lionsun_dev_sqlserver_data | ConvertFrom-Json
            if ($etiquetas.'com.docker.compose.project' -ne 'lionsun-dev') { throw 'Volumen preexistente ajeno al proyecto; se cancela.' }
        }
        & docker compose -f $compose up -d --wait --wait-timeout 240
        if ($LASTEXITCODE -ne 0) { throw 'SQL Server no arranco; no se continua con la base.' }
        Comprobar-Contenedor
        return
    }
    Comprobar-Contenedor
    if ($Accion -eq 'inicializar') {
        # Solo infraestructura local, no tablas de negocio. No cambia otras bases.
        Ejecutar-Sql "USE master; IF DB_ID(N'$base') IS NULL EXEC('CREATE DATABASE [$base]');" | Write-Host
        Ejecutar-Sql "ALTER DATABASE [$base] SET ALLOW_SNAPSHOT_ISOLATION ON;" | Write-Host
        Comprobar-Base
        return
    }
    Comprobar-Base
    Configurar-Backend
    if ($Accion -eq 'entorno') {
        Write-Host 'Variables cargadas en esta terminal. Para IntelliJ usa contextoparafronted.md.'
        return # Ejecutar con dot-sourcing para conservar variables: . .\dev\local.ps1 entorno
    }
    if ($Accion -eq 'migrar') {
        $env:LIONSUN_FLYWAY_ENABLED = 'true'
        Ejecutar-Aplicacion '--spring.main.web-application-type=none'
        Ejecutar-Sql "SET NOCOUNT ON; IF (SELECT COUNT(DISTINCT TRY_CONVERT(int,version)) FROM dbo.flyway_schema_history WHERE success=1 AND TRY_CONVERT(int,version) BETWEEN 1 AND 11) <> 11 THROW 51000, 'No estan aplicadas V1-V11', 1; SELECT version,success FROM dbo.flyway_schema_history ORDER BY installed_rank;" $base | Write-Host
    } elseif ($Accion -eq 'bootstrap') {
        $salida = Ejecutar-Sql "SET NOCOUNT ON; SELECT 'USUARIOS=' + CONVERT(varchar(20), COUNT(*)) FROM dbo.usuario;" $base
        $cantidad = Leer-CantidadUsuarios $salida
        if ($cantidad -ne 0) { throw 'Ya hay usuarios. No se repite bootstrap ni se cambia ninguna clave.' }
        $env:LIONSUN_ADMIN_NAME = Read-Host 'Nombre del administrador de desarrollo'
        $env:LIONSUN_ADMIN_USERNAME = Read-Host 'Usuario del administrador de desarrollo'
        $claveAdmin = Read-Host 'Clave de desarrollo (12+ caracteres, maximo 72 bytes UTF-8)' -AsSecureString
        $env:LIONSUN_ADMIN_PASSWORD = (New-Object System.Management.Automation.PSCredential('local', $claveAdmin)).GetNetworkCredential().Password
        $env:LIONSUN_BOOTSTRAP_ADMIN = 'true'
        try { Ejecutar-Aplicacion '--spring.main.web-application-type=none' }
        finally {
            Remove-Item Env:LIONSUN_BOOTSTRAP_ADMIN,Env:LIONSUN_ADMIN_NAME,Env:LIONSUN_ADMIN_USERNAME,Env:LIONSUN_ADMIN_PASSWORD -ErrorAction SilentlyContinue
        }
    } elseif ($Accion -eq 'backend') {
        Ejecutar-Aplicacion ''
    }
} finally {
    Remove-Item Env:LIONSUN_SQL_PASSWORD -ErrorAction SilentlyContinue
    if ($Accion -ne 'entorno') {
        Remove-Item Env:LIONSUN_DB_PASSWORD -ErrorAction SilentlyContinue
    }
    if ($Accion -eq 'migrar') { $env:LIONSUN_FLYWAY_ENABLED = 'false' }
}
