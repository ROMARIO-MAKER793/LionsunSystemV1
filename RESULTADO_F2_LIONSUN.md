# F2 — Clientes, operación idempotente y auditoría transaccional

Fecha: 2026-11-10. Entrega limitada a F2. Sin commit ni push.

## Verificación inicial

- Rama `auditoria-lionsun`; HEAD `5982ebe1a023dcb6fd628374d317a29752d66f43`; árbol e índice inicialmente limpios.
- Java/Javac Oracle 21.0.12; Maven Wrapper 3.9.15; Spring Boot 4.0.6 y dependencias gestionadas conservadas.
- Docker 29.5.3, contexto desktop-linux. El motor estaba detenido inicialmente y el propietario inició Docker Desktop.
- Lectura completa de REQUISITOS_LIONSUN_MVP.md, PLAN_IMPLEMENTACION_LIONSUN.md, DISENO_BD_LIONSUN_V1.md y RESULTADO_F1_LIONSUN.md.

## Decisiones funcionales confirmadas por el propietario

VENDEDOR y ADMINISTRADOR crean, consultan, listan y editan datos generales de cualquier cliente. Solo ADMINISTRADOR activa o desactiva. No existe eliminación física. Los inactivos se pueden consultar y conservan historial. El mantenimiento no admite saldos, crédito ni otros datos financieros.

Cada escritura registra actor autenticado, operación y antes/después en una transacción. Las futuras fases comerciales deberán rechazar clientes inactivos al ejecutar sus comandos; no se habilitan ahora operaciones financieras.

## Implementación y migración

Una única migración nueva, `src/main/resources/db/migration/V2__clientes_operaciones_historial.sql`, crea:

- `dbo.cliente`: identidad, nombre Unicode obligatorio (100), documento/teléfono opcionales (20), dirección opcional (150), activo, versión bigint y fechas UTC datetime2(6). No hay unicidad comercial de nombre/documento.
- `dbo.operacion`: actor FK usuario, tipo de comando habilitado, clave ASCII visible de 1–100 caracteres con collation binaria, huella SHA-256 binary(32), motivo, instante técnico y recibo JSON. UNIQUE(actor_id,tipo,clave_idempotencia).
- `dbo.historial_cambio`: FK operación, objetivos usuario/cliente existentes, exactamente uno; snapshots JSON válidos y al menos uno presente. Sin columnas ni FK a tablas futuras.

FK sin cascadas. Índices de consulta e historial explícitos. No se modifica V1.

Se reutiliza Cliente sin BaseEntity ni colecciones inversas hacia entidades inactivas. El conjunto JPA administrado es exactamente Usuario, Cliente, Operacion e HistorialCambio. Componentes activos limitados a f1 y f2; repositorios f2 seleccionados aparte del repositorio de usuarios de F1. Los repositories, servicios, mappers y controllers legacy de clientes y finanzas permanecen inactivos; no son vías alternativas de acceso.

Se conserva HTTP Basic, BCrypt, CSRF, roles, rechazo de JSON desconocido, `ddl-auto=validate`, configuración externa de conexión y barrera de integración que solo acepta capacidades de contenedores vivos creados por las pruebas.

## API

| Método | Ruta | Permisos y contrato |
|---|---|---|
| GET | /api/clientes?page=0&size=50 | Ambos roles; activos e inactivos; orden ID; página >=0, tamaño 1–100 |
| GET | /api/clientes/{id} | Ambos roles; incluye inactivos; 404 si no existe |
| POST | /api/clientes | Ambos roles; nombre, documento, telefono, direccion; nace activo; 201 |
| PUT | /api/clientes/{id} | Ambos roles; reemplaza datos generales, exige version y motivo; 200 |
| PATCH | /api/clientes/{id}/estado | Solo administrador; activo, version y motivo; 200 |

Toda escritura requiere cabecera `Idempotency-Key`, autenticación y token/cookie CSRF obtenidos en `GET /api/auth/csrf`. No se expone DELETE. El request no admite actor, rol, instantes técnicos ni campos financieros; tampoco activo en alta/edición general.

GET devuelve la vista con id, datos generales, activo, version, creadoEn y actualizadoEn. Las escrituras devuelven JSON `{contrato:1, operacionId, cliente:{...}}`. El replay conserva exactamente el cuerpo y código de la escritura original. Los campos opcionales ausentes, null o vacíos equivalen a null; se retiran espacios Unicode exteriores de los textos antes de persistir y calcular la huella. Las longitudes se validan sobre la entrada; no hay truncamiento.

## Transacciones, concurrencia e idempotencia

