package ru.viktor141.urlshortingservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.viktor141.urlshortingservice.dto.CreateUrlRequest;
import ru.viktor141.urlshortingservice.dto.UrlResponse;
import ru.viktor141.urlshortingservice.entity.UrlMapping;
import ru.viktor141.urlshortingservice.exception.AliasAlreadyExistsException;
import ru.viktor141.urlshortingservice.exception.UrlExpiredException;
import ru.viktor141.urlshortingservice.exception.UrlNotFoundException;
import ru.viktor141.urlshortingservice.repository.UrlMappingRepository;

import java.security.SecureRandom;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
public class UrlShortenerService {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int CODE_LENGTH = 6;
    private static final int MAX_COLLISION_RETRIES = 10;

    private final UrlMappingRepository repository;
    private final SecureRandom random = new SecureRandom();

    @Value("${app.base-url}")
    private String baseUrl;

    public UrlResponse createShortUrl(CreateUrlRequest request) throws AliasAlreadyExistsException {
        OffsetDateTime expiresAt = request.getTtlSeconds() != null
            ? OffsetDateTime.now().plusSeconds(request.getTtlSeconds())
            : null;

        String alias = request.getAlias();
        if (alias != null && !alias.isBlank()) {
            UrlMapping mapping = trySave(alias, request.getUrl(), expiresAt);
            if (mapping == null) {
                throw new AliasAlreadyExistsException(alias);
            }
            return toResponse(mapping);
        }

        for (int attempt = 0; attempt < MAX_COLLISION_RETRIES; attempt++) {
            UrlMapping mapping = trySave(generateCode(), request.getUrl(), expiresAt);
            if (mapping != null) {
                return toResponse(mapping);
            }
        }
        throw new IllegalStateException("Could not generate a unique short code after " + MAX_COLLISION_RETRIES + " attempts");
    }

    @Transactional(readOnly = true)
    public String resolveOriginalUrl(String shortCode) throws UrlNotFoundException, UrlExpiredException {
        UrlMapping mapping = repository.findByShortCode(shortCode)
            .orElseThrow(() -> new UrlNotFoundException(shortCode));

        if (mapping.isExpired()) {
            throw new UrlExpiredException(shortCode);
        }
        return mapping.getOriginalUrl();
    }

    @Transactional(readOnly = true)
    public UrlResponse getInfo(String shortCode) throws UrlNotFoundException {
        UrlMapping mapping = repository.findByShortCode(shortCode)
            .orElseThrow(() -> new UrlNotFoundException(shortCode));
        return toResponse(mapping);
    }

    // Relies on the DB unique constraint instead of an exists-check to avoid a check-then-act race; returns null on collision.
    private UrlMapping trySave(String shortCode, String originalUrl, OffsetDateTime expiresAt) {
        UrlMapping mapping = UrlMapping.builder()
            .shortCode(shortCode)
            .originalUrl(originalUrl)
            .createdAt(OffsetDateTime.now())
            .expiresAt(expiresAt)
            .build();
        try {
            repository.save(mapping);
            return mapping;
        } catch (DataIntegrityViolationException e) {
            return null;
        }
    }

    private String generateCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    private UrlResponse toResponse(UrlMapping mapping) {
        return UrlResponse.builder()
            .shortCode(mapping.getShortCode())
            .shortUrl(baseUrl + "/" + mapping.getShortCode())
            .originalUrl(mapping.getOriginalUrl())
            .createdAt(mapping.getCreatedAt())
            .expiresAt(mapping.getExpiresAt())
            .build();
    }
}
