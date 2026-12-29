package com.backend.givr.organization.entity;

import com.backend.givr.shared.dtos.TransactionStatus;
import com.backend.givr.shared.dtos.VerificationPaymentDto;
import com.backend.givr.shared.entity.projects.Project;
import com.backend.givr.shared.enums.Merchant;
import com.backend.givr.shared.enums.PaymentMethod;
import com.backend.givr.volunteer.entity.Volunteer;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Entity
@NoArgsConstructor
@Slf4j
@Getter
@Table(indexes = {@Index(unique = true, name = "ind_merchant", columnList = "merchantRefId")})
public class VerificationPayment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long paymentId;

    @ManyToOne
    private Organization organization;
    @ManyToOne
    private Volunteer volunteer;

    @ManyToOne(fetch = FetchType.LAZY)
    private Project project;

    @Enumerated(EnumType.STRING)
    private TransactionStatus status;

    @Column(nullable = false)
    private BigDecimal amount;

    @Setter
    private BigDecimal amountPaid;

    private LocalDateTime createdAt;

    private String description;

    @Setter
    private String merchantRefId;

    @Column(nullable = false)
    private String transactionRef;

    @Setter
    private String authorizationUrl;

    @Setter
    @Enumerated(EnumType.STRING)
    private PaymentMethod paymentMethod;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Merchant merchant;

    @Transient
    @Setter
    private String callbackUrl;
    private LocalDateTime updateAt;

    @PrePersist
    private void setCreatedAt(){
        this.createdAt = LocalDateTime.now(ZoneId.of("Africa/Lagos"));
    }

    @PreUpdate
    private void setUpdateAt(){
        this.updateAt = LocalDateTime.now(ZoneId.of("Africa/Lagos"));
    }

    public String extractVolunteerVerificationSession(){
       if(transactionRef.startsWith("VOL_"))
            return transactionRef.substring(4);
       else
           return null;
    }

    public void updateVolunteerSessionTransactionRef(String sessionId){
        this.transactionRef =  String.format("VOL_%s", sessionId);
    }

    public VerificationPayment(BigDecimal amount, String description, Organization organization){
        this.status = TransactionStatus.PENDING;
        this.amount = amount;
        this.description = description;
        this.merchant = Merchant.PAYSTACK;
        this.organization = organization;
        this.transactionRef = String.format("ORG_%s", UUID.randomUUID());
    }

    public VerificationPayment(BigDecimal amount, String description, Volunteer volunteer){
        this.status = TransactionStatus.PENDING;
        this.amount = amount;
        this.description = description;
        this.merchant = Merchant.PAYSTACK;
        this.volunteer = volunteer;
        this.transactionRef = String.format("VOL_%s", UUID.randomUUID());
    }

    public VerificationPayment(BigDecimal amount, String description, Project project){
        this.status = TransactionStatus.PENDING;
        this.amount = amount;
        this.description = description;
        this.merchant = Merchant.PAYSTACK;
        this.project = project;
        this.transactionRef = String.format("Project_%s", UUID.randomUUID());
    }

    public boolean updateStatus(TransactionStatus status){
        log.info("Attempting to transition from payment-{} from {} to {}", this.paymentId, this.status, status);
        switch (this.status){
            case PENDING -> {
                final List<TransactionStatus> allowedTransitions = List.of(TransactionStatus.FAILED, TransactionStatus.ONGOING, TransactionStatus.SUCCESSFUL);

                if(!allowedTransitions.contains(status))
                    return false;
            }

            case ONGOING -> {
                final List<TransactionStatus> allowedTransitions = List.of(TransactionStatus.FAILED, TransactionStatus.SUCCESSFUL);
                if(!allowedTransitions.contains(status))
                    return false;
            }
            case SUCCESSFUL, FAILED -> {
                return false;
            }
        }
        this.status = status;
        return true;
    }

    public VerificationPaymentDto toVerificationDto(){
        return new VerificationPaymentDto(status, amountPaid==null? amount: amountPaid.movePointLeft(2), transactionRef, createdAt, description, updateAt);
    }
}
