package com.votaseguro.candidate.adapter.in.web;

import com.votaseguro.candidate.adapter.in.web.dto.CandidateResponse;
import com.votaseguro.candidate.adapter.in.web.dto.ChangePositionRequest;
import com.votaseguro.candidate.application.port.in.ManageCandidatesUseCase;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Changes or removes one candidate (web console). Candidates are added through their list.
 */
@RestController
@RequestMapping("/v1/candidates")
public class CandidateController {

    private final ManageCandidatesUseCase candidates;

    public CandidateController(ManageCandidatesUseCase candidates) {
        this.candidates = candidates;
    }

    @PutMapping("/{id}")
    public CandidateResponse changePosition(@PathVariable UUID id, @Valid @RequestBody ChangePositionRequest request,
                                            @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                            @AuthenticationPrincipal Jwt jwt) {
        return CandidateResponse.from(candidates.changePosition(id, request.positionId(), request.version(),
                transactionId, CandidateListController.username(jwt)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remove(@PathVariable UUID id,
                                       @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                       @AuthenticationPrincipal Jwt jwt) {
        candidates.remove(id, transactionId, CandidateListController.username(jwt));
        return ResponseEntity.noContent().build();
    }
}
