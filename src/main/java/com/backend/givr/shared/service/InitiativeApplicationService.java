package com.backend.givr.shared.service;

import com.backend.givr.organization.repo.ProjectApplicationRepo;
import com.backend.givr.shared.dtos.DonationUpdateDto;
import com.backend.givr.shared.dtos.InitiativeApplicationForm;
import com.backend.givr.shared.dtos.InitiativeResourceDto;
import com.backend.givr.shared.dtos.VolunteerApplicationDto;
import com.backend.givr.shared.email.EmailService;
import com.backend.givr.shared.entity.Creator;
import com.backend.givr.shared.entity.InitiativeApplication;
import com.backend.givr.shared.entity.ProjectApplication;
import com.backend.givr.shared.entity.projects.Donation;
import com.backend.givr.shared.entity.projects.Initiative;
import com.backend.givr.shared.entity.projects.InitiativeItem;
import com.backend.givr.shared.enums.*;
import com.backend.givr.shared.exceptions.IllegalOperationException;
import com.backend.givr.shared.interfaces.SecurityDetails;
import com.backend.givr.shared.repo.DonationRepo;
import com.backend.givr.shared.repo.InitiativeApplicationRepo;
import com.backend.givr.volunteer.entity.Volunteer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InitiativeApplicationService {
    private final InitiativeService initiativeService;
    private final CreatorService creatorService;
    private final ApplicationService applicationService;
    private final InitiativeApplicationRepo repo;
    private final DonationRepo donationRepo;
    private final ProjectApplicationRepo applicationRepo;
    private final EmailService emailService;

    @Transactional
    public InitiativeApplication apply(Volunteer volunteer, InitiativeApplicationForm applicationForm){
        if(volunteer.getVerificationStatus() == null )
            throw new IllegalOperationException("Account not verified, only verified accounts can participate in initiatives");
        if(!volunteer.getVerificationStatus().equals(VerificationStatus.VERIFIED))
            throw new IllegalOperationException("Only verified volunteers can applyForProject to initiatives");

        try{
            Initiative initiative = initiativeService.getInitiative(applicationForm.getProjectId());
            if(initiative.getCreator().getIndividual().equals(volunteer))
                throw new IllegalOperationException("Illegal operation, initiative creator cannot apply");
        }catch (EntityNotFoundException e){
            throw new IllegalOperationException("Cannot apply to an project via a initiative");
        }
        // A volunteer could volunteer their time, service, or items
        // time and service are the same
        // Those will require the approval of the organization
        // Items do not require organization approval
        InitiativeApplication application = new InitiativeApplication();

        switch (applicationForm.getApplicationType()){
            case Items_Only -> {
                List<InitiativeItem> items = processItems(application, applicationForm.getItems(), volunteer, true);
                initiativeService.updateInitiativeItems(items);
            }
            case Time -> {
                List<InitiativeItem> items = processItems(application, applicationForm.getServices(), volunteer, false);
                initiativeService.updateInitiativeItems(items);
            }
            case Items_and_time -> {
                List<InitiativeItem> items = processItems(application, applicationForm.getItems(), volunteer, true);
                List<InitiativeItem> services = processItems(application, applicationForm.getServices(), volunteer, false);
                List<InitiativeItem> collection = new ArrayList<>(items);
                collection.addAll(services);
                initiativeService.updateInitiativeItems(collection);
            }
        }

        var projectApplication = applicationService.apply(volunteer, applicationForm, volunteer.getEmail(), ProjectType.Individual);
        application.setProjectApplication(projectApplication);
        return repo.save(application);
    }

    private List<InitiativeItem> processItems(InitiativeApplication application, List<InitiativeResourceDto> items, Volunteer volunteer, boolean updateItems){
        return updateItems ? items.stream().map((item)->{
            InitiativeItem initiativeItem = initiativeService.getInitiativeItem(item.getResourceId());
            var donation = initiativeItem.addDonation(volunteer, item.getQuantity());
            application.getItems().add(donation);
            return initiativeItem;
        }).toList() : items.stream().map((item)->{
            InitiativeItem initiativeItem = initiativeService.getInitiativeItem(item.getResourceId());
            var donation = initiativeItem.addDonation(volunteer, item.getQuantity());
            application.getServices().add(donation);
            return initiativeItem;
        }).toList() ;
    }

    public void updateApplicationStatus(Long applicationId, Creator creator,  ApplicationStatus status){
        ProjectApplication projectApplication = applicationRepo.findByIdAndProjectCreator(applicationId, creator)
                .orElseThrow(()->new EntityNotFoundException("initiative does not exist"));

        InitiativeApplication application = repo.findByProjectApplication(projectApplication)
                .orElseThrow(()-> new EntityNotFoundException("Initiative application does not exist"));
        applicationService.changeApplicationStatus(application.getProjectApplication(), status, ProjectType.Individual);
    }

    /*
    * Rules for donation need to be defined*/
    @Transactional
    public Donation updateDonation(DonationUpdateDto donationUpdateDto, String individualId){
        String donationId = donationUpdateDto.donationId();
        DonationStatus status = donationUpdateDto.status();
        Creator creator = creatorService.getCreatorByIndividualId(individualId);

        Donation donation = donationRepo.findByIdAndItemInitiativeCreator(donationId, creator)
                .orElseThrow(()-> new EntityNotFoundException(String.format("Donation with an id %s does not exist", donationId)));
        Volunteer volunteer = donation.getDonor();

        String statusName;
        List<ProjectStatus> updateRestrictedDonationUpdates = List.of(ProjectStatus.DRAFT, ProjectStatus.CLOSE, ProjectStatus.COMPLETED);
        if(updateRestrictedDonationUpdates.contains(donation.getItem().getInitiative().getStatus()))
            throw new IllegalOperationException("Donations can only be updated for OPEN and ONGOING projects ");

        switch (status){
            case Promised_Accepted -> {
                if(!donation.getStatus().equals(DonationStatus.Pending_acceptance))
                    throw new IllegalOperationException("Illegal operation, cannot accept a donation that is not pending acceptance");
                donation.setStatus(status);
                donation.increateTotalDonated();
                statusName = "Promise accepted";
                // notify donor of promise acceptance
                try{
                    emailService.sendInitiativeContributionStatusUpdated(volunteer.getFirstname(),
                            donation.getItem().getInitiative().getTitle(), donation.getItem().getResource().getName(), statusName, "",
                            volunteer.getEmail());
                } catch (RuntimeException e) {
                    log.error("Failed to notify user of accepted promise because {}", e.getLocalizedMessage());
                }
            }

            case Promise_Fulfilled -> {
                if(!donation.getStatus().equals(DonationStatus.Promised_Accepted))
                    throw new IllegalOperationException("Illegal operation, donation must be accepted first before marking as fulfilled");

                donation.setStatus(status);
                statusName = "promise fulfilled";
                // Notify user of donation
                try{
                    emailService.sendInitiativeContributionConfirmed(volunteer.getFirstname(),
                            donation.getItem().getInitiative().getTitle(), donation.getItem().getResource().getName(), statusName, donation.getItem().getInitiative().getShareableLink(),
                            volunteer.getEmail());
                }catch (RuntimeException e){
                    log.error("Failed to notify user of promise fulfilled because {}", e.getLocalizedMessage());
                }
            }

            case Promise_Rejected -> {
                if(donation.getStatus().equals(DonationStatus.Promise_Fulfilled))
                    throw new IllegalOperationException("Illegal operation, cannot reject an already fulfilled donation");

                statusName = "promise rejected";
                if(donation.getStatus().equals(DonationStatus.Promised_Accepted))
                    donation.reduceTotalDonated();
                donation.setStatus(status);
                // Notify donor of promise rejection
                try{
                    emailService.sendInitiativeContributionStatusUpdated(volunteer.getFirstname(),
                            donation.getItem().getInitiative().getTitle(), donation.getItem().getResource().getName(), statusName, "",
                            volunteer.getEmail());
                }catch (RuntimeException e){
                    log.error("Failed to notify user of rejected promise because {}", e.getLocalizedMessage());
                }
            }

            case null, default -> throw new IllegalOperationException(String.format("Updating donation to %s is not permitted", status));
        }

        return donationRepo.save(donation);
    }

    private void rejectSelfApplication(){

    }

    public PagedModel<VolunteerApplicationDto> getInitiativeApplications(String individual, ApplicationStatus status, PageRequest request) {
        Creator creator = creatorService.getCreatorByIndividualId(individual);
        return applicationService.getInitiativeApplications(creator, status, request);
    }
}
