# Validación del contrato navegador–API

Base: auditoria-lionsun, fb6c9693c42db078a50bb4632a9613a7e891be68, árbol limpio.
Estado: CONTRATO HTTP VERIFICADO, 5 integraciones aprobadas. Sin cambios de producción,
configuración, dependencias o migraciones. Sin commit ni push. Sin Angular.

## Alcance y método

AutenticacionApiIT inicia Spring Boot y sus filtros reales con SQL Server efímero,
V1–V11 y JPA validate, ContainerOnlyDriver y un contenedor sin reutilización.
HTTP sobre loopback, puerto aleatorio, cookie jar independiente por escenario,
URI y Referer del mismo origen y Origin en escrituras. No sustituye seguridad
ni añade controllers. Credenciales generadas y BCrypt en memoria/base efímera;
no hay credenciales en configuración, archivos o mensajes de prueba.
Se utiliza el alta de clientes para comprobar idempotencia sin recorrer ni
modificar reglas financieras. Las denegaciones se contrastan con once tablas.

Se encontraron Edge y Node locales, pero no Playwright, Puppeteer o herramientas
de navegador conectadas. No se instala infraestructura ni se crea un frontend.
La prueba HTTP no certifica ejecución JavaScript, políticas reales del navegador,
comportamiento móvil, caché Basic del navegador o despliegue HTTPS/proxy.

## Contrato que se verifica

1. GET /api/auth/me con Authorization: Basic (usuario:contraseña codificados
   en Base64). La codificación no cifra; en nube debe usarse HTTPS.
2. GET /api/auth/csrf con Basic y conservación de cookies del mismo origen.
   Leer headerName, token y parameterName de la respuesta JSON.
3. POST /api/clientes con Basic, cookie CSRF, cabecera headerName=token,
   Content-Type application/json e Idempotency-Key propio de la operación.
4. En reintentos conservar clave y body del comando; mantener autenticación
   y CSRF válidos. Consultar CSRF no es una nueva operación comercial.
5. GET comerciales no requieren cabecera CSRF. La ausencia de CSRF o permisos
   puede producir403; credenciales inválidas/inactivo401. No distinguir la causa
   de un403 únicamente por su código; comprobar el flujo y estado del cliente.

Observado y comprobado: cookie XSRF-TOKEN, Path=/, HttpOnly=true. En HTTP local
Secure=false; no se extrapola al despliegue HTTPS. JSON: headerName=X-XSRF-TOKEN,
parameterName=_csrf, token enmascarado distinto del valor original de la cookie.
Con Basic, cookie y token JSON en la cabecera, POST responde201. Cookie sin
cabecera, cabecera inválida, valor original de cookie como cabecera y token sin
cookie responden403. Token/cookie válidos sin Basic responden401.
El interceptor XSRF estándar basado en leer la cookie desde JavaScript no basta
con este contrato: HttpOnly impide esa lectura y el valor original no es la
representación aceptada por la cabecera. Angular puede usar explícitamente el
token JSON y la cabecera indicada, conservando la cookie, sin cambiar el servidor.

## Roles

ADMINISTRADOR: consultas y gestión administrativa existentes.
VENDEDOR: consultas comerciales y operaciones autorizadas; sin reportes F6
ni gestión de usuarios. LECTOR: consultas comerciales y F6, sin escrituras ni
gestión de usuarios. La prueba verifica estos rechazos con CSRF válido, para
separar autorización de protección CSRF. No se cambian permisos.

## Logout con Basic sin sesión

El servidor conserva SessionCreationPolicy.STATELESS y logout deshabilitado.
Angular puede vaciar credenciales/token y datos que mantiene en memoria, y dejar
de enviar Authorization. Eso no revoca la contraseña ni invalida una sesión de
servidor: no hay tal sesión de autenticación. Volver a enviar credenciales válidas
permite entrar de nuevo. Cerrar pestaña no garantiza invalidación; un navegador
puede conservar credenciales Basic en su propia caché. La prueba HTTP comprueba
retirada/reenvío de Basic con las mismas cookies, ausencia de JSESSIONID y falta
de acceso a /logout; no simula ni vacía la caché de un navegador.

## Mismo origen y límites

Angular en / y /api dirigido al backend dentro del mismo esquema/host/puerto
evita necesitar CORS para ese intercambio. Un puerto distinto sin proxy es
otro origen. No se introduce JWT, OAuth o una nueva autenticación.
HTTPS, cabeceras/cookies vistas desde el dominio final y reglas de proxy deben
verificarse al desplegar; el HTTP local efímero no los demuestra.
Credenciales y CSRF deben limitarse al origen de la API, sin persistir contraseñas
en almacenamiento del navegador ni registrarlas en logs.

## Pruebas y evidencia

AutenticacionApiIT: 5 métodos aprobados, 0 fallos, errores u omisiones;
0 reintentos; BUILD SUCCESS. Maven3min14s, clase156.8s, 23/11/2026.

| Método | Verificación aprobada |
|---|---|
| identidadCredencialesYUsuarioInactivo | Tres roles con identidad de solo cinco campos, sin secretos; credenciales incorrectas, anónimo e inactivo401; challenge Basic |
| cookieTokenCabeceraYPostProtegido | GET sin CSRF; cookie HttpOnly y token JSON enmascarado; combinaciones inválidas403 sin cambios; sin Basic401; combinación válida201 |
| rolesSeAplicanEnBackend | A/LECTOR consultan resumen; V rechazado; LECTOR no escribe ni administra usuarios con CSRF válido; A consulta usuarios; once tablas sin modificaciones |
| reintentoIdempotenteYConflictoSeguro | Primer POST201; replay201 con recibo idéntico y sin nuevos cambios; body distinto con misma clave409 seguro; exactamente un cliente, operación y auditoría nuevos |
| retirarBasicNoRevocaLasCredenciales | Mismas cookies: sin Authorization401, reenviar Basic200; sin JSESSIONID; /logout403 |

Una selección dirigida, con los filtros de producción y Java21. No se ejecutan
unitarias ni suites históricas C1–C5/F6.
Comando: mvnw.cmd -o -B -ntp -Pintegration test-compile
failsafe:integration-test failsafe:verify -Dit.test=AutenticacionApiIT,
con Java21 explícito. Evidencia: target/auth-api-integracion.log,
target/failsafe-reports/TEST-com.lionsun.integration.AutenticacionApiIT.xml,
reporte TXT y failsafe-summary.xml (completed5, failures0, errors0, skipped0,
flakes0, timeout=false). Pool/contexto y contenedor cerrados por el fixture.
Avisos de prelogin durante arranque, dialecto Hibernate explícito y arranque
Spring54.846s, sin cambios de parámetros ni atribución de causas no demostradas.

No se encontró bloqueo de backend para implementar el cliente bajo el mismo
origen. Recomendación: Basic explícito, token JSON CSRF y cookie, claves de
reintento conservadas y comprobación posterior en navegador/dominio HTTPS reales.

## Archivos y riesgos

Solo nuevos: src/test/java/com/lionsun/integration/AutenticacionApiIT.java y este
informe. Producción intacta. Persisten JDBC/HY008 histórico, latencias, arranque
lento, aviso Hikari sin causa demostrada, benchmark pendiente y concurrencia
limitada; esta validación no pretende resolverlos ni certificar rendimiento.
Git final: rama/HEAD base conservados, ningún archivo rastreado modificado,
dos archivos nuevos sin staging; diff --check correcto. Sin commit ni push.
