#!/usr/bin/env bash
# Solo servidor Linux independiente. Preparar cachés antes; no instala ni limpia Docker.
set -Eeuo pipefail
umask 077
die() { printf 'PREPROD: %s\n' "$*" >&2; exit 1; }
[[ $# == 2 && $1 == --servidor-aislado ]] || die 'Uso: bash dev/preprod-linux.sh --servidor-aislado compilar|smoke|nuevas|reportes|aplicacion|completa'
etapa=$2
case "$etapa" in compilar|smoke|nuevas|reportes|aplicacion|completa) ;; *) die 'Etapa desconocida';; esac
[[ $(uname -s) == Linux && $(uname -m) == x86_64 ]] || die 'Requiere Linux x86_64; no emulación ARM ni Windows/WSL de desarrollo'
if grep -qiE 'microsoft|wsl' /proc/sys/kernel/osrelease; then die 'WSL no es el VPS independiente autorizado'; fi
raiz=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)
cd -- "$raiz"
[[ -f mvnw && -f pom.xml ]] || die 'Repositorio incompleto'
for herramienta in awk df flock python3 tee find cp git; do command -v "$herramienta" >/dev/null || die "Falta $herramienta"; done
while IFS= read -r nombre; do
  case "$nombre" in
    LIONSUN_*|SPRING_*|JAVA_TOOL_OPTIONS|JDK_JAVA_OPTIONS|MAVEN_OPTS|MAVEN_ARGS|DOCKER_*|TESTCONTAINERS_*)
      die "Override externo no permitido: $nombre (valor protegido)";;
  esac
done < <(compgen -e)
[[ ! -f .mvn/maven.config && ! -f .mvn/jvm.config ]] || die 'Revisar configuración Maven adicional antes de ejecutar'
[[ ! -f $HOME/.testcontainers.properties ]] || die 'Usar usuario de pruebas sin overrides Testcontainers privados'
libre=$(awk '/^MemAvailable:/ {print $2}' /proc/meminfo)
[[ $libre =~ ^[0-9]+$ && $libre -ge 3145728 ]] || die 'Menos de 3 GiB disponibles; no se inicia Java/Maven'
disco=$(df -Pk . | awk 'NR==2 {print $4}')
[[ $disco =~ ^[0-9]+$ && $disco -ge 20971520 ]] || die 'Requiere 20 GiB libres para artefactos, SQL y evidencias'
[[ -n ${JAVA_HOME:-} && -x $JAVA_HOME/bin/java && -x $JAVA_HOME/bin/javac ]] || die 'Configurar JAVA_HOME con un JDK 21'
version=$("$JAVA_HOME/bin/java" --version)
[[ $version =~ ^(openjdk|java)[[:space:]]21[.[:space:]] ]] || die 'Se requiere Java 21'
if LC_ALL=C grep -q $'\r' mvnw; then die 'mvnw tiene CRLF; usar checkout Linux con LF'; fi
mkdir -p -- .local target/preprod-linux
exec 9>.local/preprod-linux.lock
flock -n 9 || die 'Ya hay una ejecución del lanzador; no iniciar Maven simultáneo'
if [[ $etapa != compilar ]]; then
  command -v docker >/dev/null || die 'Falta Docker Engine'
  endpoint=$(docker context inspect --format '{{.Endpoints.docker.Host}}')
  [[ $endpoint == unix:///var/run/docker.sock ]] || die 'Solo Docker Engine local por socket Unix estándar'
  activos=$(docker ps -q)
  [[ -z $activos ]] || die 'Hay contenedores activos; no se detienen ni se inicia otro SQL'
  docker_ram=$(docker info --format '{{.MemTotal}}')
  [[ $docker_ram =~ ^[0-9]+$ && $docker_ram -ge 6442450944 ]] || die 'Docker informa menos de 6 GiB totales'
  docker image inspect mcr.microsoft.com/mssql/server:2022-CU20-ubuntu-22.04 >/dev/null || die 'Falta imagen SQL aprobada precargada'
fi
autenticacion='AutenticacionApiIT,RolLectorIT,ReporteVentasIT,ReporteDeudoresIT,ReporteCobranzasIT,MovimientosGuiasClienteIT,ResumenAdministrativoFinancieroIT'
case "$etapa" in
  smoke) seleccion=SqlServerContainerSmokeIT;;
  nuevas) seleccion=PreproduccionCarteraIT,BodySecretIT;;
  reportes) seleccion=$autenticacion;;
  aplicacion) seleccion=LionsunSystemV1ApplicationIT;;
  completa) seleccion="SqlServerContainerSmokeIT,PreproduccionCarteraIT,BodySecretIT,$autenticacion,LionsunSystemV1ApplicationIT";;
