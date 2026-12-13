package com.votaseguro.candidate.adapter.in.web;

import com.votaseguro.candidate.adapter.in.web.dto.CandidateListRequest;
import com.votaseguro.candidate.adapter.in.web.dto.CandidateListResponse;
import com.votaseguro.candidate.adapter.in.web.dto.CandidateRequest;
import com.votaseguro.candidate.adapter.in.web.dto.CandidateResponse;
import com.votaseguro.candidate.application.port.in.ManageCandidateListsUseCase;
import com.votaseguro.candidate.application.port.in.ManageCandidatesUseCase;
import com.votaseguro.candidate.domain.model.Candidate;
import com.votaseguro.candidate.domain.model.CandidateList;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lists of an election and the candidates each one presents (web console). Role checks live in SecurityConfig.
 */
@RestController
@RequestMapping("/v1/candidate-lists")
public class CandidateListController {

    private final ManageCandidateListsUseCase lists;
    private final ManageCandidatesUseCase candidates;

    public CandidateListController(ManageCandidateListsUseCase lists, ManageCandidatesUseCase candidates) {
        this.lists = lists;
        this.candidates = candidates;
    }

    @PostMapping
    public ResponseEntity<CandidateListResponse> create(@Valid @RequestBody CandidateListRequest request,
                                                        @RequestAttribute(TransactionIdFilter.ATTRIBUTE)
                                                        String transactionId,
                                                        @AuthenticationPrincipal Jwt jwt) {
        if (request.electionId() == null) {
            throw new MissingFieldException("electionId");
        }
        CandidateList list = lists.create(request.electionId(), request.toFields(), transactionId, username(jwt));
        return ResponseEntity.created(URI.create("/v1/candidate-lists/" + list.id()))
                .body(CandidateListResponse.from(list, List.of()));
    }

    @GetMapping
    public List<CandidateListResponse> findByElection(@RequestParam UUID electionId) {
        return lists.findByElection(electionId).stream()
                .map(list -> CandidateListResponse.from(list, candidates.findByList(list.id())))
                .toList();
    }

    @GetMapping("/{id}")
    public CandidateListResponse get(@PathVariable UUID id) {
        return CandidateListResponse.from(lists.get(id), candidates.findByList(id));
    }

    @PutMapping("/{id}")
    public CandidateListResponse update(@PathVariable UUID id, @Valid @RequestBody CandidateListRequest request,
                                        @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                        @AuthenticationPrincipal Jwt jwt) {
        CandidateList list = lists.update(id, request.toFields(), request.version(), transactionId, username(jwt));
        return CandidateListResponse.from(list, candidates.findByList(id));
    }

    /** Deletes the list and its candidates. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id,
                                       @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                       @AuthenticationPrincipal Jwt jwt) {
        lists.delete(id, transactionId, username(jwt));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/candidates")
    public ResponseEntity<CandidateResponse> addCandidate(@PathVariable UUID id,
                                                          @Valid @RequestBody CandidateRequest request,
                                                          @RequestAttribute(TransactionIdFilter.ATTRIBUTE)
                                                          String transactionId,
                                                          @AuthenticationPrincipal Jwt jwt) {
        Candidate candidate = candidates.add(id, request.nationalId(), request.positionId(), transactionId,
                username(jwt));
        return ResponseEntity.created(URI.create("/v1/candidates/" + candidate.id()))
                .body(CandidateResponse.from(candidate));
    }

    static String username(Jwt jwt) {
        return jwt.getClaimAsString("username");
    }

    /** A field required only on creation, so it is checked here and not in the DTO. */
    static class MissingFieldException extends RuntimeException {

        private final String field;

        MissingFieldException(String field) {
            super(field + ": must not be null");
            this.field = field;
        }

        String field() {
            return field;
        }
    }
}
