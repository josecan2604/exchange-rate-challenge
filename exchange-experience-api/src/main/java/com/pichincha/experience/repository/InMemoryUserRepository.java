package com.pichincha.experience.repository;

import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Usuarios de la API guardados en memoria (username -> hash BCrypt).
 * La API de Experiencia no accede a base de datos; los usuarios se pierden al reiniciar, igual que H2 en memoria.
 */
@Repository
public class InMemoryUserRepository {

    private final Map<String, String> passwordHashes = new ConcurrentHashMap<>();

    /** Guarda el usuario solo si no existe. Devuelve true si lo guardó. */
    public Mono<Boolean> saveIfAbsent(String username, String passwordHash) {
        return Mono.fromSupplier(() -> passwordHashes.putIfAbsent(username, passwordHash) == null);
    }

    public Mono<String> findPasswordHash(String username) {
        return Mono.justOrEmpty(passwordHashes.get(username));
    }
}
