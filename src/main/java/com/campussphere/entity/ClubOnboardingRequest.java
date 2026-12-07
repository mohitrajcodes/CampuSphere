package com.campussphere.entity;

import com.campussphere.enums.OnboardingStatus;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "club_onboarding_requests")
public class ClubOnboardingRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "club_name", nullable = false, length = 120)
    private String clubName;

    @Column(name = "short_description", nullable = false, length = 280)
    private String shortDescription;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "logo_path", length = 500)
    private String logoPath;

    @Column(name = "website_url", length = 300)
    private String websiteUrl;

    @Column(name = "instagram_url", length = 300)
    private String instagramUrl;

    @Column(name = "linkedin_url", length = 300)
    private String linkedinUrl;

    @Column(name = "github_url", length = 300)
    private String githubUrl;

    @Column(name = "other_social_url", length = 300)
    private String otherSocialUrl;

    @Column(name = "coordinator_name", nullable = false, length = 120)
    private String coordinatorName;

    @Column(name = "coordinator_email", nullable = false, length = 160)
    private String coordinatorEmail;

    @Column(name = "coordinator_student_id", nullable = false, length = 64)
    private String coordinatorStudentId;

    @Column(name = "coordinator_phone", length = 24)
    private String coordinatorPhone;

    @Column(name = "coordinator_department", nullable = false, length = 80)
    private String coordinatorDepartment;

    @Column(name = "coordinator_password_hash", length = 255)
    private String coordinatorPasswordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private OnboardingStatus status = OnboardingStatus.PENDING;

    @Column(name = "review_notes", length = 1000)
    private String reviewNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_id")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_club_id")
    private Club createdClub;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getClubName() { return clubName; }
    public void setClubName(String clubName) { this.clubName = clubName; }

    public String getShortDescription() { return shortDescription; }
    public void setShortDescription(String shortDescription) { this.shortDescription = shortDescription; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getLogoPath() { return logoPath; }
    public void setLogoPath(String logoPath) { this.logoPath = logoPath; }

    public String getWebsiteUrl() { return websiteUrl; }
    public void setWebsiteUrl(String websiteUrl) { this.websiteUrl = websiteUrl; }

    public String getInstagramUrl() { return instagramUrl; }
    public void setInstagramUrl(String instagramUrl) { this.instagramUrl = instagramUrl; }

    public String getLinkedinUrl() { return linkedinUrl; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }

    public String getGithubUrl() { return githubUrl; }
    public void setGithubUrl(String githubUrl) { this.githubUrl = githubUrl; }

    public String getOtherSocialUrl() { return otherSocialUrl; }
    public void setOtherSocialUrl(String otherSocialUrl) { this.otherSocialUrl = otherSocialUrl; }

    public String getCoordinatorName() { return coordinatorName; }
    public void setCoordinatorName(String coordinatorName) { this.coordinatorName = coordinatorName; }

    public String getCoordinatorEmail() { return coordinatorEmail; }
    public void setCoordinatorEmail(String coordinatorEmail) { this.coordinatorEmail = coordinatorEmail; }

    public String getCoordinatorStudentId() { return coordinatorStudentId; }
    public void setCoordinatorStudentId(String coordinatorStudentId) { this.coordinatorStudentId = coordinatorStudentId; }

    public String getCoordinatorPhone() { return coordinatorPhone; }
    public void setCoordinatorPhone(String coordinatorPhone) { this.coordinatorPhone = coordinatorPhone; }

    public String getCoordinatorDepartment() { return coordinatorDepartment; }
    public void setCoordinatorDepartment(String coordinatorDepartment) { this.coordinatorDepartment = coordinatorDepartment; }

    public String getCoordinatorPasswordHash() { return coordinatorPasswordHash; }
    public void setCoordinatorPasswordHash(String coordinatorPasswordHash) { this.coordinatorPasswordHash = coordinatorPasswordHash; }

    public OnboardingStatus getStatus() { return status; }
    public void setStatus(OnboardingStatus status) { this.status = status; }

    public String getReviewNotes() { return reviewNotes; }
    public void setReviewNotes(String reviewNotes) { this.reviewNotes = reviewNotes; }

    public User getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(User reviewedBy) { this.reviewedBy = reviewedBy; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }

    public Club getCreatedClub() { return createdClub; }
    public void setCreatedClub(Club createdClub) { this.createdClub = createdClub; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
