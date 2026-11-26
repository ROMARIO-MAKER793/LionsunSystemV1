// Las suites comparten los recursos del entorno local con Angular, Java y SQL Server.
// Ejecutarlas en serie conserva los timeouts y las comprobaciones existentes.
export default { test: { fileParallelism: false } };
