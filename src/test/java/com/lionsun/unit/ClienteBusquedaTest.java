package com.lionsun.unit;

import com.lionsun.auditoria.repository.HistorialCambioRepository;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.clientes.mapper.ClienteMapper;
import com.lionsun.clientes.repository.ClienteRepository;
import com.lionsun.clientes.service.impl.ClienteServiceImpl;
import com.lionsun.operaciones.service.EjecutorOperacion;
import com.lionsun.identidad.repository.UsuarioRepository;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ClienteBusquedaTest {
    private final ClienteRepository repository = mock(ClienteRepository.class);
    private final ClienteServiceImpl service = new ClienteServiceImpl(repository,
            mock(HistorialCambioRepository.class), mock(UsuarioRepository.class), mock(EjecutorOperacion.class),
            Clock.systemUTC(), new ClienteMapper());

    @Test
    void normalizaEspaciosSinPerderCerosYConservaPaginaYOrden() {
        var entity = Cliente.builder().id(7).nombre("MARIA").documento("00012345").activo(false).build();
        when(repository.buscar(eq("MAR"), eq("00012345"), any(Pageable.class))).thenReturn(List.of(entity));
        var result = service.listar(2, 10, "  MAR\u2003", " 00012345 ");
        assertEquals(7, result.getFirst().id());
        assertFalse(result.getFirst().activo());
        var page = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).buscar(eq("MAR"), eq("00012345"), page.capture());
        assertEquals(2, page.getValue().getPageNumber());
        assertEquals(10, page.getValue().getPageSize());
        assertEquals(Sort.by("id"), page.getValue().getSort());
        verify(repository, never()).findAll(any(Pageable.class));
    }

    @Test
    void filtrosAusentesOVaciosUsanElListadoAnterior() {
        var entity = Cliente.builder().id(9).nombre("Cliente").build();
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(entity)));
        assertEquals(service.listar(0, 50, null, null), service.listar(0, 50, " \u2003", ""));
        assertEquals(9, service.listar(0, 50, "", "  ").getFirst().id());
        verify(repository, never()).buscar(any(), any(), any(Pageable.class));
    }

    @Test
    void documentoEsTextoSinLongitudObligatoriaNiConversionNumerica() {
        when(repository.buscar(isNull(), eq("00ABC-7"), any(Pageable.class))).thenReturn(List.of());
        assertTrue(service.listar(0, 100, " ", " 00ABC-7 ").isEmpty());
        verify(repository).buscar(isNull(), eq("00ABC-7"), any(Pageable.class));
    }

    @Test
    void paginacionInvalidaConFiltrosConservaElError400SinConsultar() {
        for (int[] page : new int[][] {{-1, 50}, {0, 0}, {0, 101}}) {
            var error = assertThrows(ResponseStatusException.class,
                    () -> service.listar(page[0], page[1], "MAR", "00012345"));
            assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        }
        verifyNoInteractions(repository);
    }
}
