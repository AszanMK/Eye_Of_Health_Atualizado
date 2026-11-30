package com.eyeofhealth.backend.repository;

import com.eyeofhealth.backend.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // Optional evita o NullPointerException quando o usuário não existe mais
    Optional<Usuario> findByLogin(String login);
}
