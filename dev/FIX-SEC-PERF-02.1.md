# FIX SEC-PERF-02.1 — Verificación de compilación y watch

26/11/2026, rama feature/frontend-angular.

## Diagnóstico

El código actual contiene una sola definición de AutenticacionService. Expone restaurar(): Observable<boolean> y cerrarSesion(), utilizados correctamente por autenticacion.guard.ts y layout.ts. Ambos consumidores importan ese mismo archivo. No hay renombrado pendiente ni incompatibilidad de tipos reproducible en el estado actual.

Git conserva la migración local de Basic a sesión; la versión anterior de HEAD no tenía esos métodos. Los TS2339 reportados son compatibles con una compilación intermedia de la migración o un estado anterior retenido por watch/navegador. **No se obtuvo evidencia que permita elegir una de esas causas históricas como causa exacta.** Antes de intervenir, el servidor existente ya respondía main.js con ambos métodos y sin TS2339.

## Acción mínima

No se añadieron métodos, aliases, any ni excepciones de tipado. Se notificó un cambio al watcher actual actualizando únicamente LastWriteTime de autenticacion.service.ts; se comprobó que su SHA256 permaneciera idéntico. No se reinició ni duplicó el servidor del puerto 4200. No hubo cambios funcionales en servicio, guard, layout, backend, SQL o diseño.

Único archivo nuevo del repositorio: este informe. Un verificador temporal de Chrome y perfiles de prueba quedaron bajo .local, ignorado por Git. Los cambios locales preexistentes se conservaron; sin commit/push ni Angular 03.

## Verificación ejecutada

- npm.cmd run build: aprobado, 21,541 segundos; sin TS2339 ni otros errores TypeScript.
- npm.cmd test: 58 pruebas aprobadas, cuatro archivos; runner 19,20 segundos, preparación de bundles de prueba 14,245 segundos.
- Cobertura existente ejecutada: restauración compartida de identidad y CSRF, guard/redirecciones, login, POST de logout con CSRF, cancelación y limpieza, fallo de red sin declarar cierre confirmado, sincronización entre pestañas, roles y ausencia de almacenamiento persistente de credenciales.
- Servidor watch existente: main.js HTTP 200, contiene restaurar y cerrarSesion; no contiene TS2339.
- Chrome headless real, perfil separado, http://localhost:4200/login: formulario usuario/contraseña y título Iniciar sesión presentes; sin vite-error-overlay ni TS2339. No se introdujeron credenciales.

Las comprobaciones de logout de esta tarea son frontend con transporte simulado; confirman el POST y la limpieza, no constituyen una nueva prueba de invalidación real del backend. Esa integración fue aprobada en SEC-PERF-02 y no se repitió aquí para respetar el alcance sin backend/SQL.

No queda incompatibilidad de código demostrada entre esos tres componentes. Para la pestaña que mostró el error, recargar con Ctrl+F5 y comprobar que utiliza http://localhost:4200. Si vuelve a ocurrir, conservar la hora y el log de watch para distinguir un fallo nuevo del diagnóstico histórico; no agregar métodos duplicados al servicio.
