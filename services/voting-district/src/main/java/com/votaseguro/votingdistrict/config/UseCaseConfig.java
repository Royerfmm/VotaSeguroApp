package com.votaseguro.votingdistrict.config;

import com.votaseguro.votingdistrict.adapter.out.cache.CachedCampusCatalog;
import com.votaseguro.votingdistrict.adapter.out.cache.CachedGeographyCatalog;
import com.votaseguro.votingdistrict.application.port.out.CampusCatalogPort;
import com.votaseguro.votingdistrict.application.port.out.GeographyCatalogPort;
import com.votaseguro.votingdistrict.application.service.CatalogService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the framework-free application services with their adapters. The catalogs are read through an
 * in-memory cache, because they only change with a new release and are read on almost every screen.
 */
@Configuration
public class UseCaseConfig {

    @Bean
    CatalogService catalogService(GeographyCatalogPort geography, CampusCatalogPort campus) {
        return new CatalogService(new CachedGeographyCatalog(geography), new CachedCampusCatalog(campus));
    }
}
