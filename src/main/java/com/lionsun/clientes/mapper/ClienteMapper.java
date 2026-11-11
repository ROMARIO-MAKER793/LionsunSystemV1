package com.lionsun.clientes.mapper;

import com.lionsun.clientes.dto.ClienteResponse;
import com.lionsun.clientes.entity.Cliente;
import org.springframework.stereotype.Component;

@Component
public class ClienteMapper {
    public ClienteResponse toResponse(Cliente customer) {
        return new ClienteResponse(customer.getId(), customer.getNombre(), customer.getDocumento(), customer.getTelefono(),
                customer.getDireccion(), customer.getActivo(), customer.getVersion(),
                customer.getCreadoEn(), customer.getActualizadoEn());
    }
}
