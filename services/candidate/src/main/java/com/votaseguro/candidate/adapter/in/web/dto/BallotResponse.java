package com.votaseguro.candidate.adapter.in.web.dto;

import com.votaseguro.candidate.domain.model.Ballot;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The ballot as the apps draw it: one section per authority, in order, with one option per list. The voter marks
 * one option per section or leaves it blank.
 */
public record BallotResponse(UUID electionId, String electionCode, String electionName, LocalDate votingDate,
                             String status, List<Section> sections) {

    public record Section(UUID positionId, String positionName, int displayOrder, List<Option> options) {
    }

    public record Option(UUID candidateId, String fullName, UUID listId, String listName, String listAcronym,
                         int ballotNumber, String color) {
    }

    public static BallotResponse from(Ballot ballot) {
        return new BallotResponse(ballot.election().id(), ballot.election().code(), ballot.election().name(),
                ballot.election().votingDate(), ballot.election().status(), ballot.sections().stream()
                .map(section -> new Section(section.position().id(), section.position().name(),
                        section.position().displayOrder(), section.options().stream()
                        .map(option -> new Option(option.candidate().id(), option.candidate().fullName(),
                                option.list().id(), option.list().name(), option.list().acronym(),
                                option.list().ballotNumber(), option.list().color()))
                        .toList()))
                .toList());
    }
}
