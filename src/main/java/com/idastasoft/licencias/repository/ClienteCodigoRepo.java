package com.idastasoft.licencias.repository;

import com.idastasoft.licencias.model.ClienteCodigo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ClienteCodigoRepo extends JpaRepository<ClienteCodigo, Long> {

    List<ClienteCodigo> findByCorreoAndTipoOrderByFechaCreacionDesc(String correo, String tipo);

    List<ClienteCodigo> findByCorreo(String correo);

    long countByCorreoAndTipoAndFechaCreacionAfter(String correo, String tipo, LocalDateTime desde);
}