esac
evidencia=$(mktemp -d "target/preprod-linux/$(date -u +%Y%m%dT%H%M%SZ)-$etapa-XXXXXX")
touch "$evidencia/inicio"
{
  printf 'etapa=%s\nUTC=%s\n' "$etapa" "$(date -u +%FT%TZ)"
  git rev-parse HEAD
  git status --short
  printf '%s\n' "$version"
  uname -srm
  awk '/MemTotal:|MemAvailable:/ {print}' /proc/meminfo
  df -Pk .
} > "$evidencia/entorno.txt"
argumentos=(-o -B -ntp -Pintegration -Dlionsun.preprod.aislado=true)
if [[ $etapa == compilar ]]; then argumentos+=(test-compile)
else argumentos+=("-Dit.test=$seleccion" test-compile failsafe:integration-test failsafe:verify); fi
printf 'Evidencias: %s\n' "$evidencia"
# sh evita depender del bit ejecutable de mvnw (actualmente 100644 en Git).
set +e
sh ./mvnw "${argumentos[@]}" 2>&1 | tee "$evidencia/maven.log"
estados=("${PIPESTATUS[@]}")
set -e
printf 'maven=%s tee=%s\n' "${estados[0]}" "${estados[1]}" > "$evidencia/salida.txt"
if [[ -d target/failsafe-reports ]]; then
  find target/failsafe-reports -type f -newer "$evidencia/inicio" -exec cp --parents -- '{}' "$evidencia/" \;
fi
mkdir -p "$evidencia/auxiliares"
find target -maxdepth 1 -type f -newer "$evidencia/inicio" -exec cp -- '{}' "$evidencia/auxiliares/" \;
[[ ${estados[0]} == 0 && ${estados[1]} == 0 ]] || die "Etapa fallida. Revisar $evidencia; sin reintento automático"
if [[ $etapa != compilar ]]; then
  python3 - "$evidencia" "$seleccion" <<'PY'
import pathlib, sys, xml.etree.ElementTree as ET
raiz = pathlib.Path(sys.argv[1])
reportes = list((raiz / 'target/failsafe-reports').glob('TEST-*.xml'))
if not reportes:
    raise SystemExit('Faltan XML nuevos; no se declara integración aprobada')
totales = dict.fromkeys(('tests', 'failures', 'errors', 'skipped'), 0)
esperadas = set(sys.argv[2].split(','))
presentes = set()
for reporte in reportes:
    suite = ET.parse(reporte).getroot()
    if suite.tag != 'testsuite' or not suite.attrib.get('name'):
        raise SystemExit('XML JUnit inesperado; no se aprueba la etapa')
    if int(suite.attrib['tests']) <= 0:
        raise SystemExit('Clase sin tests ejecutados; no se aprueba la etapa')
    presentes.add(suite.attrib['name'].rsplit('.', 1)[-1])
    for campo in totales:
        valor = int(suite.attrib[campo])
        if valor < 0:
            raise SystemExit('Conteo JUnit inválido')
        totales[campo] += valor
if presentes != esperadas:
    raise SystemExit(f'Clases sin evidencia: {sorted(esperadas-presentes)}; ajenas: {sorted(presentes-esperadas)}')
(raiz / 'resumen.txt').write_text(str(totales) + '\n', encoding='utf-8')
print(totales)
if totales['tests'] == 0 or any(totales[c] for c in ('failures', 'errors', 'skipped')):
    raise SystemExit('Hay errores/fallos/omisiones: detener y revisar, no aceptación completa')
PY
fi
printf 'Etapa terminada: %s. Revisar evidencia antes de continuar.\n' "$etapa"
