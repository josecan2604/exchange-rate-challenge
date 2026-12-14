package com.pichincha.experience.service;

import com.pichincha.experience.client.GoRestClient;
import com.pichincha.experience.client.SupportClient;
import com.pichincha.experience.client.dto.GoRestUser;
import com.pichincha.experience.client.dto.SupportOperationRequest;
import com.pichincha.experience.client.dto.SupportOperationResponse;
import com.pichincha.experience.client.dto.SupportRateResponse;
import com.pichincha.experience.dto.ExchangeRequest;
import com.pichincha.experience.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExchangeServiceTest {

    @Mock
    private GoRestClient goRestClient;
    @Mock
    private SupportClient supportClient;
    @InjectMocks
    private ExchangeService service;

    private final ExchangeRequest request = new ExchangeRequest(10L, new BigDecimal("100.00"), "usd", "pen");

    @Test
    void convertsAndRegistersOperationWithAuditUser() {
        when(goRestClient.findUser(10L)).thenReturn(Mono.just(new GoRestUser(10L, "Ravi Sharma", "r@x.com", "active")));
        when(supportClient.findRate("USD", "PEN")).thenReturn(Mono.just(new SupportRateResponse(1L, "USD", "PEN", new BigDecimal("3.75"))));
        when(supportClient.saveOperation(any(), eq("jose"))).thenAnswer(invocation -> {
            SupportOperationRequest op = invocation.getArgument(0);
            return Mono.just(new SupportOperationResponse(1L, op.userId(), op.userName(), op.amount(), op.fromCurrency(),
                    op.toCurrency(), op.exchangeRate(), op.convertedAmount(), LocalDateTime.now(), "jose"));
        });

        StepVerifier.create(service.exchange(request, "jose"))
                .assertNext(response -> {
                    assertThat(response.userName()).isEqualTo("Ravi Sharma");
                    assertThat(response.convertedAmount()).isEqualByComparingTo("375.00");
                    assertThat(response.requestedBy()).isEqualTo("jose");
                })
                .verifyComplete();

        ArgumentCaptor<SupportOperationRequest> captor = ArgumentCaptor.forClass(SupportOperationRequest.class);
        verify(supportClient).saveOperation(captor.capture(), eq("jose"));
        assertThat(captor.getValue().fromCurrency()).isEqualTo("USD");
        assertThat(captor.getValue().exchangeRate()).isEqualByComparingTo("3.75");
    }

    @Test
    void failsWhenUserDoesNotExist() {
        when(goRestClient.findUser(10L)).thenReturn(Mono.error(ApiException.userNotFound(10L)));
        when(supportClient.findRate("USD", "PEN")).thenReturn(Mono.just(new SupportRateResponse(1L, "USD", "PEN", new BigDecimal("3.75"))));

        StepVerifier.create(service.exchange(request, "jose"))
                .expectErrorSatisfies(error -> assertThat(((ApiException) error).getCode()).isEqualTo("USER_NOT_FOUND"))
                .verify();

        verify(supportClient, never()).saveOperation(any(), any());
    }

    @Test
    void failsWhenRateDoesNotExist() {
        when(goRestClient.findUser(10L)).thenReturn(Mono.just(new GoRestUser(10L, "Ravi Sharma", "r@x.com", "active")));
        when(supportClient.findRate("USD", "PEN")).thenReturn(Mono.error(ApiException.rateNotFound("USD", "PEN")));

        StepVerifier.create(service.exchange(request, "jose"))
                .expectErrorSatisfies(error -> assertThat(((ApiException) error).getCode()).isEqualTo("RATE_NOT_FOUND"))
                .verify();

        verify(supportClient, never()).saveOperation(any(), any());
    }

    @Test
    void rejectsSameCurrency() {
        ExchangeRequest same = new ExchangeRequest(10L, BigDecimal.TEN, "USD", "usd");

        StepVerifier.create(service.exchange(same, "jose"))
                .expectErrorSatisfies(error -> assertThat(((ApiException) error).getCode()).isEqualTo("SAME_CURRENCY"))
                .verify();
    }
}
