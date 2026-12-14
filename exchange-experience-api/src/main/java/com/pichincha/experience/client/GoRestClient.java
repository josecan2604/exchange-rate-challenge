package com.pichincha.experience.client;

import com.pichincha.experience.client.dto.GoRestUser;
import com.pichincha.experience.config.ClientsProperties;
import com.pichincha.experience.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Cliente del servicio externo GoREST: valida que el usuario exista y obtiene su nombre.
 */
@Component
public class GoRestClient {

    private static final Logger log = LoggerFactory.getLogger(GoRestClient.class);
    private static final String SERVICE = "GoREST";

    private final WebClient webClient;
    private final Duration timeout;

    public GoRestClient(@Qualifier("goRestWebClient") WebClient webClient, ClientsProperties properties) {
        this.webClient = webClient;
        this.timeout = properties.gorest().timeout();
    }

    public Mono<GoRestUser> findUser(Long userId) {
        return webClient.get()
                .uri("/public/v2/users/{id}", userId)
                .retrieve()
                .onStatus(status -> status.value() == HttpStatus.NOT_FOUND.value(),
                        response -> Mono.error(ApiException.userNotFound(userId)))
                .onStatus(HttpStatusCode::isError,
                        response -> Mono.error(ApiException.externalServiceUnavailable(SERVICE)))
                .bodyToMono(GoRestUser.class)
                .timeout(timeout)
                .doOnNext(user -> log.info("Usuario {} validado en GoREST: {}", userId, user.name()))
                .onErrorMap(error -> !(error instanceof ApiException), error -> {
                    log.error("Error consultando GoREST para el usuario {}: {}", userId, error.toString());
                    return ApiException.externalServiceUnavailable(SERVICE);
                });
    }
}
