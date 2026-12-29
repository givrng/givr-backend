package com.backend.givr.volunteer.repo;

import com.backend.givr.shared.enums.IDType;
import com.backend.givr.shared.enums.ReviewStatus;
import com.backend.givr.volunteer.entity.Volunteer;
import com.backend.givr.volunteer.entity.VolunteerVerificationSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface VolunteerVerificationSessionRepo extends JpaRepository<VolunteerVerificationSession, Long> {
    boolean existsByIdNumberAndIdType(String idNumber, IDType idType);

    Optional<VolunteerVerificationSession> findByVolunteer(Volunteer volunteer);

    Optional<VolunteerVerificationSession> findByIdTypeAndIdNumber(IDType type, String idNumber);

    @Query(
            value = """
        SELECT vp
        FROM VolunteerVerificationSession vp
        JOIN vp.volunteer v
        WHERE v.verificationStatus IS NOT NULL
        AND vp.reviewStatus = :status
        """,
            countQuery = """
        SELECT COUNT(vp)
        FROM VolunteerVerificationSession vp
        JOIN vp.volunteer v
        WHERE v.verificationStatus IS NOT NULL
        AND vp.reviewStatus = :status
        """
    )
    Page<VolunteerVerificationSession> findAllByReviewStatus(
            @Param("status") ReviewStatus status,
            Pageable pageable
    );

    @Query(value = """
    SELECT vp
        FROM VolunteerVerificationSession vp
        JOIN vp.volunteer v
        WHERE v.verificationStatus IS NOT NULL
    """, countQuery = """
            SELECT count(vp)
        FROM VolunteerVerificationSession vp
        JOIN vp.volunteer v
        WHERE v.verificationStatus IS NOT NULL
            """)
    Page<VolunteerVerificationSession> getAll(Pageable pageable);

    Optional<VolunteerVerificationSession> findBySessionId(String sessionId);

}
