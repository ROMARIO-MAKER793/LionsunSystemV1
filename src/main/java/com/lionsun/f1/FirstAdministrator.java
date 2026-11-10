package com.lionsun.f1;

import com.lionsun.entity.Usuario;
import com.lionsun.enums.RolUsuario;
import com.lionsun.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Local bootstrap only; no HTTP mapping. Refuses a nonempty user table. */
@Service
public class FirstAdministrator {
    private final EntityManager entityManager;
    private final UsuarioRepository repository;
    private final PasswordEncoder encoder;
    public FirstAdministrator(EntityManager entityManager, UsuarioRepository repository, PasswordEncoder encoder) {
        this.entityManager = entityManager; this.repository = repository; this.encoder = encoder;
    }
    @Transactional
    public void create(String nombre, String username, String password) {
        if (nombre == null || nombre.isBlank() || nombre.length() > 100 || username == null
                || !username.matches("[A-Za-z0-9._-]{3,50}"))
            throw new IllegalArgumentException("Datos de administrador inválidos");
        IdentityService.validatePassword(password);
        Number count = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM dbo.usuario WITH (TABLOCKX, HOLDLOCK)").getSingleResult();
        if (count.longValue() != 0) throw new IllegalStateException("Bootstrap rechazado: ya existen usuarios");
        repository.saveAndFlush(Usuario.builder().nombre(nombre.trim())
                .username(IdentityService.normalizeUsername(username)).passwordHash(encoder.encode(password))
                .rol(RolUsuario.ADMINISTRADOR).activo(true).build());
    }
}
