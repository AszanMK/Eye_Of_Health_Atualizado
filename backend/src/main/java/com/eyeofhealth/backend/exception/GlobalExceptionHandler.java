package com.eyeofhealth.backend.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

import java.util.stream.Collectors;

/** Converte exceções em respostas JSON {"erro": "..."} com o status HTTP correto. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ApiErro(String erro) {}

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiErro> autenticacao(AuthenticationException e) {
        return resposta(HttpStatus.UNAUTHORIZED, "E-mail ou senha incorretos.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErro> acessoNegado(AccessDeniedException e) {
        return resposta(HttpStatus.FORBIDDEN, "Acesso negado.");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErro> validacao(MethodArgumentNotValidException e) {
        String detalhes = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getDefaultMessage())
                .distinct()
                .collect(Collectors.joining("; "));
        return resposta(HttpStatus.BAD_REQUEST, detalhes.isBlank() ? "Dados inválidos." : detalhes);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErro> corpoIlegivel(HttpMessageNotReadableException e) {
        return resposta(HttpStatus.BAD_REQUEST, "Corpo da requisição inválido.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErro> arquivoGrande(MaxUploadSizeExceededException e) {
        return resposta(HttpStatusCode.valueOf(413), "A imagem é maior que o limite de 10 MB.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErro> integridade(DataIntegrityViolationException e) {
        log.warn("Violação de integridade: {}", e.getMostSpecificCause().getMessage());
        return resposta(HttpStatus.CONFLICT, "Já existe um registro com esses dados (CPF duplicado?).");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErro> status(ResponseStatusException e) {
        return resposta(e.getStatusCode(), e.getReason() != null ? e.getReason() : "Erro na requisição.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErro> generico(Exception e) {
        // Erros padrão do Spring (rota inexistente, método não permitido etc.) mantêm o status deles.
        if (e instanceof ErrorResponse er) {
            String detalhe = er.getBody().getDetail();
            return resposta(er.getStatusCode(), detalhe != null ? detalhe : "Erro na requisição.");
        }
        log.error("Erro inesperado", e);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno no servidor.");
    }

    private ResponseEntity<ApiErro> resposta(HttpStatusCode status, String mensagem) {
        return ResponseEntity.status(status).body(new ApiErro(mensagem));
    }
}
