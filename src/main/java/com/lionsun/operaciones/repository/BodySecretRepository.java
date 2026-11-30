package com.lionsun.operaciones.repository;

import java.util.*;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** Solo identidad. Los saldos pertenecen al repositorio financiero existente. */
public class BodySecretRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public BodySecretRepository(DataSource ds) { jdbc = new NamedParameterJdbcTemplate(ds); }
    public record Identidad(Integer id, String nombre, String documento) {}
    public List<Identidad> identidades(List<Integer> ids) {
        return jdbc.query("SELECT id,nombre,documento FROM dbo.cliente WHERE id IN (:ids)",
                Map.of("ids", ids), (r, n) -> new Identidad(r.getInt("id"), r.getString("nombre"), r.getString("documento")));
    }
}
