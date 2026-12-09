package com.asociacion.finanzas.repository;

import com.asociacion.finanzas.model.Miembro;
import com.asociacion.finanzas.model.TipoMembresia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MiembroRepository extends JpaRepository<Miembro, Long> {

    Optional<Miembro> findByUsername(String username);

    List<Miembro> findByAsociacionIdOrderByNombreAsc(Long asociacionId);

    long countByAsociacionIdAndTipoMembresia(Long asociacionId, TipoMembresia tipoMembresia);
}
