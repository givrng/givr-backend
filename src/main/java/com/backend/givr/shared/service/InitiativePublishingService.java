package com.backend.givr.shared.service;

import com.backend.givr.organization.security.ProjectServiceWorker;
import com.backend.givr.redis.RedisService;
import com.backend.givr.shared.entity.Creator;
import com.backend.givr.shared.entity.projects.Initiative;
import com.backend.givr.shared.entity.projects.Project;
import com.backend.givr.shared.enums.ProjectStatus;
import com.backend.givr.shared.enums.ReviewStatus;
import com.backend.givr.shared.exceptions.IllegalOperationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class InitiativePublishingService {
    private final RedisService redisService;
    private final ProjectService projectService;
    private final ProjectServiceWorker projectServiceWorker;

    public void publishProject(Project project, Creator creator) {

        if(project.getReviewStatus() != null && !project.getReviewStatus().equals(ReviewStatus.Approved))
            throw new IllegalOperationException("Project must be approved by admin to be published");

        if(!project.getCreator().equals(creator))
            throw new IllegalOperationException("Cannot publish a project that belongs to another creator");

        // Grants individual access to project in-app messages
        redisService.addAuthorizedUserProjects(creator.getIndividual().getVolunteerId(), project.getProjectId());
        project.setStatus(ProjectStatus.OPEN);

        try{
            projectService.save(project);
            projectServiceWorker.sendProjectListing(project).subscribe();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
