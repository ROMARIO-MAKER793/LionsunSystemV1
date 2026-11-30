# PREPROD-02A — Cobertura preparada para servidor aislado

30/11/2026. Rama `feature/frontend-angular`, HEAD base `9ee2d0261f2d9ebc7f8a1facd1e964b85ff573af`, inicialmente limpia. Autorización exclusiva sobre pruebas, herramientas y documentación. No hay cambios productivos, dependencias, migraciones, contratos, Docker o datos persistentes. Al cerrar la preparación, sin commit ni push; publicación posterior autorizada documentada en [GIT-11.md](GIT-11.md).

## 1. Contexto y límites

Revisados GIT-10, BODY-V1-02/03, DATOS_INICIO, incidentes DIAG-SQL/REC-SQL, fixtures y reglas vigentes. PREPROD-01 fue informado en la conversación; no existe un archivo PREPROD-01.md en el checkout. Acreditó falta de margen para un segundo SQL mientras el persistente permanece activo.

Captura de recursos de esta tarea: 7.853 MiB físicos totales y 863 MiB libres. Se decide no iniciar JVM/Maven, compilaciones ni pruebas de aplicación. No se consulta ni cambia la base persistente. No se inician/detienen contenedores.

## 2. Expectativas actualizadas

En LionsunSystemV1ApplicationIT:

- Registro de guías: PagoRepository debe tener exactamente un bean activo; ya no se exige ausencia.
- Se conserva la lista explícita de controladores y se añaden los controladores V1 hoy activos, incluido Body Secret. No se permite indiscriminadamente todo el paquete.
- La lista de servicios únicos deja de comprobar PagoService dos veces e incluye AplicacionCreditoService.
- Se mantienen las restricciones de rutas legacy, CSRF, composición, beans únicos, transacciones y assertions financieras. No se eliminan pruebas fallidas ni se cambian timeouts.

## 3. Pruebas añadidas

### PreproduccionCarteraIT — tres métodos SQL

1. Guías por API con fechas D−1/2/3 años, D fijo 30/11/2026: conserva seis dígitos y ceros iniciales, cliente, importe, fecha y origen NUEVA; comprueba saldo y antigüedad exacta por ChronoUnit, tramo MAS_90 y ventas por fecha de entrega. Duplicado en otro cliente devuelve 409 sin cambios; formatos inválidos y fecha futura devuelven 400 sin efectos. Deuda conjunta de esas tres guías 300,03, sin pagos inventados; ventas por entrega del día D, cero para ese cliente.
2. Reproduce A–F de DATOS_INICIO.md mediante clientes, guías y pagos HTTP, con fecha fija: A deuda 100; B deuda 120 tras pago 80; C deuda cero tras 150; D dos pagos 100/200 sobre 300; E guía 120/pago 170/crédito 50; F deuda 180 en tres antigüedades. Contrasta estado de cuenta, crédito, guías, cobranzas y reportes, con snapshot de tablas sin cambios durante consultas. No confunde este resultado futuro con aceptación manual del PO. No compara totales globales contra constantes cuando existen otros fixtures en la misma base.
3. Recibo descartado por el consumidor: reenvío de pago con mismo actor/cuerpo/clave obtiene idéntico recibo y tablas sin cambios; otro monto con la misma clave devuelve 409. Se simula pérdida del recibo después del commit, no una desconexión real de red.

### BodySecretIT — un método SQL con reinicios de contexto efímero

Cuatro clientes y documentos ficticios distintos, dados de alta por API. Guías y pagos por API producen deudas 100,01 / 120,01 / 0 / 0,07 y crédito exclusivo de la tercera empresa 20,01. Total esperado 220,09, sin descontar crédito. Verifica HTTP 200 para ADMINISTRADOR/LECTOR, 403 para VENDEDOR y 401 anónimo, documento/nombre/ID y contraste con fichas individuales.

Usa configuración Spring real: inicia deshabilitada; reinicia únicamente el contexto de pruebas con pertenencia derivada de IDs generados; comprueba configuración vacía/incompleta, IDs repetidos, cliente inexistente y RUC discordante en SQL. Errores 503 sin total parcial. Snapshots financieros/identidad antes/después; la alteración de documento del fixture se restaura en finally. Ningún ID o RUC operativo.

### ReporteCobranzasIT — tres métodos CSV adicionales

- Filtros cliente/método/cobrador; ingreso original positivo y reversión negativa en períodos distintos; administrador autorizado, lector/vendedor denegados y anónimo 401; parámetros inválidos; período sin datos, cabecera sin filas. Sin modificaciones durante GET.
- Exactamente 1.000 filas permitido y 1.001 rechazado con 422 sin archivo parcial. Genera 1.000 filas mediante producto de tres conjuntos de diez dígitos, sin consultas grandes de catálogo. Limpieza acotada exclusivamente a los IDs del fixture efímero, en finally.
- Commit externo entre lectura de totales y eventos de exportación: el CSV mantiene la imagen SNAPSHOT anterior mientras una lectura posterior observa el nuevo importe. Restaura fixture y comprueba aislamiento READ_COMMITTED al devolver la conexión.

