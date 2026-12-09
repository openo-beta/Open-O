package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.commn.model.Provider;
import ca.openosp.openo.utility.LoggedInInfo;
import cds.ReportsDocument.Reports;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.sql.Time;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests how the CDS export prints eForms to PDF and adds them as reports.
 *
 * @since 2026-11-25
 */
@DisplayName("CDS export of eForms")
class DemographicExportEformUnitTest extends DemographicExportActionUnitTestBase {

    @TempDir
    Path tmpDir;

    private final LoggedInInfo loggedInInfo = mock(LoggedInInfo.class);
    private final List<Map<String, Object>> eforms = new ArrayList<Map<String, Object>>();

    @BeforeEach
    void setUpEforms() throws Exception {
        reset(DemographicExportAction42Action.eformManager, DemographicExportAction42Action.providerManager);
        when(DemographicExportAction42Action.eformManager.findCurrentByDemographicIdNoData(any(), eq(54))).thenReturn(eforms);
        when(DemographicExportAction42Action.eformManager.printEformPDF(any(), anyInt())).thenAnswer(call -> {
            int fdid = call.getArgument(1);
            if (fdid == 999) throw new IllegalStateException("cannot print");
            return Files.write(Files.createTempFile(tmpDir, "eform", ".tmp"), "%PDF-1.4".getBytes());
        });
        Provider provider = new Provider();
        provider.setFirstName("doctor");
        provider.setLastName("oscardoc");
        when(DemographicExportAction42Action.providerManager.getProvider(any(), eq("999998"))).thenReturn(provider);
    }

    @AfterEach
    void resetManagers() {
        reset(DemographicExportAction42Action.eformManager, DemographicExportAction42Action.providerManager);
    }

    private Map<String, Object> eform(int fdid, String name, Time time) {
        Map<String, Object> eform = new HashMap<String, Object>();
        eform.put("id", fdid);
        eform.put("formName", name);
        eform.put("subject", "");
        eform.put("formDate", Date.valueOf("2026-11-17"));
        eform.put("formTime", time);
        eform.put("providerNo", "999998");
        eforms.add(eform);
        return eform;
    }

    @Test
    @DisplayName("should add the eForm PDF as a separate file named in FilePath")
    void shouldExportEformAsSeparatePdf_whenEformPrints() {
        eform(1404, "1.1 Lab Requisition", Time.valueOf("12:49:20"));

        action.exportEformReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        Reports report = patientRec.getReportsArray(0);
        assertThat(report.getFilePath()).isEqualTo("54_eform_1404.pdf");
        assertThat(new File(tmpDir.toFile(), "54_eform_1404.pdf")).exists();
        assertThat(action.patientSeparateFiles).extracting(File::getName).containsExactly("54_eform_1404.pdf");
        assertThat(report.getSourceAuthorPhysician().getAuthorName().getLastName()).isEqualTo("oscardoc");
        assertThat(report.getSentDateTime().getFullDateTime().get(java.util.Calendar.HOUR_OF_DAY)).isEqualTo(12);
        assertThat(report.getSentDateTime().getFullDateTime().get(java.util.Calendar.MINUTE)).isEqualTo(49);
        assertThat(report.isSetNotes()).isFalse();
    }

    @Test
    @DisplayName("should cut a form name longer than 60 characters")
    void shouldCutSubClass_whenFormNameTooLong() {
        eform(1, "A very long eForm name that is longer than the sixty characters allowed", Time.valueOf("09:00:00"));

        action.exportEformReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        assertThat(patientRec.getReportsArray(0).getSubClass()).hasSize(60);
    }

    @Test
    @DisplayName("should use midnight when the eForm has no time")
    void shouldUseMidnight_whenEformHasNoTime() {
        eform(2, "No time form", null);

        action.exportEformReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        java.util.Calendar sent = patientRec.getReportsArray(0).getSentDateTime().getFullDateTime();
        assertThat(sent.get(java.util.Calendar.DAY_OF_MONTH)).isEqualTo(17);
        assertThat(sent.get(java.util.Calendar.HOUR_OF_DAY)).isZero();
    }

    @Test
    @DisplayName("should log an error and export the other eForms when one cannot be printed")
    void shouldSkipEformWithError_whenPrintFails() {
        eform(999, "Broken form", Time.valueOf("10:00:00"));
        eform(3, "Good form", Time.valueOf("10:00:00"));

        action.exportEformReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        assertThat(patientRec.sizeOfReportsArray()).isEqualTo(1);
        assertThat(patientRec.getReportsArray(0).getSubClass()).isEqualTo("Good form");
        assertThat(action.exportError).anyMatch(line -> line.contains("Patient 54") && line.contains("could not be printed"));
    }

    @Test
    @DisplayName("should export no eForms and note it in the export log when the user may not read them")
    void shouldSkipEforms_whenUserMayNotReadThem() {
        when(DemographicExportAction42Action.eformManager.findCurrentByDemographicIdNoData(any(), eq(54)))
                .thenThrow(new RuntimeException("missing required sec object (_eform)"));

        action.exportEformReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        assertThat(patientRec.sizeOfReportsArray()).isZero();
        assertThat(action.exportError).anyMatch(line -> line.contains("eForms of Patient 54 could not be read"));
    }

    @Test
    @DisplayName("should print eForms with the read privilege and remove the printer's temporary folder")
    void shouldPrintWithReadPrivilegeAndRemoveTemporaryFolder_whenEformPrints() throws Exception {
        eform(7, "Intake", Time.valueOf("10:00:00"));
        Path printerFolder = Files.createTempDirectory(tmpDir, "tempPDF");
        when(DemographicExportAction42Action.eformManager.printEformPDF(any(), eq(7)))
                .thenReturn(Files.write(printerFolder.resolve("Intake_1.pdf"), "%PDF-1.4".getBytes()));
        File exportFolder = Files.createDirectories(tmpDir.resolve("eforms")).toFile();

        action.eformToPDF(loggedInInfo, "54", exportFolder);

        assertThat(new File(exportFolder, "54_eform_7.pdf")).exists();
        assertThat(printerFolder).doesNotExist();
        verify(DemographicExportAction42Action.eformManager, never()).createEformPDF(any(), anyInt());
    }
}
