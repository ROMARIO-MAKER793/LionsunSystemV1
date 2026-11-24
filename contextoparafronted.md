# LionsunSystemV1 — Incremento Angular 01

## Alcance

Frontend en `frontend/`, con Angular 21.2.26 LTS (CLI/Build 21.2.31), standalone, TypeScript estricto,
Router, HttpClient y formularios reactivos. Node disponible: 22.23.2; npm 10.9.8.
Compatibilidad y soporte: https://angular.dev/reference/versions y
https://angular.dev/reference/releases. Las versiones resueltas quedan en
`frontend/package-lock.json`; no se requiere Angular CLI global.

Se implementan exclusivamente `/login` y `/app`. No se implementan los prototipos
de Inicio, Clientes, Guías, Cobranzas o Reportes. El backend permanece intacto.

## Estructura

```text
frontend/
  angular.json, package.json, package-lock.json
  proxy.conf.json, tsconfig*.json, .gitignore
  src/
    index.html, main.ts, styles.css
    app/
      app.ts, app.config.ts, app.routes.ts
      auth/          servicio, interceptor, guard y pruebas
      login/         formulario, estilos y pruebas
      bienvenida/    pantalla temporal y salida
      shared/        marca provisional reemplazable
```

## Contrato de autenticación

1. El formulario envía Basic explícito a `GET /api/auth/me`.
2. Se validan identidad activa y rol ADMINISTRADOR, VENDEDOR o LECTOR.
3. Se consulta `GET /api/auth/csrf`, conservando la cookie del navegador.
4. Solo después de obtener ambos resultados se habilita el contexto autenticado.
5. El interceptor añade Basic solo a rutas relativas que comienzan por `/api/`.
   En escrituras añade el token JSON con la cabecera `X-XSRF-TOKEN`.
   No lee la cookie HttpOnly. Se deshabilita únicamente el interceptor XSRF
   predeterminado de Angular, reemplazado por el contrato explícito del backend.
6. Se envía `X-Requested-With: XMLHttpRequest` a la API para que Spring Security
   trate la petición como AJAX. El comportamiento real de `WWW-Authenticate` y
   posibles diálogos Basic debe comprobarse en navegador con el backend.

Identidad, Basic y token se mantienen exclusivamente en memoria. No se escriben
en localStorage, sessionStorage, IndexedDB o cookies JavaScript ni se registran
en logs. El formulario limpia su contraseña al finalizar el intento. El gestor
de contraseñas/autorrelleno del navegador es independiente del estado de Angular.

Los futuros comandos comerciales deberán proporcionar su propia Idempotency-Key
y conservarla con el mismo body en reintentos; el interceptor no inventa claves.
No se añaden endpoints ni se cambian contratos o permisos del backend.

## Logout y navegación

Salir elimina identidad, credenciales y CSRF del servicio, cancela solicitudes de
la API pendientes y navega a `/login`. No llama a `/logout`. Las rutas protegidas
requieren identidad y CSRF completos. Una recarga pierde el contexto y vuelve al
login. Atrás no recupera un contexto autenticado después de salir.

HTTP Basic STATELESS no ofrece revocación de sesión: este logout es local.
Reenviar credenciales válidas permite autenticarse de nuevo. No se garantiza
vaciar una caché Basic propia del navegador; requiere verificación real.

## Ejecución local

Desde una terminal en `frontend/`:

```powershell
npm.cmd ci
npm.cmd start
```

Abrir `http://localhost:4200`. El proxy dirige `/api/**` a
`http://localhost:8484`, sin modificar CORS. Mantener hostname `localhost`.
Si ya están instaladas las dependencias, basta `npm.cmd start`.

En otra terminal, desde la raíz, iniciar el backend con Java 21 y las variables
de conexión aprobadas ya configuradas para el entorno local:

```powershell
$env:JAVA_HOME = 'C:/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.7.1/jbr'
$env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
$env:LIONSUN_FLYWAY_ENABLED = 'false'
.\mvnw.cmd spring-boot:run
```

Se requieren `LIONSUN_DB_URL`, `LIONSUN_DB_USERNAME` y `LIONSUN_DB_PASSWORD` en el
entorno. No colocar credenciales en archivos del frontend. El esquema y las
cuentas de prueba deben estar previamente provisionados; no ejecutar bootstrap o
migraciones sobre una base persistente como parte de este incremento. No se
arrancó el backend en esta intervención.

