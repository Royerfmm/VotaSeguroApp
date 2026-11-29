package com.votaseguro.gateway.web;

import static com.votaseguro.gateway.web.Problems.problem;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Answer used by the circuit breakers when a microservice is down or too slow.
 */
@RestController
class FallbackController {

    @RequestMapping("/fallback/unavailable")
    ProblemDetail unavailable() {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "Service unavailable",
                "The service is temporarily unavailable; try again in a moment");
    }
}
