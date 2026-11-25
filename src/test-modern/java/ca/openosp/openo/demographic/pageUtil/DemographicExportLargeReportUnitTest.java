package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.casemgmt.service.CaseManagementManager;
import ca.openosp.openo.commn.dao.DemographicArchiveDao;
import ca.openosp.openo.commn.dao.DemographicContactDao;
import ca.openosp.openo.commn.dao.DemographicExtDao;
import ca.openosp.openo.commn.dao.Hl7TextInfoDao;
import ca.openosp.openo.commn.dao.Hl7TextMessageDao;
import ca.openosp.openo.commn.dao.PartialDateDao;
import ca.openosp.openo.documentManager.EDoc;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentCommentDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentToDemographicDao;
import ca.openosp.openo.lab.ca.all.parsers.MessageHandler;
import ca.openosp.openo.managers.SecurityInfoManager;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import cds.OmdCdsDocument;
import cds.PatientRecordDocument.PatientRecord;
import cds.ReportsDocument.Reports;
import cdsDt.ReportFormat;
import cdsDt.ReportMedia;
import org.apache.commons.codec.binary.Base64;
import org.apache.struts2.ActionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests how the CDS export handles reports too large to embed in the patient XML: they are written as
 * separate files named in FilePath (OntarioMD Implementation Guide 15.1), and a report that fails is left out
 * without leaving a half-built Report or a stray file.
 *
 * @since 2026-11-25
 */
@DisplayName("CDS export of large reports")
class DemographicExportLargeReportUnitTest extends OpenOUnitTestBase {

    private static final int OVER_10_MB = 10 * 1024 * 1024 + 1;

    @TempDir
    Path tmpDir;

    private DemographicExportAction42Action action;
    private PatientRecord patientRec;

    @BeforeEach
    void setUp() {
        createAndRegisterMock(DemographicArchiveDao.class);
        createAndRegisterMock(DemographicContactDao.class);
        createAndRegisterMock(PartialDateDao.class);
        createAndRegisterMock(HRMDocumentToDemographicDao.class);
        createAndRegisterMock(HRMDocumentDao.class);
        createAndRegisterMock(HRMDocumentCommentDao.class);
        createAndRegisterMock(CaseManagementManager.class);
        createAndRegisterMock(Hl7TextInfoDao.class);
        createAndRegisterMock(Hl7TextMessageDao.class);
        createAndRegisterMock(DemographicExtDao.class);
        createAndRegisterMock(SecurityInfoManager.class);
        ActionContext.of(new HashMap<String, Object>()).bind();

        action = new DemographicExportAction42Action();
        action.exportError = new ArrayList<String>();
        patientRec = OmdCdsDocument.Factory.newInstance().addNewOmdCds().addNewPatientRecord();
    }

    @AfterEach
    void tearDown() {
        ActionContext.clear();
    }

    private File writeFile(String name, int size) throws IOException {
        byte[] data = new byte[size];
        new Random(size).nextBytes(data);
        return Files.write(tmpDir.resolve("source").resolve(name), data).toFile();
    }

    private EDoc pdfDocument(String docId, File file) {
        EDoc edoc = mock(EDoc.class);
        when(edoc.getDocId()).thenReturn(docId);
        when(edoc.getFilePath()).thenReturn(file.getPath());
        when(edoc.getFileName()).thenReturn(file.getName());
        when(edoc.getContentType()).thenReturn("application/pdf");
        when(edoc.getType()).thenReturn("Download");
        when(edoc.getDocClass()).thenReturn("Other Letter");
        return edoc;
    }

    private String exportDir() throws IOException {
        return Files.createDirectories(tmpDir.resolve("export")).toString();
    }

    @Nested
    @DisplayName("documents")
    class Documents {

        @BeforeEach
        void createSourceDir() throws IOException {
            Files.createDirectories(tmpDir.resolve("source"));
        }

        @Test
        @DisplayName("should embed the document when it is 10 MB or less")
        void shouldEmbedDocument_whenNotOver10Mb() throws IOException {
            File source = writeFile("small.pdf", 1000);

            action.exportDocumentReport(patientRec, pdfDocument("5", source), "96", 0, exportDir());

            Reports report = patientRec.getReportsArray(0);
            assertThat(report.getContent().getMedia()).isEqualTo(Files.readAllBytes(source.toPath()));
            assertThat(report.isSetFilePath()).isFalse();
            assertThat(action.patientSeparateFiles).isEmpty();
        }

        @Test
        @DisplayName("should write a separate file named in FilePath when the document is over 10 MB")
        void shouldWriteSeparateFile_whenDocumentOver10Mb() throws IOException {
            File source = writeFile("big.pdf", OVER_10_MB);
            String exportDir = exportDir();

            action.exportDocumentReport(patientRec, pdfDocument("275", source), "96", 0, exportDir);

            Reports report = patientRec.getReportsArray(0);
            File separate = new File(exportDir, "96_doc_275.pdf");
            assertThat(report.getFilePath()).isEqualTo("96_doc_275.pdf");
            assertThat(report.getFormat()).isEqualTo(ReportFormat.BINARY);
            assertThat(report.getMedia()).isEqualTo(ReportMedia.DOWNLOAD);
            assertThat(report.isSetContent()).isFalse();
            assertThat(Files.readAllBytes(separate.toPath())).isEqualTo(Files.readAllBytes(source.toPath()));
            assertThat(action.patientSeparateFiles).containsExactly(separate);
            assertThat(action.exportError).anyMatch(line -> line.contains("96_doc_275.pdf") && line.contains("separate file"));
        }

