package com.lionsun.compartido.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;
import lombok.Setter;


@MappedSuperclass
@Getter
@Setter
public abstract class BaseEntity {
	
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Integer id;
	
	@Column(name = "fecha_creacion", nullable = false, updatable = false)
    protected LocalDateTime fechaCreacion;

    @Column(name = "fecha_actualizacion")
    protected LocalDateTime fechaActualizacion;

	
	@PrePersist
	protected void onCreate() {
		
		this.fechaCreacion = LocalDateTime.now();
	}
	
	@PreUpdate
	protected void onUpdate() {
 
		this.fechaActualizacion = LocalDateTime.now();
	}
	
		
}
