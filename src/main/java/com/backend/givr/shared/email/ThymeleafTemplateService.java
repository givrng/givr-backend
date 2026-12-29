package com.backend.givr.shared.email;

import com.backend.givr.shared.entity.projects.Project;
import com.backend.givr.shared.enums.ReviewStatus;
import jakarta.annotation.PostConstruct;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
public class ThymeleafTemplateService {
    private final SpringTemplateEngine engine;
    @Value("${client.app.baseUrl}")
    private String clientBaseUrl;
    @Value("${client.app.logoUrl:}")
    private String logoUrl;
    @Value("${client.app.supportUrl:}")
    private String supportUrl;
    @Value("${client.app.preferencesUrl:}")
    private String preferencesUrl;
    private String individualDashboard;

    @PostConstruct
    private void setIndividualDashboard(){
        individualDashboard = clientBaseUrl+"/individual";
    }

    public String otpEmail(String otp, Duration duration){
        Context context = new Context();
        context.setVariable("otp", otp);
        context.setVariable("appName", "Givr");
        context.setVariable("expiryMinutes", duration.toMinutes());
        return engine.process("email/otp", context);
    }

    public String volunteerWelcomeEmail(String firstname, String volunteerDashboardUrl){
        Context context = new Context();
        String whatsappLink = "https://chat.whatsapp.com/GpYcrwx1qtt13jyOKVJUvq?mode=gi_t";
        context.setVariable("firstname", firstname);
        context.setVariable("clientAppUrl", volunteerDashboardUrl);
        context.setVariable("whatsappLink", whatsappLink);
        return engine.process("email/volunteerWelcome", context);
    }

    public String organizationWelcomeEmail(String firstname, String organizationDashboard){
        Context context = new Context();
        context.setVariable("firstname", firstname);
        context.setVariable("clientAppUrl", organizationDashboard);
        return engine.process("email/organizationWelcome", context);
    }


    public String applicationSubmittedEmail(String firstname,String projectName, String organizationName, String address){
        Context context = new Context();
        context.setVariable("firstname", firstname);
        context.setVariable("projectName", projectName);
        context.setVariable("organizationName", organizationName);
        context.setVariable("address", address);
        return engine.process("email/applicationSubmitted", context);
    }

    public String applicationNotificationEmail(String organizationName, String projectName){
        Context context = new Context();
        context.setVariable("organizationName", organizationName);
        context.setVariable("projectName", projectName);
        return engine.process("email/applicationNotification", context);
    }

    public String applicationApproved(String firstname,String projectName, String organizationName, String address){
        Context context = new Context();
        context.setVariable("firstname", firstname);
        context.setVariable("projectName", projectName);
        context.setVariable("organizationName", organizationName);
        context.setVariable("address", address);
        return engine.process("email/applicationApproved", context);
    }

    public String applicationRejected(String firstname,String projectName, String organizationName){
        Context context = new Context();
        context.setVariable("firstname", firstname);
        context.setVariable("projectName", projectName);
        context.setVariable("organizationName", organizationName);
        return engine.process("email/applicationRejected", context);
    }

    public String projectCompleted(String firstname, String projectName,String organizationName){
        Context context = new Context();
        context.setVariable("firstname", firstname);
        context.setVariable("projectName", projectName);
        context.setVariable("organizationName", organizationName);
        return engine.process("email/projectCompletion", context);
    }

    public String certificateReady(String firstname, String projectName,String organizationName){
        Context context = new Context();
        context.setVariable("firstname", firstname);
        context.setVariable("projectName", projectName);
        context.setVariable("organizationName", organizationName);
        return engine.process("email/certificateReadyNotification", context);
    }
    public String projectCompleteAdminUpdate(String email, String projectName, String fullName){
        Context context = new Context();
        context.setVariable("volunteerFullName", fullName);
        context.setVariable("volunteerEmail", email);
        context.setVariable("projectName", projectName);
        context.setVariable("completionDate", LocalDate.now());

        return engine.process("email/adminUpdate", context);
    }

