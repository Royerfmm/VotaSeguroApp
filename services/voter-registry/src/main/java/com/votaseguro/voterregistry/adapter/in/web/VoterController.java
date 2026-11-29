package com.votaseguro.voterregistry.adapter.in.web;

import com.votaseguro.voterregistry.adapter.in.web.dto.ChangeStatusRequest;
import com.votaseguro.voterregistry.adapter.in.web.dto.PageResponse;
import com.votaseguro.voterregistry.adapter.in.web.dto.VoterRequest;
import com.votaseguro.voterregistry.adapter.in.web.dto.VoterResponse;
import com.votaseguro.voterregistry.application.port.in.FindVoterUseCase;
import com.votaseguro.voterregistry.application.port.in.PageResult;
import com.votaseguro.voterregistry.application.port.in.ProvisionAccountsUseCase;
import com.votaseguro.voterregistry.application.port.in.RegisterVoterUseCase;
import com.votaseguro.voterregistry.application.port.in.RegisterVoterUseCase.RegisterVoterCommand;
import com.votaseguro.voterregistry.application.port.in.SearchVotersUseCase;
import com.votaseguro.voterregistry.application.port.in.SearchVotersUseCase.VoterSearchCriteria;
import com.votaseguro.voterregistry.application.port.in.UpdateVoterUseCase;
import com.votaseguro.voterregistry.application.port.in.UpdateVoterUseCase.UpdateVoterCommand;
import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.Voter;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Voter administration (web) and national id lookup (desktop). Role checks live in SecurityConfig.
 */
@RestController
@RequestMapping("/v1/voters")
public class VoterController {

    private final RegisterVoterUseCase registerVoter;
    private final UpdateVoterUseCase updateVoter;
    private final SearchVotersUseCase searchVoters;
    private final FindVoterUseCase findVoter;
    private final ProvisionAccountsUseCase provisionAccounts;

    public VoterController(RegisterVoterUseCase registerVoter, UpdateVoterUseCase updateVoter,
                           SearchVotersUseCase searchVoters, FindVoterUseCase findVoter,
                           ProvisionAccountsUseCase provisionAccounts) {
        this.registerVoter = registerVoter;
        this.updateVoter = updateVoter;
        this.searchVoters = searchVoters;
        this.findVoter = findVoter;
        this.provisionAccounts = provisionAccounts;
    }

    @PostMapping
    public ResponseEntity<VoterResponse> register(@Valid @RequestBody VoterRequest request,
                                                  @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                                  @AuthenticationPrincipal Jwt jwt) {
        Voter voter = registerVoter.register(new RegisterVoterCommand(request.toFields(), request.pollingPlaceCode(),
                request.tableNumber()), transactionId, username(jwt));
        return ResponseEntity.created(URI.create("/v1/voters/by-national-id/" + voter.nationalId().value()))
                .body(VoterResponse.from(voter));
    }

    /**
     * @param query         start of the national id, or part of the first or last name
     * @param accountStatus PENDING, CREATED or FAILED
     */
    @GetMapping
    public PageResponse<VoterResponse> search(@RequestParam(required = false) String query,
                                              @RequestParam(required = false) String facultyCode,
                                              @RequestParam(required = false) AccountStatus accountStatus,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        PageResult<Voter> result = searchVoters.search(new VoterSearchCriteria(query, facultyCode, accountStatus),
                page, size);
        return new PageResponse<>(result.items().stream().map(VoterResponse::from).toList(), result.page(),
                result.size(), result.totalItems(), result.totalPages());
    }

    @GetMapping("/by-national-id/{nationalId}")
    public VoterResponse findByNationalId(@PathVariable String nationalId,
                                          @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                          @AuthenticationPrincipal Jwt jwt) {
        return VoterResponse.from(findVoter.findByNationalId(nationalId, transactionId, username(jwt)));
    }

    @PutMapping("/{nationalId:\\d{10}}")
    public VoterResponse update(@PathVariable String nationalId, @Valid @RequestBody VoterRequest request,
                                @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                @AuthenticationPrincipal Jwt jwt) {
        return VoterResponse.from(updateVoter.update(nationalId, new UpdateVoterCommand(request.toFields(),
                request.pollingPlaceCode(), request.tableNumber()), transactionId, username(jwt)));
    }

    @PatchMapping("/{nationalId:\\d{10}}/status")
    public VoterResponse changeStatus(@PathVariable String nationalId, @Valid @RequestBody ChangeStatusRequest request,
                                      @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                      @AuthenticationPrincipal Jwt jwt) {
        return VoterResponse.from(updateVoter.changeStatus(nationalId, request.active(), transactionId,
                username(jwt)));
    }

    /** Tries again to create the login account of a voter whose account status is PENDING or FAILED. */
    @PostMapping("/{nationalId:\\d{10}}/account")
    public VoterResponse retryAccount(@PathVariable String nationalId,
                                      @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                      @AuthenticationPrincipal Jwt jwt) {
        return VoterResponse.from(provisionAccounts.retryAccount(nationalId, transactionId, username(jwt)));
    }

    /** Queues the account creation of every voter whose account is PENDING or FAILED. */
    @PostMapping("/accounts/retry")
    public ResponseEntity<Map<String, Integer>> retryPendingAccounts(
            @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId, @AuthenticationPrincipal Jwt jwt) {
        int queued = provisionAccounts.retryPendingAccounts(transactionId, username(jwt));
        return ResponseEntity.accepted().body(Map.of("queued", queued));
    }

    private static String username(Jwt jwt) {
        return jwt.getClaimAsString("username");
    }
}
