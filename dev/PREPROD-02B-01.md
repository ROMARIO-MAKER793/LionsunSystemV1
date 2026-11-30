# PREPROD-02B-01 — Preparación del VPS Linux

30/11/2026. Rama feature/frontend-angular; base `850018964ef56cc2f2fe6f3a335c87699aa23c75`, inicialmente limpia. No se contrató/provisionó nada. Solo se añade el lanzador Bash y este procedimiento. No se ejecuta Java, Maven, SQL, Docker o instalación local. Sin cambios productivos; la publicación posterior se autoriza en GIT-12 y sus hashes se informan al cierre.

## Compatibilidad y limitaciones verificadas

| Pieza | Resultado de inspección |
|---|---|
| Java 21 | Fuentes release 21; usar JDK Linux amd64, no copiar JBR de Windows |
| Maven Wrapper | Existe mvnw POSIX; Git lo almacena 100644. Ejecutar `sh ./mvnw`, sin depender de chmod; Wrapper 3.3.4, distribución Maven 3.9.15 |
| Testcontainers | Requiere Docker Engine accesible; runtime Linux soportado en general, combinación concreta de versiones aún sin smoke |
| SQL Server | Imagen existente 2022-CU20-ubuntu-22.04; solo x86-64 nativo, no ARM/emulación. No cambiar CU durante la comparación inicial |
| IsolatedSqlServer | Sin rutas Windows; SQL 3 GiB, memoria interna 2 GiB, 2 CPU, puerto SQL dinámico en 127.0.0.1, sin volumen externo y sin reuse |
| ContainerOnlyDriver | Java/JDBC portable; capacidad aleatoria solo para contenedor propio vivo y base temporal. No acepta URL Dev/producción |
| Failsafe | Una JVM y JUnit secuencial; no ejecutar Maven simultáneo. Sus pruebas aún no están validadas en Linux |
| preprod-02a.ps1 | No portable: java.exe, mvnw.cmd y Get-CimInstance Win32_OperatingSystem |
| PowerShell 7 Linux | Puede instalarse como pwsh, pero no aporta WMI local ni ejecuta .exe de Windows. No soluciona por sí solo el lanzador |
| CsrfPowerShellTest | Invoca powershell.exe sin guardia de plataforma: `mvn verify` completo no es portable actualmente |
| AutenticacionApiIT | Un método asume Chrome en C:/Program Files y ejecuta node.exe; en Linux se omite mediante assumption antes de arrancar navegador |
| dev/sesion-chrome.tests.mjs | Chrome fijo de Windows. Instalar Chromium en Linux no resuelve esa ruta |

No se cambian estas pruebas de navegador/unidad en esta adaptación mínima. No crear symlinks engañosos powershell.exe/node.exe ni eliminar assertions para conseguir verde. La portabilidad de esos ensayos requiere un cambio de herramientas separado antes de afirmar validación frontend/backend completa.

## VPS propuesto y presupuesto

Para pruebas temporales: Ubuntu Server **22.04 LTS amd64**, CPU virtualizada x86-64 Intel/AMD, preferiblemente KVM; 4 vCPU, **16 GiB RAM y 80 GB SSD**. Mantener al menos 20 GiB libres en el disco y 3 GiB de MemAvailable antes de cada etapa. En Docker Engine Linux no existe la VM de Docker Desktop: el motor comparte los recursos del host. El lanzador exige que informe al menos 6 GiB totales.

Piso de planificación experimental: 2 vCPU, 8 GiB RAM y 60 GB SSD en máquina exclusiva con un solo SQL, sujeto a esas comprobaciones; no es un mínimo validado para toda la suite. Para contratar el VPS de este ensayo se recomienda 4 vCPU/16 GiB/80 GB, evitando ahorrar RAM antes de tener mediciones. Los umbrales del lanzador son condiciones de admisión, no garantías de que una etapa vaya a caber.

16 GiB es un punto de partida razonable para SO, SQL limitado a 3 GiB, Maven/JVM y cachés, no capacidad certificada. No usar el mínimo de arranque de SQL (2 GB) como dimensionamiento del sistema completo. Dos vCPU son un piso de planificación para el límite SQL; cuatro dan margen a Java. No se prescribe swap como sustituto de RAM ni se modifica el presupuesto SQL.

