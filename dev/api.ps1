param(
    [ValidateSet('verificar','crear-vendedor','crear-lector')]
    [string]$Accion = 'verificar',
    [switch]$ViaFrontend
)
$ErrorActionPreference = 'Stop'
$origen = if ($ViaFrontend) { 'http://localhost:4200' } else { 'http://localhost:8484' }
$credencial = Get-Credential -Message 'Cuenta Lionsun DE DESARROLLO (administrador para crear usuarios)'
if (!$credencial) { throw 'No se proporcionaron credenciales.' }
$headers = $null
$csrf = $null
$body = $null
$password = $null
try {
    $texto = '{0}:{1}' -f $credencial.UserName,$credencial.GetNetworkCredential().Password
    $headers = @{ Authorization = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($texto)); 'X-Requested-With' = 'XMLHttpRequest' }
    $texto = $null
    $me = Invoke-RestMethod "$origen/api/auth/me" -Headers $headers -SessionVariable sesion -TimeoutSec 20
    if (!$me.activo -or $me.rol -notin @('ADMINISTRADOR','VENDEDOR','LECTOR')) { throw 'Identidad inesperada.' }
    $csrf = Invoke-RestMethod "$origen/api/auth/csrf" -Headers $headers -WebSession $sesion -TimeoutSec 20
    if ($csrf.headerName -ne 'X-XSRF-TOKEN' -or $csrf.parameterName -ne '_csrf' -or !$csrf.token) { throw 'Contrato CSRF inesperado.' }
    Write-Host "Identidad activa verificada: $($me.username), rol $($me.rol). CSRF recibido (no se muestra)."
    if ($Accion -eq 'verificar') {
        $codigo = 0
        # WebRequestSession puede conservar cabeceras de peticiones anteriores.
        $sesion.Headers.Remove('Authorization')
        try { Invoke-RestMethod "$origen/api/auth/me" -Headers @{ 'X-Requested-With' = 'XMLHttpRequest' } -WebSession $sesion -TimeoutSec 20 | Out-Null }
        catch { if ($_.Exception.Response) { $codigo = [int]$_.Exception.Response.StatusCode } }
        if ($codigo -ne 401) { throw 'Sin Basic no se obtuvo el 401 esperado.' }
        $reingreso = Invoke-RestMethod "$origen/api/auth/me" -Headers $headers -WebSession $sesion -TimeoutSec 20
        if ($reingreso.id -ne $me.id) { throw 'Reingreso inesperado.' }
        Write-Host 'Sin Basic: 401. Reenviando Basic: identidad recuperada. Es una comprobacion HTTP, no un logout de navegador.'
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
    if ($headers) { $headers.Clear() }
    if ($sesion) { $sesion.Headers.Clear() }
    $csrf = $null; $body = $null; $password = $null; $credencial = $null; $sesion = $null
}
