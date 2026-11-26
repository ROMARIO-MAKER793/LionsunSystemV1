$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/datos-inicio-lib.ps1"
$reloj = [Diagnostics.Stopwatch]::StartNew(); $script:pruebas = 0
function Afirmar([bool]$Condicion, [string]$Mensaje) {
    if (!$Condicion) { throw "FALLO: $Mensaje" }; $script:pruebas++
}
function Debe-Fallar([scriptblock]$Accion, [string]$Mensaje) {
    $fallo=$false; try { & $Accion | Out-Null } catch { $fallo=$true }
    Afirmar $fallo $Mensaje
}
function Normalizar($Valor) { return ($Valor | ConvertTo-Json -Depth 30 | ConvertFrom-Json) }
$plan = Normalizar (Nueva-PlanInicio 'UX021-TEST' ([datetime]'2026-11-25') 970001)
Validar-PlanInicio $plan
Afirmar ($plan.operaciones.Count -eq 19) '19 operaciones basicas'
Afirmar (@($plan.operaciones | Where-Object ruta -eq '/api/clientes').Count -eq 6) 'seis clientes'
$guias = @($plan.operaciones | Where-Object ruta -eq '/api/guias')
$pagos = @($plan.operaciones | Where-Object ruta -eq '/api/cobranzas')
Afirmar ($guias.Count -eq 8 -and $pagos.Count -eq 5) 'ocho guias y cinco pagos'
Afirmar (($guias.cuerpo.importeTotal | Measure-Object -Sum).Sum -eq 1050) 'ventas 1050'
Afirmar (($pagos.cuerpo.monto | Measure-Object -Sum).Sum -eq 700) 'cobranza bruta y neta 700'
Afirmar (@($pagos | Where-Object { $_.cuerpo.modoDistribucion -ne 'FIFO' }).Count -eq 0) 'FIFO explicito'
Afirmar (@($guias.cuerpo.numeroGuia | Select-Object -Unique).Count -eq 8) 'numeros distintos'
Afirmar (($guias.cuerpo.numeroGuia | Where-Object { $_ -notmatch '^\d{6}$' }).Count -eq 0) 'seis digitos'
Afirmar ($guias[-1].cuerpo.fechaEntrega -eq '2026-08-07') 'antiguedad de 110 dias'
Debe-Fallar { Nueva-PlanInicio '../otro' ([datetime]'2026-11-25') 970001 } 'lote sin traversal'
Debe-Fallar { Nueva-PlanInicio 'UX021-TEST' ([datetime]'2026-11-25') 999993 } 'numeracion fuera de rango'
$invalido=Normalizar $plan; $invalido.base='Produccion'
Debe-Fallar { Validar-PlanInicio $invalido } 'rechaza otra base'
$invalido=Normalizar $plan; $invalido.operaciones[1].cuerpo.importeTotal=1
Debe-Fallar { Validar-PlanInicio $invalido } 'rechaza plan alterado'

