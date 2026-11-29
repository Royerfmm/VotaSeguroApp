package com.votaseguro.votingdistrict.application.port.in;

import com.votaseguro.votingdistrict.domain.Building;
import com.votaseguro.votingdistrict.domain.Faculty;
import com.votaseguro.votingdistrict.domain.Room;
import java.util.List;

/**
 * Read access to the UCE campus catalog: faculty, building and classroom.
 */
public interface BrowseCampusUseCase {

    List<Faculty> listFaculties();

    Faculty getFaculty(String facultyCode);

    List<Building> listBuildings(String facultyCode);

    List<Room> listRooms(String buildingCode);
}
