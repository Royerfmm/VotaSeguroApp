package com.votaseguro.election.application.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * The fixed voting hours of every election (for example 07:00 to 17:00 in Ecuador). It turns the date an
 * administrator picks into the exact opening and closing instants.
 */
public record VotingDay(LocalTime opensAt, LocalTime closesAt, ZoneId zone) {

    public Instant start(LocalDate date) {
        return date.atTime(opensAt).atZone(zone).toInstant();
    }

    public Instant end(LocalDate date) {
        return date.atTime(closesAt).atZone(zone).toInstant();
    }

    public LocalDate dateOf(Instant start) {
        return start.atZone(zone).toLocalDate();
    }
}
