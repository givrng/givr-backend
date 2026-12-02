package com.backend.givr.shared.repo;

import com.backend.givr.organization.entity.VerificationPayment;
import com.backend.givr.shared.dtos.TransactionStatus;
import com.backend.givr.shared.entity.Creator;
import com.backend.givr.shared.entity.ProjectPaymentReceipt;
import com.backend.givr.shared.entity.projects.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

public interface ProjectPaymentReceiptRepo extends JpaRepository<ProjectPaymentReceipt, String> {
    Optional<ProjectPaymentReceipt> findByCreatorAndProject(Creator creator, Project project);

    Optional<ProjectPaymentReceipt> findByPayment(VerificationPayment verificationPayment);

    Optional<ProjectPaymentReceipt> findByProject(Project project);

    @Query("select r.id from ProjectPaymentReceipt r where r.status in :statuses and r.createdAt > :cutoff")
    List<String> findIdsByStatusInAndCreatedAtAfter(List<TransactionStatus> statuses, ZonedDateTime cutoff);
}