Compilar y probar desde `frontend/`:

```powershell
npm.cmd run build
npm.cmd test
```

## Verificación y límites

Verificación final del 24/11/2026, después del ajuste de cancelación:

- `npm.cmd run build`: aprobado, 17.152 s; paquete inicial de 264.21 kB,
  estimación transferida de 70.81 kB, sin exceder el presupuesto.
- `npm.cmd test`: 28/28 aprobadas, dos archivos, 0 fallos; duración Vitest
  6.28 s y compilación previa de pruebas de 9.404 s. No hay casos omitidos.
- 22 casos de servicio/transporte/rutas y 6 de formulario. Se verifican los
  tres roles, rechazo de identidad inválida/inactiva, 401/403/500 y conexión,
  CSRF válido/inválido, cabeceras de escritura, exclusión de URL externas,
  logout, cancelaciones, navegación protegida, envío completo del formulario,
  validaciones, carga y ausencia de escrituras en Storage/cookies JavaScript.
- Inspección de fuentes productivas: sin referencias a localStorage,
  sessionStorage, IndexedDB, document.cookie ni console. La ausencia de
  IndexedDB se comprueba estáticamente; no mediante un navegador real.
- Git: archivos rastreados previos sin cambios, sin staging, commits o push.
  `node_modules`, `dist` y `.angular` correctamente ignorados.

La ejecución anterior al ajuste aprobó 27 casos; no se suma como pruebas distintas.
Las pruebas HTTP usan respuestas simuladas; no son una
integración con SQL Server ni una prueba de Chrome, Edge o dispositivos móviles.

No se encontró backend escuchando en 8484 durante la comprobación inicial.
No se utilizaron credenciales reales ni se alteraron datos comerciales.

Incidencias: el sandbox bloqueó el acceso inicial a npm (EACCES). Tras autorizar
la descarga, npm falló al resolver dependencias con `edgesOut`; se fijó Vitest a
4.0.18 para evitar la resolución que falló, conservando su compatibilidad con
Angular Build. No se usó `--force` ni `--legacy-peer-deps`.
El compilador y el constructor de tests también recibieron acceso denegado a
rutas superiores dentro del sandbox; se ejecutaron fuera con autorización.

## Antes de publicar en Internet

- Verificar login, CSRF, 401/403, desafío Basic, logout, recarga y navegación en
  navegador real, incluidos tamaños móviles y uso con teclado.
- Desplegar bajo HTTPS y preferentemente un mismo origen para Angular y `/api`;
  comprobar proxy, cookies y encabezados en el dominio final.
- Protección ante fuerza bruta y exceso de solicitudes obligatoria antes de
  exposición pública. No se implementan CAPTCHA ni bloqueos simulados en Angular.
- Configurar el servidor para devolver `index.html` en rutas de la SPA, manteniendo
  `/api` dirigido al backend. El servidor de desarrollo no es el despliegue final.

Rama de trabajo: `feature/frontend-angular`, base `d145fbe`. Sin commits ni push.

---

# Incremento 02 — Entorno local Windows 11 / IntelliJ

## Estado de esta entrega

**Ejecutado y verificado:** Docker 29.7.2 y Compose 5.3.1 disponibles; motor
respondiendo; sin contenedores activos en la inspeccion. Imagen SQL 2022 CU20
ya descargada. Java JBR 21.0.8 ejecutable. Compose validado con `config --quiet`
(valor ficticio solo para validar, sin crear recursos). Ambos scripts PowerShell
pasan el parser sin errores. La validacion Compose/estado/Java duro 7.6 s.

**Preparado, no ejecutado:** contenedor persistente, creacion de base, migracion,
bootstrap, arranque de backend y comprobaciones HTTP. Falta introducir la clave
SA de desarrollo mediante `configurar` y elegir la cuenta administrativa mediante
`bootstrap`. No se solicitan ni deben enviarse contraseñas por chat.

**Pendiente de prueba:** SQL healthy, conexion JDBC, Flyway V1–V11, backend real,
usuarios reales, proxy con backend y login/logout/reingreso en navegador.
No se ejecutaron Angular, Maven, integraciones ni SQL en este incremento.
Las 28 pruebas Angular pertenecen al incremento anterior.

