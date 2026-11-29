package com.votaseguro.voterregistry.application.port.in;

import com.votaseguro.voterregistry.domain.model.PollingPlace;
import java.util.List;

public interface ListPollingPlacesUseCase {

    List<PollingPlace> listAll();
}
