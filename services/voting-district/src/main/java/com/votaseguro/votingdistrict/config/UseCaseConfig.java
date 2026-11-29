package com.votaseguro.votingdistrict.config;

import com.votaseguro.votingdistrict.application.port.out.CampusCatalogPort;
import com.votaseguro.votingdistrict.application.port.out.GeographyCatalogPort;
import com.votaseguro.votingdistrict.application.service.CatalogService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the framework-free application services with their adapters.
 */
@Configuration
public class UseCaseConfig {

    @Bean
    CatalogService catalogService(GeographyCatalogPort geography, CampusCatalogPort campus) {
        return new CatalogService(geography, campus);
    }
}
