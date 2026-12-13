package com.votaseguro.candidate.domain.model;

/**
 * A voter as the voter registry knows them. Candidates take their names from here, so they match the roll.
 */
public record RegisteredVoter(String nationalId, String firstName, String lastName, boolean active) {
}
