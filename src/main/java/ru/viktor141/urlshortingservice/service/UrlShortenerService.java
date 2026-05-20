package ru.viktor141.urlshortingservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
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
import java.time.LocalDateTime;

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

    @Transactional
    public UrlResponse createShortUrl(CreateUrlRequest request) {
        String shortCode = resolveShortCode(request.getAlias());

        LocalDateTime expiresAt = request.getTtlSeconds() != null
            ? LocalDateTime.now().plusSeconds(request.getTtlSeconds())
            : null;

        UrlMapping mapping = UrlMapping.builder()
            .shortCode(shortCode)
            .originalUrl(request.getUrl())
            .createdAt(LocalDateTime.now())
            .expiresAt(expiresAt)
            .build();

        repository.save(mapping);
        return toResponse(mapping);
    }

    @Transactional(readOnly = true)
    public String resolveOriginalUrl(String shortCode) {
        UrlMapping mapping = repository.findByShortCode(shortCode)
            .orElseThrow(() -> new UrlNotFoundException(shortCode));

        if (mapping.isExpired()) {
            throw new UrlExpiredException(shortCode);
        }
        return mapping.getOriginalUrl();
    }

    @Transactional(readOnly = true)
    public UrlResponse getInfo(String shortCode) {
        UrlMapping mapping = repository.findByShortCode(shortCode)
            .orElseThrow(() -> new UrlNotFoundException(shortCode));
        return toResponse(mapping);
    }

    private String resolveShortCode(String alias) {
        if (alias != null && !alias.isBlank()) {
            if (repository.existsByShortCode(alias)) {
                throw new AliasAlreadyExistsException(alias);
            }
            return alias;
        }
        return generateUniqueCode();
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_COLLISION_RETRIES; attempt++) {
            String code = generateCode();
            if (!repository.existsByShortCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Could not generate a unique short code after " + MAX_COLLISION_RETRIES + " attempts");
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
