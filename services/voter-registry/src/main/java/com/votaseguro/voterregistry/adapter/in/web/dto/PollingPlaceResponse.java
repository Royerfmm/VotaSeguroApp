package com.votaseguro.voterregistry.adapter.in.web.dto;

import com.votaseguro.voterregistry.domain.model.PollingPlace;

public record PollingPlaceResponse(String code, String name, String address, String canton, String province) {

    public static PollingPlaceResponse from(PollingPlace place) {
        return new PollingPlaceResponse(place.code(), place.name(), place.address(), place.canton(), place.province());
    }
}
