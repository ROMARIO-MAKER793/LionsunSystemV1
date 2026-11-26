$ErrorActionPreference='Stop'
$archivoLocal=Join-Path $PSScriptRoot 'local.ps1'
$raiz=Split-Path $PSScriptRoot -Parent
$astLocal=[Management.Automation.Language.Parser]::ParseFile($archivoLocal,[ref]$null,[ref]$null)
$funcionLocal=$astLocal.Find({param($n) $n -is [Management.Automation.Language.FunctionDefinitionAst] -and $n.Name -eq 'Backend-YaActivo'},$true)
. ([scriptblock]::Create($funcionLocal.Extent.Text))
$script:pruebasLocal=0
function AfirmarLocal([bool]$Valor){if(!$Valor){throw 'Validacion del arranque fallida'};$script:pruebasLocal++}
function Get-NetTCPConnection {param($State,$LocalPort,$ErrorAction) return $global:escuchasLocal}
function Get-CimInstance {param($ClassName,$Filter) if($Filter -eq 'ProcessId=456'){return $global:padreLocal}; return $global:procesoLocal}
$global:escuchasLocal=@()
AfirmarLocal (!(Backend-YaActivo))
$global:escuchasLocal=@([pscustomobject]@{OwningProcess=123})
$global:procesoLocal=[pscustomobject]@{Name='java.exe';CommandLine="java -cp $raiz/target/classes"}
AfirmarLocal (Backend-YaActivo)
$global:procesoLocal=[pscustomobject]@{Name='java.exe';CommandLine='java @temporal';ParentProcessId=456}
$global:padreLocal=[pscustomobject]@{Name='java.exe';CommandLine="java $raiz spring-boot:run"}
AfirmarLocal (Backend-YaActivo)
$global:padreLocal=[pscustomobject]@{Name='java.exe';CommandLine='java C:/otro spring-boot:run'}
$falloLocal=$false; try {Backend-YaActivo | Out-Null} catch {$falloLocal=$true}; AfirmarLocal $falloLocal
foreach($procesoInvalido in @(
    [pscustomobject]@{Name='java.exe';CommandLine='java -cp C:/otro-proyecto'},
    [pscustomobject]@{Name='node.exe';CommandLine=$raiz}
)) {
    $global:procesoLocal=$procesoInvalido; $falloLocal=$false
    try {Backend-YaActivo | Out-Null} catch {$falloLocal=$true}
    AfirmarLocal $falloLocal
}
$global:escuchasLocal=@([pscustomobject]@{OwningProcess=123},[pscustomobject]@{OwningProcess=456})
$falloLocal=$false; try {Backend-YaActivo | Out-Null} catch {$falloLocal=$true}; AfirmarLocal $falloLocal
# Ejecutar entrada completa: debe retornar antes de Docker, DPAPI o Maven.
function git { $global:LASTEXITCODE=0; 'feature/frontend-angular' }
function docker { throw 'No debe consultar Docker para un backend ya activo' }
$global:escuchasLocal=@([pscustomobject]@{OwningProcess=123})
$global:procesoLocal=[pscustomobject]@{Name='java.exe';CommandLine="java -cp $raiz/target/classes"}
& $archivoLocal backend
AfirmarLocal $true
Write-Host "$script:pruebasLocal comprobaciones aprobadas; sin Docker, SQL, DPAPI ni lanzamiento de procesos."
