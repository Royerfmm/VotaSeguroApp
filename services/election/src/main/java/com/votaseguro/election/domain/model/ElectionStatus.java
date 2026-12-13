package com.votaseguro.election.domain.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Life cycle of an election. Only DRAFT elections can be edited (data, lists and candidates). SCHEDULED becomes
 * OPEN when the voting window starts and OPEN becomes CLOSED when it ends; CLOSED and CANCELLED are final.
 */
public enum ElectionStatus {
    DRAFT,
    SCHEDULED,
    OPEN,
    CLOSED,
    CANCELLED;

    public Set<ElectionStatus> nextStatuses() {
        return switch (this) {
            case DRAFT -> EnumSet.of(SCHEDULED, CANCELLED);
            case SCHEDULED -> EnumSet.of(DRAFT, OPEN, CANCELLED);
            case OPEN -> EnumSet.of(CLOSED);
            case CLOSED, CANCELLED -> EnumSet.noneOf(ElectionStatus.class);
        };
    }

    public boolean canMoveTo(ElectionStatus next) {
        return nextStatuses().contains(next);
    }

    public boolean isEditable() {
        return this == DRAFT;
    }
}
