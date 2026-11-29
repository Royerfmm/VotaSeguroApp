package com.votaseguro.voterregistry.adapter.in.web;

import com.votaseguro.voterregistry.adapter.in.web.dto.PollingPlaceResponse;
import com.votaseguro.voterregistry.application.port.in.ListPollingPlacesUseCase;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/polling-places")
public class PollingPlaceController {

    private final ListPollingPlacesUseCase listPollingPlaces;

    public PollingPlaceController(ListPollingPlacesUseCase listPollingPlaces) {
        this.listPollingPlaces = listPollingPlaces;
    }

    @GetMapping
    public List<PollingPlaceResponse> list() {
        return listPollingPlaces.listAll().stream().map(PollingPlaceResponse::from).toList();
    }
}
