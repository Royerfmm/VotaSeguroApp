package com.votaseguro.votingdistrict.application.port.out;

import com.votaseguro.votingdistrict.domain.Building;
import com.votaseguro.votingdistrict.domain.Faculty;
import com.votaseguro.votingdistrict.domain.Room;
import java.util.List;
import java.util.Optional;

public interface CampusCatalogPort {

    List<Faculty> findFaculties();

    Optional<Faculty> findFaculty(String facultyCode);

    List<Building> findBuildings(String facultyCode);

    boolean buildingExists(String buildingCode);

    List<Room> findRooms(String buildingCode);
}
