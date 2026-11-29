package com.votaseguro.votingdistrict.application.service;

import com.votaseguro.votingdistrict.application.port.in.BrowseCampusUseCase;
import com.votaseguro.votingdistrict.application.port.in.BrowseGeographyUseCase;
import com.votaseguro.votingdistrict.application.port.out.CampusCatalogPort;
import com.votaseguro.votingdistrict.application.port.out.GeographyCatalogPort;
import com.votaseguro.votingdistrict.domain.Building;
import com.votaseguro.votingdistrict.domain.Canton;
import com.votaseguro.votingdistrict.domain.CatalogEntryNotFoundException;
import com.votaseguro.votingdistrict.domain.Faculty;
import com.votaseguro.votingdistrict.domain.Parish;
import com.votaseguro.votingdistrict.domain.ParishLocation;
import com.votaseguro.votingdistrict.domain.Province;
import com.votaseguro.votingdistrict.domain.Room;
import java.util.List;

/**
 * Catalog queries. A missing parent (for example the cantons of a province that does not exist) is reported
 * as not found instead of an empty list, so clients can tell a typo from an empty level.
 */
public class CatalogService implements BrowseGeographyUseCase, BrowseCampusUseCase {

    private final GeographyCatalogPort geography;
    private final CampusCatalogPort campus;

    public CatalogService(GeographyCatalogPort geography, CampusCatalogPort campus) {
        this.geography = geography;
        this.campus = campus;
    }

    @Override
    public List<Province> listProvinces() {
        return geography.findProvinces();
    }

    @Override
    public List<Canton> listCantons(String provinceCode) {
        if (!geography.provinceExists(provinceCode)) {
            throw new CatalogEntryNotFoundException("Province", provinceCode);
        }
        return geography.findCantons(provinceCode);
    }

    @Override
    public List<Parish> listParishes(String cantonCode) {
        if (!geography.cantonExists(cantonCode)) {
            throw new CatalogEntryNotFoundException("Canton", cantonCode);
        }
        return geography.findParishes(cantonCode);
    }

    @Override
    public ParishLocation getParish(String parishCode) {
        return geography.findParishLocation(parishCode)
                .orElseThrow(() -> new CatalogEntryNotFoundException("Parish", parishCode));
    }

    @Override
    public List<Faculty> listFaculties() {
        return campus.findFaculties();
    }

    @Override
    public Faculty getFaculty(String facultyCode) {
        return campus.findFaculty(facultyCode)
                .orElseThrow(() -> new CatalogEntryNotFoundException("Faculty", facultyCode));
    }

    @Override
    public List<Building> listBuildings(String facultyCode) {
        getFaculty(facultyCode);
        return campus.findBuildings(facultyCode);
    }

    @Override
    public List<Room> listRooms(String buildingCode) {
        if (!campus.buildingExists(buildingCode)) {
            throw new CatalogEntryNotFoundException("Building", buildingCode);
        }
        return campus.findRooms(buildingCode);
    }
}
