package com.asociacion.finanzas.repository;

import com.asociacion.finanzas.model.Asociacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AsociacionRepository extends JpaRepository<Asociacion, Long> {
    Optional<Asociacion> findByCodigoAcceso(String codigoAcceso);
}
