package com.eyeofhealth.backend.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTCreationException;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.eyeofhealth.backend.model.Usuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
public class TokenService {

    private static final String EMISSOR = "API Eye of Health";

    private final Algorithm algoritmo;
    private final long expiracaoHoras;

    // Sem valor padrão: se o segredo não for definido, o sistema não sobe.
    public TokenService(@Value("${api.security.token.secret}") String secret,
                        @Value("${api.security.token.expiracao-horas:2}") long expiracaoHoras) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException(
                    "O segredo do JWT (variável JWT_SECRET) deve ter pelo menos 32 caracteres.");
        }
        this.algoritmo = Algorithm.HMAC256(secret);
        this.expiracaoHoras = expiracaoHoras;
    }

    public String gerarToken(Usuario usuario) {
        try {
            return JWT.create()
                    .withIssuer(EMISSOR)
                    .withSubject(usuario.getLogin())
                    // Instant não depende de fuso horário (o código antigo fixava -03:00)
                    .withExpiresAt(Instant.now().plus(Duration.ofHours(expiracaoHoras)))
                    .sign(algoritmo);
        } catch (JWTCreationException e) {
            throw new IllegalStateException("Erro ao gerar token JWT", e);
        }
    }

    /** Devolve o login do token, ou vazio se o token for inválido, adulterado ou expirado. Nunca lança exceção. */
    public Optional<String> validar(String token) {
        try {
            return Optional.ofNullable(
                    JWT.require(algoritmo).withIssuer(EMISSOR).build().verify(token).getSubject());
        } catch (JWTVerificationException e) {
            return Optional.empty();
        }
    }
}
