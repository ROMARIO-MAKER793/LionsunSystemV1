# SEC-PERF-02 — Autenticación por sesión segura

26/11/2026 · `feature/frontend-angular`.

## Resultado

Implementada la sesión HTTP administrada por Spring Security, sin fallback Basic, JWT, dependencias nuevas ni reducción de BCrypt 12. Angular conserva Login e Inicio y el diseño aprobado. Los GET financieros reutilizan la sesión; logout la invalida en el servidor. Scripts y pruebas mantenidos se adaptaron al mismo contrato.

En una comparación HTTP real con SQL Server **efímero**, Basic produjo 18 verificaciones de contraseña para 18 GET; sesión produjo una verificación en el login y ninguna adicional durante esos GET o los cambios de período. Un segundo login elevó el contador a dos. Se compararon también las respuestas financieras, ignorando solamente `consultadoEn`: iguales antes/después.

No se cambió ningún dato de `LionsunSystemV1_Dev`, entidad, servicio financiero, controller de negocio, migración, afinidad o recurso. Los contenedores de integración aplicaron las migraciones existentes a bases efímeras; no se ejecutó Flyway contra Dev. No se recargó UX021-01 ni se inició Angular 03. Sin commit/push.

## Contrato implementado

| Método/ruta | Comportamiento |
| --- | --- |
| GET `/api/auth/csrf` | Público; mismo JSON de token enmascarado y cookie HttpOnly. No entrega identidad |
| POST `/api/auth/login` | `application/x-www-form-urlencoded`, campos `username/password`, token JSON en `X-XSRF-TOKEN` y cookies; 204 al autenticar |
| GET `/api/auth/me` | Conserva UsuarioResponse; requiere sesión válida; 401 si no existe o fue revocada |
| POST `/api/auth/logout` | Exige CSRF; invalida sesión, contexto y cookies; 204. Puede cerrar una sesión expirada/ausente con un par CSRF válido |
| Reportes y escrituras comerciales | Mismos DTO, permisos, actor, idempotencia y reglas financieras |

Errores de seguridad JSON con `codigo/mensaje`, sin valores de la petición ni excepciones: 401 `NO_AUTENTICADO`; 403 `ACCESO_DENEGADO` o `CSRF_INVALIDO`; 503 `AUTENTICACION_NO_DISPONIBLE` si no se puede revalidar cuenta/rol. El filtro CSRF puede responder 403 antes de autenticar un POST; con CSRF válido, credenciales incorrectas responden 401. No se redirige a formularios HTML ni se envía desafío Basic.

Flujo Angular: obtener CSRF → POST login → renovar CSRF → consultar identidad → Inicio. La cookie previa de CSRF se elimina al autenticar; no reutilizar el token anterior. Logout obtiene un par vigente y realiza POST; descarta el token local. El próximo login empieza obteniendo otro token. No se deshabilitó la protección XOR/BREACH ni se hizo legible la cookie CSRF desde JavaScript.

## Sesión, permisos y cierre

