package com.backend.givr.volunteer.entity;

import com.backend.givr.shared.enums.*;
import com.backend.givr.volunteer.dtos.VolunteerVerificationDto;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@NoArgsConstructor
@Getter
@Setter
@Table(uniqueConstraints = @UniqueConstraint(name = "unq_id", columnNames = {"idType", "idNumber"}))
public class VolunteerVerificationSession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long verificationSessionId;

    @ManyToOne
    @JoinColumn(name = "volunteer_id")
    private Volunteer volunteer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IDType idType;

    @Column(nullable = false)
    private String idNumber;

    @Column(nullable = false)
    private String firstname;

    @Column(nullable = false)
    private String lastname;

    @Enumerated(EnumType.STRING)
    private ReviewStatus reviewStatus;

    private String checkoutUrl;
    private String review;
    private String middleName;
    private String individualLogo;
    private String remark;
    private LocalDate dateOfBirth;
    @Enumerated(EnumType.STRING)
    private Gender gender;
    @Enumerated(EnumType.STRING)
    private EmploymentLevel employmentLevel;
    private String profileUrl;
    @Enumerated(EnumType.STRING)
    private EducationLevel educationLevel;
    @Enumerated(EnumType.STRING)
    private VerificationStatus verificationStatus;
    private String sessionId;

    public VolunteerVerificationSession(VolunteerVerificationDto verificationDto, Volunteer volunteer){
        this.idNumber = verificationDto.idNumber();
        this.idType = verificationDto.idType();
        verificationStatus = VerificationStatus.PENDING;
        this.firstname = verificationDto.firstname();
        this.lastname = verificationDto.lastname();
        this.middleName = verificationDto.middleName();
        this.volunteer = volunteer;
        this.reviewStatus = ReviewStatus.Pending;
        this.individualLogo = verificationDto.individualLogo();
        this.dateOfBirth = verificationDto.dateOfBirth();
        this.gender = verificationDto.gender();
        this.educationLevel = verificationDto.educationLevel();
        this.employmentLevel = verificationDto.employmentLevel();
        this.sessionId = UUID.randomUUID().toString();
    }

    public void update(VolunteerVerificationDto verificationDto){
        this.idNumber = verificationDto.idNumber();
        this.idType = verificationDto.idType();
        verificationStatus = VerificationStatus.PENDING;
        this.firstname = verificationDto.firstname();
        this.lastname = verificationDto.lastname();
        this.middleName = verificationDto.middleName();
        this.individualLogo = verificationDto.individualLogo();
        this.profileUrl = verificationDto.profileUrl();
        this.dateOfBirth = verificationDto.dateOfBirth();
        this.gender = verificationDto.gender();
        this.educationLevel = verificationDto.educationLevel();
        this.employmentLevel = verificationDto.employmentLevel();
    }
}
