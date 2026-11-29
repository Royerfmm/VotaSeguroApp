package com.votaseguro.voterregistry.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bulk import limits, bound from "votaseguro.import.*".
 *
 * @param maxRows                 data rows accepted in one file
 * @param accountCreationParallel accounts created at the same time in the background
 */
@ConfigurationProperties(prefix = "votaseguro.import")
public record ImportProperties(int maxRows, int accountCreationParallel) {

    public ImportProperties {
        maxRows = maxRows <= 0 ? 5000 : maxRows;
        accountCreationParallel = accountCreationParallel <= 0 ? 4 : accountCreationParallel;
    }
}