# Backend simulado: almacena recibo por clave. Sin HTTP, Docker, SQL ni credenciales.
$estado=@{pendientes=[ordered]@{}; recibos=[ordered]@{}}
$servidor=@{}; $cuerpos=@{}; $script:guardados=0; $script:perderRespuesta=$true
$enviar = {
    param($metodo,$ruta,$json,$clave)
    if ($servidor.ContainsKey($clave)) {
        if ($cuerpos[$clave] -cne $json) { throw '409 simulado' }
        return $servidor[$clave]
    }
    if (!$estado.pendientes.Contains($clave.Split(':')[1])) { throw 'No se guardo antes de enviar' }
    $body=$json | ConvertFrom-Json
    if ($ruta -ne '/api/clientes' -and $body.clienteId -le 0) { throw 'Referencia no resuelta' }
    $id=$servidor.Count+1
    $recibo = [pscustomobject]@{operacionId=$id; cliente=[pscustomobject]@{id=$id}; guia=[pscustomobject]@{id=$id}; pagoId=$id}
    $servidor[$clave]=$recibo; $cuerpos[$clave]=$json
    if ($script:perderRespuesta -and $ruta -eq '/api/cobranzas') { $script:perderRespuesta=$false; throw 'Respuesta perdida despues de commit simulado' }
    return $recibo
}
$guardar={param($actual) $script:guardados++}
Debe-Fallar { Invocar-PlanInicio $plan $estado $enviar $guardar } 'interrupcion controlada'
Afirmar ($estado.pendientes.Contains('B-pago-0')) 'cuerpo guardado antes de perder respuesta'
$recibos=Invocar-PlanInicio $plan $estado $enviar $guardar
Afirmar ($servidor.Count -eq 19 -and $recibos.Count -eq 19) 'recuperacion sin duplicar efectos'
$segunda=Invocar-PlanInicio $plan $estado $enviar $guardar
Afirmar ($servidor.Count -eq 19 -and $segunda.Count -eq 19) 'repeticion completa sin duplicar'
Afirmar ($cuerpos['UX021-TEST:B-pago-0'] -ceq $estado.pendientes['B-pago-0']) 'misma clave y cuerpo de pago'
$estado.pendientes['A-cliente']='{}'
Debe-Fallar { Invocar-PlanInicio $plan $estado $enviar $guardar } 'rechaza diario discordante'
Debe-Fallar { Resolver-CuerpoInicio $plan.operaciones[1] @{} } 'rechaza dependencia ausente'
$estadoVacio=@{pendientes=[ordered]@{}; recibos=[ordered]@{}}
Debe-Fallar { Invocar-PlanInicio $plan $estadoVacio { param($m,$r,$j,$k) return @{} } $guardar } 'rechaza recibo invalido'

