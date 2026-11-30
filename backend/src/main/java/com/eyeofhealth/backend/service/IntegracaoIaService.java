package com.eyeofhealth.backend.service;

import com.eyeofhealth.backend.dto.PythonAiResponseDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

/** Conversa com a API Python. URL, chave e tempo limite vêm do application.properties. */
@Service
public class IntegracaoIaService {

    private static final Logger log = LoggerFactory.getLogger(IntegracaoIaService.class);

    private final RestClient client;
    private final String apiKey;

    public IntegracaoIaService(@Value("${ia.api.url}") String url,
                               @Value("${ia.api.key:}") String apiKey,
                               @Value("${ia.api.timeout-segundos:90}") int timeoutSegundos) {
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(Duration.ofSeconds(timeoutSegundos));
        this.client = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
        this.apiKey = apiKey;
    }

    /** Classifica a imagem, gera o Grad-CAM e tenta medir a lesão. */
    public PythonAiResponseDTO diagnosticar(byte[] imagem, String nomeArquivo) {
        return chamar("/diagnosticar", corpo(imagem, nomeArquivo, null));
    }

    /** Mede de novo a lesão dentro da caixa [x0, y0, x1, y1] (valores de 0 a 1) marcada pelo enfermeiro. */
    public PythonAiResponseDTO medir(byte[] imagem, String nomeArquivo, List<Double> caixa) {
        return chamar("/medir", corpo(imagem, nomeArquivo, caixa));
    }

    private MultiValueMap<String, Object> corpo(byte[] imagem, String nomeArquivo, List<Double> caixa) {
        MultiValueMap<String, Object> corpo = new LinkedMultiValueMap<>();
        corpo.add("file", new ByteArrayResource(imagem) {
            @Override
            public String getFilename() {
                return nomeArquivo;
            }
        });
        if (caixa != null) {
            corpo.add("caixa", caixa.stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        return corpo;
    }

    private PythonAiResponseDTO chamar(String caminho, MultiValueMap<String, Object> corpo) {
        try {
            RestClient.RequestBodySpec requisicao = client.post()
                    .uri(caminho)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .header("Bypass-Tunnel-Reminder", "true"); // necessário só se a IA estiver atrás do LocalTunnel
            if (!apiKey.isBlank()) {
                requisicao = requisicao.header("X-API-Key", apiKey);
            }
            PythonAiResponseDTO resposta = requisicao.body(corpo).retrieve().body(PythonAiResponseDTO.class);
            if (resposta == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "O motor de IA devolveu uma resposta vazia.");
            }
            return resposta;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("IA respondeu {}: {}", status, e.getResponseBodyAsString());
            if (status == 400 || status == 413 || status == 422) {
                throw new ResponseStatusException(HttpStatusCode.valueOf(422),
                        "A IA não conseguiu processar a imagem. Use uma foto JPEG ou PNG nítida.");
            }
            if (status == 401 || status == 403) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "O motor de IA recusou a chave de acesso (confira ia.api.key / IA_API_KEY).");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "O motor de IA retornou um erro (" + status + ").");
        } catch (ResourceAccessException e) {
            log.warn("Motor de IA inacessível: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Motor de IA indisponível. Verifique se a API Python está no ar (ia.api.url).");
        }
    }
}
