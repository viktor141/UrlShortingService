package ru.viktor141.urlshortingservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.viktor141.urlshortingservice.dto.CreateUrlRequest;
import ru.viktor141.urlshortingservice.dto.UrlResponse;
import ru.viktor141.urlshortingservice.service.UrlShortenerService;

import java.net.URI;

@RestController
@RequiredArgsConstructor
public class UrlShortenerController {

    private final UrlShortenerService service;

    @PostMapping("/api/shorten")
    public ResponseEntity<UrlResponse> shorten(@Valid @RequestBody CreateUrlRequest request) {
        UrlResponse response = service.createShortUrl(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode) {
        String originalUrl = service.resolveOriginalUrl(shortCode);
        return ResponseEntity.status(HttpStatus.FOUND)
            .header(HttpHeaders.LOCATION, originalUrl)
            .build();
    }

    @GetMapping("/api/info/{shortCode}")
    public ResponseEntity<UrlResponse> info(@PathVariable String shortCode) {
        return ResponseEntity.ok(service.getInfo(shortCode));
    }
}
