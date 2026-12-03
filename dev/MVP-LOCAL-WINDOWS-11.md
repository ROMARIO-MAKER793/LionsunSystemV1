# MVP local en Windows 11 — diagnóstico y punto de reanudación

Fecha: 1 de diciembre de 2026. Modalidad del diagnóstico: solo lectura.

## Veredicto

**Viable con condiciones.** La laptop puede ser un servidor local temporal de uso ligero, pero la configuración actual no está aprobada para operaciones comerciales reales. No se autorizó implementar el plan. Al terminar la jornada, el PO autorizó guardar esta conclusión y detener frontend, backend y Docker; no autorizó borrar datos ni volúmenes.

## 1. Estado observado de la laptop

- Lenovo con Windows 11 Home; 7,67 GiB de RAM utilizable.
- Muestra durante la auditoría: aproximadamente 545 MiB disponibles, 1,7 GiB de memoria comprimida y 2,1 GiB de archivo de paginación en uso. Hay presión de memoria; no se demuestra una causa única de la lentitud.
- SSD NVMe Micron: C: con 475,74 GiB totales y 191,34 GiB libres. Windows informa Healthy; no se certificó desgaste mediante una prueba completa.
- Estaban abiertos IntelliJ, Docker/WSL, Chrome, Java, Maven y Angular. Las reservas privadas observadas no equivalen a RAM residente.
- Java del PATH: 17. Backend actual: Java 21 del runtime de IntelliJ. Para operar sin IDE se requiere seleccionar Java 21 explícitamente.
- JVM actual: heap máximo aproximado de 1,9 GiB.
- Cuenta interactiva de los procesos de aplicación: LIONSUN.
- Plan Equilibrado. Cerrar la tapa suspende tanto con corriente como con batería. Suspensión por inactividad: aproximadamente 60 minutos conectado y 120 con batería.
- Batería al 84 %, con corriente. Autonomía y desgaste no acreditados. Horas activas de Windows Update: 07:00–19:00.
- Angular escuchaba en loopback:4200; backend en 127.0.0.1:8484; SQL Docker publicado únicamente en 127.0.0.1:11433 hacia 1433 del contenedor. Sin escucha observada en el 1433 de Windows. No hubo ensayo externo del router o desde otra máquina.

## 2. SQL Server y persistencia

- Contenedor activo durante la auditoría: lionsun-dev-sqlserver.
- SQL Server 2022, versión 16.0.4205.1, edición Developer.
- Base LionsunSystemV1_Dev ONLINE; datos físicos aproximadamente 72 MB y log 8 MB.
- Volumen persistente protegido: lionsun_dev_sqlserver_data, montado en /var/opt/mssql. Un volumen no equivale a un backup.
- Recuperación FULL; SNAPSHOT habilitado. Flyway V1–V11 figura aplicado satisfactoriamente.
- Conteos consultados sin modificar registros: 12 clientes, 17 guías y 9 pagos. Los 12 nombres de clientes contienen marcadores de prueba/simulación; el PO debe confirmar que todos los datos son ficticios antes de definir apertura comercial.
- Docker Engine 29.7.2 y WSL2 activos. No se encontró .wslconfig. Docker informa unos 3,66 GiB de memoria del entorno.
- Contenedor limitado a 3 GiB y 2 CPU, MSSQL_MEMORY_LIMIT_MB=2048; uso aproximado de 0,9 GiB en la muestra. max server memory conserva el valor predeterminado alto.
- Contenedor healthy; no se encontraron 701/17803 en la ventana reciente de seis horas. Esto no acredita estabilidad sostenida ni resuelve la causa histórica.
- Reinicio automático del contenedor: no. Inicio automático de Docker Desktop desactivado en la configuración inspeccionada.
- También existe SQL Server 2025 Enterprise Evaluation nativo, MSSQLSERVER, detenido pero con inicio automático. Cuenta NT Service\\MSSQLSERVER. No se iniciaron ni inspeccionaron sus bases. No es Express.

Developer no está licenciada para producción. SQL Server en WSL2 no está soportado por Microsoft para cargas de producción; limitar WSL no cambia esas condiciones. Evaluation es temporal.

Fuentes oficiales:

- https://learn.microsoft.com/en-us/sql/sql-server/editions-and-components-of-sql-server-2022?view=sql-server-ver16
- https://learn.microsoft.com/en-us/sql/linux/quickstart-install-connect-wsl-2?view=sql-server-ver16
- https://learn.microsoft.com/en-us/sql/sql-server/install/hardware-and-software-requirements-for-installing-sql-server-2022?view=sql-server-ver16

## 3. Proyecto y arquitectura propuesta