La huella usa un esquema posicional JSON versión 1, codificado UTF-8; incluye tipo, objetivo, versión esperada, todos los campos normalizados y motivo según comando. Distingue null, tipos, orden y contenido; no aplica normalización Unicode que altere caracteres internos. Actor y tipo forman parte del ámbito de la clave. Las claves distinguen mayúsculas y no se recortan.

El ejecutor establece una transacción completa (30 segundos) y rechaza su uso dentro de una transacción ya existente. Reserva operación con flush antes del efecto y completa recibo, cliente e historial antes del commit. El marcador JSON interno no se publica como operación confirmada. Un fallo revierte también la reserva; esa clave puede reintentarse.

La restricción única de SQL Server arbitra inserciones concurrentes. Tras rollback por colisión se consulta el resultado ganador en una transacción limpia: misma huella devuelve recibo original; contenido distinto produce 409. No hay locks en memoria ni caché de idempotencia. Errores de concurrencia/integridad se informan sin SQL ni secretos; el cliente puede reintentar la misma clave, sin bucles automáticos ilimitados.

Edición y estado bloquean la fila de cliente en SQL Server y comprueban versión; versión obsoleta da 409. El replay se resuelve antes de comprobar la versión actual, para devolver el resultado original aun después de modificaciones posteriores. Lectura actual disponible por GET. Auditoría guarda únicamente la vista de cliente, sin hashes BCrypt.

## Archivos

Modificados:

- src/main/java/com/lionsun/LionsunSystemV1Application.java
- src/main/java/com/lionsun/entity/Cliente.java
- src/main/java/com/lionsun/f1/IdentityConfiguration.java
- src/main/java/com/lionsun/f1/IdentitySecurity.java
- src/test/java/com/lionsun/integration/LionsunSystemV1ApplicationIT.java

Creados:

- src/main/java/com/lionsun/f2/CanonicalCommand.java
- src/main/java/com/lionsun/f2/CustomerConfiguration.java
- src/main/java/com/lionsun/f2/CustomerController.java
- src/main/java/com/lionsun/f2/CustomerErrors.java
- src/main/java/com/lionsun/f2/CustomerRepository.java
- src/main/java/com/lionsun/f2/CustomerService.java
- src/main/java/com/lionsun/f2/HistorialCambio.java
- src/main/java/com/lionsun/f2/HistorialRepository.java
- src/main/java/com/lionsun/f2/Operacion.java
- src/main/java/com/lionsun/f2/OperacionRepository.java
- src/main/java/com/lionsun/f2/OperationExecutor.java
- src/main/resources/db/migration/V2__clientes_operaciones_historial.sql
- src/test/java/com/lionsun/unit/CanonicalCommandTest.java
- RESULTADO_F2_LIONSUN.md

## Pruebas y evidencia

**BUILD SUCCESS**, 2026-11-10 22:51:59 America/Lima. Ejecución final conjunta: **4 min 49 s**.

- **20/20 unitarias**: las 18 anteriores y dos nuevas de normalización/huella canónica, sin iniciar contextos Spring, JDBC ni Docker.
- **15/15 integraciones**: 14 de LionsunSystemV1ApplicationIT y una de SqlServerContainerSmokeIT. Cero fallos, errores u omisiones.
- Motor real: **16.0.4205.1**, Developer Edition (64-bit), collation de base **SQL_Latin1_General_CP1_CI_AS**; las claves de operación usan explícitamente Latin1_General_100_BIN2.
- V1 y V2 desde vacío, checksum y Hibernate validate; metamodelo exacto de cuatro entidades y únicamente las cinco tablas previstas, incluyendo el historial de Flyway.
- Alta/consulta/listado/edición; documento opcional y duplicados permitidos; nombre y longitudes; campos desconocidos, financieros y actor falsificado rechazados; DELETE inexistente; control 400/401/403/404/409.
- Vendedor crea y edita cualquier cliente, incluso uno creado por otro vendedor; solo administrador activa/desactiva; consulta de inactivos e historial conservados.
- Actor y motivo reales, snapshots antes/después, ausencia de secretos; un CHECK de prueba sobre auditoría fuerza rollback de alta y edición, incluyendo operación, versión e historial. Tras retirar el fallo se reutiliza la clave revertida correctamente.
- Replay de alta, edición y estado, aun después de cambios posteriores; contenido distinto rechazado. Ámbito por actor/tipo, claves sensibles a mayúsculas y entradas inválidas.
- Tres carreras con dos sesiones SQL distintas bloqueadas simultáneamente: misma clave/contenido **201 + 201**, recibos idénticos y un único cliente/operación; misma clave/contenido distinto **201 + 409**; edición con versión compartida **200 + 409**, una única modificación confirmada.
- Segundo contexto contra la misma base temporal: usuarios, clientes, versiones, operaciones, historial e identidad conservados; replay original todavía válido y una sola ejecución de cada migración.
- Barrera JDBC efectiva inspeccionada; destinos no registrados rechazados antes de conectar; 42 conexiones gestionadas mediante la capacidad temporal durante la suite de aplicación. Servicios y rutas financieras legacy ausentes.

