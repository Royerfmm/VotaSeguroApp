package com.votaseguro.election.adapter.in.web;

import com.votaseguro.election.adapter.in.web.dto.ElectionRequest;
import com.votaseguro.election.adapter.in.web.dto.ElectionResponse;
import com.votaseguro.election.adapter.in.web.dto.PageResponse;
import com.votaseguro.election.application.port.in.ManageElectionsUseCase;
import com.votaseguro.election.application.port.in.PageResult;
import com.votaseguro.election.application.port.in.QueryElectionsUseCase;
import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionStatus;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Elections for the web console (administration) and the current elections for every app. Role checks live in
 * SecurityConfig.
 */
@RestController
@RequestMapping("/v1/elections")
public class ElectionController {

    /** Actions of POST /v1/elections/{id}/{action} and the status each one moves to. */
    private static final Map<String, ElectionStatus> ACTIONS = Map.of(
            "schedule", ElectionStatus.SCHEDULED,
            "draft", ElectionStatus.DRAFT,
            "cancel", ElectionStatus.CANCELLED,
            "close", ElectionStatus.CLOSED);

    private final ManageElectionsUseCase manage;
    private final QueryElectionsUseCase query;

    public ElectionController(ManageElectionsUseCase manage, QueryElectionsUseCase query) {
        this.manage = manage;
        this.query = query;
    }

    @PostMapping
    public ResponseEntity<ElectionResponse> create(@Valid @RequestBody ElectionRequest request,
                                                   @RequestAttribute(TransactionIdFilter.ATTRIBUTE)
                                                   String transactionId,
                                                   @AuthenticationPrincipal Jwt jwt) {
        if (request.code() == null) {
            throw new MissingCodeException();
        }
        Election election = manage.create(request.code(), request.toFields(), transactionId, username(jwt));
        return ResponseEntity.created(URI.create("/v1/elections/" + election.id()))
                .body(ElectionResponse.from(election));
    }

    /**
     * @param status DRAFT, SCHEDULED, OPEN, CLOSED or CANCELLED
     * @param query  part of the name or the code
     */
    @GetMapping
    public PageResponse<ElectionResponse> search(@RequestParam(required = false) ElectionStatus status,
                                                 @RequestParam(required = false) String query,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        PageResult<Election> result = this.query.search(status, query, page, size);
        return new PageResponse<>(result.items().stream().map(ElectionResponse::from).toList(), result.page(),
                result.size(), result.totalItems(), result.totalPages());
    }

    @GetMapping("/current")
    public List<ElectionResponse> current() {
        return query.current().stream().map(ElectionResponse::from).toList();
    }

    @GetMapping("/{id}")
    public ElectionResponse get(@PathVariable UUID id) {
        return ElectionResponse.from(query.get(id));
    }

    @PutMapping("/{id}")
    public ElectionResponse update(@PathVariable UUID id, @Valid @RequestBody ElectionRequest request,
                                   @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                   @AuthenticationPrincipal Jwt jwt) {
        return ElectionResponse.from(manage.update(id, request.toFields(), request.version(), transactionId,
                username(jwt)));
    }

    /**
     * Changes the status: schedule (DRAFT to SCHEDULED), draft (back to DRAFT), cancel, or close an OPEN election
     * before its end time.
     */
    @PostMapping("/{id}/{action}")
    public ElectionResponse changeStatus(@PathVariable UUID id, @PathVariable String action,
                                         @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                         @AuthenticationPrincipal Jwt jwt) {
        ElectionStatus next = ACTIONS.get(action);
        if (next == null) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        }
        return ElectionResponse.from(manage.changeStatus(id, next, transactionId, username(jwt)));
    }

    private static String username(Jwt jwt) {
        return jwt.getClaimAsString("username");
    }

    /** The code is required on creation only (it never changes), so it is checked here and not in the DTO. */
    static class MissingCodeException extends RuntimeException {
        MissingCodeException() {
            super("code: must not be blank");
        }
    }
}
