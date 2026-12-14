package com.pichincha.support;

import com.pichincha.support.repository.AuditLogRepository;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class SupportApiIntegrationTest {

    @Autowired
    private WebTestClient client;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Test
    void findsSeededRate() {
        client.get().uri("/exchange-rates?from=usd&to=pen")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.fromCurrency").isEqualTo("USD")
                .jsonPath("$.toCurrency").isEqualTo("PEN")
                .jsonPath("$.rate").isEqualTo(3.75);
    }

    @Test
    void returns404WhenRateDoesNotExist() {
        client.get().uri("/exchange-rates?from=JPY&to=PEN")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo("RATE_NOT_FOUND");
    }

    @Test
    void createsAndUpdatesRateWithAudit() {
        Map<?, ?> created = client.post().uri("/exchange-rates")
                .header("X-User", "ana")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("fromCurrency", "GBP", "toCurrency", "PEN", "rate", 4.8))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Map.class)
                .returnResult().getResponseBody();
        long id = ((Number) created.get("id")).longValue();

        client.put().uri("/exchange-rates/{id}", id)
                .header("X-User", "luis")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("fromCurrency", "GBP", "toCurrency", "PEN", "rate", 4.9))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.rate").isEqualTo(4.9)
                .jsonPath("$.createdBy").isEqualTo("ana")
                .jsonPath("$.updatedBy").isEqualTo("luis");

        // La traza conserva ambas acciones (no se pisa como updated_by)
        StepVerifier.create(auditLogRepository.findByEntityAndEntityIdOrderById("EXCHANGE_RATE", id))
                .assertNext(audit -> {
                    assertThat(audit.getAction()).isEqualTo("RATE_CREATED");
                    assertThat(audit.getPerformedBy()).isEqualTo("ana");
                })
                .assertNext(audit -> {
                    assertThat(audit.getAction()).isEqualTo("RATE_UPDATED");
                    assertThat(audit.getPerformedBy()).isEqualTo("luis");
                    assertThat(audit.getDetail()).contains("rate=4.8").contains("rate=4.9");
                })
                .verifyComplete();
    }

    @Test
    void returns404WhenUpdatingUnknownRate() {
        client.put().uri("/exchange-rates/{id}", 99999)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("fromCurrency", "USD", "toCurrency", "PEN", "rate", 3.8))
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void auditLogEndpointReturnsFilteredTraces() {
        Map<?, ?> created = client.post().uri("/exchange-rates")
                .header("X-User", "auditor")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("fromCurrency", "CHF", "toCurrency", "PEN", "rate", 4.2))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Map.class)
                .returnResult().getResponseBody();
        long id = ((Number) created.get("id")).longValue();

        client.get().uri("/audit-logs?entity=exchange_rate&entityId={id}&performedBy=auditor", id)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].action").isEqualTo("RATE_CREATED")
                .jsonPath("$[0].performedBy").isEqualTo("auditor")
                .jsonPath("$[0].detail").isEqualTo("CHF->PEN rate=4.2");

        client.get().uri("/audit-logs?performedBy=nadie")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(0);
    }

    @Test
    void rejectsDuplicatePair() {
        client.post().uri("/exchange-rates")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("fromCurrency", "USD", "toCurrency", "PEN", "rate", 3.8))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo("RATE_ALREADY_EXISTS");
    }

    @Test
    void rejectsInvalidRequest() {
        client.post().uri("/exchange-rates")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("fromCurrency", "DOLAR", "toCurrency", "PEN", "rate", -1))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void registersOperation() {
        Map<?, ?> saved = client.post().uri("/exchange-operations")
                .header("X-User", "jose")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(
                        "userId", 7012345,
                        "userName", "Ravi Sharma",
                        "amount", 100,
                        "fromCurrency", "USD",
                        "toCurrency", "PEN",
                        "exchangeRate", 3.75,
                        "convertedAmount", 375))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Map.class)
                .returnResult().getResponseBody();

        assertThat(saved.get("userName")).isEqualTo("Ravi Sharma");
        assertThat(saved.get("processDate")).isNotNull();
        assertThat(saved.get("createdBy")).isEqualTo("jose");
        long id = ((Number) saved.get("id")).longValue();

        StepVerifier.create(auditLogRepository.findByEntityAndEntityIdOrderById("EXCHANGE_OPERATION", id))
                .assertNext(audit -> {
                    assertThat(audit.getAction()).isEqualTo("EXCHANGE_PERFORMED");
                    assertThat(audit.getPerformedBy()).isEqualTo("jose");
                    assertThat(audit.getPerformedAt()).isNotNull();
                    assertThat(audit.getDetail()).contains("Ravi Sharma");
                })
                .verifyComplete();
    }
}
