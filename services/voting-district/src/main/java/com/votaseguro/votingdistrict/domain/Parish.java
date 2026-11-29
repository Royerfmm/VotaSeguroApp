package com.votaseguro.votingdistrict.domain;

/**
 * Third level of the INEC territorial division (six-digit code that starts with the canton code).
 */
public record Parish(String code, String name, String cantonCode, ParishType type) {
}
