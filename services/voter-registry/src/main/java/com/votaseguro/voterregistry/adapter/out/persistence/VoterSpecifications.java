package com.votaseguro.voterregistry.adapter.out.persistence;

import com.votaseguro.voterregistry.application.port.in.SearchVotersUseCase.VoterSearchCriteria;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Builds the search filter only from the criteria that are present, so PostgreSQL never receives untyped
 * null parameters.
 */
final class VoterSpecifications {

    private VoterSpecifications() {
    }

    static Specification<VoterEntity> matching(VoterSearchCriteria criteria) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.text() != null) {
                String text = criteria.text().toLowerCase(Locale.ROOT);
                if (text.chars().allMatch(Character::isDigit)) {
                    predicates.add(builder.like(root.get("nationalId"), escape(text) + "%", '\\'));
                } else {
                    String pattern = "%" + escape(text) + "%";
                    var firstLast = builder.concat(builder.concat(builder.lower(root.get("firstName")), " "),
                            builder.lower(root.get("lastName")));
                    var lastFirst = builder.concat(builder.concat(builder.lower(root.get("lastName")), " "),
                            builder.lower(root.get("firstName")));
                    predicates.add(builder.or(builder.like(firstLast, pattern, '\\'),
                            builder.like(lastFirst, pattern, '\\')));
                }
            }
            if (criteria.facultyCode() != null) {
                predicates.add(builder.equal(root.get("facultyCode"), criteria.facultyCode().toUpperCase(Locale.ROOT)));
            }
            if (criteria.accountStatus() != null) {
                predicates.add(builder.equal(root.get("accountStatus"), criteria.accountStatus()));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
