package ru.viktor141.urlshortingservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
public class CreateUrlRequest {

    @NotBlank(message = "URL must not be blank")
    @URL(message = "Must be a valid URL")
    private String url;

    @Pattern(
        regexp = "^[a-zA-Z0-9_-]{3,50}$",
        message = "Alias must be 3–50 characters: letters, digits, hyphens or underscores"
    )
    private String alias;

    @Positive(message = "TTL must be a positive number of seconds")
    private Long ttlSeconds;
}
