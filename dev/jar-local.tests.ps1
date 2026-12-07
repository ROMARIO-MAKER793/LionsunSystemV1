$ErrorActionPreference = 'Stop'
$archivo = Join-Path $PSScriptRoot 'jar-local.ps1'
$errores = $null
$ast = [Management.Automation.Language.Parser]::ParseFile($archivo, [ref]$null, [ref]$errores)
if ($errores.Count) { throw 'Errores de sintaxis en jar-local.ps1.' }
foreach ($funcion in $ast.FindAll({ param($n) $n -is [Management.Automation.Language.FunctionDefinitionAst] }, $false)) {
    . ([scriptblock]::Create($funcion.Extent.Text))
}
$script:casosJarLocal = 0
function Afirmar-JarLocal([bool]$Valor, [string]$Mensaje) {
    if (!$Valor) { throw $Mensaje }
    $script:casosJarLocal++
}
function Rechaza-JarLocal([scriptblock]$Accion) {
    $rechazo = $false
    try { & $Accion | Out-Null } catch { $rechazo = $true }
    Afirmar-JarLocal $rechazo 'No se rechazo una entrada peligrosa o incompleta.'
}

# Solo se evalua la guarda con memoria sintetica; no se inicia Java, Node, SQL ni Maven.
function Get-CimInstance { param($ClassName) [pscustomobject]@{ FreePhysicalMemory = $script:libreJarLocal * 1024 } }
foreach ($libre in @(433,511,1024,1535)) {
    $script:libreJarLocal = $libre
    Rechaza-JarLocal { Comprobar-MemoriaJarLocal }
}
$script:libreJarLocal = 1536
Afirmar-JarLocal ((Comprobar-MemoriaJarLocal) -eq 1536) 'Umbral incorrecto.'

$urlPruebas = 'jdbc:sqlserver://127.0.0.1:14333;databaseName=LionsunSystemV1_Pruebas;encrypt=true;trustServerCertificate=true'
Comprobar-BaseJarLocal $urlPruebas 'fixture' 'clave-no-real'
Afirmar-JarLocal $true 'Debe admitir exclusivamente el destino de pruebas documentado.'
foreach ($urlInvalida in @('', $urlPruebas.Replace('_Pruebas','_Operativa'),
        $urlPruebas.Replace('127.0.0.1','192.0.2.1'), $urlPruebas.Replace('14333','11433'),
        "$urlPruebas;databaseName=LionsunSystemV1_Operativa", "$urlPruebas;password=no-real")) {
    Rechaza-JarLocal { Comprobar-BaseJarLocal $urlInvalida 'fixture' 'clave-no-real' }
}
Rechaza-JarLocal { Comprobar-BaseJarLocal $urlPruebas '' 'clave-no-real' }
Rechaza-JarLocal { Comprobar-BaseJarLocal $urlPruebas 'fixture' '' }

$previo = $env:SPRING_APPLICATION_JSON
try {
    $env:SPRING_APPLICATION_JSON = '{"spring":{"flyway":{"enabled":true}}}'
    Rechaza-JarLocal { Comprobar-EntornoJarLocal }
} finally { $env:SPRING_APPLICATION_JSON = $previo }
$previaUrl = $env:LIONSUN_DB_URL
$previoUsuario = $env:LIONSUN_DB_USERNAME
$previaClave = $env:LIONSUN_DB_PASSWORD
try {
    $env:LIONSUN_DB_URL = $urlPruebas.Replace('_Pruebas','_Operativa')
    $env:LIONSUN_DB_USERNAME = 'fixture'
    $env:LIONSUN_DB_PASSWORD = 'clave-no-real'
    $rechazoBase = $false
    try { & $archivo -Accion iniciar -JavaHome 'JDK_INEXISTENTE' -Jar 'JAR_INEXISTENTE' }
    catch { $rechazoBase = $_.Exception.Message -match 'solo admite.*Pruebas' }
    Afirmar-JarLocal $rechazoBase 'La entrada completa debe rechazar Operativa antes de comprobar Java, JAR o conectar a SQL.'
} finally {
    $env:LIONSUN_DB_URL = $previaUrl
    $env:LIONSUN_DB_USERNAME = $previoUsuario
    $env:LIONSUN_DB_PASSWORD = $previaClave
}

