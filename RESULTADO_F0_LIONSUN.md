# LionsunSystemV1 — Resultado de Fase 0

Fecha de ejecución: 10 de noviembre de 2026. Rama: `auditoria-lionsun`.

## 1. Resultado y alcance

F0 completada: producción y tests compilan con Java 21; se ejecutaron 14 pruebas unitarias, todas aprobadas, sin contexto Spring ni conexiones a base de datos. La integración quedó separada y no se ejecutó. No se inició Spring Boot, no se conectó a SQL Server, no se instaló JDK/infraestructura, no se añadió Flyway ni se ejecutaron migraciones. No hubo commit ni push.

Todos los archivos de `src/main` conservaron sus hashes SHA-256 respecto del inicio de F0, incluidas las modificaciones locales ajenas en `VentaController.java` y `Pago.java`. No se modificaron entidades, servicios, repositories, DTOs, controllers ni configuración de producción.

Estos resultados certifican compilación y ejemplos unitarios de F0. No certifican las reglas financieras del backend, el arranque ni compatibilidad con un esquema SQL Server.

## 2. Versiones efectivas

| Componente | Comprobado |
|---|---|
| Java/Javac utilizados | JetBrains OpenJDK 21.0.8, JBR-21.0.8+9-1163.69-jcef |
| JVM de Maven | 21.0.8, proveedor JetBrains s.r.o. |
| Maven Wrapper ejecutado | Apache Maven 3.9.15 |
| Parent Spring Boot | 4.0.6, sin cambio |
| java.version / maven.compiler.release efectivos | 21 / 21 |
| Maven Compiler Plugin | 3.14.1, gestionado |
| Surefire / Failsafe | 3.5.5, gestionados; solo Surefire ejecutado |
| Lombok | 1.18.46, gestionado; processor en compilación main y test |
| JUnit Jupiter API | 6.0.3 |
| Hibernate Core | 7.2.12.Final, sin cambio |
| Driver Microsoft declarado | 13.2.1.jre11, sin cambio; excluido del runtime unitario |

La terminal inicial utilizaba Java/Javac 17.0.12 y no tenía JAVA_HOME definido. Se encontró un JDK 21 completo dentro de IntelliJ; se usó sin instalar nada:

`C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2024.3.7.1\jbr`

JAVA_HOME/PATH se establecieron solo para los procesos de comprobación/Maven. No se modificaron variables globales ni archivos personales de IntelliJ. Una terminal nueva puede seguir usando Java 17 si no se selecciona el JDK 21; el SDK/runner del IDE también debe seleccionarse explícitamente si se ejecuta desde IntelliJ.

## 3. Archivos de F0

- [pom.xml](pom.xml): Java 21; Surefire restringido a `com/lionsun/unit/**/*Test`, excluye IT y tag integration, falla si no hay unitarias; driver SQL Server excluido del classpath de ejecución unitario. Perfil Maven `integration` separado con Failsafe, sin activación automática. Sin cambio de versiones gestionadas ni dependencias de aplicación.
- Traslado de `src/test/java/com/lionsun/LionsunSystemV1ApplicationTests.java` a [LionsunSystemV1ApplicationIT.java](src/test/java/com/lionsun/integration/LionsunSystemV1ApplicationIT.java): se conserva `contextLoads()`, con nombre IT, tag integration e initializer de seguridad. No se elimina su intención ni se ejecuta en F0.
- [IntegrationDatabaseAccessPolicy.java](src/test/java/com/lionsun/testsupport/IntegrationDatabaseAccessPolicy.java): política pura, sin red, que rechaza destinos no autorizados. El registro inmutable de destinos autorizados está vacío en F0.
- [IntegrationDatabaseInitializer.java](src/test/java/com/lionsun/testsupport/IntegrationDatabaseInitializer.java): aplica la política antes de refresh del contexto, con prioridad máxima, comprobando datasource y eventual URL de migración separada.
- [MonetaryPrecisionTest.java](src/test/java/com/lionsun/unit/MonetaryPrecisionTest.java): ejemplos aritméticos puros de BigDecimal, sin cambiar reglas de producción.
- [IntegrationDatabaseAccessPolicyTest.java](src/test/java/com/lionsun/unit/IntegrationDatabaseAccessPolicyTest.java): pruebas puras de rechazo de destinos, no exposición de URL sensible y ausencia del driver en runtime unitario.
- Este informe.

