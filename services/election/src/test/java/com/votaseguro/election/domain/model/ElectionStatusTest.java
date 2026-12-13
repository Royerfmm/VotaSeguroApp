package com.votaseguro.election.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ElectionStatusTest {

    @Test
    void finalStatusesGoNowhere() {
        assertThat(ElectionStatus.CLOSED.nextStatuses()).isEmpty();
        assertThat(ElectionStatus.CANCELLED.nextStatuses()).isEmpty();
    }

    @Test
    void onlyDraftsAreEditable() {
        for (ElectionStatus status : ElectionStatus.values()) {
            assertThat(status.isEditable()).isEqualTo(status == ElectionStatus.DRAFT);
        }
    }

    @Test
    void anOpenElectionCanOnlyClose() {
        assertThat(ElectionStatus.OPEN.canMoveTo(ElectionStatus.CLOSED)).isTrue();
        assertThat(ElectionStatus.OPEN.canMoveTo(ElectionStatus.CANCELLED)).isFalse();
        assertThat(ElectionStatus.DRAFT.canMoveTo(ElectionStatus.OPEN)).isFalse();
    }
}
