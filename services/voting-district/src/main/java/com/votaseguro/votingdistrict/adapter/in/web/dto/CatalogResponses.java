package com.votaseguro.votingdistrict.adapter.in.web.dto;

import com.votaseguro.votingdistrict.domain.Building;
import com.votaseguro.votingdistrict.domain.Canton;
import com.votaseguro.votingdistrict.domain.Faculty;
import com.votaseguro.votingdistrict.domain.Parish;
import com.votaseguro.votingdistrict.domain.ParishLocation;
import com.votaseguro.votingdistrict.domain.Province;
import com.votaseguro.votingdistrict.domain.Room;

/**
 * Response bodies of the catalog API.
 */
public final class CatalogResponses {

    private CatalogResponses() {
    }

    /** Generic item of a catalog level: province, canton, faculty or building. */
    public record CatalogItem(String code, String name) {

        public static CatalogItem from(Province province) {
            return new CatalogItem(province.code(), province.name());
        }

        public static CatalogItem from(Canton canton) {
            return new CatalogItem(canton.code(), canton.name());
        }

        public static CatalogItem from(Faculty faculty) {
            return new CatalogItem(faculty.code(), faculty.name());
        }

        public static CatalogItem from(Building building) {
            return new CatalogItem(building.code(), building.name());
        }
    }

    public record ParishItem(String code, String name, String type) {

        public static ParishItem from(Parish parish) {
            return new ParishItem(parish.code(), parish.name(), parish.type().name());
        }
    }

    public record RoomItem(String code, String name, int capacity) {

        public static RoomItem from(Room room) {
            return new RoomItem(room.code(), room.name(), room.capacity());
        }
    }

    /** A parish with its canton and province, so a client can show the full location from one code. */
    public record ParishLocationResponse(String code, String name, String type, CatalogItem canton,
                                         CatalogItem province) {

        public static ParishLocationResponse from(ParishLocation location) {
            return new ParishLocationResponse(location.parish().code(), location.parish().name(),
                    location.parish().type().name(), CatalogItem.from(location.canton()),
                    CatalogItem.from(location.province()));
        }
    }
}
