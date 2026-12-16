package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.hospitalReportManager.HRMReport;
import ca.openosp.openo.hospitalReportManager.HRMReportParser;
import ca.openosp.openo.commn.dao.IncomingLabRulesDao;
import ca.openosp.openo.hospitalReportManager.HRMUtil;
import ca.openosp.openo.hospitalReportManager.dao.HRMCategoryDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentSubClassDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentToDemographicDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentToProviderDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMSubClassDao;
import ca.openosp.openo.managers.NioFileManager;
import ca.openosp.openo.hospitalReportManager.model.HRMDocumentToDemographic;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.PDFGenerationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * Tests how the PDF export saves the HRM reports of a patient.
 *
 * @since 2026-12-08
 */
@DisplayName("PDF export of HRM reports")
@Tag("unit")
@Tag("fast")
class DemographicExportHrmPdfUnitTest extends DemographicExportActionUnitTestBase {

    @TempDir
    Path tmp;

    private final LoggedInInfo loggedInInfo = mock(LoggedInInfo.class);
    private HRMDocumentToDemographicDao hrmLinks;
    private MockedStatic<HRMUtil> hrmUtil;
    private MockedStatic<HRMReportParser> hrmParser;
    private Path patientFolder;

    @BeforeEach
    void setUpHrm() throws Exception {
        // beans HRMUtil looks up when the class loads
        createAndRegisterMock(HRMDocumentToProviderDao.class);
        createAndRegisterMock(HRMSubClassDao.class);
        createAndRegisterMock(HRMDocumentSubClassDao.class);
        createAndRegisterMock(HRMCategoryDao.class);
        createAndRegisterMock(IncomingLabRulesDao.class);
        createAndRegisterMock(NioFileManager.class);
        hrmUtil = mockStatic(HRMUtil.class);
        hrmParser = mockStatic(HRMReportParser.class);
        // read after the inherited setup, which loads the action with the Spring mocks in place
        hrmLinks = DemographicExportAction42Action.hrmDocToDemographicDao;
        patientFolder = Files.createDirectories(tmp.resolve("Doe_John_1"));
        HRMDocumentToDemographic first = new HRMDocumentToDemographic();
        first.setHrmDocumentId(40);
        HRMDocumentToDemographic second = new HRMDocumentToDemographic();
        second.setHrmDocumentId(41);
        when(hrmLinks.findByDemographicNo("1")).thenReturn(Arrays.asList(first, second));
    }

    @AfterEach
    void closeStaticMocks() {
        hrmUtil.close();
        hrmParser.close();
        reset(hrmLinks);
    }

    private Path printed(String content) throws Exception {
        Path file = Files.createTempFile(tmp, "hrm", ".tmp");
        Files.write(file, content.getBytes(StandardCharsets.US_ASCII));
        return file;
    }

