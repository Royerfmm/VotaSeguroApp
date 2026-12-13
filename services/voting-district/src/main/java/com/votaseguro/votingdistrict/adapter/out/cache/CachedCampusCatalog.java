package com.votaseguro.votingdistrict.adapter.out.cache;

import com.votaseguro.votingdistrict.application.port.out.CampusCatalogPort;
import com.votaseguro.votingdistrict.domain.Building;
import com.votaseguro.votingdistrict.domain.Faculty;
import com.votaseguro.votingdistrict.domain.Room;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps the campus catalog in memory. Like the geography catalog, it only changes with a new release, and
 * only codes that exist are kept.
 */
public class CachedCampusCatalog implements CampusCatalogPort {

    private final CampusCatalogPort delegate;
    private volatile List<Faculty> faculties;
    private final Map<String, Faculty> facultiesByCode = new ConcurrentHashMap<>();
    private final Map<String, List<Building>> buildings = new ConcurrentHashMap<>();
    private final Map<String, Boolean> knownBuildings = new ConcurrentHashMap<>();
    private final Map<String, List<Room>> rooms = new ConcurrentHashMap<>();

    public CachedCampusCatalog(CampusCatalogPort delegate) {
        this.delegate = delegate;
    }

    @Override
    public List<Faculty> findFaculties() {
        List<Faculty> cached = faculties;
        if (cached == null) {
            cached = List.copyOf(delegate.findFaculties());
            faculties = cached;
        }
        return cached;
    }

    @Override
    public Optional<Faculty> findFaculty(String facultyCode) {
        Faculty cached = facultiesByCode.get(facultyCode);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<Faculty> found = delegate.findFaculty(facultyCode);
        found.ifPresent(faculty -> facultiesByCode.put(facultyCode, faculty));
        return found;
    }

    @Override
    public List<Building> findBuildings(String facultyCode) {
        return buildings.computeIfAbsent(facultyCode, code -> List.copyOf(delegate.findBuildings(code)));
    }

    @Override
    public boolean buildingExists(String buildingCode) {
        if (knownBuildings.containsKey(buildingCode)) {
            return true;
        }
        boolean exists = delegate.buildingExists(buildingCode);
        if (exists) {
            knownBuildings.put(buildingCode, Boolean.TRUE);
        }
        return exists;
    }

    @Override
    public List<Room> findRooms(String buildingCode) {
        return rooms.computeIfAbsent(buildingCode, code -> List.copyOf(delegate.findRooms(code)));
    }
}
