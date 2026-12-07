param(
    [Parameter(Mandatory=$true)]
    [ValidateSet('compilar','probar-java','inspeccionar','iniciar','probar-http')][string]$Accion,
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$Jar,
    [ValidateRange(1024,65535)][int]$Puerto = 8484
)
$ErrorActionPreference = 'Stop'
$raizJarLocal = Split-Path $PSScriptRoot -Parent

function Comprobar-MemoriaJarLocal([int]$MinimoMiB = 1536) {
    $libreMiB = [math]::Floor((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory / 1024)
    if ($libreMiB -lt $MinimoMiB) {
        throw "Memoria insuficiente: $libreMiB MiB libres; se requieren $MinimoMiB MiB. No se inicia otra carga."
    }
    return $libreMiB
}

function Comprobar-EntornoJarLocal {
    $externas = @(Get-ChildItem Env: | Where-Object {
        $_.Name -match '^(SPRING_|LIONSUN_BOOTSTRAP_|JAVA_TOOL_OPTIONS$|JDK_JAVA_OPTIONS$|JDK_JAVAC_OPTIONS$|_JAVA_OPTIONS$|JAVA_OPTS$|NODE_OPTIONS$|MAVEN_ARGS$|MAVEN_OPTS$)'
    })
    if ($externas.Count) { throw 'Usar un proceso limpio sin overrides Spring, bootstrap, JVM o Maven. No se muestran valores.' }
}

function Resolver-JavaJarLocal([string]$RutaJdk) {
    if (!$RutaJdk) { throw 'Indicar -JavaHome o JAVA_HOME con un JDK 21 independiente del IDE.' }
    $javaLocal = Join-Path $RutaJdk 'bin/java.exe'
    if (!(Test-Path -LiteralPath $javaLocal -PathType Leaf)) { throw 'No existe java.exe en el JDK indicado.' }
    $versionLocal = @(& $javaLocal --version)
    if ($LASTEXITCODE -ne 0 -or ($versionLocal -join ' ') -notmatch '^(openjdk|java) 21[.\s]') { throw 'Se requiere Java 21.' }
    return (Resolve-Path -LiteralPath $javaLocal).Path
}

function Comprobar-BaseJarLocal([string]$Url, [string]$Usuario, [string]$Clave) {
    $esperada = 'jdbc:sqlserver://127.0.0.1:14333;databaseName=LionsunSystemV1_Pruebas;encrypt=true;trustServerCertificate=true'
    if ($Url -cne $esperada) {
        throw 'Este lanzador solo admite la URL documentada de LionsunSystemV1_Pruebas en loopback:14333. No se conecta a SQL.'
    }
    if ([string]::IsNullOrWhiteSpace($Usuario) -or [string]::IsNullOrEmpty($Clave)) {
        throw 'Faltan LIONSUN_DB_USERNAME y/o LIONSUN_DB_PASSWORD; no se muestran sus valores.'
    }
}

function Argumento-NativoJarLocal([string]$Valor) {
    # Quoting Win32 para Start-Process; no ejecuta PowerShell ni expande argumentos.
    return '"' + ([regex]::Replace($Valor, '(\\*)"', '$1$1\"') -replace '(\\+)$', '$1$1') + '"'
}

function Linea-ProcesoJarLocal([string]$Archivo, [string[]]$Argumentos) {
    if ($Archivo -ieq $env:ComSpec) {
        # cmd.exe no usa el quoting CRT de un ejecutable Win32. Solo comandos internos cerrados.
        if ($Argumentos.Count -ne 4 -or $Argumentos[0] -cne '/d' -or $Argumentos[1] -cne '/s' -or
            $Argumentos[2] -cne '/c' -or $Argumentos[3] -notmatch '^[A-Za-z0-9_./=,: -]+$') {
            throw 'Argumentos cmd inesperados. No se ejecuta el proceso.'
        }
        return '/d /s /c "' + $Argumentos[3] + '"'
    }
    return ($Argumentos | ForEach-Object { Argumento-NativoJarLocal $_ }) -join ' '
}

function Ejecutar-ProcesoJarLocal([string]$Archivo, [string[]]$Argumentos, [string]$Directorio, [string]$Log) {
    Comprobar-MemoriaJarLocal | Out-Null
    $linea = Linea-ProcesoJarLocal $Archivo $Argumentos
    $proceso = Start-Process -FilePath $Archivo -ArgumentList $linea -WorkingDirectory $Directorio `
        -WindowStyle Hidden -RedirectStandardOutput "$Log.stdout.log" -RedirectStandardError "$Log.stderr.log" -PassThru
    # Windows PowerShell 5.1 necesita conservar el handle para recuperar ExitCode al terminar.
    $handleProcesoJarLocal = $proceso.Handle
    try {
        while (!$proceso.WaitForExit(2000)) {
            $libre = [math]::Floor((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory / 1024)
            if ($libre -lt 512) { throw "Presion de memoria: $libre MiB libres. Se detiene solo el proceso de build propio y sus hijos." }
        }
        $proceso.WaitForExit()
        if ($proceso.ExitCode -ne 0) { throw "Etapa fallida (exit $($proceso.ExitCode)); revisar $Log.stdout.log y $Log.stderr.log. No se reintenta." }
    } finally {
        if (!$proceso.HasExited) { & taskkill.exe /PID $proceso.Id /T /F | Out-Null }
        $proceso.Dispose()
    }
    Comprobar-MemoriaJarLocal | Out-Null
}

function Comprobar-ContenidoJarLocal([string]$RutaJar, [switch]$DevolverIndice) {
    Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $RutaJar).Path)
    try {
        foreach ($requerido in @('META-INF/MANIFEST.MF','BOOT-INF/classes/application.properties',
                'BOOT-INF/classes/com/lionsun/configuracion/ControladorFrontend.class','BOOT-INF/classes/static/ui/index.html')) {
            if (!$zip.GetEntry($requerido)) { throw "JAR incompleto: falta $requerido. No usar como artefacto integrado." }
        }
        $lector = [IO.StreamReader]::new($zip.GetEntry('META-INF/MANIFEST.MF').Open())
        try { $manifest = $lector.ReadToEnd() } finally { $lector.Dispose() }
        if ($manifest -notmatch 'Main-Class: org.springframework.boot.loader.launch.JarLauncher' -or
            $manifest -notmatch 'Start-Class: com.lionsun.LionsunSystemV1Application') { throw 'El JAR no es ejecutable Spring Boot del proyecto.' }
        $lector = [IO.StreamReader]::new($zip.GetEntry('BOOT-INF/classes/static/ui/index.html').Open())
        try { $html = $lector.ReadToEnd() } finally { $lector.Dispose() }
        if ($html -notmatch '<base href="/"' -or $html -notmatch '<app-root' -or $html -notmatch '/ui/main-[A-Z0-9]+\.js') {
            throw 'El indice no corresponde al build Angular integrado con base / y assets /ui/.'
        }
        foreach ($referencia in [regex]::Matches($html, '(?:src|href)="(/ui/[^"?#]+)"')) {
            if (!$zip.GetEntry('BOOT-INF/classes/static' + $referencia.Groups[1].Value)) { throw 'El indice referencia un asset ausente del JAR.' }
        }
        if (@($zip.Entries | Where-Object { $_.FullName -match '(^|/)(fixture\.js|.*\.map)$' }).Count) {
            throw 'El JAR contiene fixtures o sourcemaps; revisar el empaquetado.'
        }
        Write-Host "Estructura JAR verificada; SHA-256: $((Get-FileHash -LiteralPath $RutaJar -Algorithm SHA256).Hash)"
        if ($DevolverIndice) { return $html }
    } finally { $zip.Dispose() }
}

switch ($Accion) {
    'compilar' {
        Comprobar-EntornoJarLocal
        Comprobar-MemoriaJarLocal | Out-Null
        $java = Resolver-JavaJarLocal $JavaHome
        $node = (Get-Command node.exe -ErrorAction Stop).Source
        $nodeVersion = & $node --version
        if ($nodeVersion -notmatch '^v(22\.(1[2-9]|[2-9][0-9])\.|24\.)') { throw 'Usar Node ^22.12.0 o ^24.0.0, segun frontend/package.json.' }
        $cli = Join-Path $raizJarLocal 'frontend/node_modules/@angular/cli/bin/ng.js'
        if (!(Test-Path -LiteralPath $cli)) { throw 'Faltan dependencias frontend. Preparar npm ci separadamente, con memoria y red disponibles.' }
        # Un destino nuevo por intento evita mezclar assets, clases o informes anteriores. No se borra target.
        $relativo = 'target/jar-local/' + [DateTime]::Now.ToString('yyyyMMdd-HHmmss') + '-' + [guid]::NewGuid().ToString('N').Substring(0,8)
        $salida = Join-Path $raizJarLocal $relativo
        New-Item -ItemType Directory -Path $salida | Out-Null
        Ejecutar-ProcesoJarLocal $node @('--max-old-space-size=768',$cli,'build','--configuration=production',"--output-path=$salida/angular",'--deploy-url=/ui/') `
            (Join-Path $raizJarLocal 'frontend') (Join-Path $salida 'angular')
        $jdkPrevio = $env:JAVA_HOME
        try {
            $env:JAVA_HOME = Split-Path (Split-Path $java -Parent) -Parent
            $env:MAVEN_OPTS = '-Xms64m -Xmx384m'
            # Argumentos cerrados: no se interpolan secretos ni texto del usuario en cmd.exe.
            $maven = "mvnw.cmd -o -B -ntp -Pjar-local -Djar.local.directory=$relativo -DskipTests -DskipITs package"
            Ejecutar-ProcesoJarLocal $env:ComSpec @('/d','/s','/c',$maven) $raizJarLocal (Join-Path $salida 'maven')
        } finally {
            $env:JAVA_HOME = $jdkPrevio
            Remove-Item Env:MAVEN_OPTS -ErrorAction SilentlyContinue
        }
        $artefactos = @(Get-ChildItem -LiteralPath $salida -Filter '*.jar' -File)
        if ($artefactos.Count -ne 1) { throw 'No se encontro exactamente un JAR del build.' }
        Comprobar-ContenidoJarLocal $artefactos[0].FullName
        Write-Host "Artefacto: $($artefactos[0].FullName). Compilacion con tests omitidos explicitamente."
    }
    'probar-java' {
        Comprobar-EntornoJarLocal
        Comprobar-MemoriaJarLocal | Out-Null
        $java = Resolver-JavaJarLocal $JavaHome
        $salida = Join-Path $raizJarLocal ('target/jar-local-tests/' + [guid]::NewGuid().ToString('N'))
        New-Item -ItemType Directory -Path $salida | Out-Null
        $relativo = $salida.Substring($raizJarLocal.Length + 1).Replace('\','/')
        $jdkPrevio = $env:JAVA_HOME
        try {
            $env:JAVA_HOME = Split-Path (Split-Path $java -Parent) -Parent
            $env:MAVEN_OPTS = '-Xms64m -Xmx384m'
            $maven = "mvnw.cmd -o -B -ntp -Pjar-local -Djar.local.directory=$relativo -DargLine=-Xmx384m -Dtest=FrontendEmpaquetadoTest,SesionSeguraTest test"
            Ejecutar-ProcesoJarLocal $env:ComSpec @('/d','/s','/c',$maven) $raizJarLocal (Join-Path $salida 'maven')
        } finally {
            $env:JAVA_HOME = $jdkPrevio
            Remove-Item Env:MAVEN_OPTS -ErrorAction SilentlyContinue
        }
        Write-Host "Revisar XML nuevos en $salida/surefire-reports; ninguna integracion SQL seleccionada."
    }
    'inspeccionar' {
        if (!$Jar) { throw 'Indicar -Jar con la ruta del artefacto.' }
        Comprobar-ContenidoJarLocal $Jar
    }
    'iniciar' {
        Comprobar-EntornoJarLocal
        Comprobar-BaseJarLocal $env:LIONSUN_DB_URL $env:LIONSUN_DB_USERNAME $env:LIONSUN_DB_PASSWORD
        Comprobar-MemoriaJarLocal | Out-Null
        $java = Resolver-JavaJarLocal $JavaHome
        if (!$Jar) { throw 'Indicar -Jar con la ruta del artefacto integrado.' }
        Comprobar-ContenidoJarLocal $Jar
        $ocupado = @(Get-NetTCPConnection -State Listen -LocalPort $Puerto -ErrorAction SilentlyContinue)
        if ($ocupado.Count) { throw 'Puerto HTTP ocupado; no se inicia ni se detiene otro proceso.' }
        # No se aceptan argumentos Spring arbitrarios. Estos valores tienen prioridad sobre el entorno.
        # Solo HTTP loopback de pruebas: Secure=false no modifica el valor seguro predeterminado del proyecto.
        Write-Host "Inicio de prueba en http://127.0.0.1:$Puerto/login. Flyway desactivado. Parar normalmente con Ctrl+C."
        & $java '-Xms128m' '-Xmx384m' '-jar' (Resolve-Path -LiteralPath $Jar).Path `
            '--spring.config.location=classpath:/application.properties' '--server.address=127.0.0.1' "--server.port=$Puerto" `
            "--spring.datasource.url=$env:LIONSUN_DB_URL" '--spring.flyway.enabled=false' '--server.servlet.session.cookie.secure=false'
        if ($LASTEXITCODE -ne 0) { throw 'La aplicacion termino con error; revisar la consola privada.' }
    }
    'probar-http' {
        # Solo loopback y comprobaciones anonimas: no registra clientes, guias, pagos ni usuarios.
        if (!$Jar) { throw 'Indicar -Jar para contrastar el HTML servido con el artefacto exacto.' }
        $indiceEsperado = Comprobar-ContenidoJarLocal $Jar -DevolverIndice
        Add-Type -AssemblyName System.Net.Http
        $cliente = [Net.Http.HttpClient]::new()
        $cliente.Timeout = [TimeSpan]::FromSeconds(10)
        try {
            foreach ($ruta in @('/','/login','/app','/app/clientes/1','/app/guias/1/corregir','/app/reportes/body-secret')) {
                $respuesta = $cliente.GetAsync("http://127.0.0.1:$Puerto$ruta").GetAwaiter().GetResult()
                try {
                    $html = $respuesta.Content.ReadAsStringAsync().GetAwaiter().GetResult()
                    if ([int]$respuesta.StatusCode -ne 200 -or $respuesta.Content.Headers.ContentType.MediaType -ne 'text/html' -or $html -cne $indiceEsperado) {
                        throw "Fallo al recargar ruta $ruta."
                    }
                } finally { $respuesta.Dispose() }
            }
            foreach ($asset in [regex]::Matches($html, '(?:src|href)="(/ui/[^"?#]+)"')) {
                $respuesta = $cliente.GetAsync("http://127.0.0.1:$Puerto$($asset.Groups[1].Value)").GetAwaiter().GetResult()
                try {
                    if ([int]$respuesta.StatusCode -ne 200 -or $respuesta.Content.Headers.ContentType.MediaType -eq 'text/html') { throw 'Asset ausente o convertido en HTML.' }
                } finally { $respuesta.Dispose() }
            }
            foreach ($caso in @(@('/ui/no-existe.js',404),@('/app/no-existe.js',404),@('/api/auth/me',401),@('/api/clientes',401),@('/api/no-existe',401),@('/api/auth/csrf',200))) {
                $respuesta = $cliente.GetAsync("http://127.0.0.1:$Puerto$($caso[0])").GetAwaiter().GetResult()
                try {
                    if ([int]$respuesta.StatusCode -ne $caso[1]) { throw "Estado inesperado en $($caso[0])." }
                    if ($caso[0].StartsWith('/api/') -and $respuesta.Content.Headers.ContentType.MediaType -ne 'application/json') {
                        throw "La API no devolvio JSON en $($caso[0])."
                    }
                }
                finally { $respuesta.Dispose() }
            }
            $respuesta = $cliente.PostAsync("http://127.0.0.1:$Puerto/api/auth/login", [Net.Http.StringContent]::new('')).GetAwaiter().GetResult()
            try { if ([int]$respuesta.StatusCode -ne 403) { throw 'Login sin CSRF no fue rechazado.' } }
            finally { $respuesta.Dispose() }
            Write-Host 'HTTP: shell, recargas, assets, API anonima y rechazo CSRF comprobados. Falta login real y navegacion Angular autenticada.'
        } finally { $cliente.Dispose() }
    }
}
