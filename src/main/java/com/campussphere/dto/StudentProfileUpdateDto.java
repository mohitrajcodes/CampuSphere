package com.campussphere.dto;

import jakarta.validation.constraints.*;

public class StudentProfileUpdateDto {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 120)
    private String fullName;

    @NotBlank(message = "Department is required")
    @Size(max = 80)
    private String department;

    @NotNull(message = "Academic year is required")
    @Min(1)
    @Max(5)
    private Integer academicYear;

    @NotNull(message = "Semester is required")
    @Min(1)
    @Max(10)
    private Integer semester;

    @Size(max = 24)
    private String phone;

    @Size(max = 500)
    private String bio;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public Integer getAcademicYear() { return academicYear; }
    public void setAcademicYear(Integer academicYear) { this.academicYear = academicYear; }

    public Integer getSemester() { return semester; }
    public void setSemester(Integer semester) { this.semester = semester; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
}
