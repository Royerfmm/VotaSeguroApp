package com.votaseguro.votingdistrict.domain;

/**
 * A parish with the canton and province it belongs to, used to show a full residence address.
 */
public record ParishLocation(Parish parish, Canton canton, Province province) {
}
