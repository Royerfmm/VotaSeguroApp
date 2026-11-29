package com.votaseguro.voterregistry.domain.exception;

import com.votaseguro.voterregistry.domain.model.FieldIssue;
import java.util.List;

/**
 * One or more fields of a voter break a business rule (invalid national id, underage, unknown parish...).
 */
public class VoterValidationException extends RuntimeException {

    private final List<FieldIssue> issues;

    public VoterValidationException(List<FieldIssue> issues) {
        super(issues.isEmpty() ? "Invalid voter" : issues.getFirst().message());
        this.issues = List.copyOf(issues);
    }

    public List<FieldIssue> issues() {
        return issues;
    }
}
