package com.votaseguro.election.application.port.in;

/**
 * Opens the elections whose voting window started and closes the ones whose window ended.
 */
public interface AdvanceElectionStatusUseCase {

    /**
     * @return how many elections changed status
     */
    int advance();
}