    public String participationRejected(String firstname, String projectName,String organizationName){
        Context context = new Context();
        context.setVariable("firstname", firstname);
        context.setVariable("projectName", projectName);
        context.setVariable("organizationName", organizationName);
        return engine.process("email/participationRejected", context);
    }
    public String notificationForAuthUser() {
        Context context = new Context();
        context.setVariable("firstname", "GivrUser");
        return engine.process("email/oauthNotification", context);
    }

    public String verificationUpdate(@NotBlank String contactFirstname, ReviewStatus reviewStatus, String reason) {
        Context context = new Context();
        context.setVariable("firstname", contactFirstname);
        context.setVariable("status", reviewStatus);
        context.setVariable("reason", reason);
        return engine.process("email/verificationUpdate", context);
    }

    public String volunteerVerificationRejected(String firstname, String reason){
        Context context = new Context();
        context.setVariable("firstname", firstname);
        context.setVariable("reason", reason);
        context.setVariable("logoUrl", logoUrl);
        return renderInitiative("individual-verification-rejected", context);
    }

    public String individualVerificationSuccess(@NotBlank String firstname) {
        Context context = new Context();
        context.setVariable("recipientName", firstname);
        return renderInitiative("individual-account-verified", context);
    }


    public String projectCard(String title, String description, String cardUrl, String clientUrl, String projectUrl){
        Context context = new Context();
        context.setVariable("projectTitle", title);
        context.setVariable("projectDescription", description);
        context.setVariable("projectCardUrl", cardUrl);
        context.setVariable("clientUrl", clientUrl);
        context.setVariable("projectUrl", projectUrl);
        return engine.process("email/projectCard", context);
    }

    public String projectListCTA(Project p, String volunteerFirstname){

        Context context = new Context();
        String description = p.getDescription();
        int shortDescriptionLength = description.length() < 150 ? description.length(): Math.toIntExact(Math.round(description.length() * 0.7));

        context.setVariable("projectCardUrl", p.getProjectCardUrl());
        context.setVariable("firstname", volunteerFirstname);
        context.setVariable("projectName", p.getTitle());
        context.setVariable("organizationName", p.getOrganizerName());
        context.setVariable("address", p.getAddress());
        context.setVariable("startDate", p.getStartDate().toString());
        context.setVariable("endDate", p.getEndDate().toString());
        context.setVariable("description", String.format("%s ...", p.getDescription().substring(shortDescriptionLength)));
        context.setVariable("shareableLink", p.getShareableLink());

        return engine.process("email/ProjectListingCTA", context);
    }

    public String chatNotification(String volunteerName, String organizationName, String projectTitle, String content) {
        Context context = new Context();
        context.setVariable("volunteerName", volunteerName);
        context.setVariable("organizationName", organizationName);
        context.setVariable("projectTitle", projectTitle);
        context.setVariable("content", content);
        context.setVariable("chatUrl", String.format("%s/volunteer", clientBaseUrl));
        return engine.process("email/chatNotification", context);
    }

    public String joinWhatsAppNotification(String firstName, String whatsappLink, Integer memberCount){
        Context context = new Context();

        context.setVariable("firstName", firstName);
        context.setVariable("whatsappLink", whatsappLink);
        context.setVariable("memberCount", memberCount);

        return engine.process("email/JoinWhatsApp",context);
    }
    public String sendNotification(String firstName){
        Context context = new Context();
        context.setVariable("firstName", firstName);
        return engine.process("email/notification",context);
    }

    public String projectReviewUpdate(@NotBlank String name, ReviewStatus reviewStatus, String reason) {
        Context context = new Context();
        String action = switch (reviewStatus){
            case Approved -> "Log into your dashboard and publish your project";
            case Rejected -> "Review the reason and update your project accordingly";
            case null, default -> "";
        };

        context.setVariable("name", name);
        context.setVariable("status", reviewStatus);
        context.setVariable("action", action);
        return engine.process("email/projectReviewUpdate", context);

    }

