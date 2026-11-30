# BODY-V1-02 — Body Secret: resumen comercial

Actualización BODY-V1-03: el permiso vigente de consulta es ADMINISTRADOR o LECTOR; VENDEDOR y anónimo siguen denegados. Las evidencias de BODY-V1-02/GIT-09 corresponden al permiso inicial. El cambio y sus nuevas verificaciones se documentan en [BODY-V1-03.md](BODY-V1-03.md).

30/11/2026. Rama `feature/frontend-angular`, base `7a473223ea57c9f9146ecf53ee14b88fe57cb48e`.

Implementación de la alternativa B, exclusivamente informativa. Cuatro clientes independientes; sin alta de cliente grupal, transferencias de crédito ni cobranza grupal. No modifica migraciones, tablas, guías, pagos o aplicaciones. No cambia reglas financieras. Sin datos comerciales reales, commit ni push.

## Endpoint y contrato

`GET /api/admin/reportes/body-secret`, ADMINISTRADOR o LECTOR tanto en la cadena HTTP como en el Service. Anónimo: 401; VENDEDOR: 403. No acepta comandos de escritura.

Respuesta 200:

```text
{
  codigo: "BODY_SECRET",
  nombre: "Body Secret",
  moneda: "PEN",
  consultadoEn: instante UTC ISO-8601,
  empresas: [ // exactamente cuatro; orden de la configuración
    { clienteId, razonSocial, documento, deudaPendiente, creditoDisponible }
  ],
  deudaTotal
}
```

Importes JSON numéricos, generados con BigDecimal a dos decimales. Angular lee el JSON como texto y conserva los importes como decimales exactos. La comprobación del total en Angular usa centavos BigInt, sin recalcular saldos.

Se incluyen clientes sin guías, con deuda cero e inactivos. El crédito se muestra por empresa y no se resta del total. No se suman créditos para compensar deudas de otras empresas.

Configuración deshabilitada: 503 con `{codigo:"BODY_SECRET_NO_HABILITADO",mensaje}`. Configuración o identidad discordante: 503 con `{codigo:"BODY_SECRET_CONFIGURACION_INVALIDA",mensaje}`. Estos errores no contienen valores configurados ni un total parcial. Fallos transitorios/SNAPSHOT no disponible: 503 genérico; inconsistencia financiera: 500 genérico. Los mensajes de error no incluyen RUC esperados ni SQL.

## Configuración externa por entorno

Plantilla sin identidades: [body-secret.env.example](body-secret.env.example). Es informativa: Spring no carga archivos `.env` automáticamente.

- `LIONSUN_BODY_SECRET_ENABLED`: `false` por defecto; habilitar con `true`.
- `LIONSUN_BODY_SECRET_MIEMBROS`: cuatro pares `ID:RUC`, separados por comas.
- Propiedades Spring correspondientes: `lionsun.body-secret.habilitado` y `lionsun.body-secret.miembros`.
- Código y nombre son constantes de esta función: BODY_SECRET / Body Secret.

No copiar IDs/RUC reales al código, documentación, pruebas o plantilla versionados. Configurar variables en el proceso/servicio backend o un mecanismo externo protegido. Para copias locales usar `.local/`, ya ignorado por Git. No ponerlos en una línea de comandos que vaya a compartirse ni publicar salidas de entorno.

Validaciones: cuatro pares completos, IDs positivos dentro del rango SQL int, IDs distintos, RUC de once dígitos y distintos. La sintaxis no certifica el estado tributario del RUC. En cada GET habilitado se comprueba que existan exactamente las identidades configuradas y que `cliente.documento` coincida exactamente con el RUC esperado. No se resuelve por nombre ni se presupone unicidad global de documento. No cambia la validación general de clientes.

Si falta configuración o no pasa las validaciones no se ofrece un resultado financiero. La aplicación puede seguir atendiendo otras funciones. Una configuración válida en formato pero con identidades incorrectas también se rechaza. No hay configuración pública ni pantalla para administrar grupos.

