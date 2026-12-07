package com.campussphere.repository;

import com.campussphere.entity.User;
import com.campussphere.enums.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(UserRole role);

    long countByRole(UserRole role);

    long countByRoleAndEnabledTrue(UserRole role);

    List<User> findByRoleOrderByCreatedAtDesc(UserRole role);

    @Query("""
        SELECT u FROM User u
        LEFT JOIN FETCH u.studentProfile sp
        WHERE u.role = :role
        AND (:search IS NULL OR :search = '' OR
             LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(sp.studentId) LIKE LOWER(CONCAT('%', :search, '%')) OR
             LOWER(sp.department) LIKE LOWER(CONCAT('%', :search, '%')))
        """)
    Page<User> searchStudents(@Param("role") UserRole role, @Param("search") String search, Pageable pageable);
}
