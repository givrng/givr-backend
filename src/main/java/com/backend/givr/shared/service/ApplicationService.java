package com.backend.givr.shared.service;

import com.backend.givr.organization.dtos.ApplicationStats;
import com.backend.givr.organization.entity.Organization;
import com.backend.givr.organization.repo.ProjectRepo;
import com.backend.givr.shared.entity.Creator;
import com.backend.givr.shared.entity.ProjectApplication;
import com.backend.givr.organization.repo.ProjectApplicationRepo;
import com.backend.givr.organization.security.OrganizationDetailsService;
import com.backend.givr.redis.RedisService;
import com.backend.givr.shared.dtos.ProjectApplicationForm;
import com.backend.givr.shared.dtos.VolunteerApplicationDto;
import com.backend.givr.shared.email.EmailService;
import com.backend.givr.shared.entity.Skill;
import com.backend.givr.shared.entity.projects.Initiative;
import com.backend.givr.shared.entity.projects.Project;
import com.backend.givr.shared.enums.ApplicationStatus;
import com.backend.givr.shared.enums.ProjectType;
import com.backend.givr.shared.exceptions.DuplicateAccountException;
import com.backend.givr.shared.exceptions.IllegalOperationException;
import com.backend.givr.shared.exceptions.MaxApplicantsReachedException;
import com.backend.givr.shared.exceptions.ProjectDeadlinePastException;
import com.backend.givr.shared.mapper.SkillMapper;
import com.backend.givr.volunteer.entity.Volunteer;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@Slf4j
public class ApplicationService {
    @Autowired
    private ProjectApplicationRepo repo;
    @PersistenceContext
    private EntityManager em;
    @Autowired
    private EmailService emailService;
    @Autowired
    private OrganizationDetailsService organizationDetailsService;
    @Autowired
    private SkillMapper skillMapper;
    @Autowired
    private SkillService skillService;
    @Autowired
    private ProjectRepo projectRepo;
    @Autowired
    private ParticipationService participationService;
    @Autowired
    private RedisService redisService;
    @Autowired
    private ObjectMapper objectMapper;

    public ProjectApplication apply(Volunteer volunteer, ProjectApplicationForm applicationForm, String email, ProjectType projectType){
        Project project = projectRepo.findById( applicationForm.getProjectId())
                .orElseThrow(()-> new EntityNotFoundException("Attempting to apply to a project that does not exist"));

        String organizerName = project.getOrganizerName();

        if(LocalDateTime.now().isAfter(project.getDeadline().atTime(23, 59, 59)))
            throw new ProjectDeadlinePastException("Cannot applyForProject for a project past it's application period");

        var application = new ProjectApplication(project, volunteer, email);
        if(projectType== ProjectType.Organization){
            if (project.getOrganization() == null)
                application.setOrganization(project.getCreator().getOrganization());
            else
                application.setOrganization(project.getOrganization());
        }

        application.setApplicationReason(applicationForm.getReason());
        application.setIsAvailable(applicationForm.getIsAvailable());
        application.setAboutVolunteer(applicationForm.getAboutMe());

        if(Objects.nonNull(applicationForm.getAdditionalInfo()))
            application.setAdditionalInfo(applicationForm.getAdditionalInfo());

        if(Objects.nonNull(applicationForm.getMySkills())) {
            Set<Skill> specialSkillSet = skillService.updateSkills(applicationForm.getMySkills());
            List<Skill> specialSkillList = specialSkillSet==null? List.of() : specialSkillSet.stream().toList();
            application.setSpecialSkills(specialSkillList);
        }
        try{
            var projectApplication =  repo.save(application);
            if(projectType.equals(ProjectType.Organization)) {
                emailService.sendApplicationSubmittedEmail(volunteer.getFirstname(), project.getTitle(), organizerName,
                        String.format("%S, %S", project.getAddress(), project.getLocation().getState()), email);

                emailService.sendApplicationNotificationEmail(organizerName, project.getTitle(), project.getCreator().getOrganization().getEmail());

            } else {
                emailService.sendInitiativeApplicationSubmitted(volunteer.getFirstname(), project.getTitle(), LocalDateTime.now(ZoneId.of("Africa/Lagos"))
                                .format(DateTimeFormatter.ISO_LOCAL_DATE),
                        "", email);

                emailService.sendNewVolunteerApplication(organizerName, volunteer.getFirstname(), project.getTitle(), "",
                        project.getCreator().getIndividual().getEmail());
            }
            return projectApplication;
        }catch (DataIntegrityViolationException e){
            log.info(e.getLocalizedMessage());
            throw new DuplicateAccountException("Cannot applyForProject to a project more than once");
        }
    }

