package com.eyeofhealth.backend.repository;

import com.eyeofhealth.backend.model.Analise;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnaliseRepository extends JpaRepository<Analise, Long> {

    // "PacienteId" = paciente.id (a entity agora tem @ManyToOne para Paciente)
    List<Analise> findByPacienteIdOrderByCriadoEmDesc(Long pacienteId);
}