    // Initiative
    public String initiativeApplicationSubmitted(String name, String initiativeName) {
        return initiativeApplicationSubmitted(name, initiativeName,
                LocalDateTime.now(ZoneId.of("Africa/Lagos")).toString(), clientBaseUrl);
    }

    public String initiativeApplicationSubmitted(String name, String initiativeName, String submittedDate, String applicationUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("submittedDate", submittedDate);
        context.setVariable("applicationUrl", applicationUrl);
        return renderInitiative("contributor-01-application-submitted", context);
    }

    public String initiativeApplicationAccepted(String name, String initiativeName, LocalDate startDate) {
        return initiativeApplicationAccepted(name, initiativeName, startDate, clientBaseUrl);
    }

    public String initiativeApplicationAccepted(String name, String initiativeName, LocalDate startDate, String initiativeUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("startDate", startDate);
        context.setVariable("initiativeUrl", initiativeUrl);
        return renderInitiative("contributor-02-application-accepted", context);
    }

    public String initiativeApplicationRejected(String name, String initiativeName) {
        return initiativeApplicationRejected(name, initiativeName, clientBaseUrl);
    }

    public String initiativeApplicationRejected(String name, String initiativeName, String exploreUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("exploreUrl", exploreUrl);
        return renderInitiative("contributor-03-application-rejected", context);
    }

    public String initiativeServiceSubmission(String name, String initiativeName, String serviceName) {
        return initiativeServiceSubmission(name, initiativeName, serviceName, clientBaseUrl);
    }

    public String initiativeServiceSubmission(String name, String initiativeName, String serviceName, String contributionUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("serviceName", serviceName);
        contributionUrl = contributionUrl.isEmpty()? individualDashboard: contributionUrl;
        context.setVariable("contributionUrl", contributionUrl);
        return renderInitiative("contributor-04-service-submitted", context);
    }

    public String initiativeServiceAccepted(String name, String initiativeName, String serviceName, String initiativeUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("serviceName", serviceName);
        context.setVariable("initiativeUrl", initiativeUrl);
        return renderInitiative("contributor-05-service-accepted", context);
    }

    public String initiativeServiceRejected(String name, String initiativeName, String serviceName, String exploreUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("serviceName", serviceName);
        context.setVariable("exploreUrl", exploreUrl);
        return renderInitiative("contributor-06-service-rejected", context);
    }

    public String initiativeItemSubmission(String name, String initiativeName, String itemName, String quantity, String contributionUrl) {
        Context context = initiativeContext();
        contributionUrl = contributionUrl.isEmpty()? individualDashboard: contributionUrl;
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("itemName", itemName);
        context.setVariable("quantity", quantity);
        context.setVariable("contributionUrl", contributionUrl);
        return renderInitiative("contributor-07-item-submitted", context);
    }

    public String initiativeItemAccepted(String name, String initiativeName, String itemName, String quantity, String initiativeUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("itemName", itemName);
        context.setVariable("quantity", quantity);
        context.setVariable("initiativeUrl", initiativeUrl);
        return renderInitiative("contributor-08-item-accepted", context);
    }

    public String initiativeItemRejected(String name, String initiativeName, String itemName, String quantity, String exploreUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("itemName", itemName);
        context.setVariable("quantity", quantity);
        context.setVariable("exploreUrl", exploreUrl);
        return renderInitiative("contributor-09-item-rejected", context);
    }

    public String initiativeContributionStatusUpdated(String name, String initiativeName, String contributionType, String newStatus, String contributionUrl) {
        Context context = initiativeContext();
        contributionUrl = contributionUrl.isEmpty()? individualDashboard: contributionUrl;
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("contributionType", contributionType);
        context.setVariable("newStatus", newStatus);
        context.setVariable("contributionUrl", contributionUrl);
        return renderInitiative("contributor-10-contribution-status-updated", context);
    }

