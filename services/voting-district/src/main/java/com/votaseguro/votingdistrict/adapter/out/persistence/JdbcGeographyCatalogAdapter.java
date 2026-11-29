package com.votaseguro.votingdistrict.adapter.out.persistence;

import com.votaseguro.votingdistrict.application.port.out.GeographyCatalogPort;
import com.votaseguro.votingdistrict.domain.Canton;
import com.votaseguro.votingdistrict.domain.Parish;
import com.votaseguro.votingdistrict.domain.ParishLocation;
import com.votaseguro.votingdistrict.domain.ParishType;
import com.votaseguro.votingdistrict.domain.Province;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Reads the INEC catalog from MySQL. The catalog is read-only for the application: it changes only through
 * Flyway migrations.
 */
@Component
public class JdbcGeographyCatalogAdapter implements GeographyCatalogPort {

    private final JdbcClient jdbc;

    public JdbcGeographyCatalogAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Province> findProvinces() {
        return jdbc.sql("SELECT code, name FROM provinces ORDER BY name")
                .query((rs, row) -> new Province(rs.getString("code"), rs.getString("name")))
                .list();
    }

    @Override
    public boolean provinceExists(String provinceCode) {
        return exists("SELECT COUNT(*) FROM provinces WHERE code = ?", provinceCode);
    }

    @Override
    public List<Canton> findCantons(String provinceCode) {
        return jdbc.sql("SELECT code, name, province_code FROM cantons WHERE province_code = ? ORDER BY name")
                .param(provinceCode)
                .query((rs, row) -> new Canton(rs.getString("code"), rs.getString("name"),
                        rs.getString("province_code")))
                .list();
    }

    @Override
    public boolean cantonExists(String cantonCode) {
        return exists("SELECT COUNT(*) FROM cantons WHERE code = ?", cantonCode);
    }

    @Override
    public List<Parish> findParishes(String cantonCode) {
        return jdbc.sql("""
                        SELECT code, name, canton_code, parish_type FROM parishes
                        WHERE canton_code = ? ORDER BY parish_type DESC, name""")
                .param(cantonCode)
                .query((rs, row) -> new Parish(rs.getString("code"), rs.getString("name"),
                        rs.getString("canton_code"), ParishType.valueOf(rs.getString("parish_type"))))
                .list();
    }

    @Override
    public Optional<ParishLocation> findParishLocation(String parishCode) {
        return jdbc.sql("""
                        SELECT p.code, p.name, p.canton_code, p.parish_type,
                               c.name AS canton_name, c.province_code, v.name AS province_name
                        FROM parishes p
                        JOIN cantons c ON c.code = p.canton_code
                        JOIN provinces v ON v.code = c.province_code
                        WHERE p.code = ?""")
                .param(parishCode)
                .query((rs, row) -> new ParishLocation(
                        new Parish(rs.getString("code"), rs.getString("name"), rs.getString("canton_code"),
                                ParishType.valueOf(rs.getString("parish_type"))),
                        new Canton(rs.getString("canton_code"), rs.getString("canton_name"),
                                rs.getString("province_code")),
                        new Province(rs.getString("province_code"), rs.getString("province_name"))))
                .optional();
    }

    private boolean exists(String sql, String code) {
        Integer count = jdbc.sql(sql).param(code).query(Integer.class).single();
        return count != null && count > 0;
    }
}
