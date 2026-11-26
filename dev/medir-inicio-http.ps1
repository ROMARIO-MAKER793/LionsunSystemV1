param(
 [switch]$ViaFrontend,
 [ValidateRange(1,10)][int]$Rondas=1,
 [datetime]$FechaReferencia=[datetime]::MinValue,
 [ValidateSet('baseline-auto','afinidad-0-2','reversion-auto')][string]$Fase='baseline-auto'
)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'sesion-api.ps1')
$origen=if($ViaFrontend){'http://localhost:4200'}else{'http://localhost:8484'}
$cred=Get-Credential -Message 'Medicion de solo lectura: administrador o lector de desarrollo'
if(!$cred){throw 'No se proporciono credencial local'}
$h=@{};$s=New-Object Microsoft.PowerShell.Commands.WebRequestSession
try {
 $cronometroLogin=[Diagnostics.Stopwatch]::StartNew()
 $token=Iniciar-SesionApi $origen $s $cred
 $cronometroLogin.Stop(); $cred=$null; $token=$null
 [pscustomobject]@{fase=$Fase;paso='Login';origen=$origen;ruta='/api/auth/login';status=204;total_cliente_ms=[math]::Round($cronometroLogin.Elapsed.TotalMilliseconds,1);alcance='csrf+login+renovacion-csrf'} | ConvertTo-Json -Compress
 $h['X-Requested-With']='XMLHttpRequest'
 $me=Invoke-RestMethod "$origen/api/auth/me" -Method Get -Headers $h -WebSession $s -TimeoutSec 45 -MaximumRedirection 0
 if(!$me.activo -or $me.rol -notin @('ADMINISTRADOR','LECTOR')){throw 'Rol no autorizado para reportes'}
 $zona=[TimeZoneInfo]::FindSystemTimeZoneById('SA Pacific Standard Time')
 $hoy=[TimeZoneInfo]::ConvertTimeFromUtc([datetime]::UtcNow,$zona).Date
 if($FechaReferencia -ne [datetime]::MinValue){$hoy=$FechaReferencia.Date}
 $rangos=@(@{nombre='Hoy-inicial';desde=$hoy;hasta=$hoy},@{nombre='Ayer';desde=$hoy.AddDays(-1);hasta=$hoy.AddDays(-1)},@{nombre='7-dias';desde=$hoy.AddDays(-6);hasta=$hoy},@{nombre='Hoy-repetido';desde=$hoy;hasta=$hoy})
 for($ronda=1;$ronda -le $Rondas;$ronda++) {
 foreach($r in $rangos) {
  $desde=$r.desde.ToString('yyyy-MM-dd');$hasta=$r.hasta.ToString('yyyy-MM-dd')
  foreach($ruta in @("/api/admin/reportes/resumen?desde=$desde&hasta=$hasta",'/api/admin/reportes/deudores?orden=DEUDA&page=0&size=5',"/api/admin/reportes/cobranzas?desde=$desde&hasta=$hasta&page=0&size=5")) {
   $reloj=[Diagnostics.Stopwatch]::StartNew();$status=0
   try {$respuesta=Invoke-WebRequest "$origen$ruta" -Method Get -UseBasicParsing -Headers $h -WebSession $s -TimeoutSec 45 -MaximumRedirection 0; $status=[int]$respuesta.StatusCode}
   catch {if($_.Exception.Response){$status=[int]$_.Exception.Response.StatusCode}}
   finally {$reloj.Stop();$respuesta=$null}
   [pscustomobject]@{fase=$Fase;ronda=$ronda;instanteUtc=[datetime]::UtcNow.ToString('o');paso=$r.nombre;origen=$origen;ruta=$ruta;status=$status;total_cliente_ms=[math]::Round($reloj.Elapsed.TotalMilliseconds,1)} | ConvertTo-Json -Compress
   if($status -ne 200){throw 'Medicion detenida por fallo HTTP; no se reintenta'}
  }
 }
 }
} finally {
 if ($s.Cookies.GetCookies([uri]$origen)['JSESSIONID']) {
  $cronometroLogout=[Diagnostics.Stopwatch]::StartNew(); $cerrada=Cerrar-SesionApi $origen $s; $cronometroLogout.Stop()
  [pscustomobject]@{fase=$Fase;paso='Logout';origen=$origen;ruta='/api/auth/logout';status=$(if($cerrada){204}else{0});total_cliente_ms=[math]::Round($cronometroLogout.Elapsed.TotalMilliseconds,1);alcance='csrf+logout'} | ConvertTo-Json -Compress
 }
 $h.Clear();$s.Headers.Clear();$s.Cookies=New-Object Net.CookieContainer;$cred=$null;$texto=$null;$me=$null
}
