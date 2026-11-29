package com.votaseguro.votingdistrict.adapter.in.web;

import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

/**
 * Catalogs change only with a new release, so clients may keep a response for an hour. The cache is private
 * because the API requires a token.
 */
final class CatalogCache {

    private static final CacheControl ONE_HOUR = CacheControl.maxAge(Duration.ofHours(1)).cachePrivate();

    private CatalogCache() {
    }

    static <T> ResponseEntity<T> ok(T body) {
        return ResponseEntity.ok().cacheControl(ONE_HOUR).body(body);
    }
}
