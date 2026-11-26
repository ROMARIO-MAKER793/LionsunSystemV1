$ErrorActionPreference='Stop'
$global:medidor03Cantidad=0; $global:medidor03Rol='ADMINISTRADOR'; $global:medidor03Error=0; $global:medidor02Login=0; $global:medidor02Logout=0
$comprobaciones=0
function Afirmar03([bool]$Valor,[string]$Descripcion){if(!$Valor){throw "FALLO: $Descripcion"};$script:comprobaciones++}
function Get-Credential {param($Message) New-Object Management.Automation.PSCredential('fixture',(ConvertTo-SecureString 'fixture-local-no-real' -AsPlainText -Force))}
function Invoke-RestMethod {
 param($Uri,$Method,$Headers,$WebSession,$TimeoutSec,$MaximumRedirection)
 if($Method -ne 'Get' -or $Uri -notmatch '^http://localhost:(8484|4200)/api/auth/(me|csrf)$'){throw 'Identidad/CSRF fuera de contrato'}
 if($Headers.Authorization){throw 'No se permite Basic'}
 if($Uri -like '*/csrf') {
  $WebSession.Cookies.Add([uri]$Uri,(New-Object Net.Cookie('XSRF-TOKEN','cookie-fixture','/')))
  return [pscustomobject]@{headerName='X-XSRF-TOKEN';parameterName='_csrf';token='token-fixture'}
 }
 return [pscustomobject]@{activo=$true;rol=$global:medidor03Rol}
}
if(-not ('ErrorMedidor03' -as [type])){
 Add-Type 'public class RespuestaMedidor03 { public int StatusCode {get;set;} } public class ErrorMedidor03 : System.Exception { public RespuestaMedidor03 Response {get;set;} public ErrorMedidor03(int status) : base("cuerpo-interno-fixture") { Response=new RespuestaMedidor03 {StatusCode=status}; } }'
}
function Invoke-WebRequest {
 param($Uri,$Method,[switch]$UseBasicParsing,$Headers,$WebSession,$TimeoutSec,$MaximumRedirection,$ContentType,$Body)
 if($Headers.Authorization -or $MaximumRedirection -ne 0){throw 'Basic/redirect no permitido'}
 if($Method -eq 'Post' -and $Uri -match '/api/auth/(login|logout)$') {
  if(!$Headers['X-XSRF-TOKEN']){throw 'Falta CSRF'}
  if($Uri -like '*/login'){
   if($ContentType -notlike 'application/x-www-form-urlencoded*'){throw 'Formato login incorrecto'}
   $global:medidor02Login++
   $WebSession.Cookies.Add([uri]$Uri,(New-Object Net.Cookie('JSESSIONID','sesion-fixture','/')))
  } else {$global:medidor02Logout++}
  return [pscustomobject]@{StatusCode=204}
 }
 if($Method -ne 'Get' -or $Uri -notmatch '^http://localhost:(8484|4200)/api/admin/reportes/(resumen|deudores|cobranzas)\?'){throw 'Transporte fuera de contrato de lectura'}
 if(!$WebSession.Cookies.GetCookies([uri]$Uri)['JSESSIONID']){throw 'Falta cookie de sesion'}
 $global:medidor03Cantidad++
 if($global:medidor03Error){throw (New-Object ErrorMedidor03($global:medidor03Error))}
 return [pscustomobject]@{StatusCode=200;Content='contenido-financiero-fixture'}
}
$archivo=Join-Path $PSScriptRoot 'medir-inicio-http.ps1'
$salida=@(& $archivo -Rondas 2 -FechaReferencia '2026-11-25')
$todas=@($salida | ForEach-Object {$_ | ConvertFrom-Json})
$filas=@($todas | Where-Object ruta -like '/api/admin/reportes/*')
Afirmar03 ($filas.Count -eq 24 -and $global:medidor03Cantidad -eq 24) 'dos rondas, doce GET por ronda'
Afirmar03 ($global:medidor02Login -eq 1 -and $global:medidor02Logout -eq 1) 'un login y un logout por ejecucion'
Afirmar03 (@($todas | Where-Object paso -eq 'Login').Count -eq 1 -and @($todas | Where-Object paso -eq 'Logout').Count -eq 1) 'mide acceso/cierre con alcance explicito'
Afirmar03 (@($filas | Where-Object status -ne 200).Count -eq 0) 'codigos 200 registrados'
Afirmar03 (@($filas | Where-Object origen -ne 'http://localhost:8484').Count -eq 0) 'directo fijo'
Afirmar03 (($filas | Where-Object paso -eq 'Hoy-inicial' | Select-Object -First 1).ruta -like '*desde=2026-11-25&hasta=2026-11-25') 'fecha reproducible'
Afirmar03 (($filas | Where-Object paso -eq '7-dias' | Select-Object -First 1).ruta -like '*desde=2026-11-19&hasta=2026-11-25') 'rango inclusivo'
Afirmar03 (@($filas | Where-Object {$_.total_cliente_ms -lt 0 -or !$_.instanteUtc}).Count -eq 0) 'tiempos y marcas'
Afirmar03 (($salida -join '') -notmatch 'fixture-local-no-real|Authorization|contenido-financiero-fixture|cuerpo-interno-fixture|token-fixture|cookie-fixture|sesion-fixture') 'salida sin credenciales, tokens, cookies ni cuerpos'
$global:medidor03Cantidad=0
$proxy=@(& $archivo -ViaFrontend -FechaReferencia '2026-11-25' -Fase afinidad-0-2 | ForEach-Object {$_ | ConvertFrom-Json} | Where-Object ruta -like '/api/admin/reportes/*')
Afirmar03 ($proxy.Count -eq 12 -and @($proxy | Where-Object origen -ne 'http://localhost:4200').Count -eq 0) 'proxy fijo'
Afirmar03 (@($proxy | Where-Object fase -ne 'afinidad-0-2').Count -eq 0) 'fase solo etiqueta, sin cambios de recursos'
$global:medidor03Rol='VENDEDOR';$global:medidor03Cantidad=0;$fallo=$false
try {& $archivo | Out-Null} catch {$fallo=$true}
Afirmar03 ($fallo -and $global:medidor03Cantidad -eq 0) 'vendedor no solicita reportes'
$global:medidor03Rol='LECTOR'
foreach($codigo in @(401,403,503)){
 $global:medidor03Error=$codigo;$global:medidor03Cantidad=0;$fallo=$false;$registradas=@()
 try {& $archivo | ForEach-Object {$registro=$_ | ConvertFrom-Json; if($registro.ruta -like '/api/admin/reportes/*'){$registradas+=$registro}}} catch {$fallo=$true}
 Afirmar03 ($fallo -and $global:medidor03Cantidad -eq 1) "HTTP $codigo detiene sin reintento"
 Afirmar03 ($registradas.Count -eq 1 -and $registradas[0].status -eq $codigo) "HTTP $codigo queda registrado"
}
Write-Host "$comprobaciones comprobaciones aprobadas con HTTP simulado. Sin red, SQL ni cambios de afinidad."
