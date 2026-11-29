package com.votaseguro.votingdistrict.application.port.out;

import com.votaseguro.votingdistrict.domain.Canton;
import com.votaseguro.votingdistrict.domain.Parish;
import com.votaseguro.votingdistrict.domain.ParishLocation;
import com.votaseguro.votingdistrict.domain.Province;
import java.util.List;
import java.util.Optional;

public interface GeographyCatalogPort {

    List<Province> findProvinces();

    boolean provinceExists(String provinceCode);

    List<Canton> findCantons(String provinceCode);

    boolean cantonExists(String cantonCode);

    List<Parish> findParishes(String cantonCode);

    Optional<ParishLocation> findParishLocation(String parishCode);
}