Evidencia: `target/f2-final-build.log`, `target/f2-auth-report.txt`, `target/f2-concurrency-report.txt`, `target/surefire-reports/` y `target/failsafe-reports/`.

Incidencias resueltas: la primera descarga de SQL Server tardó unos 31 minutos y la extracción unos minutos adicionales. Los primeros escenarios concurrentes compartían cookies: una solicitud recibía 403 de CSRF antes de alcanzar SQL, por lo que la prueba rechazó correctamente la ausencia de dos transacciones concurrentes. Se corrigió el soporte de pruebas con clientes HTTP y cookies independientes, conservando CSRF y la exigencia de bloqueos reales. Una consulta auxiliar de metadatos requería CONVERT explícito desde sql_variant; se corrigió. Logs previos: `target/f2-build.log` y `target/f2-csrf-diagnostic-build.log`. No son fallos pendientes.

La redirección de stderr de Maven mediante PowerShell produjo registros NativeCommandError por avisos de Mockito y una salida 1 del envoltorio, aunque Maven y todos los reportes finales indican éxito. Se verificó adicionalmente el resumen Failsafe mediante `./mvnw.cmd -B -ntp -Pintegration failsafe:verify`, propagando explícitamente LASTEXITCODE, sin repetir las pruebas ni iniciar contenedores.

Comando de integración secuencial, variables solo en el proceso:

```powershell
$env:DOCKER_HOST = (docker context inspect desktop-linux --format '{{.Endpoints.docker.Host}}')
$env:LIONSUN_BOOTSTRAP_ADMIN = 'false'
.\mvnw.cmd -B -ntp -Pintegration verify
```

La configuración existente mantiene un fork, reutilización del fork, JUnit sin paralelismo y @Isolated. Los escenarios de concurrencia son dos solicitudes independientes dentro de un caso, no dos contenedores. Una conexión JDBC retiene un bloqueo; la prueba exige contar al menos dos session_id distintos con espera LCK en sys.dm_os_waiting_tasks antes de liberarlo. sys.dm_exec_requests aporta diagnóstico. Cada contendiente tiene su cliente HTTP, cookie y token CSRF.

Solo SQL Server Developer 2022 CU20, imagen oficial fija de F1, puertos aleatorios loopback, sin volúmenes ni reutilización. Límite 3 GiB/2 CPU del contenedor, memoria interna 2048 MiB. La primera ejecución descarga la imagen en esta computadora. No se inspeccionan ni modifican bases o contenedores ajenos.

Logs y reportes locales bajo target, fuera de Git.

## Límites y estado final

No se aprovisiona base persistente ni identidades SQL de despliegue. Las pruebas usan las credenciales temporales de su propio contenedor; los permisos DDL/runtime separados se aplicarán al aprovisionamiento autorizado futuro. No hay API pública para editar operaciones/historial.

Las pruebas son de desarrollo y no certifican carga sostenida ni recuperación ante caída del servidor. No se implementan guías, pagos, cobranzas, reportes ni F3. Los módulos financieros antiguos conservan su lógica y permanecen inactivos. No se usa H2, Flyway clean, Hibernate DDL ni acceso al destino anterior.

Git final: rama `auditoria-lionsun`, HEAD conservado en `5982ebe1a023dcb6fd628374d317a29752d66f43`; cinco archivos versionados modificados y catorce nuevos, enumerados arriba. Índice vacío, sin commit ni push. `git diff --check` sin errores; únicamente avisos de normalización LF/CRLF. Los cuatro documentos previos, V1, POM y código financiero permanecen intactos.

Docker al cierre: **ningún contenedor activo**, incluidos SQL Server y Ryuk. Memoria libre de Windows en la comprobación final: 1015744 KiB, aproximadamente 0.97 GiB; no se midió pico de memoria ni se cambiaron límites del host o Docker Desktop. No se consultó ni modificó la base antigua o ninguna base persistente.

**F2 completada. No se inicia F3; se espera aprobación del propietario.**
