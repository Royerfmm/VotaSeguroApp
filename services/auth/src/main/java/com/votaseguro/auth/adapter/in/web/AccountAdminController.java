package com.votaseguro.auth.adapter.in.web;

import com.votaseguro.auth.adapter.in.web.dto.AccountResponse;
import com.votaseguro.auth.adapter.in.web.dto.ChangeRolesRequest;
import com.votaseguro.auth.adapter.in.web.dto.ChangeStatusRequest;
import com.votaseguro.auth.adapter.in.web.dto.CreateVoterAccountRequest;
import com.votaseguro.auth.adapter.in.web.dto.UpdateProfileRequest;
import com.votaseguro.auth.adapter.out.security.JwtTokenIssuer;
import com.votaseguro.auth.application.port.in.AdministerAccountsUseCase;
import com.votaseguro.auth.application.port.in.AdministerAccountsUseCase.CreateVoterAccountCommand;
import com.votaseguro.auth.domain.model.UserAccount;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Account administration, restricted to ADMINISTRATOR in SecurityConfig. The voter registry calls
 * POST /v1/auth/accounts with the administrator's token when a voter is registered or imported.
 */
@RestController
@RequestMapping("/v1/auth/accounts")
public class AccountAdminController {

    private final AdministerAccountsUseCase accounts;

    public AccountAdminController(AdministerAccountsUseCase accounts) {
        this.accounts = accounts;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createVoterAccount(
            @Valid @RequestBody CreateVoterAccountRequest request,
            @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
            @AuthenticationPrincipal Jwt jwt) {
        UserAccount account = accounts.createVoterAccount(
                new CreateVoterAccountCommand(request.username(), request.fullName().trim(), request.email().trim()),
                transactionId, requester(jwt));
        return ResponseEntity.created(URI.create("/v1/auth/accounts/" + account.username()))
                .body(AccountResponse.from(account, List.of()));
    }

    @GetMapping("/{username}")
    public AccountResponse get(@PathVariable String username) {
        return AccountResponse.from(accounts.getAccount(username));
    }

    @PutMapping("/{username}/roles")
    public AccountResponse changeRoles(@PathVariable String username, @Valid @RequestBody ChangeRolesRequest request,
                                       @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                       @AuthenticationPrincipal Jwt jwt) {
        accounts.changeRoles(username, request.roles(), transactionId, requester(jwt));
        return AccountResponse.from(accounts.getAccount(username));
    }

    @PutMapping("/{username}/profile")
    public AccountResponse updateProfile(@PathVariable String username,
                                         @Valid @RequestBody UpdateProfileRequest request,
                                         @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                         @AuthenticationPrincipal Jwt jwt) {
        accounts.updateProfile(username, request.fullName().trim(), request.email().trim(), transactionId,
                requester(jwt));
        return AccountResponse.from(accounts.getAccount(username));
    }

    @PatchMapping("/{username}/status")
    public AccountResponse changeStatus(@PathVariable String username,
                                        @Valid @RequestBody ChangeStatusRequest request,
                                        @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                        @AuthenticationPrincipal Jwt jwt) {
        accounts.changeStatus(username, request.active(), transactionId, requester(jwt));
        return AccountResponse.from(accounts.getAccount(username));
    }

    @DeleteMapping("/{username}/sessions")
    public ResponseEntity<Void> endSessions(@PathVariable String username,
                                            @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                            @AuthenticationPrincipal Jwt jwt) {
        accounts.endSessions(username, transactionId, requester(jwt));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{username}/welcome")
    public AccountResponse resendWelcome(@PathVariable String username,
                                         @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                         @AuthenticationPrincipal Jwt jwt) {
        accounts.resendWelcome(username, transactionId, requester(jwt));
        return AccountResponse.from(accounts.getAccount(username));
    }

    private static String requester(Jwt jwt) {
        return jwt.getClaimAsString(JwtTokenIssuer.USERNAME_CLAIM);
    }
}
