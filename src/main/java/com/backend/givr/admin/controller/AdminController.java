package com.backend.givr.admin.controller;

import com.backend.givr.admin.dtos.*;
import com.backend.givr.admin.entity.AdminDetails;
import com.backend.givr.admin.service.AdminService;
import com.backend.givr.shared.dtos.InitiativeResponseDto;
import com.backend.givr.shared.dtos.VolunteerVerificationSessionDto;
import com.backend.givr.shared.enums.AccountType;
import com.backend.givr.shared.enums.ProjectStatus;
import com.backend.givr.shared.service.ParticipationService;
import com.backend.givr.shared.dtos.ParticipationDto;
import com.backend.givr.shared.dtos.VerificationSessionDto;
import com.backend.givr.shared.enums.ReviewStatus;
import com.backend.givr.shared.interfaces.SecurityDetails;
import com.backend.givr.shared.jwt.GivrCookie;
import com.backend.givr.shared.service.Certificate.CertificateIssuingService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/${api.version}/api/admin")
public class AdminController {

    @Autowired
    private AdminService service;
    @Autowired
    private GivrCookie givrCookie;
    @Autowired
    private ParticipationService participationService;
    @Autowired
    private CertificateIssuingService certificateService;

    @Value("${givr.allowed.admins}")
    private List<String> allowedAdmins;

    @GetMapping("/verifications/organization")
    public ResponseEntity<PagedModel<VerificationSessionDto>> getVerificationSession(@RequestParam(value = "status", required = false) ReviewStatus status,
                                                                               @RequestParam(name = "pageNum", defaultValue = "0") int pageNum,
                                                                               @RequestParam(name = "pageSize", defaultValue = "30") int pageSize){
        PageRequest pageRequest = PageRequest.of(pageNum, pageSize);
        return ResponseEntity.ok(service.getVerificationSession(status, pageRequest));
    }


    @GetMapping("/verifications/individual")
    public ResponseEntity<PagedModel<VolunteerVerificationSessionDto>> getVolunteerVerificationSession(@RequestParam(value = "status", required = false) ReviewStatus status,
                                                                                              @RequestParam(name = "pageNum", defaultValue = "0") int pageNum,
                                                                                              @RequestParam(name = "pageSize", defaultValue = "30") int pageSize){
        PageRequest pageRequest = PageRequest.of(pageNum, pageSize);
        return ResponseEntity.ok(service.getVolunteerVerificationSession(status, pageRequest));
    }

    @GetMapping("/verifications/initiatives")
    public ResponseEntity<PagedModel<InitiativeResponseDto>> getDraftInitiativesForApproval(
            @RequestParam(value = "status", required = false) ProjectStatus projectStatus,
            @RequestParam(name = "pageNum", defaultValue = "0") int pageNum,
            @RequestParam(name = "pageSize", defaultValue = "30") int pageSize
            ){
        PageRequest pageRequest = PageRequest.of(pageNum, pageSize);
        return ResponseEntity.ok(service.getInitiatives(projectStatus, pageRequest));
    }

    @PatchMapping("/verifications/initiatives/{projectId}/review")
    public ResponseEntity<ProjectReviewResponseDto> reviewInitiative(@RequestBody ProjectReviewDto review, @AuthenticationPrincipal AdminDetails details){
        return ResponseEntity.accepted().body(service.createProjectReview(review, details));
    }

    @PostMapping("/auth/request-otp")
    public ResponseEntity<Void> requestOtp(@RequestBody AdminAuthDto payload){
        if(allowedAdmins.contains(payload.email().toLowerCase())) {

            // Checks that an admin account doesn't exist before creating
            if(!service.adminExists(payload.email()))
                service.createAdmin(payload.email());

            service.requestOtp(payload.email());
        }
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/auth/verify-otp")
    public ResponseEntity<Void> authenticateAdmin(@RequestBody AdminAuthDto payload, HttpServletResponse response) throws IOException {
        AdminDetails user = service.validateOtp(payload);
        givrCookie.addCookieToResponse(user, response);
        return ResponseEntity.ok().build();
    }


    @GetMapping("/verify")
    public ResponseEntity<Void> verify(){
        return ResponseEntity.ok().build();
    }
    @PostMapping("/review")
    public ResponseEntity<ReviewResponseDto> createReview(@RequestBody ReviewDto reviewDto, @AuthenticationPrincipal SecurityDetails admin){
        return ResponseEntity.accepted().body(service.createReview(reviewDto, admin));
    }


    @GetMapping("/review/{sessionId}")
    public ResponseEntity<ReviewResponseDto> getLastSessionReview(@PathVariable(name = "sessionId") Long sessionId,
                                                                  @RequestParam(name = "account") AccountType account){
        if(account == null || account == AccountType.ADMIN)
            throw new IllegalArgumentException();
        return ResponseEntity.ok(service.getLastSessionReview(sessionId, account));
    }

    @DeleteMapping
    @PreAuthorize("hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<Void> removeAdmin(){
        return null;
    }

    @PatchMapping("/review/{sessionId}/retry")
    public ResponseEntity<Void> retryVerification(@PathVariable("sessionId") Long sessionId){
        service.retryAutomaticVerification(sessionId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/certificate/pending")
    public ResponseEntity<PagedModel<ParticipationDto>> getParticipantsAwaitingCertificate(
            @RequestParam(name = "page", defaultValue = "0") int pageNum, @RequestParam(name = "size", defaultValue = "30") int pageSize
    ){
        PagedModel<ParticipationDto> participants = participationService.findParticipantsPendingCertification(pageNum, pageSize);
        return ResponseEntity.ok(participants);
    }

    @PatchMapping("/certificate/{participantId}/approve")
    public ResponseEntity<Void> generateCertificate(@PathVariable(name = "participantId") Long participantId){
        certificateService.issueSingleCertificateTo(participantId);
        return ResponseEntity.accepted().build();
    }

    @PatchMapping("/certificate/approve")
    public ResponseEntity<Void> generateCertificates(@RequestBody BatchCertificateRequest participants){
        certificateService.issueBatchCertificates(participants);
        return ResponseEntity.accepted().build();
    }
}
