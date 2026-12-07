package com.campussphere.service;

import com.campussphere.dto.AdminClubCreateDto;
import com.campussphere.dto.ClubOnboardingDto;
import com.campussphere.dto.ClubUpdateDto;
import com.campussphere.entity.Club;
import com.campussphere.entity.ClubOnboardingRequest;
import com.campussphere.entity.User;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ClubService {

    List<Club> getActiveClubs();

    List<Club> getAllClubs();

    Club getClubBySlug(String slug);

    Club getClubById(Long clubId);

    Club getClubForCoordinator(User coordinator);

    ClubOnboardingRequest submitOnboardingRequest(ClubOnboardingDto dto, MultipartFile logoFile, String ipAddress);

    List<ClubOnboardingRequest> getAllOnboardingRequests();

    List<ClubOnboardingRequest> getPendingOnboardingRequests();

    Club approveOnboardingRequest(Long requestId, String reviewNotes, User superAdmin, String ipAddress);

    ClubOnboardingRequest rejectOnboardingRequest(Long requestId, String reviewNotes, User superAdmin, String ipAddress);

    Club createClubByAdmin(AdminClubCreateDto dto, MultipartFile logoFile, User superAdmin, String ipAddress);

    Club updateClubProfile(User coordinator, ClubUpdateDto dto, MultipartFile logoFile, String ipAddress);

    Club toggleClubStatus(Long clubId, User superAdmin, String ipAddress);

    void toggleCoordinatorAccess(Long clubId, User superAdmin, String ipAddress);
}
