package com.campussphere.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AdminClubCreateDto {

    @NotBlank(message = "Club name is required")
    @Size(min = 2, max = 120)
    private String name;

    @NotBlank(message = "Short description is required")
    @Size(min = 10, max = 280)
    private String shortDescription;

    @NotBlank(message = "Detailed description is required")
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
    private String chiefCoordinatorName;

    @NotBlank(message = "Chief Coordinator email is required")
    @Email
    @Size(max = 160)
    private String chiefCoordinatorEmail;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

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

    public String getChiefCoordinatorName() { return chiefCoordinatorName; }
    public void setChiefCoordinatorName(String chiefCoordinatorName) { this.chiefCoordinatorName = chiefCoordinatorName; }

    public String getChiefCoordinatorEmail() { return chiefCoordinatorEmail; }
    public void setChiefCoordinatorEmail(String chiefCoordinatorEmail) { this.chiefCoordinatorEmail = chiefCoordinatorEmail; }
}