    public String initiativeContributionConfirmed(String name, String initiativeName, String contributionName, String completionStatus, String initiativeUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("contributionName", contributionName);
        context.setVariable("completionStatus", completionStatus);
        context.setVariable("initiativeUrl", initiativeUrl);
        return renderInitiative("contributor-11-contribution-confirmed", context);
    }

    public String upcomingInitiativeReminder(String name, String initiativeName, String date, String location, String initiativeUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("date", date);
        context.setVariable("location", location);
        context.setVariable("initiativeUrl", initiativeUrl);
        return renderInitiative("contributor-12-upcoming-initiative-reminder", context);
    }

    public String initiativeCommitmentReminder(String name, String initiativeName, String contributionDetails, String contributionUrl, String conversationUrl) {
        Context context = initiativeContext();
        contributionUrl = contributionUrl.isEmpty()? individualDashboard : contributionUrl;
        conversationUrl = conversationUrl.isEmpty()? individualDashboard : conversationUrl;
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("contributionDetails", contributionDetails);
        context.setVariable("contributionUrl", contributionUrl);
        context.setVariable("conversationUrl", conversationUrl);
        return renderInitiative("contributor-13-commitment-reminder", context);
    }

    public String initiativeDetailsChanged(String name, String initiativeName, String initiativeUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("initiativeUrl", initiativeUrl);
        return renderInitiative("contributor-14-initiative-details-changed", context);
    }

    public String initiativeCompleted(String name, String initiativeName, String initiativeUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        context.setVariable("initiativeUrl", initiativeUrl);
        return renderInitiative("contributor-15-initiative-completed", context);
    }

    public String initiativeCancelled(String name, String initiativeName, String exploreUrl) {
        Context context = initiativeContext();
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("recipientName", name);
        exploreUrl = exploreUrl.isEmpty()? individualDashboard: exploreUrl;
        context.setVariable("exploreUrl", exploreUrl);
        return renderInitiative("contributor-16-initiative-cancelled", context);
    }

    public String newVolunteerApplication(String recipientName, String contributorName, String initiativeName, String applicationUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("contributorName", contributorName);
        context.setVariable("initiativeName", initiativeName);
        applicationUrl = applicationUrl.isEmpty()? individualDashboard: applicationUrl;
        context.setVariable("applicationUrl", applicationUrl);
        return renderInitiative("creator-01-new-volunteer-application", context);
    }

    public String newServiceOffer(String recipientName, String contributorName, String initiativeName, String serviceName, String contributionUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("contributorName", contributorName);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("serviceName", serviceName);
        contributionUrl = contributionUrl.isEmpty()? individualDashboard: contributionUrl;
        context.setVariable("contributionUrl", contributionUrl);
        return renderInitiative("creator-02-new-service-offer", context);
    }

    public String newItemContribution(String recipientName, String contributorName, String initiativeName, String itemName, String quantity, String contributionUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("contributorName", contributorName);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("itemName", itemName);
        context.setVariable("quantity", quantity);
        contributionUrl = contributionUrl.isEmpty()? individualDashboard: contributionUrl;

        context.setVariable("contributionUrl", contributionUrl);
        return renderInitiative("creator-03-new-item-contribution", context);
    }

    public String commitmentCancelledByContributor(String recipientName, String contributorName, String initiativeName, String contributionType, String dashboardUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("contributorName", contributorName);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("contributionType", contributionType);
        context.setVariable("dashboardUrl", individualDashboard);
        return renderInitiative("creator-04-commitment-cancelled", context);
    }

