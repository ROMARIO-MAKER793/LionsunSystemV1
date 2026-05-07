package com.lionsun.entity;

import java.time.LocalDateTime;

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
	
	
	protected LocalDateTime fechaCreacion;
	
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
