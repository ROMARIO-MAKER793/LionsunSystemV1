package com.lionsun.guias.entity;

import com.lionsun.compartido.entity.BaseEntity;

import com.lionsun.clientes.entity.Cliente;

import java.math.BigDecimal;
import com.lionsun.guias.entity.TipoAjuste;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Entity
@Table(name = "Ajuste")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ajuste extends BaseEntity {

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal monto;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private TipoAjuste tipo;

    @Column(name="descripcion",length = 255)
    private String descripcion;
    
    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    /*
    =========================
    RELACIONES
    =========================
    */

    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;
    

    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id")
    private Venta venta;
    

}
