package com.votaseguro.votingdistrict.adapter.out.cache;

import com.votaseguro.votingdistrict.application.port.out.GeographyCatalogPort;
import com.votaseguro.votingdistrict.domain.Canton;
import com.votaseguro.votingdistrict.domain.Parish;
import com.votaseguro.votingdistrict.domain.ParishLocation;
import com.votaseguro.votingdistrict.domain.Province;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps the geography catalog in memory. The catalog only changes with a database migration, which always
 * comes with a new release, so entries never expire. Only codes that exist are kept, so unknown codes cannot
 * grow the cache.
 */
public class CachedGeographyCatalog implements GeographyCatalogPort {

    private final GeographyCatalogPort delegate;
    private volatile List<Province> provinces;
    private final Map<String, Boolean> knownProvinces = new ConcurrentHashMap<>();
    private final Map<String, List<Canton>> cantons = new ConcurrentHashMap<>();
    private final Map<String, Boolean> knownCantons = new ConcurrentHashMap<>();
    private final Map<String, List<Parish>> parishes = new ConcurrentHashMap<>();
    private final Map<String, ParishLocation> parishLocations = new ConcurrentHashMap<>();

    public CachedGeographyCatalog(GeographyCatalogPort delegate) {
        this.delegate = delegate;
    }

    @Override
    public List<Province> findProvinces() {
        List<Province> cached = provinces;
        if (cached == null) {
            cached = List.copyOf(delegate.findProvinces());
            provinces = cached;
        }
        return cached;
    }

    @Override
    public boolean provinceExists(String provinceCode) {
        return knownProvinces.containsKey(provinceCode) || remember(knownProvinces, provinceCode,
                delegate.provinceExists(provinceCode));
    }

    @Override
    public List<Canton> findCantons(String provinceCode) {
        return cantons.computeIfAbsent(provinceCode, code -> List.copyOf(delegate.findCantons(code)));
    }

    @Override
    public boolean cantonExists(String cantonCode) {
        return knownCantons.containsKey(cantonCode) || remember(knownCantons, cantonCode,
                delegate.cantonExists(cantonCode));
    }

    @Override
    public List<Parish> findParishes(String cantonCode) {
        return parishes.computeIfAbsent(cantonCode, code -> List.copyOf(delegate.findParishes(code)));
    }

    @Override
    public Optional<ParishLocation> findParishLocation(String parishCode) {
        ParishLocation cached = parishLocations.get(parishCode);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<ParishLocation> found = delegate.findParishLocation(parishCode);
        found.ifPresent(location -> parishLocations.put(parishCode, location));
        return found;
    }

    private static boolean remember(Map<String, Boolean> known, String code, boolean exists) {
        if (exists) {
            known.put(code, Boolean.TRUE);
        }
        return exists;
    }
}
