package com.votaseguro.votingdistrict.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.votaseguro.votingdistrict.application.port.out.CampusCatalogPort;
import com.votaseguro.votingdistrict.application.port.out.GeographyCatalogPort;
import com.votaseguro.votingdistrict.domain.Building;
import com.votaseguro.votingdistrict.domain.Canton;
import com.votaseguro.votingdistrict.domain.CatalogEntryNotFoundException;
import com.votaseguro.votingdistrict.domain.Faculty;
import com.votaseguro.votingdistrict.domain.Parish;
import com.votaseguro.votingdistrict.domain.ParishLocation;
import com.votaseguro.votingdistrict.domain.ParishType;
import com.votaseguro.votingdistrict.domain.Province;
import com.votaseguro.votingdistrict.domain.Room;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CatalogServiceTest {

    private static final Province PICHINCHA = new Province("17", "Pichincha");
    private static final Canton QUITO = new Canton("1701", "Quito", "17");
    private static final Parish CUMBAYA = new Parish("170157", "Cumbayá", "1701", ParishType.RURAL);
    private static final Faculty FICA = new Faculty("FICA", "Facultad de Ingeniería y Ciencias Aplicadas");
    private static final Building BUILDING = new Building("FICA-EA", "Edificio A", "FICA");

    private final CatalogService service = new CatalogService(new FakeGeography(), new FakeCampus());

    @Test
    void listsCantonsOfAnExistingProvince() {
        assertThat(service.listCantons("17")).containsExactly(QUITO);
    }

    @Test
    void unknownProvinceIsNotFoundInsteadOfAnEmptyList() {
        assertThatThrownBy(() -> service.listCantons("99"))
                .isInstanceOf(CatalogEntryNotFoundException.class)
                .hasMessageContaining("Province 99");
    }

    @Test
    void unknownCantonIsNotFound() {
        assertThatThrownBy(() -> service.listParishes("9999")).isInstanceOf(CatalogEntryNotFoundException.class);
    }

    @Test
    void parishComesWithCantonAndProvince() {
        ParishLocation location = service.getParish("170157");

        assertThat(location.canton()).isEqualTo(QUITO);
        assertThat(location.province()).isEqualTo(PICHINCHA);
    }

    @Test
    void unknownParishIsNotFound() {
        assertThatThrownBy(() -> service.getParish("000000")).isInstanceOf(CatalogEntryNotFoundException.class);
    }

    @Test
    void buildingsOfUnknownFacultyAreNotFound() {
        assertThatThrownBy(() -> service.listBuildings("NOPE"))
                .isInstanceOf(CatalogEntryNotFoundException.class)
                .hasMessageContaining("Faculty NOPE");
    }

    @Test
    void listsRoomsOfAnExistingBuilding() {
        assertThat(service.listRooms("FICA-EA")).hasSize(1);
        assertThatThrownBy(() -> service.listRooms("FICA-EZ")).isInstanceOf(CatalogEntryNotFoundException.class);
    }

    private static final class FakeGeography implements GeographyCatalogPort {

        @Override
        public List<Province> findProvinces() {
            return List.of(PICHINCHA);
        }

        @Override
        public boolean provinceExists(String provinceCode) {
            return PICHINCHA.code().equals(provinceCode);
        }

        @Override
        public List<Canton> findCantons(String provinceCode) {
            return List.of(QUITO);
        }

        @Override
        public boolean cantonExists(String cantonCode) {
            return QUITO.code().equals(cantonCode);
        }

        @Override
        public List<Parish> findParishes(String cantonCode) {
            return List.of(CUMBAYA);
        }

        @Override
        public Optional<ParishLocation> findParishLocation(String parishCode) {
            return CUMBAYA.code().equals(parishCode)
                    ? Optional.of(new ParishLocation(CUMBAYA, QUITO, PICHINCHA))
                    : Optional.empty();
        }
    }

    private static final class FakeCampus implements CampusCatalogPort {

        @Override
        public List<Faculty> findFaculties() {
            return List.of(FICA);
        }

        @Override
        public Optional<Faculty> findFaculty(String facultyCode) {
            return FICA.code().equals(facultyCode) ? Optional.of(FICA) : Optional.empty();
        }

        @Override
        public List<Building> findBuildings(String facultyCode) {
            return List.of(BUILDING);
        }

        @Override
        public boolean buildingExists(String buildingCode) {
            return BUILDING.code().equals(buildingCode);
        }

        @Override
        public List<Room> findRooms(String buildingCode) {
            return List.of(new Room("FICA-EA-101", "Aula 101", "FICA-EA", 35));
        }
    }
}
