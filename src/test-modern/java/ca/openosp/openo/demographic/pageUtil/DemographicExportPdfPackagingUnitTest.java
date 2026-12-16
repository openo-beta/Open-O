package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.OscarProperties;
import ca.openosp.openo.commn.model.Demographic;
import ca.openosp.openo.managers.DemographicManager;
import ca.openosp.openo.utility.LoggedInInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests how the PDF export zips, logs, downloads and deletes its files.
 *
 * @since 2026-12-07
 */
@DisplayName("PDF export packaging")
@Tag("unit")
@Tag("fast")
class DemographicExportPdfPackagingUnitTest extends DemographicExportActionUnitTestBase {

    private static final String ENCRYPTED_ONLY = "demographic.export.encryptedOnly";
    private static final String PATIENT_FOLDER = "Doe_John_1234567890_1980-01-15_1";

    @TempDir
    Path tmpRoot;

    private final OscarProperties properties = OscarProperties.getInstance();
    private String oldTmpDir;
    private String oldEncryptedOnly;
    private MockHttpServletResponse response;
    private MockHttpSession session;
    private File exportDir;

    @BeforeEach
    void setUpExportFolder() throws Exception {
        oldTmpDir = properties.getProperty("TMP_DIR");
        oldEncryptedOnly = properties.getProperty(ENCRYPTED_ONLY);
        properties.setProperty("TMP_DIR", tmpRoot.toString());
        properties.setProperty(ENCRYPTED_ONLY, "false");

        response = new MockHttpServletResponse();
        MockHttpServletRequest request = new MockHttpServletRequest();
        session = new MockHttpSession();
        LoggedInInfo.setLoggedInInfoIntoSession(session, new LoggedInInfo());
        request.setSession(session);
        action.request = request;
        action.response = response;
        action.pgpReady = "No";

        exportDir = Files.createDirectories(tmpRoot.resolve("AbCdEfGh")).toFile();
        Path patient = Files.createDirectories(exportDir.toPath().resolve(PATIENT_FOLDER));
        Files.write(patient.resolve("1_echart.pdf"), "%PDF chart".getBytes(StandardCharsets.US_ASCII));
        Files.write(Files.createDirectories(patient.resolve("eforms")).resolve("1_eform_5.pdf"), "%PDF eform".getBytes(StandardCharsets.US_ASCII));
        Files.write(Files.createDirectories(patient.resolve("labs")).resolve("lab.pdf"), "%PDF lab".getBytes(StandardCharsets.US_ASCII));
    }

    @AfterEach
    void restoreProperties() {
        restore("TMP_DIR", oldTmpDir);
        restore(ENCRYPTED_ONLY, oldEncryptedOnly);
    }

    private void restore(String key, String value) {
        if (value == null) {
            properties.remove(key);
        } else {
            properties.setProperty(key, value);
        }
    }

