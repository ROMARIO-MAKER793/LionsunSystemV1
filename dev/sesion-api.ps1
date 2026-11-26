# Transporte de autenticación compartido. Solo endpoints de sesión; sin escrituras comerciales.
function Validar-OrigenSesion([string]$Origen) {
    $uriSesion = [uri]$Origen
    if (!$uriSesion.IsAbsoluteUri -or $uriSesion.Scheme -notin @('http','https') -or
        $uriSesion.Host -notin @('localhost','127.0.0.1','::1') -or $uriSesion.UserInfo -or
        $uriSesion.AbsolutePath -ne '/' -or $uriSesion.Query -or $uriSesion.Fragment) { throw 'Origen de sesion no permitido.' }
}
function Obtener-CsrfSesion([string]$Origen, $Sesion, [int]$TimeoutSec=45) {
    Validar-OrigenSesion $Origen
    $Sesion.Headers.Clear()
    $tokenSesion = Invoke-RestMethod "$Origen/api/auth/csrf" -Method Get -WebSession $Sesion -Headers @{'X-Requested-With'='XMLHttpRequest'} -TimeoutSec $TimeoutSec -MaximumRedirection 0
    $Sesion.Headers.Clear()
    if ($tokenSesion.headerName -cne 'X-XSRF-TOKEN' -or $tokenSesion.parameterName -cne '_csrf' -or !$tokenSesion.token -or
        !$Sesion.Cookies.GetCookies([uri]$Origen)['XSRF-TOKEN']) { throw 'Contrato CSRF de sesion invalido.' }
    return $tokenSesion
}
function Iniciar-SesionApi([string]$Origen, $Sesion, [Management.Automation.PSCredential]$Credencial, [int]$TimeoutSec=45) {
    Validar-OrigenSesion $Origen
    $formularioSesion=$null; $tokenSesion=$null; $cabecerasSesion=@{}
    try {
        if (!$Credencial) { throw 'Falta credencial local.' }
        $tokenSesion=Obtener-CsrfSesion $Origen $Sesion $TimeoutSec
        $cabecerasSesion=@{'X-Requested-With'='XMLHttpRequest';'X-XSRF-TOKEN'=$tokenSesion.token}
        $formularioSesion='username='+[uri]::EscapeDataString($Credencial.UserName.Trim())+'&password='+[uri]::EscapeDataString($Credencial.GetNetworkCredential().Password)
        $respuestaSesion=Invoke-WebRequest "$Origen/api/auth/login" -Method Post -UseBasicParsing -WebSession $Sesion -Headers $cabecerasSesion -ContentType 'application/x-www-form-urlencoded; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($formularioSesion)) -TimeoutSec $TimeoutSec -MaximumRedirection 0
        if ([int]$respuestaSesion.StatusCode -ne 204 -or !$Sesion.Cookies.GetCookies([uri]$Origen)['JSESSIONID']) { throw 'Login de sesion no confirmado.' }
        return Obtener-CsrfSesion $Origen $Sesion $TimeoutSec
    } catch {
        $codigoSesion=if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
        throw "Inicio de sesion detenido (HTTP $codigoSesion). Sin reintento automatico."
    } finally {
        $Sesion.Headers.Clear()
        $cabecerasSesion.Clear(); $formularioSesion=$null; $tokenSesion=$null; $respuestaSesion=$null
    }
}
function Cerrar-SesionApi([string]$Origen, $Sesion, [int]$TimeoutSec=45) {
    try {
        $tokenSesion=Obtener-CsrfSesion $Origen $Sesion $TimeoutSec
        $respuestaSesion=Invoke-WebRequest "$Origen/api/auth/logout" -Method Post -UseBasicParsing -WebSession $Sesion -Headers @{'X-Requested-With'='XMLHttpRequest';'X-XSRF-TOKEN'=$tokenSesion.token} -TimeoutSec $TimeoutSec -MaximumRedirection 0
        return [int]$respuestaSesion.StatusCode -eq 204
    } catch { return $false } # El llamador puede informar cierre no confirmado, sin filtrar excepciones.
    finally { $Sesion.Headers.Clear(); $tokenSesion=$null; $respuestaSesion=$null }
}
