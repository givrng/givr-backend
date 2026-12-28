package com.backend.givr.shared.repo;

import com.backend.givr.organization.entity.Organization;
import com.backend.givr.shared.entity.OrganizationVerificationSession;
import com.backend.givr.shared.enums.ReviewStatus;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrganizationVerificationSessionRepo extends JpaRepository<OrganizationVerificationSession, Long> {
    Optional<OrganizationVerificationSession> findByOrganization(Organization organization);

    @Nullable
    @Query(value = """
    SELECT ov from OrganizationVerificationSession ov
        JOIN ov.organization o
            where o.status IS NOT Null
                AND ov.reviewStatus =:status
    """, countQuery = """
            SELECT count(ov) from OrganizationVerificationSession ov
        JOIN ov.organization o
            where o.status IS NOT Null
                AND ov.reviewStatus =:status
            """)
    Page<OrganizationVerificationSession> findByReviewStatus(@Param("status") ReviewStatus status, Pageable pageable);

    @Query(value = """
    SELECT ov from OrganizationVerificationSession ov
        JOIN ov.organization o
            where o.status is not null
    """, countQuery = """
            SELECT ov from OrganizationVerificationSession ov
            JOIN ov.organization o
                where o.status is not null
            """)
    Page<OrganizationVerificationSession> getAll(Pageable pageable);
}