Se conservan las pruebas existentes de CSV/JSON, fórmulas, períodos, integridad y snapshot. Las nuevas pruebas SQL no sustituyen las unitarias de escape CSV ni las comprobaciones Excel/Chrome.

## 4. Soporte y aislamiento

ServidorPreproduccion reutiliza IsolatedSqlServer y ContainerOnlyDriver. No acepta JDBC/base/volumen externos. Base con UUID, credenciales aleatorias, datasource y Flyway fijados a la capacidad del contenedor propio, puerto HTTP efímero en loopback, pool de tres conexiones y reloj fijo. Requiere `-Dlionsun.preprod.aislado=true` antes de usar Docker y rechaza SQL activo detectado por imagen mssql. Es una defensa adicional, no una identificación infalible de equipos o imágenes renombradas.

El constructor cierra sus recursos si la preparación falla; el cierre revoca la capacidad y detiene únicamente su contenedor efímero. Los contextos que se reinician para variar Body Secret conservan únicamente esa base de prueba y descartan sesiones. No se usa LionsunSystemV1_Dev ni su volumen.

## 5. Cobertura financiera existente y pendiente

| Área | Fuentes existentes revisadas | Aporte o pendiente |
|---|---|---|
| Pagos/FIFO/GUIA | cobranzaSimpleAtomica, fifoDistribuyeYRevierteAtomicamente, pagoDirectoYFifoCompartenPuerta, cobranzaCreditoC3DistribucionYConsultas | Conservar y ejecutar; el nuevo caso B–F usa FIFO, no reemplaza prioridad GUIA |
| Crédito | creditoC4FuentesConsultasYReversion, creditoC4ValidacionesYRollback, creditoC4Carreras, conciliacionC5CicloCompleto | Cobertura existente; pendiente nueva ejecución real |
| Reversión | reversionCompletaContratosYSaldos, reversionRollbackYRestricciones, reversionConcurrencia, reversionReplayConcurrenteYLectores | Incluye aplicaciones y crédito reutilizado; pendiente ejecución |
| Correcciones | correccionMonetariaGuias, correccionConPagosCicloFinanciero/Rollback/Carreras/MultiplesFuentes | Sin cambios productivos; pendiente ejecución |
| Anulación | anulacionCicloFuentesYReversion, anulacionParcialYRollback, anulacionCarrerasFinancieras | Conservar antecedentes y compensaciones; pendiente ejecución |
| Idempotencia/concurrencia | concurrentSameKeyAndDifferentContentUsePersistentUniqueness, fifoConcurrencia, manualConcurrencia | No sustituir SQL por mocks; pendiente ejecución |
| Fallos parciales | auditFailureRollsBackCustomerOperationAndKeyReservation, manualRollbackCompleto y familias anteriores | Assertions existentes conservadas |
| B–F | Hasta ahora había conciliaciones similares y aceptación manual pendiente, sin el lote exacto automatizado | Añadido lote documentado A–F; PO sigue pendiente |
| Respuesta incierta | Replays SQL existentes y simulaciones Angular/Chrome | Nuevo recibo descartado; caída de transporte/proceso y recuperación operativa siguen sin ensayo nuevo |

No se garantiza que toda la suite histórica esté libre de otras expectativas obsoletas hasta compilar y ejecutarla. Si surge una diferencia de comportamiento productivo, detener y pedir aprobación; no adaptar un resultado esperado para ocultar un defecto.

## 6. Validación en esta laptop

- Compilación Java nueva: **NO EJECUTADA**, sin margen de RAM acreditado. No se presenta como compilada esta entrega.
- Pruebas JUnit/SQL nuevas o existentes: **NO EJECUTADAS**.
- Parser PowerShell de `dev/preprod-02a.ps1`: sintaxis aprobada sin ejecutar el script.
- Revisión estática de rutas, contratos DTO/JSON, fórmulas esperadas, credenciales ficticias, aislamiento y alcance; git diff --check aprobado (avisos LF/CRLF).
- Sin cambios en src/main, frontend, pom.xml, migraciones o Docker. Sin dependencias nuevas. Sin registros comerciales ni escrituras SQL ejecutadas.

Esta entrega prepara siete métodos SQL nuevos y actualiza expectativas existentes; **no certifica compilación, ejecución, estabilidad o preparación para producción**.

## 7. Ejecución futura en servidor independiente

Condiciones previas:

