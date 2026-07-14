package com.example.conservazione;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Entry point of the document-preservation ("conservazione documentale") service.
 *
 * <p>JPA auditing is enabled here so that {@code @CreatedDate} / {@code @LastModifiedDate}
 * timestamps are populated automatically on the entities.</p>
 */
@SpringBootApplication
@EnableJpaAuditing
public class ConservazioneApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConservazioneApplication.class, args);
    }
}
