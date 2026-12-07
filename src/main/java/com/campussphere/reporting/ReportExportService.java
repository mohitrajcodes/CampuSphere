package com.campussphere.reporting;

import com.campussphere.dto.ClubReportDto;
import com.campussphere.dto.EventReportDto;
import com.campussphere.dto.ParticipantDto;
import com.campussphere.dto.PlatformReportDto;
import com.campussphere.util.InputSanitizer;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class ReportExportService {

    private static final Color NAVY = new Color(15, 30, 61);
    private static final Color HEADER_BG = new Color(29, 78, 216);
    private static final Color STRIPE_BG = new Color(241, 245, 249);
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public byte[] exportParticipantsCsv(List<ParticipantDto> participants) {
        StringBuilder sb = new StringBuilder();
        sb.append("Reference,Student Name,Student ID,Email,Department,Year,Semester,Registered At,Status,Attendance,Marked By,Marked At\n");
        for (ParticipantDto p : participants) {
            sb.append(csvCell(p.registrationReference())).append(',')
              .append(csvCell(p.studentName())).append(',')
              .append(csvCell(p.studentId())).append(',')
              .append(csvCell(p.email())).append(',')
              .append(csvCell(p.department())).append(',')
              .append(p.academicYear() != null ? p.academicYear() : "").append(',')
              .append(p.semester() != null ? p.semester() : "").append(',')
              .append(csvCell(p.registeredAt() != null ? p.registeredAt().format(TS_FMT) : "")).append(',')
              .append(csvCell(p.registrationStatus().getDisplayName())).append(',')
              .append(csvCell(p.attendanceStatus().getDisplayName())).append(',')
              .append(csvCell(p.markedByName() != null ? p.markedByName() : "")).append(',')
              .append(csvCell(p.markedAt() != null ? p.markedAt().format(TS_FMT) : ""))
              .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportEventReportExcel(EventReportDto report) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = createExcelHeaderStyle(wb);

            Sheet summary = wb.createSheet("Event Summary");
            String[][] summaryRows = {
                    {"Platform", "CampuSphere — Bengal College of Engineering and Technology (BCET)"},
                    {"Report Stage", report.stage().getDisplayName()},
                    {"Event Title", report.eventTitle()},
                    {"Organizing Club", report.clubName()},
                    {"Event Date", report.eventDate().toString()},
                    {"Venue", report.venue()},
                    {"Status", report.status().getDisplayName()},
                    {"Max Capacity", String.valueOf(report.maxCapacity())},
                    {"Total Registrations", String.valueOf(report.totalRegistrations())},
                    {"Confirmed Registrations", String.valueOf(report.confirmedRegistrations())},
                    {"Cancelled Registrations", String.valueOf(report.cancelledRegistrations())},
                    {"Available Capacity", String.valueOf(report.availableCapacity())},
                    {"Present Participants", String.valueOf(report.presentCount())},
                    {"Absent Participants", String.valueOf(report.absentCount())},
                    {"Not Marked", String.valueOf(report.notMarkedCount())},
                    {"Attendance Percentage", report.attendancePercentage() + "%"}
            };
            for (int i = 0; i < summaryRows.length; i++) {
                Row row = summary.createRow(i);
                Cell c0 = row.createCell(0);
                c0.setCellValue(summaryRows[i][0]);
                c0.setCellStyle(headerStyle);
                row.createCell(1).setCellValue(summaryRows[i][1]);
            }
            summary.autoSizeColumn(0);
            summary.autoSizeColumn(1);

            Sheet participantsSheet = wb.createSheet("Participants");
            String[] cols = {"Reference", "Student Name", "Student ID", "Email", "Department", "Year", "Semester", "Registered At", "Status", "Attendance"};
            Row headerRow = participantsSheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
            }
            int rowIdx = 1;
            for (ParticipantDto p : report.participants()) {
                Row r = participantsSheet.createRow(rowIdx++);
                r.createCell(0).setCellValue(safeStr(p.registrationReference()));
                r.createCell(1).setCellValue(safeStr(p.studentName()));
                r.createCell(2).setCellValue(safeStr(p.studentId()));
                r.createCell(3).setCellValue(safeStr(p.email()));
                r.createCell(4).setCellValue(safeStr(p.department()));
                r.createCell(5).setCellValue(p.academicYear() != null ? p.academicYear().toString() : "");
                r.createCell(6).setCellValue(p.semester() != null ? p.semester().toString() : "");
                r.createCell(7).setCellValue(p.registeredAt() != null ? p.registeredAt().format(TS_FMT) : "");
                r.createCell(8).setCellValue(p.registrationStatus().getDisplayName());
                r.createCell(9).setCellValue(p.attendanceStatus().getDisplayName());
            }
            for (int i = 0; i < cols.length; i++) {
                participantsSheet.autoSizeColumn(i);
            }

            Sheet breakdownSheet = wb.createSheet("Breakdowns");
            Row bh = breakdownSheet.createRow(0);
            bh.createCell(0).setCellValue("Department");
            bh.createCell(1).setCellValue("Confirmed Participants");
            bh.getCell(0).setCellStyle(headerStyle);
            bh.getCell(1).setCellStyle(headerStyle);
            int br = 1;
            for (Map.Entry<String, Long> entry : report.departmentBreakdown().entrySet()) {
                Row row = breakdownSheet.createRow(br++);
                row.createCell(0).setCellValue(entry.getKey());
                row.createCell(1).setCellValue(entry.getValue());
            }
            breakdownSheet.autoSizeColumn(0);
            breakdownSheet.autoSizeColumn(1);

            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate Excel report", ex);
        }
    }

    public byte[] exportEventReportPdf(EventReportDto report) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 32, 32, 32, 32);
            PdfWriter.getInstance(doc, out);
            doc.open();

            addPdfBanner(doc, "Event Participation & Attendance Report",
                    report.eventTitle() + " • " + report.clubName() + " • Stage: " + report.stage().getDisplayName());

            PdfPTable kpi = new PdfPTable(4);
            kpi.setWidthPercentage(100);
            kpi.setSpacingAfter(14);
            addKpiCell(kpi, "Event Date / Venue", report.eventDate() + " | " + report.venue());
            addKpiCell(kpi, "Confirmed / Capacity", report.confirmedRegistrations() + " / " + report.maxCapacity());
            addKpiCell(kpi, "Present / Absent", report.presentCount() + " / " + report.absentCount());
            addKpiCell(kpi, "Attendance Rate", report.attendancePercentage() + "%");
            doc.add(kpi);

            PdfPTable table = new PdfPTable(new float[]{2.0f, 2.2f, 1.4f, 1.5f, 0.9f, 1.3f, 1.4f});
            table.setWidthPercentage(100);
            addTableHeader(table, "Reference", "Student Name", "Student ID", "Department", "Year", "Reg Status", "Attendance");
            int idx = 0;
            for (ParticipantDto p : report.participants()) {
                Color bg = (idx++ % 2 == 1) ? STRIPE_BG : Color.WHITE;
                addBodyCell(table, p.registrationReference(), bg);
                addBodyCell(table, p.studentName(), bg);
                addBodyCell(table, p.studentId(), bg);
                addBodyCell(table, p.department(), bg);
                addBodyCell(table, p.academicYear() != null ? "Year " + p.academicYear() : "-", bg);
                addBodyCell(table, p.registrationStatus().getDisplayName(), bg);
                addBodyCell(table, p.attendanceStatus().getDisplayName(), bg);
            }
            doc.add(table);
            addPdfFooter(doc);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate PDF report", ex);
        }
    }

    public byte[] exportClubReportExcel(ClubReportDto report) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = createExcelHeaderStyle(wb);
            Sheet sheet = wb.createSheet("Club Report");
            String[][] rows = {
                    {"Club Name", report.clubName()},
                    {"Status", report.status().getDisplayName()},
                    {"Total Events", String.valueOf(report.totalEvents())},
                    {"Upcoming Events", String.valueOf(report.upcomingEvents())},
                    {"Ongoing Events", String.valueOf(report.ongoingEvents())},
                    {"Completed Events", String.valueOf(report.completedEvents())},
                    {"Cancelled Events", String.valueOf(report.cancelledEvents())},
                    {"Total Registrations", String.valueOf(report.totalRegistrations())},
                    {"Confirmed Registrations", String.valueOf(report.confirmedRegistrations())},
                    {"Total Present", String.valueOf(report.totalPresent())},
                    {"Attendance Percentage", report.attendancePercentage() + "%"}
            };
            for (int i = 0; i < rows.length; i++) {
                Row r = sheet.createRow(i);
                Cell c0 = r.createCell(0);
                c0.setCellValue(rows[i][0]);
                c0.setCellStyle(headerStyle);
                r.createCell(1).setCellValue(rows[i][1]);
            }
            sheet.autoSizeColumn(0);
            sheet.autoSizeColumn(1);

            Sheet popular = wb.createSheet("Top Events");
            Row ph = popular.createRow(0);
            String[] pCols = {"Event Title", "Confirmed Registrations", "Max Capacity"};
            for (int i = 0; i < pCols.length; i++) {
                Cell c = ph.createCell(i);
                c.setCellValue(pCols[i]);
                c.setCellStyle(headerStyle);
            }
            int idx = 1;
            for (ClubReportDto.PopularEventStat stat : report.popularEvents()) {
                Row r = popular.createRow(idx++);
                r.createCell(0).setCellValue(stat.title());
                r.createCell(1).setCellValue(stat.confirmedRegistrations());
                r.createCell(2).setCellValue(stat.maxCapacity());
            }
            for (int i = 0; i < pCols.length; i++) popular.autoSizeColumn(i);

            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to export Club Excel report", ex);
        }
    }

    public byte[] exportClubReportPdf(ClubReportDto report) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            addPdfBanner(doc, "Club Activity & Participation Report", report.clubName() + " • Status: " + report.status().getDisplayName());

            PdfPTable kpi = new PdfPTable(3);
            kpi.setWidthPercentage(100);
            kpi.setSpacingAfter(14);
            addKpiCell(kpi, "Events (Total / Completed)", report.totalEvents() + " / " + report.completedEvents());
            addKpiCell(kpi, "Confirmed Registrations", String.valueOf(report.confirmedRegistrations()));
            addKpiCell(kpi, "Attendance Rate", report.attendancePercentage() + "% (" + report.totalPresent() + " present)");
            doc.add(kpi);

            PdfPTable table = new PdfPTable(new float[]{3.5f, 1.5f, 1.5f});
            table.setWidthPercentage(100);
            addTableHeader(table, "Most Popular Events", "Confirmed", "Max Capacity");
            int idx = 0;
            for (ClubReportDto.PopularEventStat stat : report.popularEvents()) {
                Color bg = (idx++ % 2 == 1) ? STRIPE_BG : Color.WHITE;
                addBodyCell(table, stat.title(), bg);
                addBodyCell(table, String.valueOf(stat.confirmedRegistrations()), bg);
                addBodyCell(table, String.valueOf(stat.maxCapacity()), bg);
            }
            doc.add(table);
            addPdfFooter(doc);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to export Club PDF report", ex);
        }
    }

    public byte[] exportPlatformReportExcel(PlatformReportDto report) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = createExcelHeaderStyle(wb);
            Sheet summary = wb.createSheet("Platform Overview");
            String[][] kpis = {
                    {"Institution", "Bengal College of Engineering and Technology (BCET)"},
                    {"Active Clubs", report.totalActiveClubs() + " / " + report.totalClubs()},
                    {"Registered Students", String.valueOf(report.totalStudents())},
                    {"Total Events", String.valueOf(report.totalEvents())},
                    {"Published Events", String.valueOf(report.publishedEvents())},
                    {"Confirmed Registrations", String.valueOf(report.totalConfirmedRegistrations())},
                    {"Total Present", String.valueOf(report.totalPresent())},
                    {"Overall Attendance %", report.overallAttendancePercentage() + "%"}
            };
            for (int i = 0; i < kpis.length; i++) {
                Row r = summary.createRow(i);
                Cell c0 = r.createCell(0);
                c0.setCellValue(kpis[i][0]);
                c0.setCellStyle(headerStyle);
                r.createCell(1).setCellValue(kpis[i][1]);
            }
            summary.autoSizeColumn(0);
            summary.autoSizeColumn(1);

            Sheet clubs = wb.createSheet("Club Comparison");
            Row ch = clubs.createRow(0);
            String[] cCols = {"Club Name", "Events Organized", "Confirmed Registrations", "Present Attendance"};
            for (int i = 0; i < cCols.length; i++) {
                Cell c = ch.createCell(i);
                c.setCellValue(cCols[i]);
                c.setCellStyle(headerStyle);
            }
            int idx = 1;
            for (PlatformReportDto.ClubComparisonStat stat : report.clubComparisons()) {
                Row r = clubs.createRow(idx++);
                r.createCell(0).setCellValue(stat.clubName());
                r.createCell(1).setCellValue(stat.eventCount());
                r.createCell(2).setCellValue(stat.confirmedRegistrations());
                r.createCell(3).setCellValue(stat.presentCount());
            }
            for (int i = 0; i < cCols.length; i++) clubs.autoSizeColumn(i);

            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to export Platform Excel report", ex);
        }
    }

    public byte[] exportPlatformReportPdf(PlatformReportDto report) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            addPdfBanner(doc, "BCET CampuSphere — Platform Executive Report",
                    "Institutional Event Participation & Club Analytics");

            PdfPTable kpi = new PdfPTable(4);
            kpi.setWidthPercentage(100);
            kpi.setSpacingAfter(14);
            addKpiCell(kpi, "Active Clubs", report.totalActiveClubs() + " / " + report.totalClubs());
            addKpiCell(kpi, "Students", String.valueOf(report.totalStudents()));
            addKpiCell(kpi, "Events / Registrations", report.totalEvents() + " / " + report.totalConfirmedRegistrations());
            addKpiCell(kpi, "Overall Attendance", report.overallAttendancePercentage() + "%");
            doc.add(kpi);

            PdfPTable table = new PdfPTable(new float[]{3.0f, 1.3f, 1.5f, 1.5f});
            table.setWidthPercentage(100);
            addTableHeader(table, "Club Name", "Events", "Registrations", "Present");
            int idx = 0;
            for (PlatformReportDto.ClubComparisonStat stat : report.clubComparisons()) {
                Color bg = (idx++ % 2 == 1) ? STRIPE_BG : Color.WHITE;
                addBodyCell(table, stat.clubName(), bg);
                addBodyCell(table, String.valueOf(stat.eventCount()), bg);
                addBodyCell(table, String.valueOf(stat.confirmedRegistrations()), bg);
                addBodyCell(table, String.valueOf(stat.presentCount()), bg);
            }
            doc.add(table);
            addPdfFooter(doc);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to export Platform PDF report", ex);
        }
    }

    public byte[] exportPlatformReportCsv(PlatformReportDto report) {
        StringBuilder sb = new StringBuilder();
        sb.append("Club Name,Events Organized,Confirmed Registrations,Present Attendance\n");
        for (PlatformReportDto.ClubComparisonStat stat : report.clubComparisons()) {
            sb.append(csvCell(stat.clubName())).append(',')
              .append(stat.eventCount()).append(',')
              .append(stat.confirmedRegistrations()).append(',')
              .append(stat.presentCount()).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private CellStyle createExcelHeaderStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        org.apache.poi.ss.usermodel.Font font = wb.createFont();
        font.setColor(IndexedColors.WHITE.getIndex());
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    private void addPdfBanner(Document doc, String title, String subtitle) throws Exception {
        Font brandFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, new Color(13, 148, 136));
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, NAVY);
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(71, 85, 105));

        doc.add(new Paragraph("CAMPUSPHERE • BENGAL COLLEGE OF ENGINEERING AND TECHNOLOGY", brandFont));
        Paragraph pTitle = new Paragraph(title, titleFont);
        pTitle.setSpacingBefore(4);
        doc.add(pTitle);
        Paragraph pSub = new Paragraph(subtitle, subFont);
        pSub.setSpacingAfter(14);
        doc.add(pSub);
    }

    private void addKpiCell(PdfPTable table, String label, String value) {
        PdfPCell cell = new PdfPCell();
        cell.setPadding(8);
        cell.setBackgroundColor(new Color(248, 250, 252));
        cell.setBorderColor(new Color(226, 232, 240));
        Paragraph p = new Paragraph();
        p.add(new Chunk(label + "\n", FontFactory.getFont(FontFactory.HELVETICA, 8, new Color(100, 116, 139))));
        p.add(new Chunk(value, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, NAVY)));
        cell.addElement(p);
        table.addCell(cell);
    }

    private void addTableHeader(PdfPTable table, String... headers) {
        Font f = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, f));
            cell.setBackgroundColor(HEADER_BG);
            cell.setPadding(7);
            cell.setBorderColor(HEADER_BG);
            table.addCell(cell);
        }
    }

    private void addBodyCell(PdfPTable table, String text, Color bg) {
        Font f = FontFactory.getFont(FontFactory.HELVETICA, 9, NAVY);
        PdfPCell cell = new PdfPCell(new Phrase(safeStr(text), f));
        cell.setBackgroundColor(bg);
        cell.setPadding(6);
        cell.setBorderColor(new Color(226, 232, 240));
        table.addCell(cell);
    }

    private void addPdfFooter(Document doc) throws Exception {
        Paragraph footer = new Paragraph(
                "Generated by CampuSphere BCET on " + LocalDateTime.now().format(TS_FMT),
                FontFactory.getFont(FontFactory.HELVETICA, 8, Element.ALIGN_RIGHT));
        footer.setSpacingBefore(14);
        doc.add(footer);
    }

    private String csvCell(String raw) {
        String safe = InputSanitizer.sanitizeCsvCell(raw);
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private String safeStr(String s) {
        return s != null ? s : "";
    }
}