- Rama feature/frontend-angular, HEAD 962a3346d8684a9625fe71e602cfd9189cbc3f8a. Árbol limpio antes de crear este documento; git diff --check sin errores.
- Angular respondía HTTP 200 en http://localhost:4200. /api/auth/me respondía 401 sin sesión en http://127.0.0.1:8484.
- Build Angular encontrado: 30/11/2026, anterior al HEAD. JAR encontrado: 21/11/2026, también anterior. No se generaron builds durante la auditoría.
- Autenticación vigente por sesión, CSRF y BCrypt; HTTP Basic deshabilitado. Cookies HttpOnly, SameSite Lax, Secure por defecto. El lanzador de desarrollo desactiva Secure para HTTP loopback.
- Configuración JDBC externa; el lanzador local usa sa y credencial DPAPI. No se publicaron secretos. No se detectó CORS abierto ni secretos productivos literales en los archivos versionados revisados; esto no certifica ausencia absoluta.
- Hibernate valida, no crea el esquema; Flyway está deshabilitado por defecto y clean está prohibido. No se ejecutaron migraciones.
- No hay integración de build Angular dentro de Maven ni resolución SPA implementada para el JAR. Spring Security termina en anyRequest().denyAll(): copiar archivos estáticos no es suficiente.

**Propuesta pendiente:** navegador → un JAR Spring Boot con Angular integrado → SQL Server 2022 Express nativo. Evitar IDE, Maven, ng serve y Docker/WSL durante la operación. No se propone un cambio de reglas financieras.

Para el JAR se necesitan recursos estáticos, autorización acotada del shell/assets y fallback solo para rutas de UI. Nunca convertir errores de API o assets inexistentes en index.html ni abrir indiscriminadamente la seguridad. Requiere autorización antes de cambiarlo.

Puntos de partida propuestos, no aplicados ni certificados:

- JVM: -Xms128m -Xmx512m; medir también memoria fuera del heap.
- Express: evaluar max server memory=1024 MB; no representa el máximo total del proceso.
- Pool: evaluar máximo 4 y mínimo inactivo 1, sin cambiar timeouts o aislamiento para ocultar fallos.
- Buscar al menos 1 GiB disponible sostenido bajo la concurrencia prevista.
- Express 2022 admite 10 GB por base y unos 1410 MB de buffer pool. Confirmar restauración y compatibilidad antes de trasladar datos.
- Cambiar .wslconfig sería una alternativa para desarrollo, no la solución propuesta de producción. Sus límites afectan globalmente a WSL y pueden agravar la falta de memoria de SQL.

## 4. Riesgos y aceptación pendiente

1. **P0:** no se acreditó un backup recuperable fuera de la laptop ni una restauración satisfactoria. msdb no mostró historial correspondiente. Pueden existir copias fuera de los lugares inspeccionados; no están verificadas.
2. **P0:** configuración Developer/WSL2 no apropiada para el uso comercial propuesto.
3. **P0 antes del inicio financiero:** falta aceptación integral de la versión objetivo sobre SQL real y conciliación aprobada por el PO.
4. **P1:** presión de memoria e incidentes históricos SQL sin causa raíz demostrada.
5. **P1:** empaquetado integrado y recarga SPA aún no preparados.
6. **P1:** uso de sa por la aplicación; faltan cuenta restringida, arranque autónomo, recuperación de secretos y operación sin IDE.
7. **P1:** tapa/suspensión/actualizaciones y datos de apertura sin definición operativa.

La restauración NO se ejecutó: requiere crear una base de prueba o modificar una existente, prohibido en la auditoría. Sigue siendo un requisito obligatorio y necesita autorización.

Hay evidencias históricas de pruebas; no afirmar que nunca hubo integraciones. PREPROD-02A preparó pruebas nuevas sin compilarlas/ejecutarlas en ese incremento. DEV-LOCAL-01 y SEC-PERF-02 documentan verificaciones anteriores, incluida conciliación consultiva de un lote A–F; eso no equivale a ejecutar toda la suite de preproducción ni a aceptación comercial completa.

Pendientes para la versión que se utilizará:

- Build de producción y suite frontend correspondiente.
- Compilar/ejecutar integraciones nuevas y completar conciliación A–F con aceptación del PO.
- FIFO/manual, crédito, reversiones, correcciones, anulaciones, concurrencia, idempotencia y rollback.
- CSV/SNAPSHOT, permisos, guías históricas y Body Secret SQL.
- Comparar Body Secret con sus cuatro cuentas reales únicamente en validación autorizada.
- Restauración, arranque completo después de reiniciar y estabilidad bajo concurrencia prevista.

Preferir otra máquina disponible con 16 GB para la suite SQL, sin necesidad de contratar VPS. En esta laptop solo considerar una ventana exclusiva autorizada, sin IDE ni SQL persistente simultáneo, después de acreditar margen. No iniciar una segunda instancia SQL junto a la actual.

Referencias del repositorio: PREPROD-02A.md, PREPROD-02B-01.md, DEV-LOCAL-01.md, SEC-PERF-02 y los incidentes DIAG-SQL/REC-SQL existentes en dev.

