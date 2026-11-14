package com.lionsun.cobranzas.entity;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.identidad.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Nationalized;
@Entity @Table(name="cobranza",schema="dbo") @Immutable @Getter @Setter @NoArgsConstructor
public class Cobranza {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="cliente_id",nullable=false,updatable=false) private Cliente cliente;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="vendedor_id",nullable=false,updatable=false) private Usuario vendedor;
 @Column(name="operacion_id",nullable=false,updatable=false) private Integer operacionId;
 @Nationalized @Column(length=1000,updatable=false) private String observaciones;
}