        @Test
        @DisplayName("should give each patient its own file when two patients share a large document")
        void shouldWriteOneFilePerPatient_whenTwoPatientsShareLargeDocument() throws IOException {
            File source = writeFile("shared.pdf", OVER_10_MB);
            EDoc shared = pdfDocument("63", source);
            String exportDir = exportDir();

            action.exportDocumentReport(patientRec, shared, "1", 0, exportDir);
            PatientRecord secondPatient = OmdCdsDocument.Factory.newInstance().addNewOmdCds().addNewPatientRecord();
            action.exportDocumentReport(secondPatient, shared, "2", 0, exportDir);

            assertThat(patientRec.getReportsArray(0).getFilePath()).isEqualTo("1_doc_63.pdf");
            assertThat(secondPatient.getReportsArray(0).getFilePath()).isEqualTo("2_doc_63.pdf");
            assertThat(new File(exportDir, "1_doc_63.pdf")).exists();
            assertThat(new File(exportDir, "2_doc_63.pdf")).exists();
        }

        @Test
        @DisplayName("should leave the document out with an error when it cannot be read")
        void shouldSkipDocument_whenFileCannotBeRead() throws IOException {
            File unreadable = Files.createDirectories(tmpDir.resolve("source").resolve("folder.pdf")).toFile();

            action.exportDocumentReport(patientRec, pdfDocument("7", unreadable), "96", 0, exportDir());

            assertThat(patientRec.sizeOfReportsArray()).isZero();
            assertThat(action.exportError).anyMatch(line -> line.contains("folder.pdf") && line.contains("could not be read"));
        }

        @Test
        @DisplayName("should remove the half-built report and its separate file when the report fails")
        void shouldRemoveReportAndSeparateFile_whenReportFailsToBuild() throws IOException {
            String exportDir = exportDir();
            action.exportDocumentReport(patientRec, pdfDocument("5", writeFile("good.pdf", 1000)), "96", 0, exportDir);
            EDoc failing = pdfDocument("275", writeFile("big.pdf", OVER_10_MB));
            when(failing.getDocClass()).thenThrow(new IllegalStateException("broken class"));

            action.exportDocumentReport(patientRec, failing, "96", 1, exportDir);

            assertThat(patientRec.sizeOfReportsArray()).isEqualTo(1);
            assertThat(patientRec.getReportsArray(0).isSetContent()).isTrue();
            assertThat(new File(exportDir, "96_doc_275.pdf")).doesNotExist();
            assertThat(action.patientSeparateFiles).isEmpty();
            assertThat(action.exportError).anyMatch(line -> line.contains("big.pdf") && line.contains("broken class"));
        }
    }

    @Nested
    @DisplayName("lab PDFs")
    class LabPdfs {

        private final MessageHandler handler = mock(MessageHandler.class);

        private String base64Pdf(int size) {
            byte[] data = new byte[size];
            new Random(size).nextBytes(data);
            return Base64.encodeBase64String(data);
        }

        @Test
        @DisplayName("should embed the lab PDF when it is 10 MB or less")
        void shouldEmbedLabPdf_whenNotOver10Mb() throws IOException {
            String pdf = base64Pdf(1000);

            action.exportEmbeddedLabReport(patientRec.addNewReports(), handler, "PDF", pdf, null, 0, 0, "96", 22, exportDir());

            Reports report = patientRec.getReportsArray(0);
            assertThat(report.getContent().getMedia()).isEqualTo(Base64.decodeBase64(pdf));
            assertThat(report.isSetFilePath()).isFalse();
        }

        @Test
        @DisplayName("should write a separate file named in FilePath when the lab PDF is over 10 MB")
        void shouldWriteSeparateFile_whenLabPdfOver10Mb() throws IOException {
            String pdf = base64Pdf(OVER_10_MB);
            String exportDir = exportDir();

            action.exportEmbeddedLabReport(patientRec.addNewReports(), handler, "PDF", pdf, null, 1, 2, "96", 22, exportDir);

            Reports report = patientRec.getReportsArray(0);
            File separate = new File(exportDir, "96_lab_22_1-2.pdf");
            assertThat(report.getFilePath()).isEqualTo("96_lab_22_1-2.pdf");
            assertThat(report.getFormat()).isEqualTo(ReportFormat.BINARY);
            assertThat(report.isSetContent()).isFalse();
            assertThat(Files.readAllBytes(separate.toPath())).isEqualTo(Base64.decodeBase64(pdf));
            assertThat(action.patientSeparateFiles).containsExactly(separate);
        }

        @Test
        @DisplayName("should embed the lab PDF when its separate file cannot be written")
        void shouldEmbedLabPdf_whenSeparateFileCannotBeWritten() {
            String pdf = base64Pdf(OVER_10_MB);
            String missingDir = tmpDir.resolve("missing").toString();

            action.exportEmbeddedLabReport(patientRec.addNewReports(), handler, "PDF", pdf, null, 0, 0, "96", 22, missingDir);

            Reports report = patientRec.getReportsArray(0);
            assertThat(report.isSetFilePath()).isFalse();
            assertThat(report.getContent().getMedia()).isEqualTo(Base64.decodeBase64(pdf));
            assertThat(action.patientSeparateFiles).isEmpty();
        }
    }
}
