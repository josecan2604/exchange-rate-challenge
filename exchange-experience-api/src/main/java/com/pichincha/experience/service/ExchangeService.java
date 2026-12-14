package com.pichincha.experience.service;

import com.pichincha.experience.client.GoRestClient;
import com.pichincha.experience.client.SupportClient;
import com.pichincha.experience.client.dto.SupportOperationRequest;
import com.pichincha.experience.dto.ExchangeRequest;
import com.pichincha.experience.dto.ExchangeResponse;
import com.pichincha.experience.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

@Service
public class ExchangeService {

    private static final Logger log = LoggerFactory.getLogger(ExchangeService.class);

    private final GoRestClient goRestClient;
    private final SupportClient supportClient;

    public ExchangeService(GoRestClient goRestClient, SupportClient supportClient) {
        this.goRestClient = goRestClient;
        this.supportClient = supportClient;
    }

    /**
     * 1. Valida el usuario en GoREST y obtiene la tasa en Soporte (en paralelo).
     * 2. Calcula el monto convertido.
     * 3. Registra la operación en Soporte con el usuario autenticado (auditoría).
     */
    public Mono<ExchangeResponse> exchange(ExchangeRequest request, String requestedBy) {
        String from = request.fromCurrency().trim().toUpperCase(Locale.ROOT);
        String to = request.toCurrency().trim().toUpperCase(Locale.ROOT);
        if (from.equals(to)) {
            return Mono.error(ApiException.sameCurrency());
        }

        return Mono.zip(goRestClient.findUser(request.userId()), supportClient.findRate(from, to))
                .flatMap(tuple -> {
                    var user = tuple.getT1();
                    BigDecimal rate = tuple.getT2().rate();
                    BigDecimal converted = request.amount().multiply(rate).setScale(2, RoundingMode.HALF_UP);

                    SupportOperationRequest operation = new SupportOperationRequest(
                            user.id(), user.name(), request.amount(), from, to, rate, converted);
                    return supportClient.saveOperation(operation, requestedBy);
                })
                .doOnNext(saved -> log.info("Tipo de cambio realizado id={} {} {} -> {} {} solicitadoPor={}",
                        saved.id(), saved.amount(), from, saved.convertedAmount(), to, requestedBy))
                .map(ExchangeResponse::from);
    }
}