## Procedimiento para asociar clientes reales

1. El PO identifica las cuatro razones sociales y RUC en sus documentos comerciales.
2. Registrar/revisar cada empresa mediante el flujo individual aprobado. Verificar que `documento` contiene su RUC exacto; no crear un quinto cliente llamado Body Secret.
3. Obtener los IDs del entorno correcto desde las fichas/API existentes. No reutilizar IDs de pruebas o de otra base.
4. Revisar por segunda persona/PO las cuatro correspondencias ID–RUC y las fichas. Guardar configuración fuera de Git, con fecha y responsable del cambio.
5. Establecer las variables en el backend y aplicar el reinicio/despliegue correspondiente mediante un procedimiento autorizado. Esta entrega no configura ni reinicia un backend existente.
6. Entrar como ADMINISTRADOR, abrir Reportes → Body Secret y comparar cada deuda y crédito contra su ficha individual y la documentación de Lionsun. Si hay operaciones concurrentes, realizar la comparación bajo una ventana controlada: las fichas consultadas después pueden reflejar otro instante.
7. Conciliar el total de las cuatro deudas, incluyendo ceros, sin descontar crédito. No utilizar S/ 60.000 como constante ni asumirlo como resultado.
8. Registrar aceptación del PO. Ante un cambio de pertenencia, repetir revisión y comparación completa. No editar datos financieros para hacer coincidir el total.

## Consistencia y responsabilidades

- ConfiguracionBodySecret: interpreta y valida pertenencia externa; sin acceso a base ni exposición del valor original en errores.
- BodySecretRepository: SELECT parametrizado de identidad en `cliente`, sin métodos de escritura.
- BodySecretServiceImpl: frontera readOnly SNAPSHOT4096 igual al patrón existente. Rechaza transacción exterior; no hace fallback de aislamiento. Valida todas las identidades antes de calcular cualquier saldo.
- Reutiliza `ReporteDeudoresRepository.totales` para comprobar integridad y `cliente` para deuda/crédito, incluso con deuda cero. No duplica fórmulas financieras ni cambia ese repositorio.
- Todas las lecturas JDBC participan en la misma transacción/datasource del patrón actual. Requiere `ALLOW_SNAPSHOT_ISOLATION` ya exigido por los reportes; esta entrega no lo configura.
- BodySecretController: depende de la interfaz Service; contrato GET y errores de configuración acotados a este controlador.

No se crea registro de operación/auditoría financiera por consultar. La validación de documentos y los cálculos se realizan en cada solicitud para evitar mantener una pertenencia verificada contra datos antiguos.

## Angular

Ruta `/app/reportes/body-secret`, carga diferida. Enlace en navegación de Reportes para ADMINISTRADOR y LECTOR. Acceso directo con VENDEDOR muestra restricción sin emitir GET. El backend mantiene la autorización efectiva.

Vista “Body Secret — Resumen comercial”: total y cuatro tarjetas, razón social/RUC, deuda y crédito separados, enlace nominal a cada ficha, fecha/hora Lima, actualización y errores. Sin formularios financieros. Sin valores cero ficticios cuando falla la consulta. Actualizar descarta el resultado anterior hasta recibir una respuesta completa; un fallo no deja tarjetas antiguas pareciendo vigentes. Logout/destrucción cancelan solicitudes y descartan resultados. No utiliza almacenamiento persistente del navegador.

Botones con texto y tamaño mínimo, foco visible, títulos asociados a tarjetas, estado de carga, `aria-busy`, alertas y enlaces individuales. No constituye rediseño general.

## Verificación y límites

Las pruebas de esta entrega son aisladas, sin DataSource real ni SQL. Compilar fuentes IT no equivale a ejecutarlas. No se inicia/modifica SQL Server persistente ni efímero, Docker o datos comerciales.

