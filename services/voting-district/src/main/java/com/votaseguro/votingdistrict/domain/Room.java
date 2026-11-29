package com.votaseguro.votingdistrict.domain;

/**
 * Classroom of a building; capacity is the number of people it holds, used later to size polling tables.
 */
public record Room(String code, String name, String buildingCode, int capacity) {
}
