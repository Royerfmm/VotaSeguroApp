package com.votaseguro.desktop.api.dto;

import java.time.Instant;
import java.time.LocalDate;

/**
 * An election from GET /v1/elections/current. Only an OPEN election can be voted at the polling table.
 */
public record ElectionSummary(String id, String code, String name, LocalDate votingDate, Instant startsAt,
                              Instant endsAt, String status) {

    public boolean isOpen() {
        return "OPEN".equals(status);
    }
}
