package ru.viktor141.urlshortingservice.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.viktor141.urlshortingservice.entity.UrlMapping;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class UrlMappingRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private UrlMappingRepository repository;

    private UrlMapping newMapping(String shortCode) {
        return UrlMapping.builder()
            .shortCode(shortCode)
            .originalUrl("https://example.com")
            .createdAt(OffsetDateTime.now())
            .build();
    }

    @Test
    void save_duplicateShortCode_throwsDataIntegrityViolation() {
        repository.saveAndFlush(newMapping("dup-code"));

        assertThatThrownBy(() -> repository.saveAndFlush(newMapping("dup-code")))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findByShortCode_returnsSavedMapping() {
        repository.saveAndFlush(newMapping("find-me"));

        assertThat(repository.findByShortCode("find-me"))
            .isPresent()
            .get()
            .extracting(UrlMapping::getOriginalUrl)
            .isEqualTo("https://example.com");
    }
}