Los informes y archivos de Maven se generaron bajo `target/`, ya ignorado por Git. No se utilizaron `git clean`, `git reset`, borrados recursivos ni cambios de rama.

## 4. Comandos ejecutados y resultados

### Estado inicial y versiones

Se ejecutaron `git status --short --branch`, `java -version`, `javac -version`, inspección de rutas y POM/wrapper. La comprobación inicial mostró Java 17. Se inspeccionó el JDK de IntelliJ y se comprobaron java/javac 21.0.8. La primera ejecución de su binario en sandbox recibió acceso denegado; se solicitó y obtuvo autorización para comprobarlo fuera del sandbox.

Antes de los comandos Maven se utilizó, solo en el proceso PowerShell correspondiente:

```powershell
$env:JAVA_HOME = 'C:/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.7.1/jbr'
$env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
java -version
javac -version
.\mvnw.cmd -v
```

Resultado: Java/Javac 21.0.8 y Maven 3.9.15 ejecutándose sobre ese JDK. No se alteró la distribución configurada del wrapper.

### Compilación y ejecución unitaria

```powershell
.\mvnw.cmd -o -B -ntp test
```

Primer intento sin red: compiló 92 archivos de producción y 5 archivos de tests con `javac [release 21]`. Falló antes de ejecutar tests porque faltaban dependencias de Surefire 3.5.5 en la caché (surefire-api, logger-api, shared-utils, extensions-api, maven-surefire-common, booter y extensions-spi). No fue fallo de código ni de conexión a base de datos.

Se solicitó y obtuvo autorización para descargar los componentes Maven faltantes, conservando versiones. Se ejecutó:

```powershell
.\mvnw.cmd -B -ntp test
```

Resultado: **BUILD SUCCESS**, 14 tests, 0 fallos, 0 errores, 0 omitidos. Duración informada por Maven: 15.959 s. Finalización del build: 2026-11-10T13:02:48-05:00.

El segundo comando encontró los archivos compilados al día. No activó perfil integration ni ejecutó Failsafe. No se ejecutaron `spring-boot:run`, la clase main, `-Pintegration`, `integration-test` o migraciones.

### POM efectivo y dependencias

Sin iniciar aplicación ni tests adicionales:

```powershell
.\mvnw.cmd -B -ntp org.apache.maven.plugins:maven-help-plugin:3.5.1:effective-pom '-Doutput=target/f0-effective-pom.xml'
.\mvnw.cmd -B -ntp org.apache.maven.plugins:maven-dependency-plugin:3.9.0:tree '-DoutputFile=target/f0-dependency-tree.txt'
```

Ambos finalizaron con BUILD SUCCESS. Son herramientas de inspección de construcción, no actualizaciones de dependencias de aplicación. Se verificaron Java/release 21, parent 4.0.6, Compiler 3.14.1, Surefire 3.5.5, Lombok 1.18.46 y el árbol de la tabla anterior. No aparece Flyway añadido.

Finalmente se validó XML del POM, `git diff --check`, reportes unitarios y hashes de `src/main`. No se ejecutó otra suite por no haber cambios posteriores al código probado.

## 5. Pruebas ejecutadas

| Clase | Casos | Resultado |
|---|---:|---|
| MonetaryPrecisionTest | 3 | Aprobados |
| IntegrationDatabaseAccessPolicyTest | 11 | Aprobados |
| Total | 14 | 0 fallos, 0 errores, 0 omitidos |

