package com.campussphere.repository;

import com.campussphere.entity.Club;
import com.campussphere.enums.ClubStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ClubRepository extends JpaRepository<Club, Long> {

    Optional<Club> findBySlug(String slug);

    Optional<Club> findByCoordinatorId(Long coordinatorUserId);

    boolean existsByNameIgnoreCase(String name);

    boolean existsBySlug(String slug);

    long countByStatus(ClubStatus status);

    List<Club> findByStatusOrderByNameAsc(ClubStatus status);

    List<Club> findAllByOrderByCreatedAtDesc();

    @Query("SELECT c FROM Club c LEFT JOIN FETCH c.coordinator ORDER BY c.name ASC")
    List<Club> findAllWithCoordinator();
}
