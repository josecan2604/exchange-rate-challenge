package com.pichincha.support.service;

import com.pichincha.support.dto.ExchangeOperationRequest;
import com.pichincha.support.dto.ExchangeOperationResponse;
import com.pichincha.support.model.AuditAction;
import com.pichincha.support.model.ExchangeOperation;
import com.pichincha.support.repository.ExchangeOperationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class ExchangeOperationService {

    private static final Logger log = LoggerFactory.getLogger(ExchangeOperationService.class);

    private final ExchangeOperationRepository repository;
    private final AuditService auditService;

    public ExchangeOperationService(ExchangeOperationRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    /** Caso de uso: registrar la operación de cambio (+ traza de auditoría en la misma transacción). */
    @Transactional
    public Mono<ExchangeOperationResponse> register(ExchangeOperationRequest request, String user) {
        ExchangeOperation entity = new ExchangeOperation();
        entity.setUserId(request.userId());
        entity.setUserName(request.userName());
        entity.setAmount(request.amount());
        entity.setFromCurrency(request.fromCurrency().trim().toUpperCase(Locale.ROOT));
        entity.setToCurrency(request.toCurrency().trim().toUpperCase(Locale.ROOT));
        entity.setExchangeRate(request.exchangeRate());
        entity.setConvertedAmount(request.convertedAmount());
        entity.setProcessDate(LocalDateTime.now());
        entity.setCreatedBy(user);

        return repository.save(entity)
                .flatMap(saved -> auditService.record(AuditService.ENTITY_EXCHANGE_OPERATION, saved.getId(),
                                AuditAction.EXCHANGE_PERFORMED, user,
                                "usuario=" + saved.getUserName() + " (" + saved.getUserId() + ") "
                                        + saved.getAmount() + " " + saved.getFromCurrency() + " -> "
                                        + saved.getConvertedAmount() + " " + saved.getToCurrency()
                                        + " rate=" + saved.getExchangeRate())
                        .thenReturn(saved))
                .doOnNext(saved -> log.info("Operación de cambio registrada id={} usuario={} solicitadaPor={}",
                        saved.getId(), saved.getUserName(), user))
                .map(ExchangeOperationResponse::from);
    }
}
