# DEV-LOCAL-01 — Arranque y consolidación

26/11/2026, feature/frontend-angular. No se detuvieron ni reiniciaron servicios saludables.

## Arranque normal

Desde la raíz, con Docker Desktop disponible:

```powershell
.\dev\local.ps1 estado
# Solo si SQL está detenido:
.\dev\local.ps1 sql
# Terminal backend:
.\dev\local.ps1 backend
# Terminal frontend:
cd frontend
npm.cmd start
```

Si backend ya está activo, local.ps1 backend lo informa y retorna antes de Docker, DPAPI o Maven. Si el puerto 8484 pertenece a un proceso no verificado, aborta sin detenerlo. También reconoce el proceso Java iniciado por Maven mediante @argfile, verificando el padre Maven del proyecto. No basta con que cualquier Java ocupe ese puerto.

Angular: si 4200 ya está escuchando, usar esa instancia; no aceptar otro puerto para crear duplicados. localhost:4200 utiliza el proxy hacia 8484. SQL solo publica 127.0.0.1:11433.

Parada: Ctrl+C en la terminal Angular; Ctrl+C en la terminal Spring Boot; después, `.\dev\local.ps1 detener` para SQL si se desea detenerlo. Este último comando solo detiene SQL, no Spring Boot ni Angular. No se ejecutaron estas paradas durante esta tarea.

No repetir configurar, inicializar, migrar ni bootstrap en un arranque habitual. No volver a ejecutar el generador. No usar down -v ni borrar volúmenes. Compose directo puede fallar al interpolar LIONSUN_SQL_PASSWORD si no se cargó el secreto; no equivale a un fallo de login SQL. El lanzador usa el secreto DPAPI existente sin imprimirlo.

La configuración de sesión es compatible: local.ps1 fija LIONSUN_COOKIE_SECURE=false para HTTP local. Producción HTTPS conserva Secure=true. CSRF, cookie HttpOnly/SameSite=Lax, BCrypt 12, roles, expiración y logout del servidor permanecen. Si SQL no está healthy, el script conserva el rechazo explícito y no inicia backend; no se ampliaron timeouts.

## Corrección y verificación

Único cambio funcional nuevo: detección previa del puerto backend en dev/local.ps1; pruebas en dev/local.tests.ps1. Ocho casos simulados aprobados, incluidos puerto libre, instancia propia, Maven @argfile, proceso ajeno y múltiples propietarios. La entrada completa con instancia propia retorna sin Docker, DPAPI ni Maven. Se ejecutó también contra el backend real ya activo y no lanzó otra instancia.

- Angular: build aprobado, 18,742 s; 58 pruebas aprobadas, runner 19,29 s. Sin errores TypeScript.
- Java 21/Maven Wrapper: 154 casos, cero fallos/errores, una omisión opt-in de diagnóstico F6; 2 min 39 s. Incluye sesión, CSRF, roles y logout con sesión invalidada en el entorno de pruebas sin SQL persistente.
- PowerShell: local 8; generador 47; medidor 18 comprobaciones aprobadas. El generador solo se ejecutó mediante sus dobles de prueba, no contra Dev.
- Chrome headless real: login visible sin overlay; primer intento obtuvo formulario pero agotó el plazo de cierre del proceso; repetición sin carga concurrente terminó correctamente, sin ampliar timeout.
- Servicios actuales: backend 127.0.0.1:8484, Angular ::1:4200; SQL running/healthy, límites intactos 3 GiB/2 CPU. GET CSRF 200; GET identidad anónima 401. No se obtuvieron credenciales HTTP del PO ni se repitió una sesión autenticada contra Dev.
- Conciliación SQL de solo lectura, exclusivamente LionsunSystemV1_Dev: Flyway V1–V11 correctas, lote UX021-01 con 19 operaciones, 8 guías, 5 pagos por 700. Saldos por escenario A=100, B=120, C=0, D=0, E=0, F=180; crédito E=50. Deuda total 400, tres deudores. No se escribieron ni borraron datos.
- La invalidación HTTP real, permisos e integridad de reportes tienen además la evidencia de 39 integraciones de SEC-PERF-02. No se repitieron ahora, porque requerirían detener el SQL saludable para mantener un solo SQL activo. Tampoco se ejecutó la suite extensa LionsunSystemV1ApplicationIT completa.

## Git

Se revisaron status, diff --stat y diff --check, los cambios de aplicación, transporte, pruebas y documentación. No se cambiaron rama, entidades, migraciones, servicios financieros, CPU, memoria o afinidad. Los cambios previos de Inicio y la retirada de bienvenida pertenecen al avance aprobado y se conservan.

Consolidación prevista por responsabilidad: autenticación; layout/Inicio; herramientas locales; pruebas Java; documentación. Los commits deben desplegarse como conjunto: la migración sustituye Basic y necesita clientes y pruebas adaptados. No interpretar cada commit intermedio como una versión independiente lista para desplegar.

Se incluyen fuentes y pruebas de autenticación, Inicio, scripts mantenidos de desarrollo/diagnóstico y los informes de esos incrementos. Los diagnósticos DEV-SQL anteriores se conservan como evidencia histórica; sus propuestas de afinidad no se ejecutaron en esta tarea. Permanecen excluidos .local, credencial XML DPAPI, logs, perfiles Chrome, target, node_modules, dist, .angular y datos privados. No se incorporan capturas ni cuerpos de respuestas reales.

No se hará push ni merge. Los hashes finales se informan al completar los commits; no se insertan hashes futuros en este documento.

## Pendientes

El error SQL 701 sigue sin causa raíz demostrada; healthy hoy no prueba estabilidad prolongada. La sesión elimina BCrypt repetido por GET, pero no resuelve por sí sola ese incidente. No se alteraron recursos para ocultarlo.

El avance queda apto para proponer Angular 03 después de la revisión del PO y su autorización expresa. Esta entrega no autoriza ni inicia Clientes. La comprobación autenticada del entorno Dev y la observación prolongada de SQL siguen siendo verificaciones operativas pendientes, documentadas sin presentarlas como realizadas.