    private Map<String, String> downloadedZip() throws Exception {
        Map<String, String> entries = new HashMap<String, String>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    entries.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        }
        return entries;
    }

    @Test
    @DisplayName("should download a zip with the patient folders, their subfolders and the export log")
    void shouldDownloadZipWithFoldersAndLog_whenExportFinishes() throws Exception {
        action.exportError.add("Error! The labs of Patient 1 could not be exported");

        String result = action.zipAndDownloadPdfExport(null, exportDir.toString(), "John_Doe_1_15011980", "", "");

        assertThat(result).isEqualTo("success");
        assertThat(response.getCookie("exportStatus").getValue()).isEqualTo("success");
        assertThat(response.getHeader("Content-Disposition")).contains("John_Doe_1_15011980_pdf.zip");
        Map<String, String> zip = downloadedZip();
        assertThat(zip).containsKeys(
                PATIENT_FOLDER + "/1_echart.pdf",
                PATIENT_FOLDER + "/eforms/1_eform_5.pdf",
                PATIENT_FOLDER + "/labs/lab.pdf",
                "ExportEvent.log");
        assertThat(zip.get(PATIENT_FOLDER + "/eforms/1_eform_5.pdf")).isEqualTo("%PDF eform");
        assertThat(zip.get("ExportEvent.log")).contains("Error! The labs of Patient 1 could not be exported");
    }

    @Test
    @DisplayName("should not download and should set the error status when only encrypted exports are allowed and PGP is not ready")
    void shouldFailWithErrorStatus_whenEncryptionRequiredButNotReady() throws Exception {
        properties.setProperty(ENCRYPTED_ONLY, "true");

        String result = action.zipAndDownloadPdfExport(null, exportDir.toString(), "John_Doe_1_15011980", "", "");

        assertThat(result).isEqualTo("fail");
        assertThat(response.getCookie("exportStatus").getValue()).isEqualTo(DemographicExportAction42Action.EXPORT_ERROR_NO_PGP);
        assertThat(response.getContentAsByteArray()).isEmpty();
    }

    @Test
    @DisplayName("should write None in the export log when there were no errors")
    void shouldWriteNone_whenNoErrors() throws Exception {
        action.writePdfExportLog(exportDir);

        List<String> log = Files.readAllLines(new File(exportDir, "ExportEvent.log").toPath());
        assertThat(log).contains("Errors/Notes", "None");
    }

    @Test
    @DisplayName("should delete the export folder with all its subfolders and files")
    void shouldDeleteWholeFolder_whenExportIsDone() {
        action.deleteExportFolder(exportDir.toString());

        assertThat(exportDir).doesNotExist();
        assertThat(tmpRoot).exists();
    }

    @Test
    @DisplayName("should not delete a folder outside TMP_DIR")
    void shouldKeepFolder_whenOutsideTmpDir() throws Exception {
        properties.setProperty("TMP_DIR", exportDir.toPath().resolve(PATIENT_FOLDER).resolve("labs").toString());

        action.deleteExportFolder(exportDir.toString());

        assertThat(exportDir).exists();
    }

    @Test
    @DisplayName("should note a part that fails in the export log and still run the next part")
    void shouldNoteErrorAndGoOn_whenOnePartFails() {
        List<String> ran = new ArrayList<String>();

        action.exportPdfPart("1", "labs", () -> {
            throw new SecurityException("missing required sec object (_lab)");
        });
        action.exportPdfPart("1", "documents", () -> ran.add("documents"));

        assertThat(action.exportError).containsExactly("Error! The labs of Patient 1 could not be exported");
        assertThat(ran).containsExactly("documents");
    }

    @Test
    @DisplayName("should delete the export folder when the export stops on an error")
    void shouldDeleteExportFolder_whenExportStopsOnError() {
        DemographicManager demographicManager = DemographicExportAction42Action.demographicManager;
        when(demographicManager.getDemographic(any(), anyString())).thenThrow(new OutOfMemoryError("test"));
        String tmpDir = tmpRoot.resolve("StopsOnE").toString();

        try {
            assertThatThrownBy(() -> action.exportPdf(null, Arrays.asList("1"), tmpDir, "", ""))
                    .isInstanceOf(OutOfMemoryError.class);
        } finally {
            reset(demographicManager);
        }

        assertThat(new File(tmpDir)).doesNotExist();
    }

    @Test
    @DisplayName("should set the error status and delete the export folder when no patient was exported")
    void shouldSetErrorStatus_whenNoPatientExported() throws Exception {
        String tmpDir = tmpRoot.resolve("NoPatien").toString();

        String result = action.exportPdf(null, Arrays.asList(""), tmpDir, "", "");

        assertThat(result).isEqualTo("fail");
        assertThat(response.getCookie("exportStatus").getValue()).isEqualTo(DemographicExportAction42Action.EXPORT_ERROR_NO_PATIENT);
        assertThat(action.exportError).containsExactly("Error! No Demographic Number");
        assertThat(new File(tmpDir)).doesNotExist();
    }

    @Test
    @DisplayName("should stop with the error status and delete the export folder when the session has already ended")
    void shouldStopWithErrorStatus_whenSessionEndedBeforeExport() throws Exception {
        DemographicManager demographicManager = DemographicExportAction42Action.demographicManager;
        session.invalidate();
        String tmpDir = tmpRoot.resolve("SessEnd1").toString();

        try {
            String result = action.exportPdf(null, Arrays.asList("1"), tmpDir, "", "");

            assertThat(result).isEqualTo(DemographicExportAction42Action.NONE);
            verify(demographicManager, never()).getDemographic(any(), anyString());
        } finally {
            reset(demographicManager);
        }
        assertThat(response.getCookie("exportStatus").getValue()).isEqualTo(DemographicExportAction42Action.EXPORT_ERROR_SESSION);
        assertThat(new File(tmpDir)).doesNotExist();
    }

    @Test
    @DisplayName("should not download a zip and should delete the export folder when the session ends during the export")
    void shouldNotDownload_whenSessionEndsDuringExport() throws Exception {
        DemographicManager demographicManager = DemographicExportAction42Action.demographicManager;
        Demographic patient = new Demographic();
        patient.setDemographicNo(1);
        patient.setFirstName("John");
        patient.setLastName("Doe");
        patient.setYearOfBirth("1980");
        patient.setMonthOfBirth("01");
        patient.setDateOfBirth("15");
        patient.setPatientStatus("AC");
        // the same user logs in somewhere else while the patient is exported
        when(demographicManager.getDemographic(any(), anyString())).thenAnswer(invocation -> {
            session.invalidate();
            return patient;
        });
        String tmpDir = tmpRoot.resolve("SessEnd2").toString();

        try {
            String result = action.exportPdf(null, Arrays.asList("1"), tmpDir, "", "");

            assertThat(result).isEqualTo(DemographicExportAction42Action.NONE);
        } finally {
            reset(demographicManager);
        }
        assertThat(response.getCookie("exportStatus").getValue()).isEqualTo(DemographicExportAction42Action.EXPORT_ERROR_SESSION);
        assertThat(response.getContentAsByteArray()).isEmpty();
        assertThat(response.getHeader("Content-Disposition")).isNull();
        assertThat(new File(tmpDir)).doesNotExist();
    }

    @Test
    @DisplayName("should name the encryption as the reason when PGP fails to encrypt the export")
    void shouldSetEncryptReason_whenPgpFails() throws Exception {
        String oldBin = properties.getProperty("PGP_BIN");
        properties.setProperty("PGP_BIN", "/bin/false");
        action.pgpReady = "Yes";

        try {
            String result = action.zipAndDownloadPdfExport(null, exportDir.toString(), "John_Doe_1_15011980", "", "");

            assertThat(result).isEqualTo("fail");
        } finally {
            restore("PGP_BIN", oldBin);
        }
        assertThat(response.getCookie("exportStatus").getValue()).isEqualTo(DemographicExportAction42Action.EXPORT_ERROR_ENCRYPT);
        assertThat(response.getContentAsByteArray()).isEmpty();
    }

    @Test
    @DisplayName("should name the export folder as the reason when it cannot be created")
    void shouldSetFolderReason_whenExportFolderCannotBeCreated() throws Exception {
        String tmpDir = tmpRoot.resolve("missing").resolve("FolderXx").toString();

        String result = action.exportPdf(null, Arrays.asList("1"), tmpDir, "", "");

        assertThat(result).isEqualTo("fail");
        assertThat(response.getCookie("exportStatus").getValue()).isEqualTo(DemographicExportAction42Action.EXPORT_ERROR_FOLDER);
    }

    @Test
    @DisplayName("should report no patient exported when every part of the only patient fails")
    void shouldSetNoPatientStatus_whenEveryPartOfThePatientFails() throws Exception {
        DemographicManager demographicManager = DemographicExportAction42Action.demographicManager;
        Demographic patient = new Demographic();
        patient.setDemographicNo(1);
        patient.setFirstName("John");
        patient.setLastName("Doe");
        patient.setYearOfBirth("1980");
        patient.setMonthOfBirth("01");
        patient.setDateOfBirth("15");
        patient.setPatientStatus("AC");
        when(demographicManager.getDemographic(any(), anyString())).thenReturn(patient);
        String tmpDir = tmpRoot.resolve("AllFail1").toString();

        try {
            // nothing is ticked, so only the chart is printed, and the chart printer fails without its beans
            String result = action.exportPdf(null, Arrays.asList("1"), tmpDir, "", "");

            assertThat(result).isEqualTo("fail");
        } finally {
            reset(demographicManager);
        }
        assertThat(action.exportError).containsExactly("Error! The chart of Patient 1 could not be exported");
        assertThat(response.getCookie("exportStatus").getValue()).isEqualTo(DemographicExportAction42Action.EXPORT_ERROR_NO_PATIENT);
        assertThat(response.getContentAsByteArray()).isEmpty();
        assertThat(new File(tmpDir)).doesNotExist();
    }

    @Test
    @DisplayName("should name the encryption as the reason when the encryption is interrupted")
    void shouldSetEncryptReason_whenEncryptionIsInterrupted() throws Exception {
        // a PGP program that runs until it is stopped
        Path slowPgp = Files.write(tmpRoot.resolve("slow-pgp.sh"), "#!/bin/sh\nexec sleep 30\n".getBytes(StandardCharsets.US_ASCII));
        assertThat(slowPgp.toFile().setExecutable(true)).isTrue();
        String oldBin = properties.getProperty("PGP_BIN");
        properties.setProperty("PGP_BIN", slowPgp.toString());
        action.pgpReady = "Yes";
        String[] result = new String[1];
        boolean[] stillInterrupted = new boolean[1];
        // Util reads a mocked bean when the class loads; the mock only works on this thread, so load Util here, not in the export thread
        Class.forName(Util.class.getName(), true, Util.class.getClassLoader());
        Thread export = new Thread(() -> {
            try {
                result[0] = action.zipAndDownloadPdfExport(null, exportDir.toString(), "John_Doe_1_15011980", "", "");
            } catch (Exception e) {
                result[0] = e.getClass().getSimpleName();
            }
            stillInterrupted[0] = Thread.currentThread().isInterrupted();
        });

        try {
            export.start();
            // the zip is written before the encryption starts
            long deadline = System.currentTimeMillis() + 10000;
            while (!new File(exportDir, "John_Doe_1_15011980_pdf.zip").exists() && System.currentTimeMillis() < deadline) {
                Thread.sleep(50);
            }
            Thread.sleep(500);
            export.interrupt();
            export.join(10000);
        } finally {
            restore("PGP_BIN", oldBin);
        }
        assertThat(export.isAlive()).isFalse();
        assertThat(result[0]).isEqualTo("fail");
        assertThat(stillInterrupted[0]).isTrue();
        assertThat(response.getCookie("exportStatus").getValue()).isEqualTo(DemographicExportAction42Action.EXPORT_ERROR_ENCRYPT);
        assertThat(response.getContentAsByteArray()).isEmpty();
    }
}
