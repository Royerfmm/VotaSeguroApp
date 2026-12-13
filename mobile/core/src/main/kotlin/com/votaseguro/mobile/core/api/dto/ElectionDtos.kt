package com.votaseguro.mobile.core.api.dto

import kotlinx.serialization.Serializable

/** An authority to elect in an election, in ballot order. */
@Serializable
data class ElectionPosition(val id: String, val name: String, val displayOrder: Int)

/**
 * An election from GET /v1/elections/current (scheduled or open). [votingDate] is an ISO date; [startsAt] and
 * [endsAt] are ISO instants of the 07:00 to 17:00 voting day.
 */
@Serializable
data class ElectionSummary(
    val id: String,
    val code: String,
    val name: String,
    val description: String? = null,
    val scope: String,
    val facultyCode: String? = null,
    val votingDate: String,
    val startsAt: String,
    val endsAt: String,
    val status: String,
    val positions: List<ElectionPosition> = emptyList(),
) {
    val isOpen: Boolean get() = status == "OPEN"
}

/** One option of a ballot section: a candidate of a list. */
@Serializable
data class BallotOption(
    val candidateId: String,
    val fullName: String,
    val listId: String,
    val listName: String,
    val listAcronym: String? = null,
    val ballotNumber: Int,
    val color: String,
)

/** One authority of the ballot with its candidates; the voter picks one or leaves it blank. */
@Serializable
data class BallotSection(
    val positionId: String,
    val positionName: String,
    val displayOrder: Int,
    val options: List<BallotOption> = emptyList(),
)

/** GET /v1/ballots/{electionId}: the candidates of a published election, grouped by authority. */
@Serializable
data class Ballot(
    val electionId: String,
    val electionCode: String,
    val electionName: String,
    val votingDate: String,
    val status: String,
    val sections: List<BallotSection> = emptyList(),
)
