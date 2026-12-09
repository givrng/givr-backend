package com.backend.givr.shared.service;

import com.backend.givr.config.properties.VerificationFeeProperties;
import com.backend.givr.organization.dtos.CheckoutResponse;
import com.backend.givr.organization.entity.Organization;
import com.backend.givr.organization.entity.VerificationPayment;
import com.backend.givr.organization.repo.VerificationPaymentRepo;
import com.backend.givr.shared.dtos.PublishProjectDto;
import com.backend.givr.shared.dtos.TransactionStatus;
import com.backend.givr.shared.dtos.VerificationPaymentDto;
import com.backend.givr.shared.email.EmailService;
import com.backend.givr.shared.entity.Creator;
import com.backend.givr.shared.entity.GivrTransaction;
import com.backend.givr.shared.entity.ProjectPaymentReceipt;
import com.backend.givr.shared.entity.projects.Initiative;
import com.backend.givr.shared.entity.projects.Project;
import com.backend.givr.shared.enums.TransactionType;
import com.backend.givr.shared.exceptions.OngoingTransactionException;
import com.backend.givr.shared.interfaces.SecurityDetails;
import com.backend.givr.shared.repo.GivrTransactionRepo;
import com.backend.givr.shared.repo.ProjectPaymentReceiptRepo;
import com.backend.givr.volunteer.entity.Volunteer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceHelper {

    private final CreatorService creatorService;
    private final VerificationPaymentRepo paymentRepo;
    private final TransactionTemplate transactionTemplate;
    private final PaystackClient merchant;
    private final VerificationFeeProperties verificationFee;
    private final ProjectPaymentReceiptRepo projectPaymentReceiptRepo;
    private final InitiativePublishingService publishingService;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;
    private final GivrTransactionRepo givrTransactionRepo;


    @Scheduled(cron = "0 */2 * * * *")
    public void verifyPendingInitiativePayments(){
        ZonedDateTime thirtyMinutesAgo = ZonedDateTime.now(ZoneId.of("Africa/Lagos"));
        thirtyMinutesAgo = thirtyMinutesAgo.minusMinutes(30);

        List<String> ids = projectPaymentReceiptRepo.findIdsByStatusInAndCreatedAtAfter(List.of(TransactionStatus.PENDING, TransactionStatus.ONGOING), thirtyMinutesAgo);


        for(var id: ids){
            try{
                transactionTemplate.executeWithoutResult(s->{
                    var receipt = projectPaymentReceiptRepo.findById(id).orElseThrow();
                    verifyInitiativeTransactionReceipt(receipt);
                });
            } catch (Exception e) {
                log.error("Verification failed for receipt {}", id, e);
            }
        }
    }

    public VerificationPaymentDto verifyInitiativeTransaction(Initiative initiative){
        ProjectPaymentReceipt receipt = projectPaymentReceiptRepo.findByProject(initiative)
                .orElseThrow(()->new EntityNotFoundException(String.format("No payment for initiative %s", initiative.getProjectId())));
        return verifyInitiativeTransactionReceipt(receipt);
    }

    public void failedTransaction(VerificationPayment payment){
        ProjectPaymentReceipt receipt = projectPaymentReceiptRepo.findByPayment(payment)
                .orElseThrow(()-> new EntityNotFoundException(String.format("No corresponding receipt for verification payment %s", payment.getPaymentId())));

        receipt.setStatus(payment.getStatus());
    }

    public void confirmAndPublish(VerificationPayment verificationPayment, Initiative initiative){
        Optional<ProjectPaymentReceipt> optionalReceipt = projectPaymentReceiptRepo.findByPayment(verificationPayment);

        if(optionalReceipt.isEmpty()) {
            log.error("Processed payment for verification-payment-{} does not have a corresponding projectPaymentReceipt", verificationPayment.getPaymentId());
            return;
        }
        ProjectPaymentReceipt receipt = optionalReceipt.get();

        confirmAndPublish(verificationPayment, receipt, initiative);

    }

    /*This is meant to be in payment service, but due to cyclic dependency between payment
    service and initiative service, this had to be moved to the next best service file */
    @Transactional
    public CheckoutResponse createInitiativePayment(Initiative initiative, SecurityDetails details, PublishProjectDto publishProjectDto){
        if(initiative == null || details == null)
            return null;

        var fee = verificationFee.initiativeCreationFee();

        Creator creator = creatorService.getCreatorByIndividualId(details.getId());
        String callbackUrl = publishProjectDto.callbackUrl();

        String description = String.format("Initiative Creation Fee for Initiative-%s", initiative.getProjectId());

        Optional<VerificationPayment> optionalPayment = paymentRepo.findFirstByProjectOrderByCreatedAtDesc(initiative);

        if(optionalPayment.isPresent()){
            var payment = optionalPayment.get();
            if(payment.getStatus().equals(TransactionStatus.PENDING))
                return new CheckoutResponse(payment.getAuthorizationUrl());
            else if (payment.getStatus().equals(TransactionStatus.ONGOING)) {
                throw new OngoingTransactionException(String.format("Transaction for initiative %s is %s", initiative.getProjectId(), payment.getStatus()));
            }
        }

        VerificationPayment payment =  createVerificationPayment(fee, description, initiative);
        Optional<ProjectPaymentReceipt> optionalReceipt = projectPaymentReceiptRepo.findByProject(initiative);

        payment.setCallbackUrl(callbackUrl);
        payment = paymentRepo.save(payment);
        String email = details.getUsername();

        if(optionalReceipt.isPresent()){
            ProjectPaymentReceipt paymentReceipt = optionalReceipt.get();
            if (paymentReceipt.getStatus() == TransactionStatus.FAILED) {
                paymentReceipt.setPayment(payment);
                paymentReceipt.setStatus(TransactionStatus.PENDING);
                return processCheckoutUrl(payment, email);
            }
        }

        ProjectPaymentReceipt paymentReceipt = new ProjectPaymentReceipt(creator, initiative, payment);
        projectPaymentReceiptRepo.save(paymentReceipt);

        return processCheckoutUrl(payment, email);
    }

    public void createGivrTransaction(VerificationPayment payment, TransactionType type){
        if(givrTransactionRepo.existsBytransactionRef(payment.getTransactionRef()))
            return;
        GivrTransaction transaction = new GivrTransaction(payment.getMerchant(), payment.getTransactionRef(), payment.getAmountPaid(), type);
        givrTransactionRepo.save(transaction);
    }

    private VerificationPaymentDto verifyInitiativeTransactionReceipt(ProjectPaymentReceipt receipt){
        VerificationPayment payment = receipt.getPayment();

        if(payment.getStatus() == TransactionStatus.SUCCESSFUL || payment.getStatus() == TransactionStatus.FAILED){
            receipt.setStatus(payment.getStatus());
            return payment.toVerificationDto();
        }

        if (payment.getMerchantRefId() == null)
            return payment.toVerificationDto();

        String transactionData = merchant.getTransaction(payment.getMerchantRefId());
        if(transactionData == null)
            throw new EntityNotFoundException(String.format("No record of transaction for transaction reference %s from merchant", payment.getTransactionRef()));

        try{
            JsonNode node = objectMapper.readTree(transactionData);
            JsonNode data = node.get("data");
            BigDecimal amount = BigDecimal.valueOf(data.get("amount").asDouble());

            TransactionStatus currentStatus = payment.getStatus();
            String status = data.get("status").asText();

            boolean statusUpdated = switch (status){
                case "success"-> {
                    var updated = payment.updateStatus(TransactionStatus.SUCCESSFUL);
                    if(updated){
                        payment.setAmountPaid(amount);
                        createGivrTransaction(payment, TransactionType.INITIATIVE_CREATION);
                        confirmAndPublish(payment, receipt, receipt.getProject());
                    }
                    yield updated;
                }

                case "pending", "ongoing", "processing" -> payment.updateStatus(TransactionStatus.ONGOING);

                case "abandoned", "queued" -> payment.updateStatus(TransactionStatus.PENDING);

                case "failed" -> payment.updateStatus(TransactionStatus.FAILED);

                default -> {
                    log.warn("Unhandled Paystack status {} for {}", status, payment.getMerchantRefId());
                    yield false;
                }
            };
            log.info("Transitioned payment {} status from {} to {}", payment.getPaymentId(), currentStatus, payment.getStatus());
            receipt.setStatus(payment.getStatus());
            paymentRepo.save(payment);
            projectPaymentReceiptRepo.save(receipt);
        } catch (JsonProcessingException e) {
            log.error("Failed to process transaction with merchant ref {} because {}",payment.getMerchantRefId(), e.getLocalizedMessage());
            return null;
        }
        return payment.toVerificationDto();
    }


    private CheckoutResponse processCheckoutUrl(VerificationPayment payment, String email){
        var checkout = merchant.initializePayment(email, payment);
        paymentRepo.save(payment);
        return new CheckoutResponse(checkout);
    }

    private VerificationPayment createVerificationPayment(Double amount, String description, Object reason){
        if( reason instanceof Volunteer volunteer)
            return new VerificationPayment(BigDecimal.valueOf(amount), description, volunteer);
        else if(reason instanceof Organization organization)
            return new VerificationPayment(BigDecimal.valueOf(amount), description, organization);
        else if (reason instanceof Project project)
            return new VerificationPayment(BigDecimal.valueOf(amount), description, project);
        throw new IllegalArgumentException("Unknown Verification reason");
    }


    private void confirmAndPublish(VerificationPayment verificationPayment, ProjectPaymentReceipt receipt, Project initiative){

        receipt.setStatus(verificationPayment.getStatus());
        initiative.setCreationReceipt(projectPaymentReceiptRepo.save(receipt));
        publishingService.publishProject(initiative, initiative.getCreator());

        Volunteer volunteer = initiative.getCreator().getIndividual();
        emailService.sendActivationPaymentConfirmed(initiative.getOrganizerName(), verificationPayment.getAmount().toPlainString(),
                initiative.getTitle(), verificationPayment.getTransactionRef(), initiative.getShareableLink(), volunteer.getEmail());
    }
}
