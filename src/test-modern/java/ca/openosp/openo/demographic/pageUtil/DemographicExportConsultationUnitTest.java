package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.consultations.ConsultationRequestSearchFilter;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.PDFGenerationException;
import ca.openosp.openo.webserv.rest.to.model.ConsultationRequestSearchResult;
import cds.ReportsDocument.Reports;
import cdsDt.ReportClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * Tests how the CDS export prints consultation requests to PDF and adds them as reports.
 *
 * @since 2026-11-26
 */
@DisplayName("CDS export of consultation requests")
class DemographicExportConsultationUnitTest extends DemographicExportActionUnitTestBase {

    @TempDir
    Path tmpDir;

    private final LoggedInInfo loggedInInfo = mock(LoggedInInfo.class);
    // consultation requests by the status asked for; the null key is the search without a status
    private final Map<Integer, List<ConsultationRequestSearchResult>> byStatus = new HashMap<Integer, List<ConsultationRequestSearchResult>>();

    @BeforeEach
    void setUpConsultations() throws Exception {
        reset(DemographicExportAction42Action.consultationManager);
        when(DemographicExportAction42Action.consultationManager.getConsultationCount(any(ConsultationRequestSearchFilter.class)))
                .thenAnswer(call -> found(call.getArgument(0)).size());
        when(DemographicExportAction42Action.consultationManager.search(any(), any(ConsultationRequestSearchFilter.class)))
                .thenAnswer(call -> found(call.getArgument(1)));
        when(DemographicExportAction42Action.consultationManager.renderConsultationRequest(any(), any())).thenAnswer(call -> {
            ConsultationRequestSearchResult consult = call.getArgument(1);
            if (consult.getId() == 999) throw new PDFGenerationException("cannot print");
            return Files.write(Files.createTempFile(tmpDir, "consult", ".tmp"), "%PDF-1.4".getBytes());
        });
    }

    @AfterEach
    void resetManager() {
        reset(DemographicExportAction42Action.consultationManager);
    }

    private List<ConsultationRequestSearchResult> found(ConsultationRequestSearchFilter filter) {
        return byStatus.getOrDefault(filter.getStatus(), Collections.emptyList());
    }

    private void consult(Integer status, int id, String service) {
        ConsultationRequestSearchResult consult = new ConsultationRequestSearchResult();
        consult.setId(id);
        consult.setServiceName(service);
        consult.setReferralDate(new Date());
        byStatus.computeIfAbsent(status, s -> new ArrayList<ConsultationRequestSearchResult>()).add(consult);
    }

    @Test
    @DisplayName("should add the consultation PDF as a separate file named in FilePath")
    void shouldExportConsultationAsSeparatePdf_whenConsultationPrints() {
        consult(null, 12, "Cardiology");

        action.exportConsultationReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        Reports report = patientRec.getReportsArray(0);
        assertThat(report.getFilePath()).isEqualTo("54_consult_12.pdf");
        assertThat(new File(tmpDir.toFile(), "54_consult_12.pdf")).exists();
        assertThat(report.getClass1()).isEqualTo(ReportClass.CONSULTANT_REPORT);
        assertThat(report.getSubClass()).isEqualTo("Cardiology");
        assertThat(report.isSetSentDateTime()).isTrue();
    }

    @Test
    @DisplayName("should also export Completed and Booking Confirmed consultations")
    void shouldExportCompletedAndBookedConsultations_whenPatientHasThem() {
        consult(null, 1, "Open");
        consult(4, 2, "Completed");
        consult(5, 3, "Booked");

        action.exportConsultationReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        assertThat(patientRec.sizeOfReportsArray()).isEqualTo(3);
    }

    @Test
    @DisplayName("should skip a consultation that cannot be printed and note it in the export log")
    void shouldSkipConsultation_whenConsultationCannotBePrinted() {
        consult(null, 999, "Broken");
        consult(null, 12, "Cardiology");

        action.exportConsultationReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        assertThat(patientRec.sizeOfReportsArray()).isEqualTo(1);
        assertThat(action.exportError).anyMatch(line -> line.contains("A consultation request of Patient 54 could not be printed"));
    }

    @Test
    @DisplayName("should export no consultations and note it in the export log when the user may not read them")
    void shouldSkipConsultations_whenUserMayNotReadThem() {
        consult(null, 12, "Cardiology");
        when(DemographicExportAction42Action.consultationManager.search(any(), any(ConsultationRequestSearchFilter.class)))
                .thenThrow(new RuntimeException("Access Denied"));

        action.exportConsultationReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        assertThat(patientRec.sizeOfReportsArray()).isZero();
        assertThat(action.exportError).anyMatch(line -> line.contains("Consultation requests of Patient 54 could not be read"));
    }

    @Test
    @DisplayName("should remove the printer's temporary folder of each consultation, printed or not")
    void shouldRemoveTemporaryFolder_whenConsultationIsSavedOrFails() throws Exception {
        consult(null, 12, "Cardiology");
        consult(null, 13, "Neurology");
        Path savedFolder = Files.createTempDirectory(tmpDir, "tempPDF");
        Path failedFolder = Files.createTempDirectory(tmpDir, "tempPDF");
        doAnswer(call -> {
            ConsultationRequestSearchResult consult = call.getArgument(1);
            Path folder = consult.getId() == 12 ? savedFolder : failedFolder;
            return Files.write(folder.resolve("temporaryPDF1.pdf"), "%PDF-1.4".getBytes());
        }).when(DemographicExportAction42Action.consultationManager).renderConsultationRequest(any(), any());
        // the second consultation cannot be saved: its file name is taken by a folder
        File exportFolder = Files.createDirectories(tmpDir.resolve("consultationRequests")).toFile();
        Files.createDirectories(exportFolder.toPath().resolve("54_consult_13.pdf").resolve("taken"));

        action.consultRequestToPDF(loggedInInfo, "54", exportFolder);

        assertThat(new File(exportFolder, "54_consult_12.pdf")).isFile();
        assertThat(savedFolder).doesNotExist();
        assertThat(failedFolder).doesNotExist();
        assertThat(action.exportError).containsExactly("Error! A consultation request of Patient 54 could not be printed to PDF, not exported");
    }
}