## 5. Plan propuesto, sin ejecutar

1. Acordar alcance del piloto, usuarios simultáneos, horario, RPO/RTO y clasificación de datos actuales.
2. Backup SQL y copia externa protegida antes de cualquier traslado. Restauración autorizada en base de prueba, integridad y conciliación. Verificar el archivo por sí solo no demuestra recuperación.
3. Evaluar instalación nativa de Express 2022, compatibilidad del esquema/restauración y acceso local. No usar SQL 2025 Evaluation como atajo ni introducir silenciosamente un cambio de versión.
4. Preparar JAR integrado con Java 21 explícito y probar rutas SPA, login/logout, CSRF y permisos.
5. Configuración operativa, memoria/pool medidos, cuenta SQL restringida, secretos fuera de Git y migraciones controladas.
6. Arranque con cuenta dedicada y espera de SQL; una sola aplicación. Resolver el servicio SQL nativo actual antes de un reinicio para evitar dos motores.
7. Energía y actualizaciones acordadas; backup nocturno mediante Programador de tareas, retención, copia externa, alertas y restauraciones periódicas. Si perder un día no es aceptable, definir mayor frecuencia y estrategia de logs.
8. Logs rotados sin secretos; medir memoria, paginación, latencia, espacio libre, edad del backup y disponibilidad.
9. Ejecutar aceptación integral y ensayo de recuperación.
10. Solo después: Cloudflare Tunnel + Access, dominio, MFA, autorización explícita y protección contra acceso que omita Access. Conservar autenticación/roles de Lionsun, HTTPS y SQL sin publicar. Referencia: https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/
11. Actualizaciones con JAR versionado, copia anterior y backup previo. Rollback de aplicación no revierte una migración SQL.

## 6. Autorizaciones necesarias

- Instalar/cambiar edición o instancia SQL y trasladar datos.
- Crear base de prueba y restaurar; cualquier parada para ensayo o traslado.
- Decidir el destino de SQL 2025 Evaluation sin borrarlo automáticamente.
- Cambiar empaquetado, autorización de recursos frontend y fallback SPA.
- Límites de memoria, pool, WSL, cuentas, permisos, secretos y arranque automático.
- Política de tapa/suspensión/actualizaciones y disponibilidad de la laptop.
- RPO/RTO, destino de backups, retención y responsable de restauraciones.
- Datos reales, corte e ingreso histórico.
- Autorización de la empresa para acceso a la laptop desde Internet mediante Cloudflare, dominio, usuarios, MFA y tratamiento de información.

## Reanudación de desarrollo mañana

Estos son los comandos existentes de desarrollo, NO el despliegue productivo propuesto:

1. Abrir Docker Desktop y esperar a que el motor esté disponible.
2. Desde la raíz: `.\dev\local.ps1 estado`. Si SQL está detenido: `.\dev\local.ps1 sql`; esperar disponibilidad.
3. Terminal backend, desde la raíz: `.\dev\local.ps1 backend`.
4. Terminal frontend: `cd frontend` y `npm.cmd start`.
5. Abrir http://localhost:4200; backend en http://127.0.0.1:8484 y proxy /api existente.

No repetir configurar, inicializar, migrar ni bootstrap en un arranque habitual. No iniciar SQL nativo adicional ni pruebas Testcontainers. No usar down -v ni eliminar el volumen protegido. Si hay presión de memoria o SQL no está healthy, detener el arranque y diagnosticar; no aumentar timeouts ni reiniciar en bucle.

No hacer commit/push ni implementar el plan sin autorización. Este documento guarda el diagnóstico, no acredita producción ni aceptación financiera.

## Cierre de jornada

Parada autorizada por el PO después del diagnóstico y realizada el 01/12/2026:

- Angular y npm del proyecto detenidos; backend Spring Boot y Maven detenidos.
- Contenedor SQL detenido y volumen lionsun_dev_sqlserver_data comprobado antes de cerrar Docker; no se eliminó ningún contenedor, volumen ni base.
- SQL agotó el plazo de parada de 60 segundos y terminó con código 137; Docker informó OOMKilled=false. No se puede calificar como un cierre limpio ni atribuir el resultado a falta de memoria solo por ese código.
- Docker Desktop confirmó la parada. Verificación posterior: cero procesos de la aplicación identificados o procesos de Docker Desktop/backend/build, y cero escuchas en 4200, 8484 y 11433.
- WSL informa docker-desktop Stopped. El servicio SQL nativo MSSQLSERVER también permanece Stopped.
- Antes de usar la base mañana: comprobar logs de inicio y finalización de recuperación SQL, disponibilidad y consultas de solo lectura. Si aparecen errores, conservar evidencia y detener el arranque operativo; no reiniciar repetidamente ni ejecutar reparaciones automáticas.
- Se creó únicamente este documento; sin commit ni push. No se implementó el plan de MVP.
