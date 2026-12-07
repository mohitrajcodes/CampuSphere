package com.campussphere.dto;

import jakarta.validation.constraints.*;

public class ClubOnboardingDto {

    @NotBlank(message = "Club name is required")
    @Size(min = 2, max = 120)
    private String clubName;

    @NotBlank(message = "Short description is required")
    @Size(min = 10, max = 280)
    private String shortDescription;

    @NotBlank(message = "Detailed club description is required")
    @Size(min = 20, max = 5000)
    private String description;

    @Size(max = 300)
    private String websiteUrl;

    @Size(max = 300)
    private String instagramUrl;

    @Size(max = 300)
    private String linkedinUrl;

    @Size(max = 300)
    private String githubUrl;

    @Size(max = 300)
    private String otherSocialUrl;

    @NotBlank(message = "Chief Coordinator name is required")
    @Size(min = 2, max = 120)
    private String coordinatorName;

    @NotBlank(message = "Chief Coordinator email is required")
    @Email(message = "Valid coordinator email is required")
    @Size(max = 160)
    private String coordinatorEmail;

    @NotBlank(message = "Coordinator Student ID is required")
    @Size(min = 3, max = 64)
    private String coordinatorStudentId;

    @Size(max = 24)
    private String coordinatorPhone;

    @NotBlank(message = "Coordinator department is required")
    @Size(max = 80)
    private String coordinatorDepartment;

    @NotBlank(message = "Coordinator login password is required")
    @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
    private String coordinatorPassword;

    @NotBlank(message = "Please confirm your password")
    private String coordinatorConfirmPassword;

    public String getClubName() { return clubName; }
    public void setClubName(String clubName) { this.clubName = clubName; }

    public String getShortDescription() { return shortDescription; }
    public void setShortDescription(String shortDescription) { this.shortDescription = shortDescription; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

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

    public String getCoordinatorPassword() { return coordinatorPassword; }
    public void setCoordinatorPassword(String coordinatorPassword) { this.coordinatorPassword = coordinatorPassword; }

    public String getCoordinatorConfirmPassword() { return coordinatorConfirmPassword; }
    public void setCoordinatorConfirmPassword(String coordinatorConfirmPassword) { this.coordinatorConfirmPassword = coordinatorConfirmPassword; }
}