- `IF_REQUIRED`, login mediante filtro estándar y rotación `changeSessionId`. El contexto queda guardado por la integración estándar de Spring Security con HttpSession, sin un controlador de login manual.
- Cookie de sesión HttpOnly, SameSite=Lax, host-only, seguimiento por cookies y sesión solo en memoria, sin remember-me ni persistencia en disco. Reiniciar el backend requiere otro login.
- Inactividad de 30 minutos. No es un límite absoluto: las peticiones también renuevan actividad. No se afirma que cerrar una pestaña revoque la sesión del servidor.
- `Secure=true` por defecto. `dev/local.ps1 backend` y `entorno` fijan `LIONSUN_COOKIE_SECURE=false` para el HTTP local en loopback. Un arranque HTTP local directo desde IntelliJ también necesita esa variable; fuera de loopback se requiere HTTPS y conservar Secure. No se cambió el almacenamiento DPAPI de la contraseña SQL.
- El principal conserva ID y nombre/autoridades; Spring elimina contraseña y credenciales antes de guardar la autenticación. Pruebas inspeccionan el contexto de sesión y verifican que ambos campos de contraseña/credenciales sean nulos.
- Antes de cada petición protegida, una proyección consulta ID, activo y rol sin seleccionar el hash. Si falta la cuenta, cambia ID/rol o queda inactiva, se invalida la sesión y responde 401. No se actualizan silenciosamente las autoridades antiguas. El servidor falla cerrado si la consulta no puede ejecutarse.
- ADMINISTRADOR y LECTOR conservan reportes. VENDEDOR conserva su espacio operativo y no solicita reportes. LECTOR sigue sin escrituras. Se conservan reglas HTTP, autorización de servicio y actor derivado del servidor.
- Angular restaura `/me` y CSRF al entrar en una ruta protegida tras recargar. Comparte la restauración en curso para evitar solicitudes duplicadas. No guarda Basic, contraseña o token de autenticación; CSRF e identidad quedan solo en memoria.
- Logout cancela consultas y limpia datos financieros temporales inmediatamente. La navegación al Login confirma primero el POST exitoso. Si falla la red, muestra que el cierre del servidor no se pudo confirmar y permite reintentar.
- `BroadcastChannel` comunica únicamente la cadena `sesion-cambiada`, sin datos personales ni secretos. En Chrome, otra pestaña descarta identidad, token y consultas al cambiar/cerrar sesión. No utiliza localStorage como bus de eventos.

## Rendimiento medido

Archivo de la corrida final: `target/sec-perf-02-http-1795706241849.jsonl`. Contiene solamente fases, rutas, códigos y tiempos; no cuerpos, cabeceras, cookies, tokens o credenciales.

Se ejecutaron solicitudes HTTP con Java HttpClient contra Spring Boot y SQL Server CU20 efímero. Misma base, usuario, datos y rutas; se cambió únicamente la estrategia de autenticación mediante una configuración **exclusiva de prueba** para el baseline Basic. Basic no existe como modo alternativo de producción. Un calentamiento por ruta excluido y cinco muestras medidas por combinación.

| GET | Basic: mediana ms | Sesión: mediana ms | Sesión: mínimo–máximo ms |
| --- | ---: | ---: | ---: |
| Resumen | 1.244,2 | 333,3 | 228,3–439,0 |
| Deudores | 1.333,2 | 301,1 | 230,8–307,2 |
| Cobranzas | 977,1 | 342,5 | 127,6–517,1 |

Todos esos GET respondieron 200. POST login inicial: **1.492,9 ms**, 204. POST logout: **7,7 ms**, 204. Nuevo POST login: **754,0 ms**, 204. Estos tiempos de POST excluyen la obtención previa de CSRF. El primer login puede incluir la inicialización del hash ficticio que Spring usa contra ataques de enumeración por tiempo; no se eliminó esa protección.

Cambios de período con sesión, GET resumen/cobranzas respectivamente: Ayer 248,7/73,7 ms; 7 días 208,8/79,8 ms; mes 302,0/53,2 ms; regreso a Hoy 24,4/21,6 ms. Son solicitudes secuenciales del control HTTP; no un tiempo de render Angular.

Chrome headless real ejecutó el Angular compilado, servido por un proxy local de prueba hacia ese backend efímero. Tiempos observables hasta completar las tarjetas: Hoy **521 ms**, Ayer **803 ms**, 7 días **322 ms**, Este mes **578 ms**; dos GET financieros por cambio, conservando deudores. Recarga con restauración de sesión: **1.706 ms**, sin repetir POST login. El sondeo DOM fue de 30 ms: incluye transporte, procesamiento, actualización visual y espera del sondeo; no es CPU de render exclusivo.

Límites de estas mediciones:

- La base efímera del ensayo de autenticación tiene clientes de prueba y no contiene UX021-01 ni su actividad financiera. Las otras integraciones de reportes sí verifican sus fixtures financieros con importes y movimientos. No extrapolar porcentajes o tiempos al lote Dev ni al despliegue final.
- No se obtuvo una nueva pareja autenticada antes/después contra Dev con credenciales del PO. Los resultados parciales previos del PO permanecen históricos; no se mezclaron con estas muestras ni se inventaron p95.
- Se confirmó la eliminación de BCrypt por GET y una reducción de latencia en el control. No se midió tiempo exclusivo de BCrypt, Tomcat, Hikari o JDBC por petición. La latencia residual requiere perfil propio antes de atribuirla a SQL.
- El proxy de la prueba Chrome no es `ng serve :4200`. No se presenta como una medición nueva del proxy Angular de desarrollo. No se alteró su configuración.

