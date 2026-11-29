package com.votaseguro.voterregistry.adapter.out.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "voter_imports")
public class VoterImportEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "total_rows", nullable = false)
    private int totalRows;

    @Column(name = "imported_rows", nullable = false)
    private int importedRows;

    @Column(name = "rejected_rows", nullable = false)
    private int rejectedRows;

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "import_id", nullable = false)
    @OrderBy("lineNumber ASC, id ASC")
    private List<VoterImportErrorEntity> errors = new ArrayList<>();

    @Transient
    private boolean newRow;

    protected VoterImportEntity() {
    }

    VoterImportEntity(UUID id, String fileName, int totalRows, int importedRows, int rejectedRows, String createdBy,
                      Instant createdAt, List<VoterImportErrorEntity> errors) {
        this.id = id;
        this.fileName = fileName;
        this.totalRows = totalRows;
        this.importedRows = importedRows;
        this.rejectedRows = rejectedRows;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.errors = new ArrayList<>(errors);
        this.newRow = true;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return newRow;
    }

    String getFileName() {
        return fileName;
    }

    int getTotalRows() {
        return totalRows;
    }

    int getImportedRows() {
        return importedRows;
    }

    int getRejectedRows() {
        return rejectedRows;
    }

    String getCreatedBy() {
        return createdBy;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    List<VoterImportErrorEntity> getErrors() {
        return errors;
    }
}
