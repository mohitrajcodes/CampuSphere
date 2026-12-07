package com.campussphere.repository;

import com.campussphere.entity.ClubOnboardingRequest;
import com.campussphere.enums.OnboardingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ClubOnboardingRequestRepository extends JpaRepository<ClubOnboardingRequest, Long> {

    List<ClubOnboardingRequest> findByStatusOrderByCreatedAtDesc(OnboardingStatus status);

    @Query("SELECT r FROM ClubOnboardingRequest r LEFT JOIN FETCH r.createdClub ORDER BY r.createdAt DESC")
    List<ClubOnboardingRequest> findAllByOrderByCreatedAtDesc();

    long countByStatus(OnboardingStatus status);

    boolean existsByClubNameIgnoreCaseAndStatus(String clubName, OnboardingStatus status);

    boolean existsByCoordinatorEmailIgnoreCaseAndStatus(String coordinatorEmail, OnboardingStatus status);
}
