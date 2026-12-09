package com.asociacion.finanzas.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "miembros", schema = "finanzas_asoc")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Miembro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(unique = true, length = 50)
    private String username;

    @Column(length = 150)
    private String password;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "role_id", nullable = false)
    private Rol role;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_membresia", length = 30, nullable = false)
    private TipoMembresia tipoMembresia;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "asociacion_id", nullable = false)
    private Asociacion asociacion;

    @Column(name = "is_administrador")
    private Boolean administrador = false;

    @Column(nullable = false)
    private Boolean activo = true;
}
