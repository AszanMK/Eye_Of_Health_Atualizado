package com.eyeofhealth.backend;

import com.eyeofhealth.backend.model.Usuario;
import com.eyeofhealth.backend.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }

    /** Cria o usuário de teste apenas no perfil "dev" e só se a tabela de usuários estiver vazia. */
    @Bean
    @Profile("dev")
    public CommandLineRunner criarUsuarioTeste(UsuarioRepository usuarioRepository,
                                               PasswordEncoder passwordEncoder,
                                               @Value("${app.seed.login}") String login,
                                               @Value("${app.seed.senha}") String senha) {
        return args -> {
            if (usuarioRepository.count() == 0) {
                Usuario usuario = new Usuario();
                usuario.setLogin(login);
                usuario.setSenha(passwordEncoder.encode(senha));
                usuarioRepository.save(usuario);
                System.out.println("Usuário de teste criado (perfil dev): " + login);
            }
        };
    }
}
