package ru.viktor141.urlshortingservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import ru.viktor141.urlshortingservice.dto.CreateUrlRequest;
import ru.viktor141.urlshortingservice.dto.UrlResponse;
import ru.viktor141.urlshortingservice.entity.UrlMapping;
import ru.viktor141.urlshortingservice.exception.AliasAlreadyExistsException;
import ru.viktor141.urlshortingservice.exception.UrlExpiredException;
import ru.viktor141.urlshortingservice.exception.UrlNotFoundException;
import ru.viktor141.urlshortingservice.repository.UrlMappingRepository;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UrlShortenerServiceTest {

    @Mock
    private UrlMappingRepository repository;

    @InjectMocks
    private UrlShortenerService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "baseUrl", "http://localhost:8080");
    }

    @Test
    void createShortUrl_withoutAlias_generatesCode() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");

        UrlResponse response = service.createShortUrl(req);

        assertThat(response.getOriginalUrl()).isEqualTo("https://example.com");
        assertThat(response.getShortCode()).hasSize(6);
        assertThat(response.getShortUrl()).startsWith("http://localhost:8080/");
        assertThat(response.getExpiresAt()).isNull();
    }

    @Test
    void createShortUrl_withoutAlias_retriesOnCollision() {
        when(repository.save(any()))
            .thenThrow(new DataIntegrityViolationException("duplicate"))
            .thenAnswer(inv -> inv.getArgument(0));

        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");

        UrlResponse response = service.createShortUrl(req);

        assertThat(response.getShortCode()).hasSize(6);
        verify(repository, times(2)).save(any());
    }

    @Test
    void createShortUrl_withAlias_usesAlias() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");
        req.setAlias("my-link");

        UrlResponse response = service.createShortUrl(req);

        assertThat(response.getShortCode()).isEqualTo("my-link");
        assertThat(response.getShortUrl()).isEqualTo("http://localhost:8080/my-link");
    }

    @Test
    void createShortUrl_withAlias_throwsWhenAliasAlreadyExists() {
        when(repository.save(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");
        req.setAlias("taken");

        assertThatThrownBy(() -> service.createShortUrl(req))
            .isInstanceOf(AliasAlreadyExistsException.class)
            .hasMessageContaining("taken");
    }

    @Test
    void createShortUrl_withTtl_setsExpiresAt() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");
        req.setTtlSeconds(3600L);

        UrlResponse response = service.createShortUrl(req);

        assertThat(response.getExpiresAt()).isNotNull();
        assertThat(response.getExpiresAt()).isAfter(OffsetDateTime.now());
    }

    @Test
    void resolveOriginalUrl_returnsOriginalUrl() {
        UrlMapping mapping = UrlMapping.builder()
            .shortCode("abc123")
            .originalUrl("https://example.com")
            .createdAt(OffsetDateTime.now())
            .expiresAt(null)
            .build();
        when(repository.findByShortCode("abc123")).thenReturn(Optional.of(mapping));

        String result = service.resolveOriginalUrl("abc123");

        assertThat(result).isEqualTo("https://example.com");
    }

    @Test
    void resolveOriginalUrl_throwsWhenNotFound() {
        when(repository.findByShortCode("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resolveOriginalUrl("unknown"))
            .isInstanceOf(UrlNotFoundException.class);
    }

    @Test
    void resolveOriginalUrl_throwsWhenExpired() {
        UrlMapping mapping = UrlMapping.builder()
            .shortCode("old")
            .originalUrl("https://example.com")
            .createdAt(OffsetDateTime.now().minusDays(2))
            .expiresAt(OffsetDateTime.now().minusDays(1))
            .build();
        when(repository.findByShortCode("old")).thenReturn(Optional.of(mapping));

        assertThatThrownBy(() -> service.resolveOriginalUrl("old"))
            .isInstanceOf(UrlExpiredException.class);
    }

    @Test
    void getInfo_returnsUrlInfo() {
        UrlMapping mapping = UrlMapping.builder()
            .id(1L)
            .shortCode("abc123")
            .originalUrl("https://example.com")
            .createdAt(OffsetDateTime.now())
            .expiresAt(null)
            .build();
        when(repository.findByShortCode("abc123")).thenReturn(Optional.of(mapping));

        UrlResponse response = service.getInfo("abc123");

        assertThat(response.getShortCode()).isEqualTo("abc123");
        assertThat(response.getOriginalUrl()).isEqualTo("https://example.com");
    }

    @Test
    void getInfo_throwsWhenNotFound() {
        when(repository.findByShortCode("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getInfo("ghost"))
            .isInstanceOf(UrlNotFoundException.class);
    }
}