    public ProjectApplication apply(Volunteer volunteer, ProjectApplicationForm applicationForm, String email){
        return apply( volunteer, applicationForm, email, ProjectType.Organization);
    }

    public void cancelApplication(Long projectId, Volunteer volunteer){
        Project project = em.getReference(Project.class, projectId);
        repo.deleteByProjectAndVolunteer(project, volunteer);
    }

    public void notifyApplicationChange(ProjectApplication application, Project project, ApplicationStatus status, ProjectType projectType){
        switch (status){
            case APPROVED -> {
                String name = project.getOrganizerName();
                String address = String.format("%s, %S", project.getAddress(), project.getLocation().getState());
                if(projectType.equals(ProjectType.Organization))
                    emailService.sendApplicationApproved(application.getVolunteer().getFirstname(), project.getTitle(),
                        name,address, application.getEmail());
                else emailService.sendInitiativeApplicationAccepted(application.getVolunteer().getFirstname(), project.getTitle(), project.getStartDate(),
                        project.getShareableLink(), application.getEmail());
            }
            case REJECTED -> {
                String name = project.getOrganizerName();
                if(projectType.equals(ProjectType.Organization))
                    emailService.sendApplicationRejected(application.getVolunteer().getFirstname(), project.getTitle(),
                        name, application.getEmail());
                else
                    emailService.sendInitiativeApplicationRejected(application.getVolunteer().getFirstname(), project.getTitle(),
                            "", application.getEmail());
            }
        }
    }



    @Transactional
    public void changeApplicationStatus(Long applicationId, Organization organization, ApplicationStatus status){
        if(applicationId==null)
            throw new IllegalArgumentException("Null values are not accepted");

        ProjectApplication application = repo.findByIdAndOrganization(applicationId, organization).orElseThrow();

        changeApplicationStatus(application, status);
    }



    protected void changeApplicationStatus(ProjectApplication application, ApplicationStatus status, ProjectType type){
        Project project = application.getProject();

        if(project.getApprovedList().size() >= project.getMaxVolunteers())
            throw new MaxApplicantsReachedException("Maximum applicants reached");

        if(status == ApplicationStatus.APPLIED)
            throw new IllegalOperationException("Cannot change status to applied");

        if(status == ApplicationStatus.APPROVED)
            participationService.createParticipation(project, application);

        application.setStatus(status);
        repo.save(application);

        if(status == ApplicationStatus.APPROVED){
            redisService.addAuthorizedUserProjects(application.getVolunteer().getVolunteerId(), project.getProjectId());
        }
        notifyApplicationChange(application, project, status, type);
    }

    protected void changeApplicationStatus(ProjectApplication application, ApplicationStatus status){
       changeApplicationStatus(application, status, ProjectType.Organization);
    }

    private void checkNull(Project project, Volunteer volunteer){
        if(Objects.isNull(volunteer) && Objects.isNull(project))
            throw new IllegalArgumentException("Null values are not accepted");
    }

    public List<ProjectApplication> getAppliedProjects(Volunteer volunteer){
        return repo.findAllByVolunteer(volunteer);
    }

    public List<VolunteerApplicationDto> getProjectsApplications(Organization organization, ApplicationStatus status){
        return repo.findAllByOrganizationAndStatus(organization, status).stream().map(VolunteerApplicationDto::new).toList();
    }

    public PagedModel<VolunteerApplicationDto> getInitiativeApplications(Creator creator, ApplicationStatus status, PageRequest pageRequest){
        PageRequest request = pageRequest.withSort(Sort.by("appliedAt").descending());
        Page<ProjectApplication> page = repo.findAllByProjectCreatorAndStatus(creator, status, request);

        PageImpl<VolunteerApplicationDto> volunteerApplicationDtos = new PageImpl<>(page.getContent().stream().map(VolunteerApplicationDto::new).toList(),
                page.getPageable(), page.getTotalElements());

        return new PagedModel<>(volunteerApplicationDtos);
    }

    public ApplicationStats getVolunteerStats(Organization organization){
        int approved = repo.countByStatusAndOrganization(ApplicationStatus.APPLIED, organization);
        int applied = repo.countByStatusAndOrganization(ApplicationStatus.APPLIED, organization);
        int rejected = repo.countByStatusAndOrganization(ApplicationStatus.REJECTED, organization);

        return new ApplicationStats(applied, approved, rejected);
    }
}
