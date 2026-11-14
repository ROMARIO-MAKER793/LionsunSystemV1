package com.lionsun.guias.service;

import jakarta.persistence.EntityManagerFactory;
import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Barrera temporal F3: F4 debe sustituirla por consulta real de antecedentes.
 * No hay flag de configuración para omitir la comprobación.
 */
public class BarreraFaseSinPagos {
 private final EntityManagerFactory emf;
 private final ListableBeanFactory beans;
 private final JdbcTemplate jdbc;
 public BarreraFaseSinPagos(EntityManagerFactory emf,ListableBeanFactory beans,JdbcTemplate jdbc) {
  this.emf=emf;this.beans=beans;this.jdbc=jdbc;
 }
 public void verificar() {
  try {
   var entidades=emf.getMetamodel().getEntities().stream().map(e->e.getJavaType().getName()).collect(Collectors.toSet());
   var esperadas=Set.of("com.lionsun.identidad.entity.Usuario","com.lionsun.clientes.entity.Cliente",
      "com.lionsun.operaciones.entity.Operacion","com.lionsun.auditoria.entity.HistorialCambio",
      "com.lionsun.guias.entity.Venta","com.lionsun.guias.entity.Ajuste");
   var repos=Set.copyOf(Arrays.asList(beans.getBeanNamesForType(org.springframework.data.repository.Repository.class)));
   if(!entidades.equals(esperadas) || !repos.equals(Set.of("usuarioRepository","clienteRepository",
      "operacionRepository","historialCambioRepository","ventaRepository","ajusteRepository"))) bloquear();
   for(String name:beans.getBeanDefinitionNames()) {
    Class<?> type=beans.getType(name,false);
    if(type!=null && type.getName().startsWith("com.lionsun.cobranzas.")) bloquear();
   }
   if(!Integer.valueOf(1).equals(jdbc.queryForObject(
      "SELECT HAS_PERMS_BY_NAME(DB_NAME(),'DATABASE','VIEW DEFINITION')",Integer.class))) bloquear();
   var tablas=Set.copyOf(jdbc.queryForList(
     "SELECT SCHEMA_NAME(schema_id)+'.'+name FROM sys.tables WHERE is_ms_shipped=0",String.class));
   if(!tablas.equals(Set.of("dbo.usuario","dbo.cliente","dbo.operacion","dbo.historial_cambio",
      "dbo.venta","dbo.ajuste","dbo.flyway_schema_history"))) bloquear();
  } catch(ResponseStatusException e) {throw e;}
  catch(RuntimeException e) {bloquear();}
 }
 private static void bloquear() {throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);}
}
