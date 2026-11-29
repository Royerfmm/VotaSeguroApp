package com.votaseguro.voterregistry.adapter.out.persistence;

import com.votaseguro.voterregistry.domain.model.AccountStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "voters")
public class VoterEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "national_id", nullable = false, unique = true, length = 10)
    private String nationalId;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "birth_date", nullable = false)
    private LocalDate birthDate;

    @Column(length = 150)
    private String email;

    @Column(length = 20)
    private String phone;

    @Column(name = "parish_code", length = 6)
    private String parishCode;

    @Column(name = "main_street", length = 150)
    private String mainStreet;

    @Column(name = "secondary_street", length = 150)
    private String secondaryStreet;

    @Column(name = "house_number", length = 20)
    private String houseNumber;

    @Column(name = "address_reference", length = 255)
    private String addressReference;

    @Column(name = "faculty_code", length = 10)
    private String facultyCode;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "polling_place_id")
    private PollingPlaceEntity pollingPlace;

    @Column(name = "table_number")
    private Integer tableNumber;

    @Column(nullable = false)
    private boolean active;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 10)
    private AccountStatus accountStatus;

    @Column(name = "import_id")
    private UUID importId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** True for rows of a bulk import, so they are inserted without a lookup first. */
    @Transient
    private boolean newRow;

    protected VoterEntity() {
    }

    VoterEntity(UUID id, String nationalId, String firstName, String lastName, LocalDate birthDate, String email,
                String phone, String parishCode, String mainStreet, String secondaryStreet, String houseNumber,
                String addressReference, String facultyCode, PollingPlaceEntity pollingPlace, Integer tableNumber,
                boolean active, AccountStatus accountStatus, UUID importId, Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.nationalId = nationalId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.birthDate = birthDate;
        this.email = email;
        this.phone = phone;
        this.parishCode = parishCode;
        this.mainStreet = mainStreet;
        this.secondaryStreet = secondaryStreet;
        this.houseNumber = houseNumber;
        this.addressReference = addressReference;
        this.facultyCode = facultyCode;
        this.pollingPlace = pollingPlace;
        this.tableNumber = tableNumber;
        this.active = active;
        this.accountStatus = accountStatus;
        this.importId = importId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    VoterEntity markNew() {
        this.newRow = true;
        return this;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return newRow;
    }

    String getNationalId() {
        return nationalId;
    }

    String getFirstName() {
        return firstName;
    }

    String getLastName() {
        return lastName;
    }

    LocalDate getBirthDate() {
        return birthDate;
    }

    String getEmail() {
        return email;
    }

    String getPhone() {
        return phone;
    }

    String getParishCode() {
        return parishCode;
    }

    String getMainStreet() {
        return mainStreet;
    }

    String getSecondaryStreet() {
        return secondaryStreet;
    }

    String getHouseNumber() {
        return houseNumber;
    }

    String getAddressReference() {
        return addressReference;
    }

    String getFacultyCode() {
        return facultyCode;
    }

    PollingPlaceEntity getPollingPlace() {
        return pollingPlace;
    }

    Integer getTableNumber() {
        return tableNumber;
    }

    boolean isActive() {
        return active;
    }

    AccountStatus getAccountStatus() {
        return accountStatus;
    }

    UUID getImportId() {
        return importId;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