1. Servidor exclusivamente de pruebas, sin volumen, bases, credenciales ni acceso operativo a Lionsun. No usar esta laptop. Revisar contexto/daemon Docker y ausencia de cargas ajenas; no cambiar de contexto hacia un servidor comercial.
2. JDK 21, distribución del Maven Wrapper ya disponible en caché, caché Maven completa de dependencias aprobadas y las imágenes Testcontainers/SQL CU20 ya aprovisionadas. Maven se ejecuta offline; no instalar dependencias nuevas en esta tarea. El script comprueba imagen SQL, pero las imágenes auxiliares de Testcontainers también deben estar disponibles previamente.
3. Recomendación de planificación: servidor con 16 GiB RAM y Docker con al menos 6 GiB, disco libre para bases/reportes; no son mínimos certificados por carga. El fixture conserva el límite SQL de 3 GiB/2 CPU y MSSQL_MEMORY_LIMIT_MB=2048. El lanzador exige 3 GiB físicos libres antes de Maven y ningún contenedor activo antes de integración. Estos umbrales conservadores no sustituyen monitorizar memoria y detenerse ante presión.
4. Una sola invocación Maven a la vez; sin IDE/build/otra suite simultánea. Failsafe ya fija una JVM y JUnit secuencial. Conservar reportes Surefire/Failsafe y consola en destino protegido; no publicar secretos o recibos privados.
5. Para integración Angular/backend existente en AutenticacionApiIT: Node admitido, dependencias frontend aprobadas disponibles, Chrome y build Angular preparados. Sin esos requisitos no considerar completa la aceptación de navegador, aunque otras integraciones pasen. Los fixtures reales nuevos son HTTP/backend, no validación de render.

En PowerShell de Windows, desde el repositorio del servidor de pruebas, sustituyendo solo la ruta del JDK:

```powershell
& ./dev/preprod-02a.ps1 -JavaHome 'C:/Java/jdk-21' -ServidorAislado -Etapa compilar
& ./dev/preprod-02a.ps1 -JavaHome 'C:/Java/jdk-21' -ServidorAislado -Etapa smoke
& ./dev/preprod-02a.ps1 -JavaHome 'C:/Java/jdk-21' -ServidorAislado -Etapa nuevas
& ./dev/preprod-02a.ps1 -JavaHome 'C:/Java/jdk-21' -ServidorAislado -Etapa reportes
& ./dev/preprod-02a.ps1 -JavaHome 'C:/Java/jdk-21' -ServidorAislado -Etapa aplicacion
```

**Ejecutar cada línea por separado, revisar código de salida, JUnit, skips y recursos antes de la siguiente.** El script no cambia Docker, no detiene servicios ajenos, no limpia volúmenes y rechaza overrides JDBC/bootstrap/JVM/Maven del proceso. La etapa compilar solo ejecuta test-compile. La etapa nuevas selecciona PreproduccionCarteraIT,BodySecretIT; reportes selecciona autenticación, lector y reportes, incluido CSV; aplicacion ejecuta LionsunSystemV1ApplicationIT completo.

Comando Maven exacto para las pruebas nuevas, solo tras esas comprobaciones y con JAVA_HOME apuntando a Java 21:

```powershell
./mvnw.cmd -o -B -ntp -Pintegration -Dlionsun.preprod.aislado=true '-Dit.test=PreproduccionCarteraIT,BodySecretIT' test-compile failsafe:integration-test failsafe:verify
```

Para aceptación conjunta posterior, tras revisar los resultados dirigidos y bajo autorización del plan de ejecución:

```powershell
& ./dev/preprod-02a.ps1 -JavaHome 'C:/Java/jdk-21' -ServidorAislado -Etapa completa
```

Equivale a `./mvnw.cmd -o -B -ntp -Pintegration -Dlionsun.preprod.aislado=true verify`. Es una ejecución adicional conjunta, no necesaria para ocultar fallos dirigidos. No ejecutar la secuencia pegando todas las líneas ni reintentar hasta conseguir verde.

## 8. Riesgos y cierre

Pendientes: compilar las nuevas fuentes, ejecutar SQL, analizar fallos y skips, validar carga y estabilidad prolongada (701/17803 sin causa raíz), backups/restauración y carga histórica. Los fixtures no resuelven responsables históricos desconocidos ni distinguen origen importado: NUEVA se conserva. Body Secret requiere además aceptación posterior contra cuentas reales; B–F automático no inventa aceptación del PO.

Archivos: modificados LionsunSystemV1ApplicationIT y ReporteCobranzasIT; creados ServidorPreproduccion, PreproduccionCarteraIT, BodySecretIT, dev/preprod-02a.ps1 y este informe. Sin eliminaciones/traslados; al cerrar la preparación, sin staging, commit o push. Véase GIT-11 para la publicación posterior.
