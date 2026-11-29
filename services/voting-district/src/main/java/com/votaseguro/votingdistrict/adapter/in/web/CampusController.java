package com.votaseguro.votingdistrict.adapter.in.web;

import com.votaseguro.votingdistrict.adapter.in.web.dto.CatalogResponses.CatalogItem;
import com.votaseguro.votingdistrict.adapter.in.web.dto.CatalogResponses.RoomItem;
import com.votaseguro.votingdistrict.application.port.in.BrowseCampusUseCase;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * UCE campus catalog, browsed level by level: faculty, then building, then classroom.
 */
@RestController
@RequestMapping("/v1")
public class CampusController {

    private final BrowseCampusUseCase campus;

    public CampusController(BrowseCampusUseCase campus) {
        this.campus = campus;
    }

    @GetMapping("/faculties")
    public ResponseEntity<List<CatalogItem>> faculties() {
        return CatalogCache.ok(campus.listFaculties().stream().map(CatalogItem::from).toList());
    }

    @GetMapping("/faculties/{facultyCode}")
    public ResponseEntity<CatalogItem> faculty(@PathVariable String facultyCode) {
        return CatalogCache.ok(CatalogItem.from(campus.getFaculty(facultyCode)));
    }

    @GetMapping("/faculties/{facultyCode}/buildings")
    public ResponseEntity<List<CatalogItem>> buildings(@PathVariable String facultyCode) {
        return CatalogCache.ok(campus.listBuildings(facultyCode).stream().map(CatalogItem::from).toList());
    }

    @GetMapping("/buildings/{buildingCode}/rooms")
    public ResponseEntity<List<RoomItem>> rooms(@PathVariable String buildingCode) {
        return CatalogCache.ok(campus.listRooms(buildingCode).stream().map(RoomItem::from).toList());
    }
}
