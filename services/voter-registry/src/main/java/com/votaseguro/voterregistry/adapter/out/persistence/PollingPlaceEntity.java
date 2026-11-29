package com.votaseguro.voterregistry.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "polling_places")
public class PollingPlaceEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 255)
    private String address;

    @Column(nullable = false, length = 100)
    private String canton;

    @Column(nullable = false, length = 100)
    private String province;

    protected PollingPlaceEntity() {
    }

    public PollingPlaceEntity(UUID id, String code, String name, String address, String canton, String province) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.address = address;
        this.canton = canton;
        this.province = province;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public String getCanton() {
        return canton;
    }

    public String getProvince() {
        return province;
    }
}
