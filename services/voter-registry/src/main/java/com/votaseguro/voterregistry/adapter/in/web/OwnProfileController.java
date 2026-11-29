package com.votaseguro.voterregistry.adapter.in.web;

import com.votaseguro.voterregistry.adapter.in.web.dto.UpdateContactRequest;
import com.votaseguro.voterregistry.adapter.in.web.dto.VoterResponse;
import com.votaseguro.voterregistry.application.port.in.ManageOwnProfileUseCase;
import com.votaseguro.voterregistry.domain.model.ContactInfo;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for the voter (mobile app). The voter's national id is the "username" claim of the token,
 * so a voter can only read and change their own record.
 */
@RestController
@RequestMapping("/v1/voters/me")
public class OwnProfileController {

    private final ManageOwnProfileUseCase manageOwnProfile;

    public OwnProfileController(ManageOwnProfileUseCase manageOwnProfile) {
        this.manageOwnProfile = manageOwnProfile;
    }

    @GetMapping
    public VoterResponse get(@AuthenticationPrincipal Jwt jwt) {
        return VoterResponse.from(manageOwnProfile.getOwnProfile(jwt.getClaimAsString("username")));
    }

    @PatchMapping
    public VoterResponse updateContact(@Valid @RequestBody UpdateContactRequest request,
                                       @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId,
                                       @AuthenticationPrincipal Jwt jwt) {
        ContactInfo contact = new ContactInfo(request.email(), request.phone());
        return VoterResponse.from(
                manageOwnProfile.updateOwnContact(jwt.getClaimAsString("username"), contact, transactionId));
    }
}
