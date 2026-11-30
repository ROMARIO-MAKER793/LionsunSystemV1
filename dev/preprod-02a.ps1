param(
    [Parameter(Mandatory=$true)][string]$JavaHome,
    [Parameter(Mandatory=$true)][ValidateSet('compilar','smoke','nuevas','reportes','aplicacion','completa')][string]$Etapa,
    [switch]$ServidorAislado
)
$ErrorActionPreference='Stop'
if (!$ServidorAislado) { throw 'Requiere confirmar un servidor independiente. No ejecutar en la laptop con SQL persistente.' }
$raiz=Split-Path $PSScriptRoot -Parent
Set-Location -LiteralPath $raiz
$java=Join-Path $JavaHome 'bin/java.exe'
if (!(Test-Path -LiteralPath $java)) { throw 'No existe el JDK indicado; no se instala automáticamente.' }
$version=@(& $java --version)
if ($LASTEXITCODE -ne 0 -or ($version -join ' ') -notmatch '^(openjdk|java) 21[.\s]') { throw 'Se requiere Java 21.' }
$externas=@(Get-ChildItem Env: | Where-Object { $_.Name -match '^(LIONSUN_DB_|LIONSUN_BOOTSTRAP_|SPRING_DATASOURCE_|SPRING_FLYWAY_|SPRING_APPLICATION_JSON$|JAVA_TOOL_OPTIONS$|JDK_JAVA_OPTIONS$|MAVEN_ARGS$|MAVEN_OPTS$)' })
if ($externas.Count) { throw 'Hay configuración externa JDBC/bootstrap/JVM/Maven. Usar un proceso de pruebas limpio; no se muestran sus valores.' }
# Umbral conservador de admisión, no certificación de capacidad o rendimiento.
$memoria=Get-CimInstance Win32_OperatingSystem
if ($memoria.FreePhysicalMemory -lt 3*1024*1024) { throw 'Menos de 3 GiB físicos libres. No se inicia Maven.' }
if ($Etapa -ne 'compilar') {
    $activos=@(& docker ps --format '{{.ID}}')
    if ($LASTEXITCODE -ne 0) { throw 'Docker no disponible.' }
    if ($activos.Count) { throw 'Hay contenedores activos. No se detienen ni se inicia SQL adicional.' }
    & docker image inspect mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04 --format '{{.Id}}' | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Falta imagen aprobada precargada. No se descarga automáticamente.' }
    $dockerRam=& docker info --format '{{.MemTotal}}'
    if ($LASTEXITCODE -ne 0 -or [long]$dockerRam -lt 6GB) { throw 'Requiere al menos 6 GiB disponibles para el motor Docker de pruebas.' }
}
$selecciones=@{
    smoke='SqlServerContainerSmokeIT'
    nuevas='PreproduccionCarteraIT,BodySecretIT'
    reportes='AutenticacionApiIT,RolLectorIT,ReporteVentasIT,ReporteDeudoresIT,ReporteCobranzasIT,MovimientosGuiasClienteIT,ResumenAdministrativoFinancieroIT'
    aplicacion='LionsunSystemV1ApplicationIT'
}
$env:JAVA_HOME=$JavaHome
$argumentos=@('-o','-B','-ntp','-Pintegration','-Dlionsun.preprod.aislado=true')
if ($Etapa -eq 'compilar') { $argumentos+=@('test-compile') }
elseif ($Etapa -eq 'completa') { $argumentos+=@('verify') }
else { $argumentos+=@("-Dit.test=$($selecciones[$Etapa])",'test-compile','failsafe:integration-test','failsafe:verify') }
& ./mvnw.cmd @argumentos
if ($LASTEXITCODE -ne 0) { throw "Etapa $Etapa fallida. Conservar evidencia y detener el plan; no se reintenta." }
Write-Output "Etapa $Etapa terminada. Revisar reportes JUnit/omisiones antes de autorizar la siguiente."