Verificación inicial: 26/26 Java (incluye regresión de deudores), Maven offline/Java 21.0.8, 1 min 46 s; 22/22 Angular dirigidas, 18,47 s más compilación 64,136 s; build producción 40,042 s, inicial 499,85 kB. Los primeros intentos en sandbox fueron bloqueados por permisos de Java/lectura de archivos; las ejecuciones autorizadas posteriores pasaron. No se instalaron dependencias.

Resultados finales:

| Verificación | Resultado | Duración |
|---|---|---|
| Java 21 explícito, Maven Wrapper offline; compilación y BodySecretTest, BodySecretSeguridadTest, ReporteDeudoresTest, ConfiguracionTecnicaTest, SesionSeguraTest | 42/42, cero fallos/errores/omisiones | Maven 2 min 14 s |
| Suite Angular completa, incluyendo Body Secret y navegación existente | 742/742, 20 archivos, cero fallos/omisiones | Vitest 72,06 s + compilación 34,478 s |
| Build producción final | Aprobado; inicial 499,85 kB, componente diferido 6,38 kB | 50,289 s |
| Chrome `node dev/clientes-chrome.tests.mjs --body-secret` | OK; 1280/375/320, cuatro empresas, deuda cero, total, enlaces, teclado, actualización, errores y roles; API totalmente simulada, cero escrituras | Menos de 10 s hasta resultado OK |
| `node --check` de ambos scripts y `git diff --check` | Aprobados; avisos habituales LF/CRLF | Sin incidencias funcionales |

Los tests nuevos verifican además rechazo de IDs/documentos repetidos o incompletos, documento discordante sin filtración, cliente inexistente, fallo de integridad, ausencia de fallback SNAPSHOT, transacción exterior, decimales grandes, contrato HTTP y autorización HTTP/Service real con repositorios simulados. El modo Chrome intercepta toda /api/ y rechaza solicitudes inesperadas; no usa una cuenta real. Para ese ensayo se inició temporalmente Angular local y se detuvo al terminar; no se inició backend ni SQL.

## Archivos y Git

17 archivos creados:

- Backend: `configuracion/ConfiguracionBodySecret.java`; `operaciones/controller/BodySecretController.java`, `dto/BodySecretResponse.java`, `exception/BodySecretNoDisponible.java`, `repository/BodySecretRepository.java`, `service/BodySecretService.java`, `service/impl/BodySecretServiceImpl.java`.
- Pruebas Java: `BodySecretTest.java`, `BodySecretSeguridadTest.java`.
- Angular Reportes: `body-secret.service.ts`, `body-secret.ts`, `body-secret.html`, `body-secret.css`, `body-secret.spec.ts`.
- Desarrollo/documentación: este informe, `body-secret.env.example`, `body-secret-chrome.mjs`.

6 archivos modificados: `LionsunSystemV1Application.java` (composición explícita), `ConfiguracionSeguridad.java` (GET administrativo), `application.properties` (dos propiedades externas), `app.routes.ts` (ruta diferida), `reportes-nav.ts` (enlace por rol) y `dev/clientes-chrome.tests.mjs` (nuevo modo simulado).

Sin archivos trasladados/eliminados. Al cerrar la implementación, rama `feature/frontend-angular` con cambios pendientes sin staging, commit ni push. La consolidación y publicación posterior autorizada se documentan en [GIT-09.md](GIT-09.md). No se modifican los repositorios o cálculos financieros reutilizados ni las migraciones. No se instalaron dependencias.

Pendientes: integración real de la nueva composición JDBC/SNAPSHOT, ensayo frente a escrituras concurrentes y comprobación de ausencia de cambios persistentes en SQL aislado cuando se autorice iniciar SQL. Activación en entorno autorizado y comparación de los cuatro saldos/créditos contra las cuentas reales de Lionsun. Las pruebas simuladas no certifican estos puntos. **Body Secret implementado; no validado con cuentas reales.**