    public String commitmentUpdated(String recipientName, String contributorName, String initiativeName, String contributionType, String contributionUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("contributorName", contributorName);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("contributionType", contributionType);
        contributionUrl = contributionUrl.isEmpty()? individualDashboard: contributionUrl;
        context.setVariable("contributionUrl", contributionUrl);
        return renderInitiative("creator-05-commitment-updated", context);
    }

    public String initiativeStartingSoon(String recipientName, String initiativeName, String startDate, String dashboardUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("startDate", startDate);
        context.setVariable("dashboardUrl", individualDashboard);
        return renderInitiative("creator-06-initiative-starting-soon", context);
    }

    public String initiativeEndingSoon(String recipientName, String initiativeName, String endDate, String dashboardUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("endDate", endDate);
        context.setVariable("dashboardUrl", String.format("%s/volunteer", clientBaseUrl));
        return renderInitiative("creator-07-initiative-ending-soon", context);
    }

    public String initiativeApprovedPaymentRequired(String recipientName, String initiativeName, String amount, String publishUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("amount", amount);
        publishUrl = publishUrl.isEmpty()? individualDashboard: publishUrl;
        context.setVariable("publishUrl", publishUrl);
        return renderInitiative("creator-08-initiative-approved-payment-required", context);
    }

    public String initiativeApprovedFree(String recipientName, String initiativeName, String publishUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("initiativeName", initiativeName);
        publishUrl = publishUrl.isEmpty()? individualDashboard: publishUrl;
        context.setVariable("publishUrl", publishUrl);
        return renderInitiative("creator-08b-initiative-approved-free", context);
    }

    public String initiativeRejected(String recipientName, String initiativeName, String rejectionReason, String editUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("rejectionReason", rejectionReason);
        editUrl = editUrl.isEmpty()? individualDashboard: editUrl;
        context.setVariable("editUrl", editUrl);
        return renderInitiative("creator-09-initiative-rejected", context);
    }

    public String onboardingPaymentConfirmed(String recipientName, String amount, String paymentReference, String verificationUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("amount", amount);
        context.setVariable("paymentReference", paymentReference);
        context.setVariable("verificationUrl", individualDashboard);
        return renderInitiative("email-01-onboarding-payment-confirmation", context);
    }

    public String onboardingPaymentFailed(String recipientName, String amount, String paymentUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("amount", amount);
        paymentUrl = paymentUrl.isEmpty()? individualDashboard: paymentUrl;

        context.setVariable("paymentUrl", paymentUrl);
        return renderInitiative("email-01b-onboarding-payment-failed", context);
    }

    public String firstInitiativeLiveFree(String recipientName, String initiativeName, String initiativeUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("initiativeUrl", initiativeUrl);
        context.setVariable("dashboardUrl", individualDashboard);
        return renderInitiative("email-02-first-initiative-live-free", context);
    }

    public String activationPaymentConfirmed(String recipientName, String amount, String initiativeName, String paymentReference,String initiativeUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("amount", amount);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("paymentReference", paymentReference);
        context.setVariable("dashboardUrl", individualDashboard);
        context.setVariable("initiativeUrl", initiativeUrl);
        return renderInitiative("email-03-activation-payment-confirmation", context);
    }

    public String activationPaymentFailed(String recipientName, String amount, String initiativeName, String publishUrl) {
        Context context = initiativeContext();
        context.setVariable("recipientName", recipientName);
        context.setVariable("amount", amount);
        context.setVariable("initiativeName", initiativeName);
        context.setVariable("publishUrl", publishUrl);
        return renderInitiative("email-04-activation-payment-failed", context);
    }

    private Context initiativeContext() {
        Context context = new Context();
        context.setVariable("appUrl", clientBaseUrl);
        context.setVariable("logoUrl", logoUrl);
        context.setVariable("supportUrl", supportUrl);
        context.setVariable("preferencesUrl", preferencesUrl);
        return context;
    }

    private String renderInitiative(String templateName, Context context) {
        return engine.process("email/initiative/" + templateName, context);
    }
}

