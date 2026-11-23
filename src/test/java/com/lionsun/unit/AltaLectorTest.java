package com.lionsun.unit;

import com.lionsun.identidad.dto.CrearVendedorRequest;
import com.lionsun.identidad.entity.*;
import com.lionsun.identidad.mapper.UsuarioMapper;
import com.lionsun.identidad.repository.UsuarioRepository;
import com.lionsun.identidad.service.impl.UsuarioServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AltaLectorTest {
    private final UsuarioRepository usuarios=mock(UsuarioRepository.class);
    private final PasswordEncoder encoder=mock(PasswordEncoder.class);
    private final UsuarioServiceImpl service=new UsuarioServiceImpl(usuarios,new UsuarioMapper(),encoder);

    @Test void altaFijaRolYConservaAltaVendedor() {
        when(encoder.encode(anyString())).thenReturn("hash-interno");
        when(usuarios.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        var request=new CrearVendedorRequest(" Dueño ","Owner.Test","x".repeat(12));
        var lector=service.crearLector(request);
        assertEquals(RolUsuario.LECTOR,lector.getRol());
        assertEquals("owner.test",lector.getUsername());
        assertEquals("Dueño",lector.getNombre());
        assertEquals(RolUsuario.VENDEDOR,service.crearVendedor(request).getRol());
    }

    @Test void contrasenaInvalidaNoSePersisteNiCodifica() {
        for(String password:new String[]{null,"corta","á".repeat(37)})
            assertThrows(IllegalArgumentException.class,()->service.crearLector(new CrearVendedorRequest("Dueño","owner.test",password)));
        verifyNoInteractions(usuarios,encoder);
    }

    @Test void usernameDuplicadoEsConflicto() {
        when(usuarios.existsByUsername("owner.test")).thenReturn(true);
        var fallo=assertThrows(ResponseStatusException.class,()->service.crearLector(new CrearVendedorRequest("Dueño","OWNER.TEST","x".repeat(12))));
        assertEquals(409,fallo.getStatusCode().value());
        verify(usuarios,never()).saveAndFlush(any()); verifyNoInteractions(encoder);
    }
}
