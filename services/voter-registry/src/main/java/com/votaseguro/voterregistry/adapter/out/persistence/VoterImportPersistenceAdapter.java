package com.votaseguro.voterregistry.adapter.out.persistence;

import com.votaseguro.voterregistry.application.port.out.VoterImportRepositoryPort;
import com.votaseguro.voterregistry.domain.model.Voter;
import com.votaseguro.voterregistry.domain.model.VoterImport;
import com.votaseguro.voterregistry.domain.model.VoterImport.AccountProgress;
import com.votaseguro.voterregistry.domain.model.VoterImport.RowIssue;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class VoterImportPersistenceAdapter implements VoterImportRepositoryPort {

    private final VoterImportJpaRepository imports;
    private final VoterJpaRepository voters;

    VoterImportPersistenceAdapter(VoterImportJpaRepository imports, VoterJpaRepository voters) {
        this.imports = imports;
        this.voters = voters;
    }

    @Override
    @Transactional
    public VoterImport saveWithVoters(VoterImport voterImport, List<Voter> newVoters) {
        List<VoterImportErrorEntity> errors = voterImport.errors().stream()
                .map(error -> new VoterImportErrorEntity(error.line(), error.field(), error.code(), error.message()))
                .toList();
        imports.save(new VoterImportEntity(voterImport.id(), voterImport.fileName(), voterImport.totalRows(),
                voterImport.importedRows(), voterImport.rejectedRows(), voterImport.createdBy(),
                voterImport.createdAt(), errors));
        voters.saveAll(newVoters.stream().map(voter -> VoterPersistenceAdapter.toEntity(voter).markNew()).toList());
        return voterImport;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VoterImport> findById(UUID id) {
        return imports.findById(id).map(entity -> new VoterImport(entity.getId(), entity.getFileName(), false,
                entity.getTotalRows(), entity.getImportedRows(), entity.getRejectedRows(),
                entity.getErrors().stream()
                        .map(error -> new RowIssue(error.getLineNumber(), error.getField(), error.getCode(),
                                error.getMessage()))
                        .toList(),
                AccountProgress.NONE, entity.getCreatedBy(), entity.getCreatedAt()));
    }
}
