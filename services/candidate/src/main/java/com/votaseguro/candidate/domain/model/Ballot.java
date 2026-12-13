package com.votaseguro.candidate.domain.model;

import java.util.List;

/**
 * The ballot of an election, grouped by authority: for each position (in ballot order) the candidates of every
 * list, by ballot number. The voter picks one candidate per position, or a blank vote.
 */
public record Ballot(ElectionSnapshot election, List<Section> sections) {

    public record Section(ElectionSnapshot.Position position, List<Option> options) {
    }

    public record Option(Candidate candidate, CandidateList list) {
    }
}