Precisión: suma decimal exacta 0.10+0.20+0.70; conciliación de 100.00 con 33.33+33.33+33.34; rechazo de fracción de centavo mediante RoundingMode.UNNECESSARY y aceptación de ceros decimales sobrantes sin pérdida.

Aislamiento: rechazo de null/vacío/blancos, localhost, 127.0.0.1, nombre que contiene test, origen remoto, contenedor aparente, URL JDBC de contenedor y H2; rechazo ante URL de migración separada sin incluirla en mensajes. Se usaron cadenas sintéticas; nunca se intentó conectarlas. Un caso probó mediante carga de clase sin inicialización que el driver SQL Server no existe en el classloader de unitarias.

Reportes locales generados:

- `target/surefire-reports/com.lionsun.unit.MonetaryPrecisionTest.txt`
- `target/surefire-reports/com.lionsun.unit.IntegrationDatabaseAccessPolicyTest.txt`
- XML equivalentes con java.version=21.0.8 y java.home del JDK seleccionado.
- No existe `target/failsafe-reports` en esta ejecución.

## 6. Evidencia y límites del aislamiento

1. El build por defecto solo descubre los tests de la carpeta/package unit. La integración tiene nombre IT y tag excluido; Failsafe solo se incorpora en perfil integration explícito.
2. Las únicas clases ejecutadas son las dos unitarias de los reportes. No usan `@SpringBootTest`, SpringExtension, ApplicationContext, DataSource, DriverManager ni sockets.
3. El driver Microsoft se retira únicamente del classpath Surefire; una prueba confirmó ClassNotFoundException. El driver de producción permanece declarado e intacto.
4. `contextLoads()` se compila, pero no se ejecuta. Tiene initializer antes de refresh y política fail-closed que no autoriza ningún destino en F0. No basta llamar al servidor localhost, incluir test en su nombre o activar un perfil para autorizarlo.
5. El guard consulta también una URL separada eventual de Flyway, sin incorporar Flyway. Como el registro autorizado está vacío, todo datasource informado y también uno faltante bloquean integración antes de inicializar beans JDBC.
6. No se realizó una prueba de arranque del guard con Spring: eso sería ejecutar integración, expresamente excluido. Se verificó la política con unitarias y se inspeccionó su enlace en la clase IT. No se realizó captura de tráfico; la evidencia procede de selección de tests, código ejecutado y classpath.

Es una barrera del proyecto, no un aislamiento del sistema operativo ni una garantía frente a alguien que modifique código para quitarla. En F1 debe reemplazarse el registro vacío por autorización verificable de un destino efímero/dedicado confiable y validar overrides de entorno antes de conectar. No autorizar una URL arbitraria por una bandera `true` o por su nombre.

## 7. Pendientes y estado Git

- Preparar y autorizar destino SQL Server aislado en F1; no ejecutar todavía el perfil integration. Actualmente será bloqueado por diseño.
- Seleccionar JDK21 en nuevas terminales/Maven runner de IntelliJ; no se cambió configuración global o `.idea`.
- El backend financiero conserva los defectos documentados y aún no tiene integración certificada. Este trabajo no los modifica.
- Revisar cambios de F0 antes de commit. No se hizo commit ni push.

Estado observado al cerrar: rama `auditoria-lionsun` siguiendo `origin/auditoria-lionsun`; `pom.xml` modificado por F0; test original trasladado (Git muestra D hasta indexar y detectar rename); nuevos directorios integration/testsupport/unit y este informe sin seguimiento. `VentaController.java` y `Pago.java` conservan cambios locales previos. Los cuatro documentos REQUISITOS, PLAN, DISENO y DIAGNOSTICO ya estaban sin seguimiento al comenzar y no se modificaron en F0.

La siguiente fase requiere aprobación separada. **Detenerse tras F0; no comenzar F1.**