# Analisis de sintaxis de los scripts completos, sin ejecutarlos.
foreach ($archivo in @('datos-inicio.ps1','datos-inicio-lib.ps1')) {
    $tokens=$null; $errores=$null
    [Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot $archivo),[ref]$tokens,[ref]$errores) | Out-Null
    Afirmar ($errores.Count -eq 0) "Sintaxis $archivo"
}
# Validar barreras del script completo con comandos simulados. Ningun comando
# Docker/HTTP/SQL real puede atravesar estos dobles.
$global:inicioFixtureHttp=0; $global:inicioFixtureDocker=0; $global:inicioFixtureRol='ADMINISTRADOR'; $global:inicioFixtureBase=$true
$global:inicioFixtureClientes = @()
function git { $global:LASTEXITCODE=0; return 'feature/frontend-angular' }
function docker {
    $global:inicioFixtureDocker++; $global:LASTEXITCODE=0
    $argumentos=$args -join ' '
    if ($argumentos -match 'Config.Labels') { return '{"com.docker.compose.project":"lionsun-dev"}' }
    if ($argumentos -match 'Config.Image') { return 'mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04' }
    if ($argumentos -match 'NetworkSettings.Ports') { return '{"1433/tcp":[{"HostIp":"127.0.0.1","HostPort":"11433"}]}' }
    if ($args[0] -eq 'exec') {
        if (!$global:inicioFixtureBase) { $global:LASTEXITCODE=1; return 'Base no permitida' }
        return 'DEV-OK|2026-11-01T12:00:00.000'
    }
    throw 'Comando Docker no previsto en simulacion'
}
function Get-NetTCPConnection { param($State,$LocalPort) return [pscustomobject]@{OwningProcess=12345;LocalAddress='127.0.0.1'} }
function Get-Process { param($Id) return [pscustomobject]@{ProcessName='java'} }
function Get-Credential { param($Message) return New-Object Management.Automation.PSCredential('fixture',(ConvertTo-SecureString 'solo-fixture-sin-red' -AsPlainText -Force)) }
function Invoke-RestMethod {
    param($Uri,$Method,$Headers,$WebSession,$TimeoutSec,$MaximumRedirection,$ErrorAction)
    $global:inicioFixtureHttp++
    if ($Method -ne 'GET' -or $MaximumRedirection -ne 0) { throw 'Escritura/redirect prohibido en comprobacion' }
    if ($Uri -like '*/auth/me') { return [pscustomobject]@{id=1;activo=$true;rol=$global:inicioFixtureRol} }
    if ($Uri -like '*/auth/csrf') {
        $WebSession.Cookies.Add([uri]$Uri,(New-Object Net.Cookie('XSRF-TOKEN','cookie-fixture','/')))
        return [pscustomobject]@{headerName='X-XSRF-TOKEN';parameterName='_csrf';token='fixture'}
    }
    # Reproducir el contenedor JSON que devuelve Invoke-RestMethod, incluso [].
    if ($Uri -like '*/api/clientes?*') { Write-Output -NoEnumerate $global:inicioFixtureClientes; return }
    if ($Uri -like '*/api/guias?*') { return $null }
    throw 'Endpoint no previsto en simulacion'
}
function Invoke-WebRequest {
    param($Uri,$Method,$Headers,$WebSession,$TimeoutSec,$MaximumRedirection,$ContentType,$Body,[switch]$UseBasicParsing)
    if ($Method -ne 'POST' -or $Uri -notmatch '/api/auth/(login|logout)$' -or $Headers.Authorization -or !$Headers['X-XSRF-TOKEN']) { throw 'Transporte de sesion no previsto' }
    if ($Uri -like '*/login') { $WebSession.Cookies.Add([uri]$Uri,(New-Object Net.Cookie('JSESSIONID','sesion-fixture','/'))) }
    return [pscustomobject]@{StatusCode=204}
}
& "$PSScriptRoot/datos-inicio.ps1" -Accion plan -Lote UX021-VALIDACION | Out-Null
Afirmar ($global:inicioFixtureHttp -eq 0 -and $global:inicioFixtureDocker -eq 0) 'plan por defecto sin conexiones'
Debe-Fallar { & "$PSScriptRoot/datos-inicio.ps1" -Accion cargar -Lote UX021-VALIDACION } 'carga requiere confirmacion explicita de base'
Afirmar ($global:inicioFixtureDocker -eq 0) 'sin confirmacion ni siquiera consulta Docker'
$global:inicioFixtureBase=$false
Debe-Fallar { & "$PSScriptRoot/datos-inicio.ps1" -Accion comprobar -Lote UX021-VALIDACION } 'SQL no acreditado bloquea antes de HTTP'
Afirmar ($global:inicioFixtureHttp -eq 0) 'no autentica ante SQL no acreditado'
$global:inicioFixtureBase=$true; $global:inicioFixtureRol='VENDEDOR'
Debe-Fallar { & "$PSScriptRoot/datos-inicio.ps1" -Accion comprobar -Lote UX021-VALIDACION } 'rechaza vendedor'
$global:inicioFixtureRol='ADMINISTRADOR'
& "$PSScriptRoot/datos-inicio.ps1" -Accion comprobar -Lote UX021-VALIDACION
Afirmar ($global:inicioFixtureHttp -gt 2) 'preflight completo con lecturas simuladas'
Afirmar (!(Test-Path (Join-Path (Split-Path $PSScriptRoot -Parent) '.local/datos-inicio/UX021-VALIDACION.estado.json'))) 'comprobar no crea diario de carga'
$global:inicioFixtureClientes = @([pscustomobject]@{id=71;nombre='PRUEBA UX021-VALIDACION A - Deuda sin pagos'})
$mensajeConflicto = ''
try { & "$PSScriptRoot/datos-inicio.ps1" -Accion comprobar -Lote UX021-VALIDACION } catch { $mensajeConflicto = $_.Exception.Message }
Afirmar ($mensajeConflicto -like 'Nombre de prueba preexistente sin diario.*') 'un cliente real en array sigue bloqueando sin diario'
$global:inicioFixtureClientes = @([pscustomobject]@{id=71;nombre='Duplicado 1'},[pscustomobject]@{id=72;nombre='Duplicado 2'})
Debe-Fallar { & "$PSScriptRoot/datos-inicio.ps1" -Accion comprobar -Lote UX021-VALIDACION } 'varios clientes siguen bloqueando sin diario'
$global:inicioFixtureClientes = @()
$astApi = [Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot 'datos-inicio.ps1'), [ref]$null, [ref]$null)
$funcApi = $astApi.Find({param($n) $n -is [Management.Automation.Language.FunctionDefinitionAst] -and $n.Name -eq 'Api'},$true)
. ([scriptblock]::Create($funcApi.Extent.Text))
# ErrorResponse usa StatusCode sin depender del tipo concreto del cliente HTTP.
if (-not ('ErrorDatosFixture' -as [type])) {
    Add-Type -TypeDefinition 'public class RespuestaDatosFixture { public int StatusCode {get;set;} } public class ErrorDatosFixture : System.Exception { public RespuestaDatosFixture Response {get;set;} public ErrorDatosFixture(int codigo) : base("detalle-interno-no-publicable") { Response=new RespuestaDatosFixture {StatusCode=codigo}; } }'
}
$global:datosFixtureCsrfValido=$true
function Invoke-RestMethod {
    param($Uri,$Method,$Headers,$WebSession,$TimeoutSec,$MaximumRedirection,$ErrorAction,$Body,$ContentType)
    if ($Method -eq 'GET' -and $Uri -like '*/auth/csrf') {
        if (!$global:datosFixtureCsrfValido) {return [pscustomobject]@{headerName='OTRA';parameterName='_csrf';token='valor-token-fixture'}}
        return [pscustomobject]@{headerName='X-XSRF-TOKEN';parameterName='_csrf';token='valor-token-fixture'}
    }
    $global:datosFixtureIntentos++
    throw (New-Object ErrorDatosFixture($global:datosFixtureCodigo))
}
$origen='http://localhost:8484'; $sesion=New-Object Microsoft.PowerShell.Commands.WebRequestSession
$sesion.Cookies.Add([uri]$origen,(New-Object Net.Cookie('XSRF-TOKEN','valor-cookie-fixture','/')))
$headers=@{'X-XSRF-TOKEN'='valor-token-fixture'}
foreach ($codigoHttp in @(401,403,409)) {
    $global:datosFixtureCodigo=$codigoHttp; $global:datosFixtureIntentos=0; $mensajeHttp=''
    try { Api POST '/api/clientes' '{"nombre":"fixture"}' 'clave-fixture' } catch { $mensajeHttp=$_.Exception.Message }
    Afirmar ($mensajeHttp -like "*HTTP $codigoHttp*Metodo=POST; ruta=/api/clientes.*") "identifica operacion HTTP $codigoHttp"
    Afirmar ($global:datosFixtureIntentos -eq 1) "no reintenta HTTP $codigoHttp"
    Afirmar ($mensajeHttp -notmatch 'valor-basic-fixture|valor-token-fixture|valor-cookie-fixture|detalle-interno-no-publicable') "sin secretos HTTP $codigoHttp"
    if ($codigoHttp -eq 403) { Afirmar ($mensajeHttp -like '*TokenCsrfPresente=True; CookieCsrfPresente=True*') '403 informa presencia sin atribuir causa' }
}
$global:datosFixtureIntentos=0; $global:datosFixtureCsrfValido=$false
Debe-Fallar { Api POST '/api/clientes' '{}' 'clave-fixture' } 'CSRF renovado invalido bloquea antes del POST'
Afirmar ($global:datosFixtureIntentos -eq 0) 'no escribe si falla renovacion CSRF'
$global:datosFixtureCsrfValido=$true; $sesion.Cookies=New-Object Net.CookieContainer
Debe-Fallar { Api POST '/api/clientes' '{}' 'clave-fixture' } 'cookie ausente bloquea antes del POST'
Afirmar ($global:datosFixtureIntentos -eq 0) 'no escribe sin cookie'
$headers.Clear(); $sesion=$null
$reloj.Stop()
Write-Host "$script:pruebas validaciones aprobadas en $($reloj.Elapsed.TotalSeconds.ToString('F2')) s. Sin acceso a red/base."
