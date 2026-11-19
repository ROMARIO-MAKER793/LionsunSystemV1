package com.lionsun.guias.entity;
import com.lionsun.clientes.entity.Cliente;
import com.lionsun.identidad.entity.Usuario;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.*;
import org.hibernate.annotations.Nationalized;
@Entity @Table(name="venta", schema="dbo") @Getter @Setter @NoArgsConstructor
public class Venta {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
 @Column(name="numero_guia",nullable=false,length=6,updatable=false) private String numeroGuia;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="cliente_id",nullable=false) private Cliente cliente;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="vendedor_id") private Usuario vendedor;
 @Column(name="fecha_entrega",nullable=false) private LocalDate fechaEntrega;
 @Column(name="cantidad_docenas") private Integer cantidadDocenas;
 @Nationalized @Column(length=1000) private String observaciones;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=12,updatable=false) private OrigenVenta origen;
 @Column(name="operacion_alta_id",nullable=false,updatable=false) private Integer operacionAltaId;
 @Version @Column(nullable=false) private Long version;
 @Column(name="operacion_anulacion_id") private Integer operacionAnulacionId;
}
