package com.votaseguro.voterregistry.adapter.out.persistence;

import com.votaseguro.voterregistry.domain.model.AccountStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface VoterJpaRepository extends JpaRepository<VoterEntity, UUID>, JpaSpecificationExecutor<VoterEntity> {

    Optional<VoterEntity> findByNationalId(String nationalId);

    /**
     * Search page with the polling place of each voter in the same query, instead of one extra query per polling
     * place.
     */
    @Override
    @EntityGraph(attributePaths = "pollingPlace")
    Page<VoterEntity> findAll(Specification<VoterEntity> spec, Pageable pageable);

    boolean existsByNationalId(String nationalId);

    @Query("select v.nationalId from VoterEntity v where v.nationalId in :nationalIds")
    List<String> findExistingNationalIds(@Param("nationalIds") Collection<String> nationalIds);

    @Query("select v.nationalId from VoterEntity v where v.accountStatus in :statuses order by v.createdAt")
    List<String> findNationalIdsByAccountStatus(@Param("statuses") Collection<AccountStatus> statuses,
                                                Pageable pageable);

    @Query("select v.accountStatus, count(v) from VoterEntity v where v.importId = :importId group by v.accountStatus")
    List<Object[]> countAccountStatusByImport(@Param("importId") UUID importId);
}
