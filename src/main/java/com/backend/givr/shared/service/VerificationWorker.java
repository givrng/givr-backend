package com.backend.givr.shared.service;

import com.backend.givr.organization.entity.VerificationPayment;
import com.backend.givr.shared.email.EmailService;

import com.backend.givr.shared.entity.OrganizationVerificationSession;
import com.backend.givr.shared.repo.OrganizationVerificationSessionRepo;

import com.backend.givr.volunteer.entity.VolunteerVerificationSession;
import com.backend.givr.volunteer.repo.VolunteerRepo;
import com.backend.givr.volunteer.repo.VolunteerVerificationSessionRepo;
import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;


@Service
@Slf4j
@RequiredArgsConstructor
public class VerificationWorker {

    private final QoreIdClient verificationClient;
    private final OrganizationVerificationSessionRepo organizationVerificationSessionRepo;
    private final VolunteerRepo volunteerRepo;
    private final VolunteerVerificationSessionRepo volunteerVerificationSessionRepo;
    private final EmailService emailService;

    private final Logger logger = LoggerFactory.getLogger(VerificationWorker.class);
//
//    value = Exception.class,
//    maxAttempts = 3,
//    backoff = @Backoff(delay = 2000)
    @Async
    @Retryable(
            retryFor = Exception.class,
            maxAttempts = 3,
            backoff = @Backoff(delay = 2000)
    )
    public void verifyContactPersonInformation(OrganizationVerificationSession verificationSession){
        try{
            verificationClient.verifyOrganization(verificationSession);
        } catch (JsonProcessingException e) {
            logger.error("Verification for {} failed because of {}", verificationSession.getSessionId(), e.getLocalizedMessage());
        }finally {
            organizationVerificationSessionRepo.save(verificationSession);
        }
    }

    @Async
    @Retryable(
            retryFor = Exception.class,
            maxAttempts = 3,
            backoff = @Backoff(delay = 2000)
    )
    public void verifyVolunteer(VolunteerVerificationSession verificationSession, VerificationPayment payment) {
        try{
            verifyVolunteer(verificationSession);
            try{
                emailService.sendOnboardingPaymentConfirmed(verificationSession.getFirstname(),
                        payment.getAmount().toPlainString(), payment.getTransactionRef(), "", verificationSession.getVolunteer().getEmail());
            }catch (RuntimeException e){
                log.error("Failed to send onboarding notification because {}", e.getLocalizedMessage());
            }
        } catch (JsonProcessingException e) {
            logger.error("Volunteer verification for {} failed because of {}", verificationSession.getVerificationSessionId(), e.getLocalizedMessage());

        } catch (RuntimeException e) {
            emailService.sendVerificationStatusUpdate(verificationSession.getFirstname(), verificationSession.getVolunteer().getEmail(),
                    verificationSession.getReviewStatus(), verificationSession.getReview());
        }
    }

    public void verifyVolunteer(VolunteerVerificationSession verificationSession) throws JsonProcessingException {
        verificationClient.verifyVolunteer(verificationSession);
        volunteerRepo.save(verificationSession.getVolunteer());
        volunteerVerificationSessionRepo.save(verificationSession);
    }

}