## Scripts y compatibilidad

`dev/sesion-api.ps1` centraliza login, CSRF y logout. Valida origen loopback, conserva cookies en WebRequestSession, no sigue redirecciones, renueva CSRF tras login y borra cabeceras retenidas por PowerShell. Contraseña solo en el POST de login, sin Basic ni ficheros de credenciales nuevos.

Consumidores adaptados: `dev/api.ps1`, `dev/datos-inicio.ps1`, `dev/medir-inicio-http.ps1`, pruebas PowerShell y clientes HTTP de integración. El acceso directo con Basic ahora responde 401; no hay transición silenciosa manteniendo ambos mecanismos.

El generador conserva plan, diario, actor, comprobación de base, FIFO, barreras contra duplicados e Idempotency-Key. No reintenta 401/403/409 ni vuelve a autenticar automáticamente para repetir una escritura. Solo se ejecutaron sus pruebas simuladas; no se ejecutó su carga real. Los POST de login/logout son cambios de estado de autenticación, no movimientos financieros.

El medidor registra login y logout por separado del bucle GET. Su fila Login indica explícitamente `alcance=csrf+login+renovacion-csrf`; no comparar ese total de tres llamadas con el POST aislado de la tabla anterior. La fila Logout incluye obtención CSRF y POST. La copia local histórica `.local/devsql02-http.ps1` delega al medidor vigente.

## Verificación

| Ejecución | Resultado |
| --- | --- |
| Maven Wrapper, Java 21, suite unitaria completa | 153 casos, cero fallos/errores, una omisión; 2 min 15 s |
| Verificación final dirigida: SesionSeguraTest, CsrfPowerShellTest, AplicacionCreditoTest | 15 aprobadas, incluida prueba adicional Secure/HTTPS; 1 min 56 s |
| Angular build producción final | Aprobado; 29,470 s; bundle inicial 342,57 kB |
| Angular unitarias finales | 58 aprobadas; 23,92 s, más preparación del runner |
| Generador y medidor, HTTP simulado | 47 y 18 comprobaciones aprobadas; sin red ni SQL |
| MovimientosGuiasClienteIT / ReporteCobranzasIT / ReporteDeudoresIT / ReporteVentasIT / RolLectorIT | 5 / 6 / 6 / 7 / 5 aprobadas: 29 casos |
| AutenticacionApiIT, corrida final | 10 aprobadas, cero omisiones; Maven 4 min 23 s; clase 216,9 s |
| Chrome real por CDP, sin librerías nuevas | Login, recarga, roles, CSRF, cookies, storage, filtros, teclado móvil, otra pestaña, logout/replay y nuevo login aprobados |

La omisión unitaria corresponde al diagnóstico F6 condicionado por una propiedad JVM (`OptInDiagnosticoF6Test`); no se activó ese diagnóstico ajeno al incremento. Las 39 integraciones aprobadas se verificaron en dos ejecuciones: 29 reportes/roles en la primera y los 10 casos de autenticación en la repetición dirigida final. No se afirma una segunda ejecución de las otras 29.

Incidencias corregidas sin debilitar aserciones:

- La revalidación compara roles `ROLE_*`, conservando autoridades técnicas de Spring Security 7 que no representan roles de negocio.
- PowerShell conserva cabeceras en WebRequestSession; se limpian entre llamadas para no reutilizar un token accidentalmente. La prueba real negativa CSRF detectó ese comportamiento.
- Un fixture preexistente de AplicacionCreditoTest recibía 0 de Mockito para `Integer operacionAnulacionId`; se hizo explícito null para representar una guía vigente. Todas sus aserciones de importes, 101 fuentes y secuencia permanecen. Servicio financiero intacto.
- La primera corrida Chrome falló al simular Enter sin esperar el viewport/foco y sin el texto de tecla. Se corrigió la automatización; la prueba final pasó sin cambiar CSS ni menú.
- El lanzador temporal de integración distingue warnings Java por stderr del exit code de Maven y restaura el contenedor Dev en finally.

