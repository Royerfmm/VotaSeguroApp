package com.votaseguro.voterregistry.domain.model;

import java.util.UUID;

/**
 * A physical voting location (usually a school) where voters are assigned.
 */
public record PollingPlace(UUID id, String code, String name, String address, String canton, String province) {
}
