package com.pichincha.experience.client;

import com.pichincha.experience.client.dto.SupportOperationRequest;
import com.pichincha.experience.client.dto.SupportOperationResponse;
import com.pichincha.experience.client.dto.SupportRateResponse;
import com.pichincha.experience.config.ClientsProperties;
import com.pichincha.experience.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Cliente de la API de Soporte (la única que accede a la base de datos).
 */
@Component
public class SupportClient {

    public static final String USER_HEADER = "X-User";

    private static final Logger log = LoggerFactory.getLogger(SupportClient.class);
    private static final String SERVICE = "API de Soporte";

    private final WebClient webClient;
    private final Duration timeout;

    public SupportClient(@Qualifier("supportWebClient") WebClient webClient, ClientsProperties properties) {
        this.webClient = webClient;
        this.timeout = properties.support().timeout();
    }

    public Mono<SupportRateResponse> findRate(String from, String to) {
        return webClient.get()
                .uri(uri -> uri.path("/exchange-rates").queryParam("from", from).queryParam("to", to).build())
                .retrieve()
                .onStatus(status -> status.value() == HttpStatus.NOT_FOUND.value(),
                        response -> Mono.error(ApiException.rateNotFound(from, to)))
                .onStatus(HttpStatusCode::isError,
                        response -> Mono.error(ApiException.externalServiceUnavailable(SERVICE)))
                .bodyToMono(SupportRateResponse.class)
                .timeout(timeout)
                .onErrorMap(error -> !(error instanceof ApiException), this::unavailable);
    }

    public Mono<SupportOperationResponse> saveOperation(SupportOperationRequest request, String requestedBy) {
        return webClient.post()
                .uri("/exchange-operations")
                .header(USER_HEADER, requestedBy)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .onStatus(HttpStatusCode::isError,
                        response -> Mono.error(ApiException.externalServiceUnavailable(SERVICE)))
                .bodyToMono(SupportOperationResponse.class)
                .timeout(timeout)
                .onErrorMap(error -> !(error instanceof ApiException), this::unavailable);
    }

    private ApiException unavailable(Throwable error) {
        log.error("Error llamando a la API de Soporte: {}", error.toString());
        return ApiException.externalServiceUnavailable(SERVICE);
    }
}
