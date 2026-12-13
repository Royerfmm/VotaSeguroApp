package com.votaseguro.election.config;

import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Election rules, bound from "votaseguro.election.*". Every election is a single voting day: it opens at
 * votingDayStart and closes at votingDayEnd, both in the given time zone.
 *
 * @param votingDayStart opening time, 07:00 by default
 * @param votingDayEnd   closing time, 17:00 by default
 * @param timeZone       time zone of those times, America/Guayaquil by default
 */
@ConfigurationProperties(prefix = "votaseguro.election")
public record ElectionProperties(LocalTime votingDayStart, LocalTime votingDayEnd, ZoneId timeZone) {

    public ElectionProperties {
        votingDayStart = votingDayStart == null ? LocalTime.of(7, 0) : votingDayStart;
        votingDayEnd = votingDayEnd == null ? LocalTime.of(17, 0) : votingDayEnd;
        timeZone = timeZone == null ? ZoneId.of("America/Guayaquil") : timeZone;
        if (!votingDayEnd.isAfter(votingDayStart)) {
            throw new IllegalStateException("votaseguro.election.voting-day-end must be after voting-day-start");
        }
    }
}
