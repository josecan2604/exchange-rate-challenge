package com.pichincha.experience.service;

import com.pichincha.experience.dto.AuthRequest;
import com.pichincha.experience.dto.RegisterResponse;
import com.pichincha.experience.dto.TokenResponse;
import com.pichincha.experience.exception.ApiException;
import com.pichincha.experience.repository.InMemoryUserRepository;
import com.pichincha.experience.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final InMemoryUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(InMemoryUserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public Mono<RegisterResponse> register(AuthRequest request) {
        String username = request.username().trim();
        // BCrypt consume CPU: se ejecuta fuera del event loop
        return Mono.fromCallable(() -> passwordEncoder.encode(request.password()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(hash -> userRepository.saveIfAbsent(username, hash))
                .flatMap(saved -> saved
                        ? Mono.just(new RegisterResponse(username, "Usuario registrado correctamente"))
                        : Mono.<RegisterResponse>error(ApiException.userAlreadyExists(username)))
                .doOnNext(response -> log.info("Usuario registrado: {}", username));
    }

    public Mono<TokenResponse> token(AuthRequest request) {
        String username = request.username().trim();
        return userRepository.findPasswordHash(username)
                .switchIfEmpty(Mono.error(ApiException.invalidCredentials()))
                .flatMap(hash -> Mono.fromCallable(() -> passwordEncoder.matches(request.password(), hash))
                        .subscribeOn(Schedulers.boundedElastic()))
                .flatMap(matches -> matches
                        ? Mono.just(jwtService.generate(username))
                        : Mono.<TokenResponse>error(ApiException.invalidCredentials()))
                .doOnNext(response -> log.info("Token emitido para: {}", username));
    }
}
