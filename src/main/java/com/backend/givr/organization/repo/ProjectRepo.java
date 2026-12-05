package com.backend.givr.organization.repo;

import com.backend.givr.organization.entity.Organization;
import com.backend.givr.shared.entity.Creator;
import com.backend.givr.shared.entity.projects.Project;
import com.backend.givr.shared.enums.ProjectStatus;
import com.backend.givr.shared.enums.ReviewStatus;
import com.backend.givr.volunteer.entity.Volunteer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ProjectRepo extends JpaRepository<Project, Long> {
    List<Project> findAllByOrganizationOrderByCreatedAtAsc(Organization organization);

    Optional<Project> findByProjectIdAndOrganization(Long projectId, Organization organization);

    List<Project> findAllByStatus(ProjectStatus projectStatus);

    Page<Project> findAllByStatusAndDeadlineAfter(ProjectStatus projectStatus, LocalDate deadline, Pageable pageable);
    @Query("""
            SELECT p from Project p
            WHERE p.deadline < :today
            """)
    List<Project> findExpiredProjects(LocalDate today);

    @Query("""
            SELECT p from Project p
            WHERE :weekFromToday >  p.endDate
            """)
    List<Project> findClosingProjects(LocalDate weekFromToday);

    @Query("""
    SELECT p
    FROM Project p
    WHERE p.location.state = :state
    AND p.status = :status
    AND EXISTS (
        SELECT 1
        FROM Volunteer v
        JOIN v.skills vs
        JOIN p.requiredSkills ps
        WHERE v = :volunteer
        AND ps = vs
    )
""")
    List<Project> findProjectsWithAnyMatchingSkill(Volunteer volunteer, String state, ProjectStatus status);

    List<Project> findAllByOrganizationAndStatus(Organization organization, ProjectStatus status);

    List<Project> findAllByOrganizationAndStatusNot(Organization organization, ProjectStatus projectStatus);

    Optional<Project> findByProjectIdAndStatusNot(Long projectId, ProjectStatus status);

    long countByCreatorAndReviewStatusAndStatus(Creator creator, ReviewStatus reviewStatus, ProjectStatus status);

    long countByOrganizationAndStatus(Organization organization, ProjectStatus projectStatus);

    @Query("""
            SELECT p from Project p
            LEFT JOIN p.creator c
            where p.projectId = :projectId
            AND ( c.organization = :organization OR p.organization=:organization)
            AND p.status <> :status
            
            """)
    Optional<Project> findByProjectIdAndOrganizationAndStatusNot(@Param("projectId") Long projectId, @Param("organization") Organization organization, @Param("status") ProjectStatus projectStatus);
}