Archivos nuevos: `dev/compose.yaml`, `dev/local.ps1`, `dev/api.ps1`.
Modificados: `.gitignore` y este informe. Se conserva el frontend preexistente,
todavia sin commit, y no se modifican backend, migraciones ni tests.

## Primera preparacion (una sola vez)

Abrir Docker Desktop en modo contenedores Linux. En PowerShell, desde la raiz:

```powershell
.\dev\local.ps1 configurar
.\dev\local.ps1 sql
.\dev\local.ps1 inicializar
.\dev\local.ps1 migrar
.\dev\local.ps1 bootstrap
```

- `configurar` pide una contraseña SQL nueva de desarrollo con entrada oculta.
  La guarda como PSCredential protegida con DPAPI en
  `.local/sqlserver.credential.xml`, ignorado por Git. Solo tu usuario Windows
  en este equipo puede descifrarla. No sobrescribe un secreto existente.
- `sql` crea/inicia exclusivamente `lionsun-dev-sqlserver`, espera salud SQL y
  utiliza `lionsun_dev_sqlserver_data`. No ejecutar junto a Testcontainers SQL.
- `inicializar` crea, solo si falta, `LionsunSystemV1_Dev` y habilita
  `ALLOW_SNAPSHOT_ISOLATION`, como requieren las consultas existentes. No crea
  tablas de negocio ni usuarios.
- `migrar` comprueba contenedor, puerto y base, muestra versiones previas y
  rechaza un historial fallido/inesperado. Arranca la aplicacion sin servidor web
  con Flyway habilitado solo para esta ejecucion. Flyway aplica pendientes y
  valida checksums. Comprueba las once versiones exitosas al terminar.
- `bootstrap` pide nombre, username y contraseña ADMINISTRADOR de desarrollo.
  Usa el mecanismo existente, sin servidor web. Rechaza una tabla de usuarios
  no vacia. No modifica claves de cuentas existentes ni inserta usuarios por SQL.
  Flyway permanece deshabilitado en bootstrap y ejecucion normal.

Los scripts fijan el destino JDBC a
`jdbc:sqlserver://127.0.0.1:11433;databaseName=LionsunSystemV1_Dev;encrypt=true;trustServerCertificate=true`.
SQL se publica solo en loopback; `trustServerCertificate=true` y SA son exclusivos
de este entorno local aislado. No copiar esta configuracion a produccion.
No hay cambio de valores predeterminados en `application.properties`.

## Uso diario: iniciar y detener

Terminal 1, raiz del repositorio:

```powershell
.\dev\local.ps1 sql
.\dev\local.ps1 backend
```

Terminal 2, raiz del repositorio:

```powershell
cd frontend
npm.cmd start
```

Abrir `http://localhost:4200`. Backend: `http://localhost:8484`.
El script de backend fija tambien `SERVER_ADDRESS=127.0.0.1` para este proceso.
El proxy Angular existente mantiene `/api/**` hacia `http://localhost:8484`.
No es necesario configurar CORS.

Para detener: Ctrl+C en Angular; Ctrl+C en backend; despues, desde la raiz:

```powershell
.\dev\local.ps1 detener
```

Volver a ejecutar `sql` conserva base y usuarios. No repetir bootstrap si ya hay
cuentas. No borrar ni recrear el secreto para rotar SA: el volumen conserva la
clave anterior. No borrar volumenes, no usar `down -v` ni `flyway clean`.
Para empezar desde cero, solicitar un procedimiento separado de respaldo y una
nueva base/volumen; esta entrega no incluye comandos de borrado.

## Ejecutar desde IntelliJ IDEA

Seleccionar JDK 21 en Project SDK y en la configuracion de ejecucion de
`com.lionsun.LionsunSystemV1Application`, con directorio de trabajo en la raiz.
No añadir argumentos de migracion o bootstrap a la ejecucion normal.

Opcion recomendada: cerrar todas las instancias de IntelliJ y abrirlo desde una
PowerShell que ya tenga el entorno cargado:

```powershell
. .\dev\local.ps1 entorno
& 'C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2024.3.7.1\bin\idea64.exe' .
```

