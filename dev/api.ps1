param(
    [ValidateSet('verificar','crear-vendedor','crear-lector')]
    [string]$Accion = 'verificar',
    [switch]$ViaFrontend
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'sesion-api.ps1')
$origen = if ($ViaFrontend) { 'http://localhost:4200' } else { 'http://localhost:8484' }
$credencial = Get-Credential -Message 'Cuenta Lionsun DE DESARROLLO (administrador para crear usuarios)'
if (!$credencial) { throw 'No se proporcionaron credenciales.' }
$headers = $null
$csrf = $null
$body = $null
$password = $null
try {
    $headers = @{ 'X-Requested-With' = 'XMLHttpRequest' }
    $sesion = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $csrf = Iniciar-SesionApi $origen $sesion $credencial 20
    $credencial = $null
    $me = Invoke-RestMethod "$origen/api/auth/me" -Headers $headers -WebSession $sesion -TimeoutSec 20
    if (!$me.activo -or $me.rol -notin @('ADMINISTRADOR','VENDEDOR','LECTOR')) { throw 'Identidad inesperada.' }
    $csrf = Invoke-RestMethod "$origen/api/auth/csrf" -Headers $headers -WebSession $sesion -TimeoutSec 20
    if ($csrf.headerName -ne 'X-XSRF-TOKEN' -or $csrf.parameterName -ne '_csrf' -or !$csrf.token) { throw 'Contrato CSRF inesperado.' }
    Write-Host "Identidad activa verificada: $($me.username), rol $($me.rol). CSRF recibido (no se muestra)."
    if ($Accion -eq 'verificar') {
        $codigo = 0
        $reutilizada = Invoke-RestMethod "$origen/api/auth/me" -Headers $headers -WebSession $sesion -TimeoutSec 20
        if ($reutilizada.id -ne $me.id) { throw 'Sesion inesperada.' }
        if (!(Cerrar-SesionApi $origen $sesion 20)) { throw 'Logout del servidor no confirmado.' }
        try { Invoke-RestMethod "$origen/api/auth/me" -Headers @{ 'X-Requested-With' = 'XMLHttpRequest' } -WebSession $sesion -TimeoutSec 20 | Out-Null }
        catch { if ($_.Exception.Response) { $codigo = [int]$_.Exception.Response.StatusCode } }
        if ($codigo -ne 401) { throw 'La sesion cerrada no obtuvo el 401 esperado.' }
        Write-Host 'GET reutiliza sesion sin Basic. Logout del servidor confirmado; GET posterior: 401.'
    } else {
        if ($me.rol -ne 'ADMINISTRADOR') { throw 'Se requiere administrador de desarrollo.' }
        $nombre = Read-Host 'Nombre del nuevo usuario DE DESARROLLO'
        $username = Read-Host 'Username del nuevo usuario DE DESARROLLO'
        $segura = Read-Host 'Clave nueva (12+ caracteres, maximo 72 bytes UTF-8)' -AsSecureString
        $password = (New-Object System.Management.Automation.PSCredential('local', $segura)).GetNetworkCredential().Password
        $body = @{ nombre=$nombre; username=$username; password=$password } | ConvertTo-Json -Compress
        $headers[$csrf.headerName] = $csrf.token
        $ruta = if ($Accion -eq 'crear-lector') { '/api/admin/usuarios/lectores' } else { '/api/admin/usuarios' }
        $creado = Invoke-RestMethod "$origen$ruta" -Method Post -Headers $headers -WebSession $sesion -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body)) -TimeoutSec 20
        Write-Host "Usuario creado: $($creado.username), rol $($creado.rol)."
    }
} catch {
    # No imprimir la solicitud, el JSON de alta, cabeceras ni la excepcion completa.
    $codigo = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 'sin respuesta HTTP o verificacion fallida' }
    throw "La comprobacion/alta no termino correctamente ($codigo). Revisa servicios, rol y datos; no se reintenta automaticamente."
} finally {
    if ($sesion -and $sesion.Cookies.GetCookies([uri]$origen)['JSESSIONID']) {
        if (!(Cerrar-SesionApi $origen $sesion 20)) { Write-Warning 'No se confirmo el cierre de sesion del servidor.' }
    }
    if ($headers) { $headers.Clear() }
    if ($sesion) { $sesion.Headers.Clear() }
    $csrf = $null; $body = $null; $password = $null; $credencial = $null; $sesion = $null
}
