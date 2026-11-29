package com.votaseguro.votingdistrict.application.port.in;

import com.votaseguro.votingdistrict.domain.Canton;
import com.votaseguro.votingdistrict.domain.Parish;
import com.votaseguro.votingdistrict.domain.ParishLocation;
import com.votaseguro.votingdistrict.domain.Province;
import java.util.List;

/**
 * Read access to the INEC territorial catalog: province, canton and parish.
 */
public interface BrowseGeographyUseCase {

    List<Province> listProvinces();

    List<Canton> listCantons(String provinceCode);

    List<Parish> listParishes(String cantonCode);

    ParishLocation getParish(String parishCode);
}