El objetivo de **S/ 50/mes para producción es independiente**. No se acredita aquí que soporte esta configuración, licenciamiento, backup, disco, IPv4, impuestos y tráfico. Para pruebas elegir facturación horaria sin permanencia, revisar precio/hora real en la región y registrar un plazo de eliminación (por ejemplo, una jornada inicial, ampliable tras revisar resultados). Costo = horas facturadas × tarifa + extras; no se fija una cotización ni se promete duración de toda la suite.

SQL Developer sirve para este entorno ficticio de pruebas; no trasladar esa edición automáticamente a producción. La edición productiva y su costo quedan por decidir. No contratar ARM barato para intentar emular esta imagen.

## Nuevo lanzador Linux

`dev/preprod-linux.sh`, Bash nativo, se invoca con `--servidor-aislado ETAPA`. Rechaza plataforma distinta de Linux x86-64, overrides JDBC/bootstrap/JVM/Maven, Docker remoto, configuración Testcontainers privada, falta de RAM/disco, SQL no precargado o contenedores activos. Solo admite socket `unix:///var/run/docker.sock`. La confirmación es una declaración del operador, no detección infalible de la máquina.

Usa flock para impedir dos instancias del propio lanzador en el mismo checkout; el operador debe impedir también Maven manual/otros checkouts simultáneos. No detiene servicios ajenos ni borra contenedores/volúmenes. Usa Maven offline después de preparar cachés, conserva stdout/stderr, estado de Maven/tee, XML nuevos y auxiliares. No hace retries ni cambia timeouts.

Las etapas compilar/smoke/nuevas/reportes/aplicacion mantienen las selecciones del procedimiento anterior. **completa ejecuta la integración funcional conjunta, NO el ciclo Maven verify ni las unitarias**: selecciona las once clases funcionales/smoke/nuevas, excluyendo únicamente las clases de diagnóstico opt-in. Evita así ejecutar CsrfPowerShellTest en Linux. Esta diferencia respecto al lanzador Windows es explícita, no una aprobación sustitutiva de esas unitarias.

El parser de XML rechaza faltas de evidencia, cero tests, errores, fallos **y omisiones**. Por ello reportes/completa previsiblemente terminarán con incidencia por el ensayo Chrome Windows omitido. Conservar el resultado: no declarar aprobación completa ni repetir la etapa para ocultarlo. Las demás integraciones de esa invocación pueden aportar resultados individuales. Resolver el pendiente de navegador o aprobar un plan de validación separado antes de continuar la aceptación global.

Auditoría GIT-12: se refuerza el rechazo explícito de WSL, de variables LIONSUN_*/SPRING_*/DOCKER_*/TESTCONTAINERS_* externas y de resultados sin XML para cualquiera de las clases seleccionadas. Se rechazan XML ajenos a la selección, estructuras/conteos inválidos y campos de conteo ausentes. No basta que una sola clase produzca un XML con tests positivos. Estos cambios evitan presentar evidencia parcial como una etapa completa; se revisan estáticamente, sin ejecutar el lanzador ni integraciones.

## Seguridad e instalación futura (solo VPS contratado expresamente)

1. Proyecto cloud separado; MFA en cuenta del proveedor y SSH por clave, acceso limitado a IP administrativa mediante firewall del proveedor. No abrir 1433, 11433, 8484, 4200, rangos efímeros ni Docker API. El firewall externo importa también para puertos auxiliares de Testcontainers/Ryuk; UFW por sí solo no garantiza proteger puertos publicados por Docker.
2. Usuario de pruebas sin credenciales comerciales; acceso Git de solo lectura temporal si el repositorio es privado. No copiar .env, .local, DPAPI, perfiles, volúmenes o backups de la laptop. Una clave de despliegue temporal es propia de este VPS, no una credencial operativa.
3. Revisar arquitectura y sistema antes de instalar:

```bash
uname -m                      # x86_64
cat /etc/os-release           # Ubuntu 22.04
free -h
df -h /
```

Instalación propuesta, **no ejecutada**. Solo sobre servidor nuevo y vacío con sudo:

```bash
sudo apt-get update
sudo apt-get install -y ca-certificates curl git unzip python3 util-linux openjdk-21-jdk-headless
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
echo 'deb [arch=amd64 signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu jammy stable' | sudo tee /etc/apt/sources.list.d/docker.list >/dev/null
sudo apt-get update
sudo apt-get install -y docker-ce docker-ce-cli containerd.io
sudo systemctl enable --now docker
sudo usermod -aG docker "$USER"
```

