package com.votaseguro.votingdistrict.adapter.in.web;

import com.votaseguro.votingdistrict.adapter.in.web.dto.CatalogResponses.CatalogItem;
import com.votaseguro.votingdistrict.adapter.in.web.dto.CatalogResponses.ParishItem;
import com.votaseguro.votingdistrict.adapter.in.web.dto.CatalogResponses.ParishLocationResponse;
import com.votaseguro.votingdistrict.application.port.in.BrowseGeographyUseCase;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * INEC territorial catalog, browsed level by level: province, then canton, then parish.
 */
@RestController
@RequestMapping("/v1")
public class GeographyController {

    private final BrowseGeographyUseCase geography;

    public GeographyController(BrowseGeographyUseCase geography) {
        this.geography = geography;
    }

    @GetMapping("/provinces")
    public ResponseEntity<List<CatalogItem>> provinces() {
        return CatalogCache.ok(geography.listProvinces().stream().map(CatalogItem::from).toList());
    }

    @GetMapping("/provinces/{provinceCode}/cantons")
    public ResponseEntity<List<CatalogItem>> cantons(@PathVariable String provinceCode) {
        return CatalogCache.ok(geography.listCantons(provinceCode).stream().map(CatalogItem::from).toList());
    }

    @GetMapping("/cantons/{cantonCode}/parishes")
    public ResponseEntity<List<ParishItem>> parishes(@PathVariable String cantonCode) {
        return CatalogCache.ok(geography.listParishes(cantonCode).stream().map(ParishItem::from).toList());
    }

    @GetMapping("/parishes/{parishCode}")
    public ResponseEntity<ParishLocationResponse> parish(@PathVariable String parishCode) {
        return CatalogCache.ok(ParishLocationResponse.from(geography.getParish(parishCode)));
    }
}
