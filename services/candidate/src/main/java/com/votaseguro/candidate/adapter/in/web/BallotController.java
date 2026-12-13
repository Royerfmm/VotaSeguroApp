package com.votaseguro.candidate.adapter.in.web;

import com.votaseguro.candidate.adapter.in.web.dto.BallotResponse;
import com.votaseguro.candidate.application.port.in.ReadBallotUseCase;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The ballot of an election for every app (desktop to vote, mobile to see the candidates, web to preview).
 * Voters and polling officers see it once the election is scheduled; staff can preview a draft.
 */
@RestController
@RequestMapping("/v1/ballots")
public class BallotController {

    private static final Set<String> STAFF = Set.of("ROLE_ADMINISTRATOR", "ROLE_ANALYST", "ROLE_AUDITOR");
    /** On voting day every desktop asks for the ballot; a short private cache saves repeated calls. */
    private static final CacheControl SHORT_CACHE = CacheControl.maxAge(Duration.ofSeconds(30)).cachePrivate();

    private final ReadBallotUseCase ballots;

    public BallotController(ReadBallotUseCase ballots) {
        this.ballots = ballots;
    }

    @GetMapping("/{electionId}")
    public ResponseEntity<BallotResponse> ballot(@PathVariable UUID electionId, Authentication authentication) {
        boolean preview = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .anyMatch(STAFF::contains);
        return ResponseEntity.ok().cacheControl(SHORT_CACHE)
                .body(BallotResponse.from(ballots.ballot(electionId, preview)));
    }
}