Cerrar/reabrir SSH después de cambiar el grupo. El grupo docker equivale a privilegios root sobre el host; no agregar usuarios ajenos. No instalar Docker Desktop, SQL nativo, Maven del sistema o PowerShell para ejecutar este lanzador. Registrar versiones obtenidas; si Docker nuevo no es compatible con el Testcontainers resuelto, detener y analizar el smoke antes de cambiar versiones.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
java --version
javac --version
docker version
docker context inspect --format '{{.Endpoints.docker.Host}}'
docker info --format 'RAM={{.MemTotal}} CPUs={{.NCPU}}'
docker ps -a
```

## Obtener únicamente fuentes y preparar cachés

Clonar mediante HTTPS público si corresponde, o SSH de lectura autorizado; no insertar tokens en URL/comandos:

```bash
git clone --branch feature/frontend-angular git@github.com:ROMARIO-MAKER793/LionsunSystemV1.git
cd LionsunSystemV1
git checkout --detach origin/feature/frontend-angular
git rev-parse HEAD
git status --short
```

No continuar hasta comparar HEAD con el hash publicado y confirmado en el cierre de GIT-12. La base anterior 8500189 no contiene el lanzador; usar la revisión publicada de GIT-12. Como alternativa de preparación previa a publicación, se pueden transferir exclusivamente los dos archivos revisados y registrar sus hashes; no mezclar esa alternativa con un checkout completo aprobado sin registrar el cambio. Ejemplo desde la carpeta del proyecto en la laptop, sustituyendo el destino:

```text
scp dev/preprod-linux.sh dev/PREPROD-02B-01.md usuario@IP_VPS:/home/usuario/LionsunSystemV1/dev/
```

Verificar hashes SHA-256 de ambos lados, host key SSH y LF en los scripts. No transferir el workspace completo. Guardar HEAD y diff/status junto a evidencia para identificar también estos archivos no versionados. mvnw está almacenado sin bit ejecutable: se usa sh, sin modificarlo.

Con recursos ya comprobados, en el VPS, **aprovisionamiento previo con red**, sin tests:

```bash
sh ./mvnw -B -ntp -Pintegration -DskipTests -DskipITs verify
docker pull mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04
```

El primer comando compila y resuelve plugins/caché; NO demuestra pruebas aprobadas y debe detener el plan si no compila. Ambos flags de omisión son explícitos. El Wrapper puede descargar su distribución en este paso. Precargar también las imágenes auxiliares correspondientes a la versión de Testcontainers realmente resuelta; no fijar un Ryuk arbitrario ni deshabilitar su limpieza. Si aún falta una imagen, el primer smoke puede requerir descarga: el lanzador no ejecuta docker pull, pero Testcontainers puede hacerlo. Registrar tags/digests usados.

La imagen SQL actual se mantiene para reproducibilidad; no actualizarla durante el mismo ensayo. Las dependencias resueltas son las aprobadas por pom.xml/Wrapper; este procedimiento no añade dependencias al proyecto.

## Ejecutar por etapas y conservar evidencia

Solo después del aprovisionamiento, con daemon exclusivo, ninguna otra suite y sin presión:

```bash
bash -n dev/preprod-linux.sh
bash dev/preprod-linux.sh --servidor-aislado compilar
# Revisar resultado antes de invocar cada línea siguiente por separado:
bash dev/preprod-linux.sh --servidor-aislado smoke
bash dev/preprod-linux.sh --servidor-aislado nuevas
bash dev/preprod-linux.sh --servidor-aislado reportes
bash dev/preprod-linux.sh --servidor-aislado aplicacion
# Solo después de revisar incidencias/omisiones y autorizar aceptación conjunta:
bash dev/preprod-linux.sh --servidor-aislado completa
```

No pegar toda la secuencia: una omisión/fallo exige detener y revisar. En particular reportes tiene la limitación Chrome descrita. Desde otra sesión SSH observar `free -h`, `vmstat 2`, `df -h`, `docker stats --no-stream`. Detener ordenadamente el Maven propio ante memoria disponible insuficiente, paginación sostenida, OOM, 701/17803 o falta de espacio. No aumentar RAM/timeouts a ciegas ni reiniciar SQL como “solución”; conservar cronología y logs del contenedor efímero exacto antes de limpiarlo.

El lanzador genera directorios privados únicos en target/preprod-linux con entorno, maven.log, salida, XML nuevos y auxiliares. No confundirlos con XML de invocaciones anteriores en target/failsafe-reports. Hay que revisar también skips y códigos finales. Los logs pueden contener información de pruebas/credenciales efímeras: restringir acceso y no adjuntarlos públicamente.

Al terminar, en el VPS:

```bash
tar -czf "$HOME/preprod-evidencias.tgz" -C target preprod-linux
sha256sum "$HOME/preprod-evidencias.tgz"
```

Desde la laptop, descargar con scp, verificar checksum y abrir el archivo antes de eliminar el servidor. Guardar por separado source HEAD, hashes del lanzador, resumen de resultados, versiones Java/Docker/SQL y cualquier evidencia diagnóstica adicional relevante de target. No incluir perfiles Chrome/cookies en un paquete compartido.

## Cierre y eliminación sin cargos residuales

1. Confirmar que no sigue ejecutándose Maven y que las evidencias están descargadas e íntegras. Si hay una prueba colgada, conservar su diagnóstico antes de interrumpir únicamente el proceso propio.
2. Revisar contenedores del VPS; la limpieza normal corresponde a Testcontainers. No usar prune ni comandos que puedan alcanzar otro host. No es necesario borrar volúmenes manualmente para destruir este VPS de pruebas.
3. En la consola del proveedor, comprobar nombre/ID/IP del VPS temporal y **eliminarlo**, no solo apagarlo. Revisar por separado discos/volúmenes, snapshots, backups, IP reservada y otros recursos facturables que puedan sobrevivir a la VM; borrar únicamente los creados para este ensayo, una vez conservada evidencia.
4. Revocar acceso Git/credenciales temporales del VPS y comprobar inventario e importes pendientes de facturación. Conservar comprobante de eliminación. Programar recordatorio/alerta de gasto antes de comenzar; no confiar en que apagar termina cargos.

## Verificación local y pendientes

Syntax Bash mediante Git Bash `--noprofile --norc -n`: aprobada sin ejecutar el lanzador ni usar WSL. git diff --check y revisión estática: sin errores. No se instalaron dependencias, no se inició SQL/Docker ni se provisionó un VPS. Sin cambios en tests Java, pom.xml, Flyway o producto.

Pendientes: primera compilación Java de PREPROD-02A, compatibilidad real Docker/Testcontainers, smoke y todas las integraciones, portabilidad de las pruebas Windows y aceptación frontend real; capacidad y costos medidos, estabilidad prolongada SQL, backups/restauración y carga real posterior. Esta tarea no valida A–F ni las cuentas comerciales de Body Secret.

## Fuentes oficiales consultadas

- [Requisitos de SQL Server Linux](https://learn.microsoft.com/en-us/sql/linux/sql-server-linux-setup): x64 y mínimo de arranque; no dimensionamiento de este proyecto.
- [Contenedores SQL Server](https://learn.microsoft.com/sql/linux/quickstart-install-connect-docker): plataforma nativa x86-64 y ejecución de imagen Linux.
- [Testcontainers y runtime Docker](https://java.testcontainers.org/supported_docker_environment/).
- [Maven Wrapper](https://maven.apache.org/tools/wrapper/index.html) y [omisión explícita de tests Failsafe](https://maven.apache.org/surefire/maven-failsafe-plugin/examples/skipping-tests.html).
- [Instalación Docker Ubuntu](https://docs.docker.com/engine/install/ubuntu/) y [privilegios del grupo docker](https://docs.docker.com/engine/install/linux-postinstall/).
- [PowerShell Ubuntu](https://learn.microsoft.com/en-us/powershell/scripting/install/install-ubuntu) y [Get-CimInstance limitado a Windows](https://learn.microsoft.com/en-us/powershell/module/cimcmdlets/get-ciminstance?view=powershell-7.5).
- [Ediciones SQL Server 2022](https://learn.microsoft.com/en-us/sql/sql-server/editions-and-components-of-sql-server-2022/): Developer no es edición productiva.
- [Ejemplo de facturación cloud Hetzner](https://docs.hetzner.com/cloud/billing/faq/): horas, recursos adicionales y eliminación; no es selección de proveedor ni cotización.