No se ejecutó la clase extensa LionsunSystemV1ApplicationIT completa; se adaptó su transporte y compiló. Tampoco se ejecutaron todas las integraciones existentes ajenas a esta autenticación. No se ensayó HTTPS real con certificado ni estabilidad prolongada del incidente 701.

## Archivos del incremento

Creados:

- `src/main/java/com/lionsun/configuracion/{UsuarioAutenticado,FiltroEstadoSesion,RespuestasSeguridad}.java`.
- `src/main/java/com/lionsun/identidad/dto/EstadoAutenticacion.java`.
- `src/test/java/com/lionsun/unit/SesionSeguraTest.java` y `src/test/java/com/lionsun/testsupport/SesionesPrueba.java`.
- `dev/sesion-api.ps1`, `dev/sesion-chrome.tests.mjs` y este informe.

Modificados:

- Backend: ConfiguracionSeguridad, UsuarioRepository y application.properties.
- Angular: auth/autenticacion.service.ts, autenticacion.guard.ts, autenticacion.interceptor.ts y autenticacion.spec.ts; layout/layout.ts, layout.html y layout.spec.ts; inicio/inicio.spec.ts; frontend/README.md. Login conserva su formulario y se integra a través del servicio actualizado.
- Scripts/documentación: dev/api.ps1, local.ps1, datos-inicio.ps1, datos-inicio.tests.ps1, datos-inicio-security.tests.ps1, medir-inicio-http.ps1, medir-inicio-http.tests.ps1 y DATOS_INICIO.md.
- Integración: AutenticacionApiIT, LionsunSystemV1ApplicationIT, MovimientosGuiasClienteIT, ReporteCobranzasIT, ReporteDeudoresIT, ReporteVentasIT y RolLectorIT; unitarias CsrfPowerShellTest y el fixture de AplicacionCreditoTest.

Sin traslados ni eliminaciones propios. Se conservaron los cambios preexistentes de Angular 02.x, incluida la eliminación ya pendiente de bienvenida.ts y las rutas existentes. Los scripts y logs operativos bajo `.local/`, las métricas y el perfil privado Chrome bajo `target/` están ignorados por Git. Ningún cambio en pom.xml, entidades o migraciones.

## Entorno y prueba manual en Chrome

SQL Dev se detuvo temporalmente durante cada ejecución de integración para mantener un solo SQL activo. Se restauró el **mismo contenedor y volumen**, sin recrearlos. Recursos conservados: 3 GiB y cuota de 2 CPU; estado healthy antes del arranque final. El backend se inicia con `dev/local.ps1 backend`, sin Flyway ni bootstrap.

Comprobación final realizada: backend Java PID 30776 en `127.0.0.1:8484`, iniciado correctamente en 30,367 s; Angular PID 29816 en `::1:4200`; SQL `running/healthy` con los límites anteriores. GET Dev `/api/auth/csrf`: 200, contrato JSON válido, cookie HttpOnly y Secure=false local; GET `/api/auth/me` anónimo: 401. No se imprimieron cookies ni tokens. Ambas aplicaciones quedaron ejecutándose para la validación manual. `git diff --check` y el análisis de sintaxis de los cinco scripts de transporte finalizaron sin errores.

```powershell
# Terminal backend, si no está ya iniciado:
.\dev\local.ps1 backend
# Otra terminal:
cd frontend
npm.cmd start
```

