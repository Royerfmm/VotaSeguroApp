package com.votaseguro.votingdistrict.domain;

/**
 * First level of the INEC territorial division (two-digit code, for example 17 Pichincha).
 */
public record Province(String code, String name) {
}
