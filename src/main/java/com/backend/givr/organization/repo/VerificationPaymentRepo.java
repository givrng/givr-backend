package com.backend.givr.organization.repo;

import com.backend.givr.organization.entity.VerificationPayment;
import com.backend.givr.shared.entity.projects.Initiative;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VerificationPaymentRepo extends JpaRepository<VerificationPayment, Long> {
    Optional<VerificationPayment> findByMerchantRefId(String transactionRef);

    Optional<VerificationPayment> findByProject(Initiative initiative);

    Optional<VerificationPayment> findFirstByProjectOrderByCreatedAtDesc(Initiative initiative);

}