1. Abrir `http://localhost:4200/app` y recargar con Ctrl+F5. Iniciar sesión con una cuenta local real. En Network: CSRF → POST login 204 → renovación CSRF → me 200. Los GET de Inicio no llevan Authorization ni repiten login.
2. En Application, verificar cookie JSESSIONID HttpOnly/SameSite=Lax; Secure es false en el HTTP local. localStorage/sessionStorage deben quedar vacíos de identidad, credenciales o autenticación. No compartir capturas de cookies, tokens o HAR.
3. Cambiar Hoy, Ayer, 7 días y Este mes. Revisar tiempos y peticiones; deudores no debe recargarse solo por cambiar período dentro de su vigencia de 30 s. Actualizar fuerza las consultas. Recargar `/app`: debe restaurar identidad sin pedir contraseña ni POST login.
4. Para contrastar UX021-01, usar **Fechas 25/11/2026**: el día actual ya es 26/11, por lo que Hoy/Ayer no equivalen a los del día de carga. Si no hubo otros movimientos, los valores esperados comunicados por el PO para ese rango son ventas 100, cobranzas 700, deuda actual 400 y tres deudores. Esta conciliación Dev posterior al cambio requiere la cuenta del PO; no se afirma realizada aquí.
5. Abrir otra pestaña de Inicio y cerrar sesión en una. Ambas deben descartar datos temporales. Volver a `/app` debe llevar a Login. La cookie anterior debe ser rechazada; no copiarla para compartirla.
6. Comprobar LECTOR sin escrituras y VENDEDOR operativo sin solicitudes administrativas. Reducir viewport a 375 px, abrir Menú con teclado, cerrar con Escape y verificar foco; repetir logout dentro del menú.

Mediciones del entorno Dev, solo lectura comercial, credencial en diálogo local:

```powershell
.\dev\medir-inicio-http.ps1 -FechaReferencia '2026-11-25' -Rondas 3 |
    Tee-Object .local/sec-perf-02-dev-directo.jsonl
.\dev\medir-inicio-http.ps1 -ViaFrontend -FechaReferencia '2026-11-25' -Rondas 3 |
    Tee-Object .local/sec-perf-02-dev-proxy.jsonl
.\dev\api.ps1 -Accion verificar
```

No ejecutar cargar para verificar autenticación. Para repetir integración, compilar Angular primero y detener de forma controlada el backend/SQL Dev antes de ejecutar Maven con el perfil integration; no ejecutar SQL efímero en paralelo con el persistente. Los comandos exactos usados fueron `mvnw.cmd -B -ntp test`, el build/test Angular y `mvnw.cmd -B -ntp -Pintegration -Dit.test=AutenticacionApiIT,ReporteVentasIT,ReporteDeudoresIT,ReporteCobranzasIT,MovimientosGuiasClienteIT,RolLectorIT test-compile failsafe:integration-test failsafe:verify`; la repetición final seleccionó solo AutenticacionApiIT. Usar Java 21 explícitamente y Maven Wrapper.

## Pendientes y reversión

- Medición autenticada Dev/proxy y conciliación visual del lote por el PO. El control efímero no sustituye esas mediciones del entorno de trabajo.
- TLS real del despliegue, comportamiento en el dispositivo móvil físico y observación prolongada de SQL 701 quedan fuera de esta validación. Eliminar BCrypt de GET no demuestra resolver el incidente SQL.
- No hay expiración absoluta, remember-me, revocación global administrativa ni infraestructura de sesiones distribuidas. Futuros cambios de contraseña deben revocar sesiones afectadas; hoy no existe ese endpoint. Las cuentas/roles sí se revalidan ya en cada solicitud protegida.
- La cookie robada sigue siendo una credencial: HttpOnly, TLS, SameSite y CSRF reducen exposición, pero no sustituyen prevenir XSS. No se introdujo una política nueva de límites de intentos de login.
- Reversión, si se autoriza: restaurar conjuntamente la versión anterior de backend, Angular y scripts y reiniciar backend para descartar sesiones. No mantener Basic como bypass ni realizar rollback SQL. No usar reset/clean sobre este workspace con cambios previos; no se creó un commit de reversión.

Rama `feature/frontend-angular`, cambios pendientes para revisión; sin commit/push.

Referencias de implementación consultadas: [sesiones Spring Security 7](https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/session-management.html), [CSRF y renovación para aplicaciones JavaScript](https://docs.spring.io/spring-security/reference/7.0/servlet/exploits/csrf.html), [login mediante filtros estándar](https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/passwords/form.html). La inicialización del hash ficticio está en [DaoAuthenticationProvider 7.0.5](https://github.com/spring-projects/spring-security/blob/7.0.5/core/src/main/java/org/springframework/security/authentication/dao/DaoAuthenticationProvider.java).
