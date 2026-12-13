package com.votaseguro.election.domain.model;

import java.util.UUID;

/**
 * An authority elected in the election, for example "Rector" or "Dean". Each voter picks one candidate (or a
 * blank vote) per position. The display order is its place on the ballot, starting at 1.
 */
public record ElectionPosition(UUID id, String name, int displayOrder) {
}
