package com.eyeofhealth.backend.controller;

import com.eyeofhealth.backend.model.Usuario;
import com.eyeofhealth.backend.security.TokenService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AutenticacaoController {

    private final AuthenticationManager manager;
    private final TokenService tokenService;

    public AutenticacaoController(AuthenticationManager manager, TokenService tokenService) {
        this.manager = manager;
        this.tokenService = tokenService;
    }

    // Senha errada gera BadCredentialsException, convertida em 401 pelo GlobalExceptionHandler.
    @PostMapping("/login")
    public ResponseEntity<DadosTokenJWT> efetuarLogin(@RequestBody @Valid DadosAutenticacao dados) {
        var autenticacao = manager.authenticate(
                new UsernamePasswordAuthenticationToken(dados.login(), dados.senha()));
        String token = tokenService.gerarToken((Usuario) autenticacao.getPrincipal());
        return ResponseEntity.ok(new DadosTokenJWT(token));
    }

    public record DadosAutenticacao(@NotBlank(message = "Informe o e-mail.") String login,
                                    @NotBlank(message = "Informe a senha.") String senha) {}

    public record DadosTokenJWT(String token) {}
}
