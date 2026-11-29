package com.votaseguro.votingdistrict.adapter.out.persistence;

import com.votaseguro.votingdistrict.application.port.out.CampusCatalogPort;
import com.votaseguro.votingdistrict.domain.Building;
import com.votaseguro.votingdistrict.domain.Faculty;
import com.votaseguro.votingdistrict.domain.Room;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Reads the UCE campus catalog (faculty, building, classroom) from MySQL.
 */
@Component
public class JdbcCampusCatalogAdapter implements CampusCatalogPort {

    private final JdbcClient jdbc;

    public JdbcCampusCatalogAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Faculty> findFaculties() {
        return jdbc.sql("SELECT code, name FROM faculties ORDER BY name")
                .query((rs, row) -> new Faculty(rs.getString("code"), rs.getString("name")))
                .list();
    }

    @Override
    public Optional<Faculty> findFaculty(String facultyCode) {
        return jdbc.sql("SELECT code, name FROM faculties WHERE code = ?")
                .param(facultyCode)
                .query((rs, row) -> new Faculty(rs.getString("code"), rs.getString("name")))
                .optional();
    }

    @Override
    public List<Building> findBuildings(String facultyCode) {
        return jdbc.sql("SELECT code, name, faculty_code FROM buildings WHERE faculty_code = ? ORDER BY name")
                .param(facultyCode)
                .query((rs, row) -> new Building(rs.getString("code"), rs.getString("name"),
                        rs.getString("faculty_code")))
                .list();
    }

    @Override
    public boolean buildingExists(String buildingCode) {
        Integer count = jdbc.sql("SELECT COUNT(*) FROM buildings WHERE code = ?").param(buildingCode)
                .query(Integer.class).single();
        return count != null && count > 0;
    }

    @Override
    public List<Room> findRooms(String buildingCode) {
        return jdbc.sql("SELECT code, name, building_code, capacity FROM rooms WHERE building_code = ? ORDER BY code")
                .param(buildingCode)
                .query((rs, row) -> new Room(rs.getString("code"), rs.getString("name"),
                        rs.getString("building_code"), rs.getInt("capacity")))
                .list();
    }
}
