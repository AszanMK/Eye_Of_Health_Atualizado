package com.eyeofhealth.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.UUID;

/** Guarda e lê as imagens em disco. O nome do arquivo é sempre gerado aqui (nunca vem do usuário). */
@Service
public class ArmazenamentoService {

    private final Path pasta;

    public ArmazenamentoService(@Value("${app.uploads.dir:uploads}") String diretorio) throws IOException {
        this.pasta = Paths.get(diretorio).toAbsolutePath().normalize();
        Files.createDirectories(pasta);
    }

    public String salvarBytes(byte[] dados, String extensao) {
        String nome = UUID.randomUUID() + "." + extensao;
        try {
            Files.write(pasta.resolve(nome), dados);
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao gravar a imagem em disco", e);
        }
        return nome;
    }

    /** Aceita "data:image/jpeg;base64,AAAA..." ou só o base64. */
    public String salvarDataUri(String dataUri) {
        int virgula = dataUri.indexOf(',');
        String base64 = virgula >= 0 ? dataUri.substring(virgula + 1) : dataUri;
        byte[] dados;
        try {
            dados = Base64.getMimeDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "A IA devolveu uma imagem inválida.");
        }
        String extensao = detectarExtensao(dados);
        if (extensao == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "A IA devolveu uma imagem em formato desconhecido.");
        }
        return salvarBytes(dados, extensao);
    }

    public byte[] ler(String nome) {
        Path arquivo = pasta.resolve(nome).normalize();
        // Garante que o caminho não "escapa" da pasta de uploads
        if (!arquivo.startsWith(pasta) || !Files.isRegularFile(arquivo)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Arquivo não encontrado.");
        }
        try {
            return Files.readAllBytes(arquivo);
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler a imagem do disco", e);
        }
    }

    public void apagar(String nome) {
        try {
            Path arquivo = pasta.resolve(nome).normalize();
            if (arquivo.startsWith(pasta)) {
                Files.deleteIfExists(arquivo);
            }
        } catch (IOException ignorado) {
            // arquivo antigo que não pôde ser apagado não impede o fluxo
        }
    }

    /** Descobre o formato pelos primeiros bytes (e não pelo nome ou Content-Type, que o cliente pode forjar). */
    public static String detectarExtensao(byte[] d) {
        if (d == null) {
            return null;
        }
        if (d.length > 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (d.length > 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') {
            return "png";
        }
        return null;
    }

    public static MediaType tipoPorNome(String nome) {
        return nome.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
    }
}
