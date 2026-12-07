package com.campussphere.service;

import com.campussphere.dto.ClubReportDto;
import com.campussphere.dto.EventReportDto;
import com.campussphere.dto.PlatformReportDto;
import com.campussphere.entity.User;
import com.campussphere.enums.ReportStage;

import java.time.LocalDate;

public interface ReportService {

    EventReportDto generateEventReport(User actor, Long eventId, ReportStage stage);

    ClubReportDto generateClubReport(User actor, Long clubId, LocalDate fromDate, LocalDate toDate);

    PlatformReportDto generatePlatformReport(User superAdmin, LocalDate fromDate, LocalDate toDate);
}
