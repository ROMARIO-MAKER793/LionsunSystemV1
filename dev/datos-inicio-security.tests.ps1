param([Parameter(Mandatory=$true)][int]$Puerto)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'sesion-api.ps1')
$origen="http://127.0.0.1:$Puerto"
$sesion=New-Object Microsoft.PowerShell.Commands.WebRequestSession
$headers=@{'X-Requested-With'='XMLHttpRequest'}
$ast=[Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot 'datos-inicio.ps1'),[ref]$null,[ref]$null)
$func=$ast.Find({param($n) $n -is [Management.Automation.Language.FunctionDefinitionAst] -and $n.Name -eq 'Api'},$true)
. ([scriptblock]::Create($func.Extent.Text))
function Credencial-Fixture([string]$Nombre) { return New-Object Management.Automation.PSCredential($Nombre,(ConvertTo-SecureString 'fixture-password' -AsPlainText -Force)) }
function Probar-Rechazo([string]$Caso,[hashtable]$Cabeceras,[int]$Esperado,[string]$Ruta='/api/clientes',[string]$Metodo='POST',$Navegacion=$sesion) {
 $codigo=0
 $Navegacion.Headers.Clear()
 try { Invoke-RestMethod "$origen$Ruta" -Method $Metodo -WebSession $Navegacion -Headers $Cabeceras -TimeoutSec 10 -MaximumRedirection 0 | Out-Null }
 catch { if($_.Exception.Response){$codigo=[int]$_.Exception.Response.StatusCode} }
 if($codigo -ne $Esperado){throw "Caso ${Caso}: status inesperado $codigo"}
}
try {
 $csrf=Iniciar-SesionApi $origen $sesion (Credencial-Fixture 'fixture-admin') 10
 $me=Api GET '/api/auth/me'
 for($i=0;$i -lt 19;$i++) {
  Api GET '/api/auth/me' | Out-Null
  $ruta=@('/api/clientes','/api/guias','/api/cobranzas')[$i%3]
  $r=Api POST $ruta '{}' "fixture:$i"
  if(!$r.operacionId){throw 'Falta recibo de fixture'}
 }
 Probar-Rechazo 'sin-token' @{} 403
 Probar-Rechazo 'token-invalido' @{'X-XSRF-TOKEN'='invalido'} 403
 $cookie=$sesion.Cookies.GetCookies([uri]$origen)['XSRF-TOKEN']
 Probar-Rechazo 'cookie-sin-mascara' @{'X-XSRF-TOKEN'=$cookie.Value} 403
 Probar-Rechazo 'sin-sesion' @{} 401 '/api/auth/me' 'GET' (New-Object Microsoft.PowerShell.Commands.WebRequestSession)
 # Una lectura ya no vuelve a autenticar ni elimina la cookie CSRF.
 $vigente=Obtener-CsrfSesion $origen $sesion 10
 Api GET '/api/auth/me' | Out-Null
 $r=Invoke-RestMethod "$origen/api/clientes" -Method Post -WebSession $sesion -Headers @{'X-XSRF-TOKEN'=$vigente.token} -TimeoutSec 10
 if(!$r.operacionId){throw 'Token vigente no sobrevive al GET'}
 $lector=New-Object Microsoft.PowerShell.Commands.WebRequestSession
 $tokenLector=Iniciar-SesionApi $origen $lector (Credencial-Fixture 'fixture-lector') 10
 Probar-Rechazo 'lector-token-valido' @{'X-XSRF-TOKEN'=$tokenLector.token} 403 '/api/clientes' 'POST' $lector
 if(!(Cerrar-SesionApi $origen $lector 10)){throw 'Logout lector no confirmado'}
 $idAnterior=$sesion.Cookies.GetCookies([uri]$origen)['JSESSIONID'].Value
 if(!(Cerrar-SesionApi $origen $sesion 10)){throw 'Logout administrador no confirmado'}
 $replay=New-Object Microsoft.PowerShell.Commands.WebRequestSession
 $replay.Cookies.Add([uri]$origen,(New-Object Net.Cookie('JSESSIONID',$idAnterior,'/')))
 Probar-Rechazo 'replay-sesion-cerrada' @{} 401 '/api/auth/me' 'GET' $replay
 Write-Host 'SEGURIDAD_OK: sesiones, token enmascarado, cookie, GET estable, roles y logout; sin persistencia.'
} finally { $headers.Clear(); $sesion.Cookies=New-Object Net.CookieContainer; $csrf=$null; $idAnterior=$null }
