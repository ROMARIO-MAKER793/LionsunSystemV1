#Configuración de Conexión a SQL Server (Spring Boot)

##Contexto

Al configurar la conexión entre Spring Boot y SQL Server, se presentaron errores relacionados con la conexión TCP/IP, a pesar de que la aplicación iniciaba correctamente.

---

## Problema detectado

#Error en consola:

Unable to obtain JDBC connection
Connection refused: connect (port 1433)

# Causa real

- SQL Server NO tenía habilitado TCP/IP
- Spring Boot intenta conectarse por TCP/IP (no Named Pipes como SSMS)
- Aunque el servidor ("DESKTOP-XXXX") estaba correcto, la conexión fallaba

---

## Configuración aplicada

#1. "application.properties"

spring.datasource.url=jdbc:sqlserver://DESKTOP-XXXX;databaseName=ventas_medias;encrypt=false
spring.datasource.username=sa
spring.datasource.password=********

spring.datasource.driver-class-name=com.microsoft.sqlserver.jdbc.SQLServerDriver

spring.jpa.database-platform=org.hibernate.dialect.SQLServerDialect
spring.jpa.hibernate.ddl-auto=validate

spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true

---

# Sobre "spring.jpa.database-platform"

spring.jpa.database-platform=org.hibernate.dialect.SQLServerDialect

#✔ ¿Para qué sirve?

Le indica a Hibernate:

- Qué tipo de base de datos estás usando
- Cómo generar SQL compatible con SQL Server

#Ejemplo:

- Manejo de fechas
- Tipos de datos ("DATETIME2", "BIT", etc.)
- Sintaxis específica de SQL Server

#Sin esto, Hibernate puede:

- generar SQL incorrecto
- o fallar al iniciar

---

# Solución principal (CRÍTICA)

Habilitar TCP/IP en SQL Server

Herramienta usada:

## SQL Server Configuration Manager

Pasos:

1. Ir a:
   
   SQL Server Network Configuration
→ Protocols for SQLEXPRESS (o instancia)

2. Activar:
   
   TCP/IP → ENABLED

3. Ir a:
   
   Properties → IP Addresses → IPAll

4. Configurar:
   
   TCP Port = 1433
TCP Dynamic Ports = (vacío)

5. Reiniciar servicio:
   
   SQL Server Services → Restart

---

# Importante

- SSMS puede conectarse sin TCP/IP (usa Named Pipes)
- Spring Boot requiere TCP/IP
- Si TCP/IP no está habilitado → la app NO se conecta

---

# Configuración adicional aplicada

server.port=8844

✔ ¿Por qué?

- Evitar conflicto con otro servicio en el puerto 8080
- No afecta la conexión a base de datos

---

# Resultado

- Conexión exitosa a SQL Server ✔
- Hibernate validando esquema ✔
- Aplicación lista para trabajar con JPA ✔

---

# Lecciones clave

- Spring Boot usa TCP/IP por defecto
- SQL Server no siempre lo tiene habilitado
- El puerto 1433 debe estar activo o definido
- Siempre documentar errores de conexión

---