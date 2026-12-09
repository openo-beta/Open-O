package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.encounter.data.EctFormData.PatientForm;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.PDFGenerationException;
import cds.ReportsDocument.Reports;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * Tests how the CDS export prints patient forms (such as AR and Rourke) to PDF and adds them as reports.
 *
 * @since 2026-11-26
 */
@DisplayName("CDS export of patient forms")
class DemographicExportPatientFormUnitTest extends DemographicExportActionUnitTestBase {

    @TempDir
    Path tmpDir;

    private final LoggedInInfo loggedInInfo = mock(LoggedInInfo.class);
    private final List<PatientForm> forms = new ArrayList<PatientForm>();

    @BeforeEach
    void setUpForms() throws Exception {
        reset(DemographicExportAction42Action.formsManager);
        when(DemographicExportAction42Action.formsManager.getEncounterFormsbyDemographicNumber(any(), eq(54), eq(false), eq(false))).thenReturn(forms);
        when(DemographicExportAction42Action.formsManager.renderFormAsPDFFromTemplate(any(), any(PatientForm.class))).thenAnswer(call -> {
            PatientForm form = call.getArgument(1);
            if (form.formId == 999) throw new PDFGenerationException("cannot print");
            if (form.formId == 500) return null;
            return Files.write(Files.createTempFile(tmpDir, "form", ".tmp"), "%PDF-1.4".getBytes());
        });
    }

    @AfterEach
    void resetManager() {
        reset(DemographicExportAction42Action.formsManager);
    }

    private PatientForm form(String name, int formId, String created, String edited) throws Exception {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        PatientForm form = new PatientForm(name, formId, 54,
                created == null ? null : format.parse(created), edited == null ? null : format.parse(edited));
        forms.add(form);
        return form;
    }

    @Test
    @DisplayName("should add the form PDF as a separate file with the form dates")
    void shouldExportFormAsSeparatePdf_whenFormPrints() throws Exception {
        form("Rourke2020", 81, "2026-11-17 00:00", "2026-11-17 12:47");

        action.exportPatientFormReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        Reports report = patientRec.getReportsArray(0);
        assertThat(report.getFilePath()).isEqualTo("54_form_Rourke2020_81.pdf");
        assertThat(new File(tmpDir.toFile(), "54_form_Rourke2020_81.pdf")).exists();
        assertThat(report.getSubClass()).isEqualTo("Rourke2020");
        assertThat(report.getMessageUniqueID()).isEqualTo("81");
        assertThat(report.getSentDateTime().getFullDateTime().get(Calendar.YEAR)).isEqualTo(2026);
        assertThat(report.getEventDateTime().getFullDateTime().get(Calendar.HOUR_OF_DAY)).isEqualTo(12);
        assertThat(action.patientSeparateFiles).hasSize(1);
    }

    @Test
    @DisplayName("should leave out a form that has no Jasper template")
    void shouldLeaveOutForm_whenFormHasNoTemplate() throws Exception {
        form("Annual", 500, "2026-11-17 00:00", "2026-11-17 12:47");

        action.exportPatientFormReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        assertThat(patientRec.sizeOfReportsArray()).isZero();
        assertThat(action.patientSeparateFiles).isEmpty();
    }

    @Test
    @DisplayName("should leave the dates out when the form has none")
    void shouldSkipDates_whenFormHasNoDates() throws Exception {
        form("Annual", 13, null, null);

        action.exportPatientFormReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        Reports report = patientRec.getReportsArray(0);
        assertThat(report.isSetSentDateTime()).isFalse();
        assertThat(report.isSetEventDateTime()).isFalse();
    }

    @Test
    @DisplayName("should skip a form that cannot be printed and note it in the export log")
    void shouldSkipForm_whenFormCannotBePrinted() throws Exception {
        form("Rourke2017", 999, "2026-11-17 00:00", "2026-11-17 12:47");
        form("Annual", 13, "2026-11-17 00:00", "2026-11-17 12:47");

        action.exportPatientFormReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        assertThat(patientRec.sizeOfReportsArray()).isEqualTo(1);
        assertThat(patientRec.getReportsArray(0).getSubClass()).isEqualTo("Annual");
        assertThat(action.exportError).anyMatch(line -> line.contains("A form of Patient 54 could not be printed"));
    }

    @Test
    @DisplayName("should export no forms and note it in the export log when the user may not read them")
    void shouldSkipForms_whenUserMayNotReadThem() {
        when(DemographicExportAction42Action.formsManager.getEncounterFormsbyDemographicNumber(any(), eq(54), eq(false), eq(false)))
                .thenThrow(new RuntimeException("missing required sec object (_form)"));

        action.exportPatientFormReports(patientRec, loggedInInfo, "54", tmpDir.toString());

        assertThat(patientRec.sizeOfReportsArray()).isZero();
        assertThat(action.exportError).anyMatch(line -> line.contains("Forms of Patient 54 could not be read"));
    }

    @Test
    @DisplayName("should remove the printer's temporary folder of each form")
    void shouldRemoveTemporaryFolder_whenFormIsSaved() throws Exception {
        form("Rourke2020", 81, "2026-11-17 00:00", "2026-11-17 12:47");
        Path printerFolder = Files.createTempDirectory(tmpDir, "tempPDF");
        when(DemographicExportAction42Action.formsManager.renderFormAsPDFFromTemplate(any(), any(PatientForm.class)))
                .thenReturn(Files.write(printerFolder.resolve("Rourke2020_81.pdf"), "%PDF-1.4".getBytes()));
        File exportFolder = Files.createDirectories(tmpDir.resolve("patientForms")).toFile();

        action.formsToPDF(loggedInInfo, "54", exportFolder);

        assertThat(new File(exportFolder, "54_form_Rourke2020_81.pdf")).isFile();
        assertThat(printerFolder).doesNotExist();
    }
}
