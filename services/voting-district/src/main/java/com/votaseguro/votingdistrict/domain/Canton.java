package com.votaseguro.votingdistrict.domain;

/**
 * Second level of the INEC territorial division (four-digit code that starts with the province code).
 */
public record Canton(String code, String name, String provinceCode) {
}
