package com.asociacion.finanzas.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "asociaciones", schema = "finanzas_asoc")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Asociacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(name = "codigo_acceso", nullable = false, unique = true, length = 50)
    private String codigoAcceso;

    @Column(length = 20)
    private String rfc;

    @Column(name = "fecha_creacion", updatable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();
}
