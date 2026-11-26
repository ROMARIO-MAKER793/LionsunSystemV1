# SEC-PERF-01 — BCrypt y alternativa de autenticación para la V1

Fecha: 25/11/2026. Rama: `feature/frontend-angular`. Evaluación, sin implementación de otra autenticación.

## Conclusión y grado de confirmación

**Está confirmado por el código que la configuración actual vuelve a autenticar con BCrypt en cada petición Basic.** El coste 12 es deliberado y se conserva. El control previo de BCrypt, los tiempos HTTP aportados por el PO y las consultas SQL cortas hacen de esta verificación la explicación principal de la latencia habitual. **No está confirmado mediante tiempos correlacionados que represente una proporción determinada de cada GET real de reportes.** No presentar 800,1 ms como una medición del filtro del backend ni restarlo de 1,1–1,2 s para inventar el tiempo del servicio.

Recomiendo una sesión HTTP gestionada por Spring Security para la aplicación Angular de la V1: BCrypt al iniciar sesión; contexto autenticado reutilizado en las siguientes peticiones. No recomiendo bajar el coste, almacenar credenciales Basic en una caché ni introducir JWT para este monolito. La recomendación arquitectónica tiene fundamento suficiente; la validación cuantitativa del beneficio sigue pendiente.

Spring Security explica que las funciones adaptativas de contraseña son intencionadamente costosas y recomienda intercambiar la contraseña por una credencial de corta duración para las solicitudes posteriores. [Documentación oficial: almacenamiento de contraseñas](https://docs.spring.io/spring-security/reference/7.0/features/authentication/password-storage.html).

## Evidencia y mediciones

### Flujo vigente inspeccionado

`ConfiguracionSeguridad.java` declara `BCryptPasswordEncoder(12)`, `SessionCreationPolicy.STATELESS` y HTTP Basic. No configura una caché de autenticaciones reutilizable entre peticiones. El `UserDetailsService` consulta al usuario y entrega su estado/rol al proveedor de autenticación.

El interceptor Angular agrega `Authorization` a cada llamada relativa `/api/`; `AutenticacionService` mantiene Basic solo en memoria. Un login Angular realiza primero `GET /api/auth/me` y luego `GET /api/auth/csrf`: ambos autenticados. Cada GET posterior de resumen, deudores o cobranzas entra nuevamente al mecanismo Basic. No hay un paso de autenticación reutilizable entre esos GET por el mero hecho de compartir cookies o una conexión HTTP.

La secuencia es BasicAuthenticationFilter → AuthenticationManager/proveedor de usuarios → verificación de contraseña → autorización → controlador/servicio. Las reglas HTTP y `@PreAuthorize` de los tres servicios financieros siguen restringidas a ADMINISTRADOR y LECTOR. VENDEDOR no debe consultarlos. [Documentación oficial: Basic](https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/passwords/basic.html).

### Mediciones previas disponibles, no repetidas ni emparejadas en esta tarea

| Etapa | Resultado disponible | Alcance real |
| --- | --- | --- |
| HTTP autenticado directo/proxy | Habitualmente 1.100–1.200 ms; primer resumen 2.890 ms | Resultados parciales comunicados por PO; faltan JSONL completos para estadísticas por endpoint |
| BCrypt 12 | Mediana 800,1 ms; ocho verificaciones después de tres calentamientos | JVM Java 21 independiente, datos ficticios; no autenticación de una petición del backend |
| HTTP sin Authorization | Mediana 4,5 ms directo; 14,3 ms proxy | GET `/api/auth/me`, 401; no accede al reporte |
| Motor SQL: resumen | Media 6,826 ms; máximo 84,676 ms | Estadísticas históricas del plan en caché |
| Motor SQL: deudores | Totales 2,609 ms; página 1,429 ms de media | Cohortes distintas; no sumar medias como si fueran una petición |
| Motor SQL: cobranzas | Totales 0,598 ms; página 1,075 ms de media | No incluye préstamo Hikari ni toda la llamada JDBC |
| Motor SQL: usuario | Media 0,282 ms | Consulta del usuario; excluye el cálculo BCrypt en Java |

Detalle y muestras: [DEV-SQL-04](DEV-SQL-04.md). Las cifras no permiten explicar por sí solas el acceso frío de 2.890 ms, calcular porcentajes exactos ni descartar esperas intermitentes de conexión.

### Trabajo realmente realizado en SEC-PERF-01

- Se verificaron los listeners: backend Java PID 11464 en `127.0.0.1:8484` y Angular PID 29816 en `::1:4200`.
- Docker informó `running/healthy`, límite 3.221.225.472 bytes y NanoCpus 2.000.000.000. No se aplicó afinidad ni se cambió ningún recurso.
- Se buscó evidencia previa: no había archivos JFR completados, logs de acceso preparados ni JSONL autenticados completos disponibles para esta correlación.
- Se inició **una** grabación local del backend con `dev/devsql04-minimo.jfc`: solo muestreo de ejecución, CPU, esperas y GC, sin valores HTTP, credenciales, variables de entorno ni parámetros SQL. Archivo ignorado por Git: `.local/sec-perf-01.jfr`, 266.317 bytes.
- JFR informó inicio 22:20:10 UTC, duración registrada 1.361 s, 221 muestras de ejecución, 781 eventos ThreadPark, cuatro SocketRead y dos GC. **Ninguna muestra de ejecución pertenecía a hilos HTTP de 8484; ninguna permitió atribuir BCrypt a un GET.** Los conteos globales de esperas no son tiempos de reportes. No hubo una ronda autenticada correlacionable disponible durante esta captura.
- Se solicitó una duración de 300 s, pero el archivo informa 1.361 s. Esta diferencia es una incidencia de temporización que debe aclararse antes de usar esta captura como ensayo estable; no se atribuye a una causa concreta. No extraer tasas, porcentajes de CPU por petición ni conclusiones de estabilidad a partir de ella.
- La grabación terminó. Un intento de detenerla llegó cuando ya había finalizado; `JFR.check` confirmó **No available recordings**. No quedó una grabación nuestra activa ni se reinició el backend.
- Se pidió al PO ejecutar el medidor con credenciales en su terminal. No se obtuvieron credenciales ni resultados autenticados nuevos durante el trabajo. La repetición del microbenchmark Java no produjo resultados utilizables y no se informa como una nueva medición aprobada.

**Desglose de una misma petición real:** HTTP cliente, Tomcat, autenticación completa, BCrypt, servicio, adquisición Hikari y JDBC siguen sin una serie conjunta disponible. Tampoco se midió renderizado Angular. No son valores cero. La captura sin muestras HTTP no descarta BCrypt: no contiene la carga necesaria para contrastarlo.

## Cómo terminar la confirmación sin cambiar código productivo

1. Usar el access log Tomcat y el JFR mínimo descritos en DEV-SQL-04, con el mismo equipo/energía, sin suspensión, depuración pausada, compilaciones ni otras solicitudes. El access log se habilita en un arranque controlado del backend; nunca iniciar una segunda instancia sobre 8484. No activar logs de cuerpos, Authorization, cookies o parámetros. Mantener la afinidad SQL AUTO durante todo este diagnóstico de autenticación.
2. Grabar JFR después del calentamiento e inmediatamente ejecutar la ronda autenticada. El PO proporciona la credencial únicamente al diálogo local. Confirmar que los intervalos de grabación y JSONL se solapan y que no hay saltos de reloj. Usar un nombre de grabación/archivo nuevo para no sobrescribir evidencia.
3. Ejecutar los comandos de lectura siguientes, con los servicios ya disponibles. La etiqueta `baseline-auto` del medidor no aplica afinidad:

```powershell
.\dev\medir-inicio-http.ps1 -FechaReferencia '2026-11-25' -Rondas 3 -Fase baseline-auto |
    Tee-Object .local/sec-perf-01-directo.jsonl
.\dev\medir-inicio-http.ps1 -ViaFrontend -FechaReferencia '2026-11-25' -Rondas 3 -Fase baseline-auto |
    Tee-Object .local/sec-perf-01-proxy.jsonl
```

Cada origen genera 36 GET de reportes y un GET de identidad previo no cronometrado. Conservar solicitudes frías y analizarlas aparte de las calientes. No reinterpretar las 36 llamadas del medidor como las solicitudes reales de un cambio de filtro Angular: el medidor consulta deliberadamente los tres reportes en cada paso.

4. Relacionar JSONL y access log por orden, path, código y hora, sin tráfico concurrente. Tomcat `%D` está en microsegundos y mide procesamiento servidor; dividir entre 1.000. El patrón de DEV-SQL-04 excluye query y contenido. Cliente y servidor son mediciones separadas, no sumar sus tiempos. [Tomcat 11: access log](https://tomcat.apache.org/tomcat-11.0-doc/config/valve.html).
5. En el intervalo de cada solicitud, comprobar muestras de `BCrypt` en su hilo HTTP y esperas en `HikariPool.getConnection`/driver SQL Server. JFR proporciona evidencia por muestreo y esperas superiores al umbral; **no es un cronómetro exacto por método**. No convertir muestras × 20 ms en una duración exacta ni confundir la pila externa de BasicAuthenticationFilter con tiempo exclusivo de autenticación.
6. Si se exige una duración exacta de cada etapa, la instrumentación preparada no basta. Hace falta un ensayo temporal acotado que mida entrada/salida de autenticación/PasswordEncoder, servicio, préstamo Hikari y ejecución JDBC con identificador de petición y sin argumentos. No se añadió un agente ni se modificaron beans productivos para simular esa precisión. Una prueba aislada con repositorios simulados tampoco reemplazaría los tiempos del entorno real.

Criterio de confirmación: BCrypt debe aparecer como trabajo dominante en los mismos GET cuyo total servidor es alto, repetidamente y no solo en un microbenchmark. Informar por endpoint/origen n, mediana y p95 de rondas completas; con pocas muestras, indicar que p95 no es una estimación estable. Un perfil sin actividad o con suspensión/saltos de tiempo debe repetirse.

## Comparación de alternativas

| Aspecto | A. Basic stateless actual | B. Sesión Spring Security | C. JWT bearer propio |
| --- | --- | --- | --- |
| Trabajo por petición | Consulta de usuario y BCrypt en cada autenticación | Recuperar contexto de sesión; BCrypt solo en login | Verificar firma/claims; BCrypt en emisión inicial |
| Backend | Sin cambio; mantiene el coste repetido | Política de sesión, login/logout, cookies y ciclo de vida | Emisión/validación, claves, expiración y revocación/renovación |
| Angular | Conserva Basic en memoria y lo envía en cada GET | Envía cookie administrada por navegador; elimina Basic | Debe administrar acceso y renovación con almacenamiento cuidadosamente elegido |
| CSRF | Se conserva, como ahora | Obligatorio en login, logout y escrituras | Obligatorio si se usan cookies; bearer en cabecera cambia el análisis, no resuelve XSS |
| Fijación/robo | No hay sesión autenticada que fijar; robar Basic permite reutilizar contraseña | Rotación de ID en login; una cookie robada sigue siendo una credencial hasta revocación/expiración | Robo permite replay hasta expiración/revocación; rotación de refresh añade trabajo |
| Expiración/logout | Logout Angular borra memoria; no revoca la contraseña en servidor | Timeout y logout real invalidando sesión | Borrar token local no revoca los ya emitidos; requiere estrategia adicional |
| Rol/activo | Se recargan al autenticar cada petición | Evitar autoridades obsoletas mediante validación/revocación explícita | Los claims también pueden quedar obsoletos; necesita política equivalente |
| Reinicio backend | Las credenciales siguen sirviendo | Sesiones solo en memoria se pierden; nuevo login | Pueden seguir válidos con clave estable; no equivale a revocación automática |
| Pruebas/mantenimiento | Mantiene pruebas, no elimina latencia | Cambios acotados en pruebas de autenticación/Angular/clientes de API | Más escenarios de claves, refresh y revocación; sin ventaja demostrada para esta V1 |

No se propone una tercera alternativa implementable en este incremento: JWT no ofrece una ventaja actual que compense su complejidad para un navegador y un monolito. Compartir cookies mediante un único origen público simplifica la opción B; no se requiere Redis, OAuth externo ni una nueva dependencia de sesiones distribuidas.

## Arquitectura recomendada, pendiente de aprobación

- Mantener BCrypt 12 y el proveedor de usuarios vigente para el login. Usar el filtro estándar de autenticación de Spring Security, sin un controlador que se limite a asignar SecurityContextHolder. Configurar guardado del SecurityContext en HttpSession y estrategia de cambio del ID al autenticar. Deshabilitar Basic en el modo final: dejarlo como acceso paralelo haría ambiguo el logout y podría conservar verificaciones repetidas. [Persistencia](https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/persistence.html), [sesión y fijación](https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/session-management.html).
- Sesiones locales en memoria, sin persistencia en disco y sin remember-me. Cookie de sesión host-only, HttpOnly, Secure en despliegue HTTPS y SameSite=Lax. No poner `Secure=true` en el HTTP local porque impediría que ese entorno enviase la cookie. TLS es obligatorio fuera de loopback. Limitar el seguimiento de sesión a cookies; no transportar el ID en URLs.
- Proponer 30 minutos de inactividad, sujeto a decisión del PO. Las consultas de fondo también pueden renovar inactividad; no prometer un límite absoluto con solo configurar ese timeout. Un límite absoluto, cierre global de otras sesiones o “recordarme” serían decisiones adicionales.
- Mantener repositorio CSRF de cookie HttpOnly y token JSON enmascarado, con `X-XSRF-TOKEN`; no cambiar automáticamente al patrón que lee una cookie desde JavaScript. Obtener token antes del login y renovarlo después del login/logout. Esto requiere autorizar el GET mínimo de CSRF antes de autenticarse; no concede acceso a identidad ni reportes. [CSRF para aplicaciones JavaScript](https://docs.spring.io/spring-security/reference/7.0/servlet/exploits/csrf.html).
- Conservar autorización HTTP, de servicio, los tres roles y actor derivado del servidor. Para no perder la comprobación actual de cuenta activa/rol en cada petición, proponer una consulta ligera de estado/rol basada en la identidad de sesión, sin recuperar/verificar la contraseña. Si desaparece el usuario, se desactiva o cambia su rol, invalidar esa sesión y exigir reautenticación. Fallar cerrado si esa validación no puede ejecutarse. Es una propuesta de comportamiento que debe aprobarse y probarse; una sesión estándar por sí sola no actualiza esos atributos. No hace falta una tabla ni una migración para este control. Futuros cambios de contraseña exigirían además revocar sesiones afectadas.
- No guardar contraseña, Basic ni hash BCrypt en el estado de sesión de larga duración. Verificar el borrado de credenciales del Authentication después del login; conservar solamente la identidad y autoridades necesarias. Angular tampoco debe conservar contraseña o Basic después de enviar el login.
- Logout POST validado con CSRF: invalidar HttpSession, limpiar SecurityContext, token CSRF y cookie de sesión. Después, Angular borra identidad/datos temporales y cancela solicitudes. Un fallo de red no confirma que la sesión haya sido revocada en el servidor; prever recuperación/reintento de logout sin repetir escrituras comerciales. [Logout Spring Security](https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/logout.html).

HttpOnly dificulta leer la cookie desde JavaScript, pero no impide que un XSS realice acciones con ella. SameSite complementa CSRF; no lo sustituye. Reducir duración y habilitar TLS limita exposición, no vuelve inofensivo el robo de la cookie. Revisar límites de intentos de login como política separada si se necesita protección adicional: la sesión no elimina el coste BCrypt de intentos fallidos.

### Contratos propuestos, ninguno creado todavía

| Ruta | Propuesta para revisar |
| --- | --- |
| GET `/api/auth/csrf` | Mismo JSON de token; permitir obtenerlo antes del login; no incluir identidad |
| POST `/api/auth/login` | Filtro estándar, cuerpo form-urlencoded `username/password`, CSRF obligatorio; 204 sin cuerpo al autenticar; 401 genérico con CSRF válido y credenciales incorrectas; 403 si falla CSRF |
| GET `/api/auth/me` | Conservar UsuarioResponse y acceso autenticado; usar cookie, devolver 401 si no hay sesión válida |
| POST `/api/auth/logout` | Logout de servidor con CSRF; 204 en caso exitoso; definir y probar expiración/repetición |
| Rutas comerciales/reportes | Conservar DTO, importes, filtros, idempotencia, roles y reglas financieras |

Evitar redirecciones HTML en llamadas API. Login y CSRF son públicos solo en el sentido necesario para autenticarse: las demás rutas continúan denegadas por defecto. Esta tabla cambia la autenticación vigente y requiere aprobación expresa antes de implementarse.

### Archivos y clientes que cambiarían

Backend: `configuracion/ConfiguracionSeguridad.java`; configuración de cookie/timeout en `src/main/resources/application.properties` y configuración de despliegue; soporte acotado de identidad para comprobar estado/rol, `identidad/repository/UsuarioRepository.java` si se usa una proyección mínima. Revisar `identidad/controller/UsuarioController.java` para conservar su contrato CSRF/me; el login no necesita lógica financiera ni un controlador de negocio nuevo. No se prevén cambios en entidades, migraciones o servicios financieros.

Angular: `frontend/src/app/auth/autenticacion.service.ts`, `autenticacion.interceptor.ts`, `autenticacion.guard.ts`, login y sus pruebas; `layout/layout.ts` y pruebas para esperar el logout del servidor; inicialización/rutas para restaurar sesión mediante `/me` al recargar. Conservar cancelación en logout y limpieza de los datos de Inicio. El interceptor seguirá restringiendo credenciales al origen propio; no reenviar cookies ni secretos a URLs externas.

Otros consumidores: `dev/datos-inicio.ps1`, sus pruebas/biblioteca de transporte si corresponde, `dev/medir-inicio-http.ps1` y utilidades que envíen Basic; deben iniciar sesión una vez y conservar cookies/CSRF. **Adaptar el generador no autoriza volver a cargar UX021-01.** Revisar referencias Basic con búsqueda antes de cerrar la migración.

Pruebas afectadas: `AutenticacionApiIT`, `CsrfPowerShellTest`, integraciones de clientes/reportes y soporte HTTP, pruebas de autenticación, guard, interceptor y layout Angular. No sustituir aserciones de permisos por mocks de usuario en las pruebas HTTP de seguridad.

## Plan por etapas y reversión

1. **Cerrar evidencia:** completar la ronda autenticada con Tomcat/JFR y documentar tiempos medidos y vacíos. Ningún cambio de afinidad SQL en esta comparación. La existencia del incidente 701 se investiga separadamente; migrar autenticación no demuestra haberlo resuelto.
2. **Aprobar contrato:** confirmar rutas/login form-urlencoded, códigos, timeout, cookies por entorno y revocación de cuenta/rol. Esta evaluación no es autorización para cambiar Spring Security.
3. **Backend aislado:** implementar sesión con componentes estándar y BCrypt 12. Probar login válido/inválido, borrado de credenciales, persistencia de contexto, rotación de ID (el ID previo no autentica), expiración y reinicio. Usar pruebas sin DB o SQL efímero conforme a AGENTS; nunca cambiar registros Dev como preparación de pruebas.
4. **Seguridad:** probar ADMINISTRADOR/LECTOR/VENDEDOR para lecturas/escrituras, cuenta inactiva/rol cambiado, denegación por defecto, POST sin CSRF y con token inválido, renovación tras login/logout, logout real y replay de cookie invalidada. Una respuesta 401 por credenciales requiere un token CSRF válido si el POST exige CSRF; no ocultar un 403 como un fallo de contraseña. Comprobar que respuestas/logs/sesión no contienen credenciales ni hashes. Evaluar varias pestañas y solicitudes en curso durante logout; una escritura ya enviada no se revierte por cancelar su cliente.
5. **Angular y herramientas:** retirar Basic en memoria, restaurar `/me` al recargar sin bucles de login, inicializar CSRF, diferenciar 401 de 403, tratar logout de red fallido, cancelar respuestas tardías y limpiar datos por usuario. Adaptar generador/medidor sin cargar datos. Ejecutar build Angular y las pruebas de autenticación, navegación, Inicio y transporte afectadas.
6. **Comparar:** misma carga, usuario, fecha, datos, JVM, perfil y SQL AUTO. Medir login aparte de los GET de sesión; comprobar que los GET posteriores no vuelven a ejecutar BCrypt. Comparar mediana/p95 por ruta, concurrencia breve y uso CPU; conservar errores y calentamiento. No prometer un objetivo de milisegundos hasta medirlo. Validar saldos de Inicio sin escrituras.
7. **Reversión:** conservar versión anterior revisable antes del cambio. Si falla seguridad o rendimiento, desplegar juntos backend y frontend anteriores, reiniciar el backend para descartar sesiones en memoria y volver al cliente Basic previo. No mantener ambos mecanismos como fallback silencioso. No hay rollback SQL ni migraciones previstos; no borrar datos ni usar reset destructivo. La ejecución de esta reversión y cualquier commit/despliegue requieren autorización correspondiente.

## Verificación y estado Git de esta evaluación

Se ejecutó `dev/medir-inicio-http.tests.ps1`: **16 comprobaciones aprobadas**, HTTP simulado. La primera invocación terminó en aproximadamente 1,22 s; se repitió al cierre y el cronómetro del script registró 7,385 s, nuevamente 16 aprobadas. Son duraciones de ejecución de validaciones, no latencias HTTP. Valida rutas GET, rangos, códigos de error, ausencia de secretos en salida y detención sin reintentos. No valida latencia real, sesión propuesta ni seguridad de una implementación todavía inexistente. `git diff --check` terminó sin errores; emitió avisos de conversión LF/CRLF sobre archivos preexistentes de Angular.

No se ejecutaron compilación Java/Angular, suites financieras, Testcontainers ni pruebas de navegador: no se cambió código de aplicación y no corresponde afirmar que la arquitectura propuesta pasó esas pruebas. Sin mediciones autenticadas correlacionadas nuevas, la Fase A permanece incompleta en su parte experimental.

Archivo creado en el repositorio: `dev/SEC-PERF-01.md`. Artefactos locales ignorados: JFR y analizador de conteos `.local/leer-sec-perf-01.ps1`. Ningún archivo productivo modificado por esta evaluación; ningún archivo trasladado/eliminado. Se conservaron los cambios locales preexistentes de Angular y utilidades DEV. Rama `feature/frontend-angular`, sin commit/push, migraciones, escrituras financieras, cambios de seguridad o CPU ni Angular 03.
