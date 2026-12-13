package com.votaseguro.desktop.api.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * GET /v1/ballots/{electionId}: one section per authority, in order, with one option per list. The voter marks at
 * most one option per section; no mark is a blank vote for that authority.
 */
public record BallotResponse(String electionId, String electionCode, String electionName, LocalDate votingDate,
                             String status, List<Section> sections) {

    public BallotResponse {
        sections = sections == null ? List.of() : List.copyOf(sections);
    }

    public Optional<Section> section(String positionId) {
        return sections.stream().filter(section -> section.positionId().equals(positionId)).findFirst();
    }

    public record Section(String positionId, String positionName, int displayOrder, List<Option> options) {

        public Section {
            options = options == null ? List.of() : List.copyOf(options);
        }

        public Optional<Option> option(String candidateId) {
            return options.stream().filter(option -> option.candidateId().equals(candidateId)).findFirst();
        }
    }

    public record Option(String candidateId, String fullName, String listId, String listName, String listAcronym,
                         int ballotNumber, String color) {
    }
}
