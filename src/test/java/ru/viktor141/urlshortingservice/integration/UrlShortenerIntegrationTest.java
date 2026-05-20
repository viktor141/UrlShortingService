package ru.viktor141.urlshortingservice.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.viktor141.urlshortingservice.dto.CreateUrlRequest;
import ru.viktor141.urlshortingservice.dto.UrlResponse;
import ru.viktor141.urlshortingservice.repository.UrlMappingRepository;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("test")
class UrlShortenerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @LocalServerPort
    private int port;

    private WebTestClient webTestClient;

    @Autowired
    private UrlMappingRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        webTestClient = WebTestClient
            .bindToServer()
            .baseUrl("http://localhost:" + port)
            .build();
    }

    @Test
    void shorten_createsShortUrl() {
        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");

        webTestClient.post().uri("/api/shorten")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(req)
            .exchange()
            .expectStatus().isCreated()
            .expectBody(UrlResponse.class)
            .value(body -> {
                assertThat(body.getOriginalUrl()).isEqualTo("https://example.com");
                assertThat(body.getShortCode()).hasSize(6);
                assertThat(body.getExpiresAt()).isNull();
            });
    }

    @Test
    void shorten_withAlias_usesAlias() {
        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");
        req.setAlias("my-alias");

        webTestClient.post().uri("/api/shorten")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(req)
            .exchange()
            .expectStatus().isCreated()
            .expectBody(UrlResponse.class)
            .value(body -> assertThat(body.getShortCode()).isEqualTo("my-alias"));
    }

    @Test
    void shorten_duplicateAlias_returnsConflict() {
        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");
        req.setAlias("dup-alias");

        webTestClient.post().uri("/api/shorten")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(req)
            .exchange()
            .expectStatus().isCreated();

        webTestClient.post().uri("/api/shorten")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(req)
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shorten_withTtl_setsExpiresAt() {
        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");
        req.setTtlSeconds(3600L);

        webTestClient.post().uri("/api/shorten")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(req)
            .exchange()
            .expectStatus().isCreated()
            .expectBody(UrlResponse.class)
            .value(body -> assertThat(body.getExpiresAt()).isNotNull());
    }

    @Test
    void shorten_invalidUrl_returnsBadRequest() {
        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("not-a-url");

        webTestClient.post().uri("/api/shorten")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(req)
            .exchange()
            .expectStatus().isBadRequest();
    }

    @Test
    void redirect_redirectsToOriginalUrl() {
        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");
        req.setAlias("redir-test");

        webTestClient.post().uri("/api/shorten")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(req)
            .exchange()
            .expectStatus().isCreated();

        webTestClient.get().uri("/redir-test")
            .exchange()
            .expectStatus().isFound()
            .expectHeader().valueEquals("Location", "https://example.com");
    }

    @Test
    void redirect_unknownCode_returnsNotFound() {
        webTestClient.get().uri("/unknownXX")
            .exchange()
            .expectStatus().isNotFound();
    }

    @Test
    void info_returnsUrlDetails() {
        CreateUrlRequest req = new CreateUrlRequest();
        req.setUrl("https://example.com");
        req.setAlias("info-test");

        webTestClient.post().uri("/api/shorten")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(req)
            .exchange()
            .expectStatus().isCreated();

        webTestClient.get().uri("/api/info/info-test")
            .exchange()
            .expectStatus().isOk()
            .expectBody(UrlResponse.class)
            .value(body -> {
                assertThat(body.getOriginalUrl()).isEqualTo("https://example.com");
                assertThat(body.getShortCode()).isEqualTo("info-test");
            });
    }

    @Test
    void info_unknownCode_returnsNotFound() {
        webTestClient.get().uri("/api/info/ghost")
            .exchange()
            .expectStatus().isNotFound();
    }
}
