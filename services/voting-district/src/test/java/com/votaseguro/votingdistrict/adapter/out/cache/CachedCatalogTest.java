package com.votaseguro.votingdistrict.adapter.out.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.votaseguro.votingdistrict.application.port.out.CampusCatalogPort;
import com.votaseguro.votingdistrict.application.port.out.GeographyCatalogPort;
import com.votaseguro.votingdistrict.domain.Building;
import com.votaseguro.votingdistrict.domain.Canton;
import com.votaseguro.votingdistrict.domain.Faculty;
import com.votaseguro.votingdistrict.domain.Parish;
import com.votaseguro.votingdistrict.domain.ParishLocation;
import com.votaseguro.votingdistrict.domain.Province;
import com.votaseguro.votingdistrict.domain.Room;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CachedCatalogTest {

    private final CountingGeography geography = new CountingGeography();
    private final CountingCampus campus = new CountingCampus();
    private final CachedGeographyCatalog cachedGeography = new CachedGeographyCatalog(geography);
    private final CachedCampusCatalog cachedCampus = new CachedCampusCatalog(campus);

    @Test
    void readsTheProvincesOnlyOnce() {
        cachedGeography.findProvinces();
        cachedGeography.findProvinces();

        assertThat(cachedGeography.findProvinces()).containsExactly(new Province("17", "Pichincha"));
        assertThat(geography.calls.get()).isEqualTo(1);
    }

    @Test
    void remembersExistingCodesButAsksAgainForUnknownOnes() {
        assertThat(cachedGeography.provinceExists("17")).isTrue();
        assertThat(cachedGeography.provinceExists("17")).isTrue();
        assertThat(cachedGeography.provinceExists("99")).isFalse();
        assertThat(cachedGeography.provinceExists("99")).isFalse();

        assertThat(geography.calls.get()).isEqualTo(3);
    }

    @Test
    void readsTheBuildingsOfAFacultyOnlyOnce() {
        cachedCampus.findBuildings("FICA");
        cachedCampus.findBuildings("FICA");
        cachedCampus.findFaculties();
        cachedCampus.findFaculties();

        assertThat(campus.calls.get()).isEqualTo(2);
    }

    @Test
    void doesNotRememberAMissingFaculty() {
        assertThat(cachedCampus.findFaculty("NONE")).isEmpty();
        assertThat(cachedCampus.findFaculty("NONE")).isEmpty();
        assertThat(cachedCampus.findFaculty("FICA")).isPresent();
        assertThat(cachedCampus.findFaculty("FICA")).isPresent();

        assertThat(campus.calls.get()).isEqualTo(3);
    }

    private static final class CountingGeography implements GeographyCatalogPort {

        private final AtomicInteger calls = new AtomicInteger();

        @Override
        public List<Province> findProvinces() {
            calls.incrementAndGet();
            return List.of(new Province("17", "Pichincha"));
        }

        @Override
        public boolean provinceExists(String provinceCode) {
            calls.incrementAndGet();
            return "17".equals(provinceCode);
        }

        @Override
        public List<Canton> findCantons(String provinceCode) {
            calls.incrementAndGet();
            return List.of();
        }

        @Override
        public boolean cantonExists(String cantonCode) {
            calls.incrementAndGet();
            return false;
        }

        @Override
        public List<Parish> findParishes(String cantonCode) {
            calls.incrementAndGet();
            return List.of();
        }

        @Override
        public Optional<ParishLocation> findParishLocation(String parishCode) {
            calls.incrementAndGet();
            return Optional.empty();
        }
    }

    private static final class CountingCampus implements CampusCatalogPort {

        private final AtomicInteger calls = new AtomicInteger();

        @Override
        public List<Faculty> findFaculties() {
            calls.incrementAndGet();
            return List.of(new Faculty("FICA", "Facultad de Ingeniería y Ciencias Aplicadas"));
        }

        @Override
        public Optional<Faculty> findFaculty(String facultyCode) {
            calls.incrementAndGet();
            return "FICA".equals(facultyCode)
                    ? Optional.of(new Faculty("FICA", "Facultad de Ingeniería y Ciencias Aplicadas"))
                    : Optional.empty();
        }

        @Override
        public List<Building> findBuildings(String facultyCode) {
            calls.incrementAndGet();
            return List.of(new Building("FICA-EA", "Edificio A", "FICA"));
        }

        @Override
        public boolean buildingExists(String buildingCode) {
            calls.incrementAndGet();
            return true;
        }

        @Override
        public List<Room> findRooms(String buildingCode) {
            calls.incrementAndGet();
            return List.of();
        }
    }
}
