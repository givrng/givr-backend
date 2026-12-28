package com.backend.givr.volunteer.entity;

import com.backend.givr.shared.entity.Location;
import com.backend.givr.shared.entity.Skill;
import com.backend.givr.shared.entity.VolunteerCertificate;
import com.backend.givr.shared.enums.*;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.validator.constraints.URL;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


@Entity
@Getter
@Setter
public class Volunteer {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String volunteerId;
    private String firstname;
    private String middleName;
    private String lastname;
    private String phoneNumber;

    // BIO Data
    @Enumerated(EnumType.STRING)
    private EmploymentLevel employmentLevel;
    @Enumerated(EnumType.STRING)
    private EducationLevel educationLevel;
    @Enumerated(EnumType.STRING)
    private Gender gender;
    private LocalDate dob;
    // ----end----

    // Security information
    @Email(message = "Invalid email format")
    @Column(unique = true, nullable = false)
    private String email;
    private String password;
    @Enumerated(EnumType.STRING)
    private AuthProviderType authProvider;
    private String providerId;
    //--- end ---
    @ManyToOne
    @JoinColumn(name = "location_id")
    private Location location;

    private Boolean emailIsVerified;
    private Boolean phoneIsVerified;

    @URL
    private String profileUrl;
    private String logo;
    private double rating = 0.0;

    // Volunteer verification
    @OneToMany(cascade = CascadeType.ALL, mappedBy = "volunteer", orphanRemoval = true)
    private List<VolunteerVerificationSession> verificationSessions = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    private VerificationStatus verificationStatus;

    @ManyToMany(cascade = CascadeType.MERGE)
    @JoinTable(name = "volunteer_skills", joinColumns = @JoinColumn(name = "volunteer_id"), inverseJoinColumns = @JoinColumn(name = "skill_id"))
    private Set<Skill> skills = new HashSet<>();

    @OneToMany(mappedBy = "certifiedVolunteer")
    private List<VolunteerCertificate> certificates = new ArrayList<>();
    private Boolean profileCompleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public void setOAuthDetails(OidcUser user, AuthProviderType type){
        this.email = user.getEmail();
        this.authProvider = type;
        this.providerId = user.getSubject();
    }

    public void setUsernamePasswordDetails(String email, String password){
        this.email = email;
        this.password = password;
        this.authProvider = AuthProviderType.LOCAL;
    }
    @PrePersist
    private void setCreatedAt(){
        this.createdAt = LocalDateTime.now(ZoneId.of("Africa/Lagos"));
    }

    @PreUpdate
    private void setUpdatedAt() {
        this.updatedAt = LocalDateTime.now(ZoneId.of("Africa/Lagos"));
    }

    public void updateDetails(VolunteerVerificationSession session){
        if(session == null)
            return;
        firstname = session.getFirstname();
        middleName = session.getMiddleName();
        lastname = session.getLastname();
        dob = session.getDateOfBirth();
        employmentLevel = session.getEmploymentLevel();
        educationLevel = session.getEducationLevel();
        gender = session.getGender();
        verificationStatus = VerificationStatus.VERIFIED;
    }
}
