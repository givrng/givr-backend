package com.backend.givr.shared.service;
import com.backend.givr.organization.entity.Organization;
import com.backend.givr.organization.entity.VerificationPayment;
import com.backend.givr.organization.repo.VerificationPaymentRepo;
import com.backend.givr.organization.security.OrganizationDetailsService;
import com.backend.givr.shared.dtos.TransactionStatus;
import com.backend.givr.shared.email.EmailService;
import com.backend.givr.shared.entity.GivrTransaction;
import com.backend.givr.shared.entity.projects.Initiative;
import com.backend.givr.shared.entity.projects.Project;
import com.backend.givr.shared.enums.ReviewStatus;
import com.backend.givr.shared.enums.TransactionType;
import com.backend.givr.shared.enums.VerificationStatus;
import com.backend.givr.shared.exceptions.UnknownPaymentPrefixException;
import com.backend.givr.shared.repo.GivrTransactionRepo;
import com.backend.givr.shared.repo.OrganizationVerificationSessionRepo;
import com.backend.givr.volunteer.entity.Volunteer;
import com.backend.givr.volunteer.service.VolunteerVerificationSessionService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;


/**
 * Payment service handles verification of payment to PayStack, initiates verifications, and notifies users*/
@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentService {

    private final ObjectMapper mapper;
    private final OrganizationDetailsService detailsService;
    private final EmailService emailService;
    private final EntityManager manager;

    private final VerificationWorker verificationWorker;
    private final VerificationPaymentRepo repo;
    private final GivrTransactionRepo givrTransactionRepo;
    private final OrganizationVerificationSessionRepo verificationSessionRepo;
    private final PaymentServiceHelper helper;
    private final VolunteerVerificationSessionService volunteerVerificationSessionService;


    /**
     * Verification payment was successful*/
    @Transactional
    public void handleSuccessfulPaymentCollection(String payload) throws JsonProcessingException {
        JsonNode node = mapper.readTree(payload);
        JsonNode eventData = node.path("data");
        processSuccessfulPaymentData(eventData);
    }


    @Transactional
    public void handleFailedPaymentCollect(String body) throws JsonProcessingException {
        JsonNode node = mapper.readTree(body);
        JsonNode eventData = node.path("data");

        String merchantRef = eventData.path("reference").asText().trim();
        log.info("Failed transaction for MerchantId {}", merchantRef);

        VerificationPayment payment = repo.findByMerchantRefId(merchantRef).orElseThrow();
        String transactionRef = payment.getTransactionRef();
        payment.updateStatus(TransactionStatus.FAILED);

        if(transactionRef.startsWith("Project")){
            helper.failedTransaction(payment);
        }
    }

    private void processSuccessfulPaymentData(JsonNode eventData){

        String merchantRef = eventData.path("reference").asText().trim();
        double amountPaid = eventData.path("amount").asDouble();
        log.info("MerchantId {}", merchantRef);

        VerificationPayment payment;
        try{
           payment = repo.findByMerchantRefId(merchantRef).orElseThrow();
        } catch (RuntimeException e) {
            log.error("Failed to fetch payment corresponding to merchant reference {}", merchantRef);
            return;
        }

        String transactionRef = payment.getTransactionRef();
        if(!payment.updateStatus(TransactionStatus.SUCCESSFUL)){
            log.warn("Ignoring success webhook for {} in state {}", merchantRef, payment.getStatus());
            return;
        }
        payment.setAmountPaid(new BigDecimal(amountPaid));
        String email;

        if(transactionRef.startsWith("ORG")){
            Organization organization = manager.getReference(payment.getOrganization());
            organization.setStatus(VerificationStatus.PENDING);
            email = detailsService.getEmail(payment.getOrganization());
            var session = verificationSessionRepo.findByOrganization(organization);
            helper.createGivrTransaction(payment, TransactionType.ORGANIZATION_PAYMENT);
            session.ifPresent(verificationWorker::verifyContactPersonInformation);
        } else if (transactionRef.startsWith("VOL")) {
            Volunteer volunteer = manager.getReference(payment.getVolunteer());
            volunteer.setVerificationStatus(VerificationStatus.PENDING);
            email = volunteer.getEmail();

            var session = volunteerVerificationSessionService.getVerificationSessionBySessionId(payment.extractVolunteerVerificationSession());
            helper.createGivrTransaction(payment, TransactionType.VOLUNTEER_PAYMENT);
            try{
                emailService.sendOnboardingPaymentConfirmed(volunteer.getFirstname(),
                        payment.getAmount().toPlainString(), payment.getTransactionRef(), "", email);
            }catch (RuntimeException e){
                log.error("Failed to send onboarding notification because {}", e.getLocalizedMessage());
            }
            session.ifPresent(s-> verificationWorker.verifyVolunteer(s, payment));
        } else if (transactionRef.startsWith("Project")) {
            Project project = (Project) Hibernate.unproxy(payment.getProject());

            if (project instanceof Initiative initiative){
                email = project.getCreator().getIndividual().getEmail();
                helper.confirmAndPublish(payment,initiative);
            } else
                email = detailsService.getEmail(project.getCreator().getOrganization());

            helper.createGivrTransaction(payment, TransactionType.INITIATIVE_CREATION);
        } else throw new UnknownPaymentPrefixException(String.format("Unknown transactionRef: %s", transactionRef));

        emailService.sendVerificationStatusUpdate(email, email, ReviewStatus.Pending, "");
    }



    private void handleSuccessfulTransaction(){

    }

    private void handleFailedTransaction(){

    }

}
