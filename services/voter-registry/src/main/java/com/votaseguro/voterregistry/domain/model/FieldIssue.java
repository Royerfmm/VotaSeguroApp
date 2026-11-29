package com.votaseguro.voterregistry.domain.model;

/**
 * A problem with one field of a voter record. The code is stable and translated by the clients.
 *
 * @param field field name, for example "nationalId" or "parishCode"
 * @param code  REQUIRED, TOO_LONG, INVALID_NATIONAL_ID, INVALID_DATE, UNDERAGE_VOTER, INVALID_EMAIL,
 *              INVALID_PHONE, UNKNOWN_PARISH, UNKNOWN_FACULTY, DUPLICATE_VOTER or DUPLICATE_IN_FILE
 */
public record FieldIssue(String field, String code, String message) {
}