Afirmar-JarLocal ((Argumento-NativoJarLocal 'C:\Java 21\bin\java.exe') -ceq '"C:\Java 21\bin\java.exe"') 'Quoting de ruta con espacios incorrecto.'
Afirmar-JarLocal ((Argumento-NativoJarLocal 'carpeta con espacio\') -ceq '"carpeta con espacio\\"') 'Quoting de barra final incorrecto.'

# Verificar rechazo de JAR antiguos y de artefactos sin assets, sin cargar ninguna clase Java.
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
$carpeta = Join-Path (Split-Path $PSScriptRoot -Parent) ('target/jar-local-guardas/' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $carpeta | Out-Null
# Prueba real de quoting y exit code con cmd.exe; no inicia herramientas de desarrollo.
Ejecutar-ProcesoJarLocal $env:ComSpec @('/d','/s','/c','echo JAR_LOCAL_CMD_OK') $carpeta (Join-Path $carpeta 'cmd')
Afirmar-JarLocal (([string](Get-Content -Raw (Join-Path $carpeta 'cmd.stdout.log'))).Trim() -ceq 'JAR_LOCAL_CMD_OK') 'cmd.exe no interpreto correctamente el comando.'
Rechaza-JarLocal { Ejecutar-ProcesoJarLocal $env:ComSpec @('/d','/s','/c','exit /b 7') $carpeta (Join-Path $carpeta 'error') }
Rechaza-JarLocal { Linea-ProcesoJarLocal $env:ComSpec @('/d','/s','/c','echo uno & echo dos') }
# Simular presion durante un build, sin iniciar ni terminar procesos reales.
$script:procesoSimuladoJar = [pscustomobject]@{ Handle=1; Id=424242; HasExited=$false; Dispuesto=$false }
$script:procesoSimuladoJar | Add-Member ScriptMethod WaitForExit { param($Milisegundos) return $false }
$script:procesoSimuladoJar | Add-Member ScriptMethod Dispose { $this.Dispuesto=$true }
function Start-Process {
    param($FilePath,$ArgumentList,$WorkingDirectory,$WindowStyle,$RedirectStandardOutput,$RedirectStandardError,[switch]$PassThru)
    $script:libreJarLocal = 433
    return $script:procesoSimuladoJar
}
function taskkill.exe { $script:terminacionJar = $args -join ' '; $script:procesoSimuladoJar.HasExited=$true }
try {
    $presionDetectadaJar = $false
    try { Ejecutar-ProcesoJarLocal 'proceso-simulado.exe' @('build') $carpeta (Join-Path $carpeta 'simulado') }
    catch { $presionDetectadaJar = $_.Exception.Message -match 'Presion de memoria' }
    Afirmar-JarLocal $presionDetectadaJar 'Debe detener la etapa al detectar memoria baja durante la ejecucion.'
    Afirmar-JarLocal ($script:terminacionJar -ceq '/PID 424242 /T /F' -and $script:procesoSimuladoJar.Dispuesto) 'Solo debe terminar y liberar el proceso propio simulado.'
} finally {
    Remove-Item Function:Start-Process
    Remove-Item Function:taskkill.exe
    $script:libreJarLocal = 1536
}
function Crear-ZipJarLocal([string]$Nombre, [hashtable]$Entradas) {
    $ruta = Join-Path $carpeta $Nombre
    $zip = [IO.Compression.ZipFile]::Open($ruta, [IO.Compression.ZipArchiveMode]::Create)
    try {
        foreach ($nombreEntrada in $Entradas.Keys) {
            $escritor = [IO.StreamWriter]::new($zip.CreateEntry($nombreEntrada).Open())
            try { $escritor.Write($Entradas[$nombreEntrada]) } finally { $escritor.Dispose() }
        }
    } finally { $zip.Dispose() }
    return $ruta
}
$entradas = @{
    'META-INF/MANIFEST.MF' = "Main-Class: org.springframework.boot.loader.launch.JarLauncher`r`nStart-Class: com.lionsun.LionsunSystemV1Application`r`n"
    'BOOT-INF/classes/application.properties' = '# fixture'
    'BOOT-INF/classes/com/lionsun/configuracion/ControladorFrontend.class' = 'fixture-no-ejecutable'
    'BOOT-INF/classes/static/ui/index.html' = '<base href="/"><app-root></app-root><script src="/ui/main-TEST.js"></script>'
}
$incompleto = Crear-ZipJarLocal 'incompleto.zip' $entradas
Rechaza-JarLocal { Comprobar-ContenidoJarLocal $incompleto }
$entradas['BOOT-INF/classes/static/ui/main-TEST.js'] = '// fixture'
$completo = Crear-ZipJarLocal 'estructura.zip' $entradas
Comprobar-ContenidoJarLocal $completo
Afirmar-JarLocal $true 'La estructura de empaquetado deberia ser aceptada; no demuestra ejecutabilidad.'
$indiceFixture = Comprobar-ContenidoJarLocal $completo -DevolverIndice
Afirmar-JarLocal ($indiceFixture -ceq $entradas['BOOT-INF/classes/static/ui/index.html']) 'Debe poder contrastar el HTML HTTP con el indice exacto del artefacto.'
$entradas['BOOT-INF/classes/static/ui/fixture.js'] = '// no debe empaquetarse'
$conFixture = Crear-ZipJarLocal 'fixture.zip' $entradas
Rechaza-JarLocal { Comprobar-ContenidoJarLocal $conFixture }
$entradas.Remove('BOOT-INF/classes/static/ui/fixture.js')
$entradas.Remove('BOOT-INF/classes/com/lionsun/configuracion/ControladorFrontend.class')
$obsoleto = Crear-ZipJarLocal 'obsoleto.zip' $entradas
Rechaza-JarLocal { Comprobar-ContenidoJarLocal $obsoleto }

Write-Host "$script:casosJarLocal comprobaciones aprobadas; memoria sintetica, destino SQL, estructura ZIP y cmd.exe minimo. Sin Java, Maven, Angular, Docker ni conexiones SQL."
