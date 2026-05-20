package ru.viktor141.urlshortingservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.viktor141.urlshortingservice.entity.UrlMapping;

import java.util.Optional;

public interface UrlMappingRepository extends JpaRepository<UrlMapping, Long> {

    Optional<UrlMapping> findByShortCode(String shortCode);

    boolean existsByShortCode(String shortCode);
}
