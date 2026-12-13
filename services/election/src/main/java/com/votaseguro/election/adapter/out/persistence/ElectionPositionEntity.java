package com.votaseguro.election.adapter.out.persistence;

import com.votaseguro.election.domain.model.ElectionPosition;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "election_positions")
public class ElectionPositionEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "election_id", nullable = false)
    private ElectionEntity election;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected ElectionPositionEntity() {
    }

    ElectionPositionEntity(ElectionEntity election, ElectionPosition position) {
        this.id = position.id();
        this.election = election;
        update(position);
    }

    UUID getId() {
        return id;
    }

    void update(ElectionPosition position) {
        this.name = position.name();
        this.displayOrder = position.displayOrder();
    }

    ElectionPosition toDomain() {
        return new ElectionPosition(id, name, displayOrder);
    }
}
