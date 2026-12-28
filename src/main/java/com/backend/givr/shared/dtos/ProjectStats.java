package com.backend.givr.shared.dtos;

public record ProjectStats(
        Long publishableProjects,
        Long pendingApplications,
        Long pendingDonations,
        Long acceptedDonations
) {
}