    @Test
    @DisplayName("should save each HRM report as a PDF in the hrm folder and remove the temporary prints")
    void shouldSaveEachReportAsPdf_whenReportsPrint() throws Exception {
        Path first = printed("%PDF report 40");
        Path second = printed("%PDF report 41");
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 40)).thenReturn(first);
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 41)).thenReturn(second);

        action.hrmToPDF(loggedInInfo, "1", patientFolder);

        assertThat(new String(Files.readAllBytes(patientFolder.resolve("hrm/1_hrm_40.pdf")), StandardCharsets.US_ASCII)).isEqualTo("%PDF report 40");
        assertThat(patientFolder.resolve("hrm/1_hrm_41.pdf")).exists();
        assertThat(first).doesNotExist();
        assertThat(second).doesNotExist();
        assertThat(action.exportError).isEmpty();
    }

    @Test
    @DisplayName("should note a report that cannot be printed and still save the next one")
    void shouldNoteErrorAndGoOn_whenOneReportFails() throws Exception {
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 40)).thenThrow(new PDFGenerationException("bad report", new RuntimeException()));
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 41)).thenReturn(printed("%PDF report 41"));

        action.hrmToPDF(loggedInInfo, "1", patientFolder);

        assertThat(action.exportError).containsExactly("Error! HRM report 40 of Patient 1 could not be printed to PDF, not exported");
        assertThat(patientFolder.resolve("hrm/1_hrm_40.pdf")).doesNotExist();
        assertThat(patientFolder.resolve("hrm/1_hrm_41.pdf")).exists();
    }

    @Test
    @DisplayName("should save a report that is not a PDF as its original file and note it")
    void shouldSaveOriginalFile_whenReportIsNotPdf() throws Exception {
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 40)).thenReturn(printed("word document bytes"));
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 41)).thenReturn(printed("%PDF report 41"));
        HRMReport report = mock(HRMReport.class);
        when(report.getFileExtension()).thenReturn(".doc");
        hrmParser.when(() -> HRMReportParser.parseReport(eq(loggedInInfo), eq(40))).thenReturn(report);

        action.hrmToPDF(loggedInInfo, "1", patientFolder);

        assertThat(patientFolder.resolve("hrm/1_hrm_40.doc")).exists();
        assertThat(patientFolder.resolve("hrm/1_hrm_41.pdf")).exists();
        assertThat(action.exportError).containsExactly("Warning! HRM report 40 of Patient 1 is not a PDF, exported as the original .doc file");
    }

    @Test
    @DisplayName("should note an empty print as not exported")
    void shouldNoteError_whenPrintIsEmpty() throws Exception {
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 40)).thenReturn(printed(""));
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 41)).thenReturn(printed("%PDF report 41"));

        action.hrmToPDF(loggedInInfo, "1", patientFolder);

        assertThat(action.exportError).containsExactly("Error! HRM report 40 of Patient 1 could not be printed to PDF, not exported");
        assertThat(patientFolder.resolve("hrm/1_hrm_41.pdf")).exists();
    }

    @Test
    @DisplayName("should note the HRM reports once and go on when the user may not read HRM reports")
    void shouldNoteOnce_whenUserMayNotReadHrm() {
        hrmUtil.when(() -> HRMUtil.renderHRM(any(), any())).thenThrow(new SecurityException("missing required sec object (_hrm)"));

        action.exportPdfPart("1", "HRM reports", () -> action.hrmToPDF(loggedInInfo, "1", patientFolder));

        assertThat(action.exportError).containsExactly("Error! The HRM reports of Patient 1 could not be exported");
    }

    @Test
    @DisplayName("should not create an hrm folder when the patient has no HRM reports")
    void shouldNotCreateFolder_whenNoReports() {
        when(hrmLinks.findByDemographicNo("1")).thenReturn(Arrays.asList());

        action.hrmToPDF(loggedInInfo, "1", patientFolder);

        assertThat(patientFolder.resolve("hrm")).doesNotExist();
    }

    /**
     * Writes a print the way the HRM printer does: one file in its own tempPDF folder.
     */
    private Path printedInOwnFolder(String content) throws Exception {
        Path folder = Files.createTempDirectory(tmp, "tempPDF");
        Path file = folder.resolve("temporaryPDF1.pdf");
        Files.write(file, content.getBytes(StandardCharsets.US_ASCII));
        return file;
    }

    @Test
    @DisplayName("should remove the printer's temporary folder after each report, printed or not")
    void shouldRemoveTemporaryFolder_whenReportIsSavedOrFails() throws Exception {
        Path saved = printedInOwnFolder("%PDF report 40");
        Path empty = printedInOwnFolder("");
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 40)).thenReturn(saved);
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 41)).thenReturn(empty);

        action.hrmToPDF(loggedInInfo, "1", patientFolder);

        assertThat(patientFolder.resolve("hrm/1_hrm_40.pdf")).exists();
        assertThat(saved.getParent()).doesNotExist();
        assertThat(empty.getParent()).doesNotExist();
    }

    @Test
    @DisplayName("should keep a folder that is not the printer's own or still holds other files")
    void shouldKeepFolder_whenNotEmptyOrNotPrinterFolder() throws Exception {
        Path shared = printedInOwnFolder("%PDF report 40");
        Path other = Files.write(shared.getParent().resolve("other.pdf"), "%PDF other".getBytes(StandardCharsets.US_ASCII));
        Path plain = printed("%PDF report 41");
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 40)).thenReturn(shared);
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 41)).thenReturn(plain);

        action.hrmToPDF(loggedInInfo, "1", patientFolder);

        assertThat(other).exists();
        assertThat(plain.getParent()).exists();
        assertThat(patientFolder.resolve("hrm/1_hrm_41.pdf")).exists();
    }

    @Test
    @DisplayName("should add the dot to an original file extension given without one")
    void shouldAddDot_whenExtensionHasNone() throws Exception {
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 40)).thenReturn(printed("word document bytes"));
        hrmUtil.when(() -> HRMUtil.renderHRM(loggedInInfo, 41)).thenReturn(printed("%PDF report 41"));
        HRMReport report = mock(HRMReport.class);
        when(report.getFileExtension()).thenReturn("docx");
        hrmParser.when(() -> HRMReportParser.parseReport(eq(loggedInInfo), eq(40))).thenReturn(report);

        action.hrmToPDF(loggedInInfo, "1", patientFolder);

        assertThat(patientFolder.resolve("hrm/1_hrm_40.docx")).exists();
        assertThat(action.exportError).containsExactly("Warning! HRM report 40 of Patient 1 is not a PDF, exported as the original .docx file");
    }

    @Test
    @DisplayName("should name the extension of the original file with one leading dot, or .bin when unknown")
    void shouldNormalizeExtension_whenReadFromReport() {
        assertThat(DemographicExportAction42Action.hrmFileExtension(reportWithExtension(".doc"))).isEqualTo(".doc");
        assertThat(DemographicExportAction42Action.hrmFileExtension(reportWithExtension("rtf"))).isEqualTo(".rtf");
        assertThat(DemographicExportAction42Action.hrmFileExtension(reportWithExtension(" "))).isEqualTo(".bin");
        assertThat(DemographicExportAction42Action.hrmFileExtension(reportWithExtension("."))).isEqualTo(".bin");
        assertThat(DemographicExportAction42Action.hrmFileExtension(reportWithExtension(null))).isEqualTo(".bin");
        assertThat(DemographicExportAction42Action.hrmFileExtension(null)).isEqualTo(".bin");
    }

    private HRMReport reportWithExtension(String extension) {
        HRMReport report = mock(HRMReport.class);
        when(report.getFileExtension()).thenReturn(extension);
        return report;
    }
}
