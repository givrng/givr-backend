package com.backend.givr.shared.email;

import com.backend.givr.shared.entity.projects.Project;
import com.backend.givr.shared.enums.*;
import com.backend.givr.shared.exceptions.FailedToSendOTPException;
import com.backend.givr.shared.otp.OTP;
import com.backend.givr.shared.otp.OTPGenerator;
import com.backend.givr.shared.otp.OTPService;
import com.backend.givr.volunteer.entity.Volunteer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resend.Resend;
import com.resend.core.exception.ResendException;
import com.resend.services.broadcasts.model.CreateBroadcastOptions;
import com.resend.services.broadcasts.model.CreateBroadcastResponseSuccess;
import com.resend.services.broadcasts.model.SendBroadcastOptions;
import com.resend.services.contacts.model.*;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;
import com.resend.services.segments.model.CreateSegmentOptions;
import com.resend.services.segments.model.CreateSegmentResponseSuccess;
import jakarta.annotation.PostConstruct;
import jakarta.validation.constraints.NotBlank;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class EmailService {

    @Value("${RESEND_API_TOKEN}")
    private String apiToken;

    @Value("${givr.allowed.admins}")
    private List<String> admins;

    @Value("${app.email-subject}")
    private String emailSubject;
    @Autowired
    private OTPService otpService;

    @Autowired
    private ThymeleafTemplateService emailTemplateService;
    @Autowired
    private ObjectMapper mapper;

    private Resend resend;

    private final Logger logger = LoggerFactory.getLogger(EmailService.class);

    @PostConstruct
    private void setResend(){
        this.resend = new Resend(apiToken);
    }

    public void sendOtpTo(String email, AccountType accountType, OtpPurpose purpose)  {
        String otpToken = OTPGenerator.generateOTP();
        String html = emailTemplateService.otpEmail(otpToken, OTPGenerator.DURATION);

        CreateEmailOptions params = CreateEmailOptions.builder()
                .from("Givr Notification <no-reply@notifications.givr.ng>")
                .to(email)
                .subject("GIVR OTP Request")
                .html(html)
                .build();
        OTP otp = otpService.generateOtp(email, otpToken, accountType, purpose);

        if(otp.isSent())
            return;

        try {
            CreateEmailResponse data = resend.emails().send(params);
            otpService.markAsSent(otp, data.getId());
        } catch (ResendException e) {
            otpService.deleteOtp(otp);
            throw new FailedToSendOTPException(e.getLocalizedMessage());
        }
    }

    public void sendPasswordChangeNotificationForOauthUser( String email){
        String html = emailTemplateService.notificationForAuthUser();
        sendEmail(html, email, "Password Reset");
    }

    public void sendWelcomeEmail(String firstname, String volunteerDashboardUrl, String email){
        String html = emailTemplateService.volunteerWelcomeEmail(firstname, volunteerDashboardUrl);
        sendEmail(html, email, "Welcome to Givr");
    }

    public void sendOrganizationWelcomeEmail(String firstname, String organizationDashboardUrl, String email){
        String html = emailTemplateService.organizationWelcomeEmail(firstname, organizationDashboardUrl);
        sendEmail(html, email, "Welcome to Givr");
    }

    public void sendApplicationSubmittedEmail(String firstname,String projectName, String organizationName, String address, String recipient){
        String html = emailTemplateService.applicationSubmittedEmail(firstname, projectName, organizationName, address);
        sendEmail(html, recipient, "BaseProject application submitted");
    }

    public void sendApplicationNotificationEmail(String organizationName,String projectName, String recipient){
        String html = emailTemplateService.applicationNotificationEmail(organizationName, projectName);
        sendEmail(html, recipient, "BaseProject application notification");
    }
    public void sendApplicationApproved(String firstname,String projectName, String organizationName, String address, String recipient){
        String html = emailTemplateService.applicationApproved(firstname, projectName, organizationName, address);
        sendEmail(html, recipient, "BaseProject application approved");
    }

    public void sendApplicationRejected(String firstname,String projectName, String organizationName, String recipient){
        String html = emailTemplateService.applicationRejected(firstname, projectName, organizationName);
        sendEmail(html, recipient, "BaseProject application rejected");
    }

    public void sendInitiativeApplicationSubmitted(String name, String initiativeName, String submittedDate, String applicationUrl, String recipient) {
        String html = emailTemplateService.initiativeApplicationSubmitted(name, initiativeName, submittedDate, applicationUrl);
        sendEmail(html, recipient, "Application submitted: " + initiativeName);
    }

    public void sendInitiativeApplicationAccepted(String name, String initiativeName, LocalDate startDate, String initiativeUrl, String recipient) {
        String html = emailTemplateService.initiativeApplicationAccepted(name, initiativeName, startDate);
        sendEmail(html, recipient, "Your application was accepted: " + initiativeName);
    }

    public void sendInitiativeApplicationRejected(String name, String initiativeName, String exploreUrl, String recipient) {
        String html = emailTemplateService.initiativeApplicationRejected(name, initiativeName, exploreUrl);
        sendEmail(html, recipient, "An update on your application: " + initiativeName);
    }

    public void sendInitiativeServiceSubmission(String name, String initiativeName, String serviceName, String contributionUrl, String recipient) {
        String html = emailTemplateService.initiativeServiceSubmission(name, initiativeName, serviceName, contributionUrl);
        sendEmail(html, recipient, "Service offer submitted: " + initiativeName);
    }

    public void sendInitiativeServiceAccepted(String name, String initiativeName, String serviceName, String initiativeUrl, String recipient) {
        String html = emailTemplateService.initiativeServiceAccepted(name, initiativeName, serviceName, initiativeUrl);
        sendEmail(html, recipient, "Service offer accepted: " + initiativeName);
    }

    public void sendInitiativeServiceRejected(String name, String initiativeName, String serviceName, String exploreUrl, String recipient) {
        String html = emailTemplateService.initiativeServiceRejected(name, initiativeName, serviceName, exploreUrl);
        sendEmail(html, recipient, "An update on your service offer: " + initiativeName);
    }

    public void sendInitiativeItemSubmission(String name, String initiativeName, String itemName, String quantity, String contributionUrl, String recipient) {
        String html = emailTemplateService.initiativeItemSubmission(name, initiativeName, itemName, quantity, contributionUrl);
        sendEmail(html, recipient, "Item contribution submitted: " + initiativeName);
    }

    public void sendInitiativeItemAccepted(String name, String initiativeName, String itemName, String quantity, String initiativeUrl, String recipient) {
        String html = emailTemplateService.initiativeItemAccepted(name, initiativeName, itemName, quantity, initiativeUrl);
        sendEmail(html, recipient, "Item contribution accepted: " + initiativeName);
    }

    public void sendInitiativeItemRejected(String name, String initiativeName, String itemName, String quantity, String exploreUrl, String recipient) {
        String html = emailTemplateService.initiativeItemRejected(name, initiativeName, itemName, quantity, exploreUrl);
        sendEmail(html, recipient, "An update on your item contribution: " + initiativeName);
    }

    public void sendInitiativeContributionStatusUpdated(String name, String initiativeName, String contributionType, String newStatus, String contributionUrl, String recipient) {
        String html = emailTemplateService.initiativeContributionStatusUpdated(name, initiativeName, contributionType, newStatus, contributionUrl);
        sendEmail(html, recipient, "Contribution status updated: " + initiativeName);
    }

    public void sendInitiativeContributionConfirmed(String name, String initiativeName, String contributionName, String completionStatus, String initiativeUrl, String recipient) {
        String html = emailTemplateService.initiativeContributionConfirmed(name, initiativeName, contributionName, completionStatus, initiativeUrl);
        sendEmail(html, recipient, "Contribution confirmed: " + initiativeName);
    }

    public void sendUpcomingInitiativeReminder(String name, String initiativeName, String date, String location, String initiativeUrl, String recipient) {
        String html = emailTemplateService.upcomingInitiativeReminder(name, initiativeName, date, location, initiativeUrl);
        sendEmail(html, recipient, "Upcoming initiative reminder: " + initiativeName);
    }

    public void sendInitiativeCommitmentReminder(String name, String initiativeName, String contributionDetails, String contributionUrl, String conversationUrl, String recipient) {
        String html = emailTemplateService.initiativeCommitmentReminder(name, initiativeName, contributionDetails, contributionUrl, conversationUrl);
        sendEmail(html, recipient, "Commitment reminder: " + initiativeName);
    }

    public void sendInitiativeDetailsChanged(String name, String initiativeName, String initiativeUrl, String recipient) {
        String html = emailTemplateService.initiativeDetailsChanged(name, initiativeName, initiativeUrl);
        sendEmail(html, recipient, "Initiative details changed: " + initiativeName);
    }

    public void sendInitiativeCompleted(String name, String initiativeName, String initiativeUrl, String recipient) {
        String html = emailTemplateService.initiativeCompleted(name, initiativeName, initiativeUrl);
        sendEmail(html, recipient, "Initiative completed: " + initiativeName);
    }

    public void sendInitiativeCancelled(String name, String initiativeName, String exploreUrl, String recipient) {
        String html = emailTemplateService.initiativeCancelled(name, initiativeName, exploreUrl);
        sendEmail(html, recipient, "Initiative cancelled: " + initiativeName);
    }

    public void sendNewVolunteerApplication(String recipientName, String contributorName, String initiativeName, String applicationUrl, String recipient) {
        String html = emailTemplateService.newVolunteerApplication(recipientName, contributorName, initiativeName, applicationUrl);
        sendEmail(html, recipient, "New volunteer application: " + initiativeName);
    }

    public void sendNewServiceOffer(String recipientName, String contributorName, String initiativeName, String serviceName, String contributionUrl, String recipient) {
        String html = emailTemplateService.newServiceOffer(recipientName, contributorName, initiativeName, serviceName, contributionUrl);
        sendEmail(html, recipient, "New service offer: " + initiativeName);
    }

    public void sendNewItemContribution(String recipientName, String contributorName, String initiativeName, String itemName, String quantity, String contributionUrl, String recipient) {
        String html = emailTemplateService.newItemContribution(recipientName, contributorName, initiativeName, itemName, quantity, contributionUrl);
        sendEmail(html, recipient, "New item contribution: " + initiativeName);
    }

    public void sendCommitmentCancelledByContributor(String recipientName, String contributorName, String initiativeName, String contributionType, String dashboardUrl, String recipient) {
        String html = emailTemplateService.commitmentCancelledByContributor(recipientName, contributorName, initiativeName, contributionType, dashboardUrl);
        sendEmail(html, recipient, "Contributor commitment cancelled: " + initiativeName);
    }

    public void sendCommitmentUpdated(String recipientName, String contributorName, String initiativeName, String contributionType, String contributionUrl, String recipient) {
        String html = emailTemplateService.commitmentUpdated(recipientName, contributorName, initiativeName, contributionType, contributionUrl);
        sendEmail(html, recipient, "Contributor commitment updated: " + initiativeName);
    }

    public void sendInitiativeStartingSoon(String recipientName, String initiativeName, String startDate, String dashboardUrl, String recipient) {
        String html = emailTemplateService.initiativeStartingSoon(recipientName, initiativeName, startDate, dashboardUrl);
        sendEmail(html, recipient, "Your initiative is starting soon: " + initiativeName);
    }

    public void sendInitiativeEndingSoon(String recipientName, String initiativeName, String endDate, String dashboardUrl, String recipient) {
        String html = emailTemplateService.initiativeEndingSoon(recipientName, initiativeName, endDate, dashboardUrl);
        sendEmail(html, recipient, "Your initiative is ending soon: " + initiativeName);
    }

    public void sendInitiativeApprovedPaymentRequired(String recipientName, String initiativeName, String amount, String publishUrl, String recipient) {
        String html = emailTemplateService.initiativeApprovedPaymentRequired(recipientName, initiativeName, amount, publishUrl);
        sendEmail(html, recipient, "Your initiative was approved - payment required");
    }

    public void sendInitiativeApprovedFree(String recipientName, String initiativeName, String publishUrl, String recipient) {
        String html = emailTemplateService.initiativeApprovedFree(recipientName, initiativeName, publishUrl);
        sendEmail(html, recipient, "Your initiative was approved: " + initiativeName);
    }

    public void sendInitiativeRejected(String recipientName, String initiativeName, String rejectionReason, String editUrl, String recipient) {
        String html = emailTemplateService.initiativeRejected(recipientName, initiativeName, rejectionReason, editUrl);
        sendEmail(html, recipient, "Initiative not approved: " + initiativeName);
    }

    public void sendOnboardingPaymentConfirmed(String recipientName, String amount, String paymentReference, String verificationUrl, String recipient) {
        String html = emailTemplateService.onboardingPaymentConfirmed(recipientName, amount, paymentReference, verificationUrl);
        sendEmail(html, recipient, "Creator account payment confirmed");
    }

    public void sendOnboardingPaymentFailed(String recipientName, String amount, String paymentUrl, String recipient) {
        String html = emailTemplateService.onboardingPaymentFailed(recipientName, amount, paymentUrl);
        sendEmail(html, recipient, "Creator account payment failed");
    }

    public void sendFirstInitiativeLiveFree(String recipientName, String initiativeName, String initiativeUrl, String dashboardUrl, String recipient) {
        String html = emailTemplateService.firstInitiativeLiveFree(recipientName, initiativeName, initiativeUrl);
        sendEmail(html, recipient, "Your first initiative is live: " + initiativeName);
    }

    public void sendActivationPaymentConfirmed(String recipientName, String amount, String initiativeName, String paymentReference, String initiativeUrl, String recipient) {
        String html = emailTemplateService.activationPaymentConfirmed(recipientName, amount, initiativeName, paymentReference, initiativeUrl);
        sendEmail(html, recipient, "Your initiative is live: " + initiativeName);
    }

    public void sendActivationPaymentFailed(String recipientName, String amount, String initiativeName, String publishUrl, String recipient) {
        String html = emailTemplateService.activationPaymentFailed(recipientName, amount, initiativeName, publishUrl);
        sendEmail(html, recipient, "Complete payment to publish: " + initiativeName);
    }

    private void sendEmail (String html, String recipient, String subject){
        CreateEmailOptions params = CreateEmailOptions.builder()
                .from("Givr Notification <no-reply@notifications.givr.ng>")
                .to(recipient)
                .subject(subject)
                .html(html)
                .build();
        try {
            CreateEmailResponse data = resend.emails().send(params);
        } catch (ResendException e) {
            logger.error("Error while sending email to {}, {}", recipient, e.getLocalizedMessage());
        }
    }

    @Async
    public void sendVerificationStatusUpdate(@NotBlank String contactFirstname, String email, ReviewStatus reviewStatus, String reason) {
        String html = emailTemplateService.verificationUpdate(contactFirstname, reviewStatus, reason);
        sendEmail(html, email, "Account verification update");
    }

    @Async
    public void sendVolunteerVerificationRejected(@NotBlank String firstname, String email, String reason) {
        String html = emailTemplateService.volunteerVerificationRejected(firstname, reason);
        sendEmail(html, email, "Oops, your account verification got rejected");
    }


    @Async
    public void sendIndividualAccountVerified(@NotBlank String firstname, String email) {
        String html = emailTemplateService.individualVerificationSuccess(firstname);
        sendEmail(html, email, "Your Givr Individual Access is now active! 💙");
    }

    @Async
    public void sendProjectReviewStatusUpdate(@NotBlank String name, String email, ReviewStatus reviewStatus, String reason){
        String html = emailTemplateService.projectReviewUpdate(name, reviewStatus, reason);
        sendEmail(html, email, "Your project review update");
    }

    @Transactional
    @Async
    public void sendParticipationUpdate(Volunteer volunteer, Project project, ParticipationStatus status){
        String html = switch (status){
            case COMPLETED -> {
                updateGivrAdmin(project, volunteer);
                yield emailTemplateService.projectCompleted(volunteer.getFirstname(), project.getTitle(), project.getOrganizerName());
            }
            case REJECTED -> emailTemplateService.participationRejected(volunteer.getFirstname(), project.getTitle(), project.getOrganizerName());
            case null, default -> null;
        };
        String subject = status== ParticipationStatus.COMPLETED? "Congratulations on completing a project": "BaseProject participation Update";
        sendEmail(html, volunteer.getEmail(), subject );
    }


    public void sendCertificateReadyNotification(Volunteer volunteer, Project project){
        String html = emailTemplateService.certificateReady(volunteer.getFirstname(), project.getTitle(), project.getOrganizerName());
        sendEmail(html, volunteer.getEmail(), "Congratulations! Your certificate is now available.🎉");
    }

    private void updateGivrAdmin(Project project, Volunteer volunteer){
        String fullName = String.format("%S, %s", volunteer.getLastname(), volunteer.getFirstname());
        String html = emailTemplateService.projectCompleteAdminUpdate(volunteer.getEmail(), project.getTitle(), fullName);

        String subject = "Volunteer project completion notification";
        admins.forEach(admin-> sendEmail(html, admin, subject));
    }
    /**
     * Creates a conversation segment for a project
     * Allowing an organization broadcast to users within the segment
     * @return segment ID */
    public String createProjectSegment(String projectName) throws ResendException {
        CreateSegmentOptions options = CreateSegmentOptions.builder()
                .name(projectName)
                .build();
        CreateSegmentResponseSuccess response = resend.segments().create(options);
        return response.getId();
    }

    /**
     * Creates a recipient for organization broadcasts
     * @return Contact ID*/
    public String createContact(String email, String firstname, String lastname) throws ResendException {
        System.out.printf("%s %s %s", firstname, lastname, email);
        CreateContactOptions params = CreateContactOptions.builder()
                .email(email)
                .firstName(firstname)
                .lastName(lastname)
                .unsubscribed(false)
                .build();

        CreateContactResponseSuccess data = resend.contacts().create(params);
        return  data.getId();
    }


    public void sendProjectListingNotification(Project project, String volunteerFirstname, String recipient){
        String html = emailTemplateService.projectListCTA(project, volunteerFirstname);
        sendEmail(html, recipient, "Your Next Volunteer Opportunity Awaits");
    }

    public void sendChatNotification(String recipient, String organizationName, String projectTitle, String content){
        String html = emailTemplateService.chatNotification(recipient, organizationName, projectTitle, content);
        sendEmail(html, recipient, "New chat notification");
    }

    public void sendJoinWhatsAppNotification(String firstname, Integer memberCount, String recipient){
        String whatsappLink = "https://chat.whatsapp.com/GpYcrwx1qtt13jyOKVJUvq?mode=gi_t";
        String html = emailTemplateService.joinWhatsAppNotification(firstname, whatsappLink, memberCount);

        sendEmail(html, recipient, "Something I want you to be a part of 💙");
    }

    public void sendNotification(String firstname, String recipient){
        String html = emailTemplateService.sendNotification(firstname);
        sendEmail(html, recipient, emailSubject);
    }
}
