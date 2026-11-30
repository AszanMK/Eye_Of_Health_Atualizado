package com.eyeofhealth.backend.repository;

import com.eyeofhealth.backend.model.Paciente;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PacienteRepository extends JpaRepository<Paciente, Long> {

    boolean existsByCpf(String cpf);

    Page<Paciente> findByNomeContainingIgnoreCaseOrNumeroProntuarioContainingIgnoreCase(
            String nome, String numeroProntuario, Pageable pageable);
}
