package com.pichincha.support.service;

import com.pichincha.support.dto.ExchangeRateRequest;
import com.pichincha.support.dto.ExchangeRateResponse;
import com.pichincha.support.exception.ConflictException;
import com.pichincha.support.exception.NotFoundException;
import com.pichincha.support.model.AuditAction;
import com.pichincha.support.model.ExchangeRate;
import com.pichincha.support.repository.ExchangeRateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class ExchangeRateService {

    private static final Logger log = LoggerFactory.getLogger(ExchangeRateService.class);

    private final ExchangeRateRepository repository;
    private final AuditService auditService;

    public ExchangeRateService(ExchangeRateRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    /** Caso de uso: registrar tipo de cambio (+ traza de auditoría en la misma transacción). */
    @Transactional
    public Mono<ExchangeRateResponse> create(ExchangeRateRequest request, String user) {
        String from = normalize(request.fromCurrency());
        String to = normalize(request.toCurrency());

        return repository.findByFromCurrencyAndToCurrency(from, to)
                .flatMap(existing -> Mono.<ExchangeRate>error(new ConflictException("RATE_ALREADY_EXISTS",
                        "Ya existe un tipo de cambio para " + from + " -> " + to + " (id " + existing.getId() + ")")))
                .switchIfEmpty(Mono.defer(() -> {
                    ExchangeRate entity = new ExchangeRate();
                    entity.setFromCurrency(from);
                    entity.setToCurrency(to);
                    entity.setRate(request.rate());
                    entity.setCreatedBy(user);
                    entity.setCreatedAt(LocalDateTime.now());
                    return repository.save(entity);
                }))
                .flatMap(saved -> auditService.record(AuditService.ENTITY_EXCHANGE_RATE, saved.getId(),
                                AuditAction.RATE_CREATED, user,
                                from + "->" + to + " rate=" + saved.getRate())
                        .thenReturn(saved))
                .doOnNext(saved -> log.info("Tipo de cambio registrado id={} {}->{} por={}", saved.getId(), from, to, user))
                .map(ExchangeRateResponse::from);
    }

    /** Caso de uso: actualizar tipo de cambio (+ traza con el valor anterior y el nuevo). */
    @Transactional
    public Mono<ExchangeRateResponse> update(Long id, ExchangeRateRequest request, String user) {
        return repository.findById(id)
                .switchIfEmpty(Mono.error(new NotFoundException("RATE_NOT_FOUND",
                        "No existe el tipo de cambio con id " + id)))
                .flatMap(entity -> {
                    String before = describe(entity);
                    entity.setFromCurrency(normalize(request.fromCurrency()));
                    entity.setToCurrency(normalize(request.toCurrency()));
                    entity.setRate(request.rate());
                    entity.setUpdatedBy(user);
                    entity.setUpdatedAt(LocalDateTime.now());
                    return repository.save(entity)
                            .flatMap(saved -> auditService.record(AuditService.ENTITY_EXCHANGE_RATE, saved.getId(),
                                            AuditAction.RATE_UPDATED, user,
                                            "antes: " + before + " | después: " + describe(saved))
                                    .thenReturn(saved));
                })
                .doOnNext(saved -> log.info("Tipo de cambio actualizado id={} por={}", saved.getId(), user))
                .map(ExchangeRateResponse::from);
    }

    /** Caso de uso: buscar tipo de cambio (lectura, no genera auditoría). */
    public Mono<ExchangeRateResponse> find(String fromCurrency, String toCurrency) {
        String from = normalize(fromCurrency);
        String to = normalize(toCurrency);
        return repository.findByFromCurrencyAndToCurrency(from, to)
                .switchIfEmpty(Mono.error(new NotFoundException("RATE_NOT_FOUND",
                        "No existe tipo de cambio para " + from + " -> " + to)))
                .map(ExchangeRateResponse::from);
    }

    private static String describe(ExchangeRate rate) {
        return rate.getFromCurrency() + "->" + rate.getToCurrency() + " rate=" + rate.getRate();
    }

    private static String normalize(String currency) {
        return currency.trim().toUpperCase(Locale.ROOT);
    }
}