El punto y espacio iniciales hacen dot-sourcing: las variables quedan en esta
terminal y se heredan al nuevo proceso IDE. Una instancia de IntelliJ ya abierta
puede conservar el entorno anterior. Adaptar la ruta si cambia la instalacion.
Cerrar esta terminal al terminar; no compartir su entorno ni iniciar otros
programas desde ella mientras conserve la contraseña.

Variables que recibira IntelliJ:

| Variable | Valor local |
|---|---|
| `LIONSUN_DB_URL` | URL fija indicada arriba |
| `LIONSUN_DB_USERNAME` | `sa` |
| `LIONSUN_DB_PASSWORD` | Secreto DPAPI cargado en memoria |
| `LIONSUN_PORT` | `8484` |
| `SERVER_ADDRESS` | `127.0.0.1` |
| `LIONSUN_FLYWAY_ENABLED` | `false` |

Alternativamente, introducir esas variables en una configuracion privada del IDE,
sin compartirla ni versionarla. No pegar secretos en este informe, properties,
argumentos de ejecucion o capturas. No establecer `LIONSUN_BOOTSTRAP_ADMIN` en el
arranque diario. Si el JDK tiene otra ruta, usar `-JavaHome 'ruta-del-jdk-21'`
en las acciones del script que arrancan Java o cargan el entorno.

## Verificar y crear cuentas mediante APIs existentes

Desde la raiz, con backend disponible; los scripts solicitan credenciales
interactivamente y no muestran Basic, contraseña ni token:

```powershell
.\dev\local.ps1 estado
.\dev\api.ps1 verificar
.\dev\api.ps1 crear-vendedor
.\dev\api.ps1 crear-lector
.\dev\api.ps1 verificar -ViaFrontend
```

Para las altas, autenticarse como administrador de desarrollo. Se usan
`POST /api/admin/usuarios` y `POST /api/admin/usuarios/lectores` respectivamente,
con cookie/token CSRF obtenidos previamente. Datos: nombre, username y password;
el servidor fija el rol. No existe un endpoint de alta administrativa adicional.
No reintentar ciegamente un alta si hubo un corte: consultar antes los usuarios
con el administrador; esos endpoints no ofrecen Idempotency-Key.

`verificar` comprueba `/api/auth/me`, `/api/auth/csrf`, el 401 al retirar Basic y
el reingreso al reenviarlo. `-ViaFrontend` usa el proxy en 4200. Estas comprobaciones
HTTP no certifican JavaScript, cache Basic o logout de navegador.

En navegador: probar las tres cuentas, nombre/rol mostrado, cerrar sesion, intentar
volver a `/app`, recargar y reingresar. LECTOR no escribe; VENDEDOR no accede a
reportes administrativos. Este incremento no crea pantallas para probar esos
casos de negocio. La autorizacion sigue siendo responsabilidad del backend.

## Errores habituales

- **DataSource sin URL:** IntelliJ no heredo las variables o conserva una instancia
  anterior. Cargar entorno y volver a abrir; no añadir una conexion por defecto.
- **Docker no responde:** abrir Docker Desktop y esperar el motor Linux. Una
  denegacion del sandbox de Codex no significa que Docker este ausente.
- **Puerto ocupado:** comprobar `Get-NetTCPConnection -LocalPort 11433,8484,4200`.
  No detener procesos ajenos ni cambiar la URL silenciosamente.
- **SQL no healthy:** consultar `docker logs --tail 50 lionsun-dev-sqlserver`
  localmente, sin publicar logs sin revisar. Revisar recursos Docker y la clave
  del volumen existente. No resetear el volumen como solucion automatica.
- **Falta tabla o validacion JPA:** ejecutar primero `inicializar` y `migrar` contra
  el contenedor verificado. No usar `ddl-auto=update`.
- **Bootstrap rechazado:** ya hay usuarios; conservarlos y usar su cuenta. No hay
  recuperacion automatica de contraseña en este incremento.
- **401:** revisar credenciales y usuario activo. **403:** distinguir permisos y
  cookie/token CSRF; no deshabilitar CSRF. **502/504 o error proxy:** revisar backend.

Referencia operativa SQL: [Microsoft Learn](https://learn.microsoft.com/en-us/sql/linux/quickstart-install-connect-docker).
No se instalaron herramientas de sistema, no se crearon commits ni se publico nada.
