package ca.openosp.openo.documentManager;

import ca.openosp.openo.commn.dao.EncounterFormDao;
import ca.openosp.openo.commn.dao.OscarLogDao;
import ca.openosp.openo.commn.model.EFormData;
import ca.openosp.openo.encounter.data.EctFormData.PatientForm;
import ca.openosp.openo.hospitalReportManager.model.HRMDocument;
import ca.openosp.openo.lab.ca.on.LabResultData;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link SentAttachments}: the "Attached Files" section the Email Note and the Fax Note share.
 *
 * <p>The contract: nothing at all without attachments; otherwise the "***Attached Files***" heading, a blank line,
 * one line per attachment and a closing blank line. A line is "eForm: ", "Doc: ", "Lab: ", "HRM: " or "Form: ", then
 * the name, the date as yyyy.MM.dd (a document's read from yyyy-MM-dd or yyyy/MM/dd) and "(ID: n) " followed by the
 * line suffix (the email's attachment password, or nothing). Groups come as eForms, documents, labs, HRM reports,
 * then encounter forms; eForms, documents and HRM reports newest first, as the email note has always listed them.</p>
 *
 * @since 2026-11-30
 */
@DisplayName("SentAttachments Attached Files section")
@Tag("unit")
@Tag("fast")
@Tag("email")
@Tag("fax")
class SentAttachmentsUnitTest extends OpenOUnitTestBase {

    private static final String HEADING = "***Attached Files***\n\n";

    private SentAttachments sentAttachments;

    @BeforeEach
    void setUp() {
        createAndRegisterMock(OscarLogDao.class);
        createAndRegisterMock(EncounterFormDao.class);
        sentAttachments = new SentAttachments();
    }

    private static Date date(int year, int month, int day) {
        return new GregorianCalendar(year, month - 1, day, 9, 30).getTime();
    }

    private static EFormData eForm(int id, String formName, String subject, Date formDate) {
        EFormData eForm = new EFormData();
        eForm.setId(id);
        eForm.setFormName(formName);
        eForm.setSubject(subject);
        eForm.setFormDate(formDate);
        return eForm;
    }

    private static EDoc document(String docId, String description, String observationDate) {
        EDoc document = new EDoc();
        document.setDocId(docId);
        document.setDescription(description);
        document.setObservationDate(observationDate);
        return document;
    }

    private static LabResultData lab(String segmentId, String label, String discipline, Date date) {
        LabResultData lab = new LabResultData();
        lab.setSegmentID(segmentId);
        lab.setLabel(label);
        lab.discipline = discipline;
        lab.setDateObj(date);
        return lab;
    }

    private static HRMDocument hrmReport(int id, String displayName, Date reportDate) {
        HRMDocument hrmReport = new HRMDocument();
        ReflectionTestUtils.setField(hrmReport, "id", id);
        hrmReport.setDisplayName(displayName);
        hrmReport.setReportDate(reportDate);
        return hrmReport;
    }

    // The section's lines, once it is checked to open with the heading and close with a blank line
    private String lines(String lineSuffix) {
        StringBuilder note = new StringBuilder();
        sentAttachments.appendAttachedFiles(note, lineSuffix);
        String section = note.toString();
        assertThat(section).startsWith(HEADING).endsWith("\n\n");
        return section.substring(HEADING.length(), section.length() - 1);
    }

    @Test
    @DisplayName("should list eForms, documents, labs, HRM reports, then encounter forms, each with its date and ID")
    void shouldListEachKindInOrder_whenAllKindsAttached() {
        sentAttachments.addForm(new PatientForm("FAKE Annual", 4, 3001, date(2026, 1, 18), date(2026, 1, 18)));
        sentAttachments.addHrmReport(hrmReport(7, "FAKE Discharge summary", date(2026, 6, 2)));
        sentAttachments.addLab(lab("88", "FAKE CBC", "HAEM", date(2026, 11, 20)));
        sentAttachments.addDocument(document("15", "FAKE MRI head report", "2026-10-14"));
        sentAttachments.addEForm(eForm(55, "FAKE Referral letter", null, date(2026, 7, 23)));

        assertThat(lines("")).isEqualTo("eForm: FAKE Referral letter 2026.07.23 (ID: 55) \n"
                + "Doc: FAKE MRI head report 2026.10.14 (ID: 15) \n"
                + "Lab: FAKE CBC 2026.11.20 (ID: 88) \n"
                + "HRM: FAKE Discharge summary 2026.06.02 (ID: 7) \n"
                + "Form: FAKE Annual 2026.01.18 (ID: 4) \n");
    }

    @Test
    @DisplayName("should add the suffix, such as the email's attachment password, to every line")
    void shouldAddSuffixToEveryLine_whenSuffixGiven() {
        sentAttachments.addEForm(eForm(55, "FAKE Referral letter", null, date(2026, 7, 23)));
        sentAttachments.addDocument(document("15", "FAKE MRI head report", "2026/10/14"));

        assertThat(lines("Password: FAKE1234")).isEqualTo("eForm: FAKE Referral letter 2026.07.23 (ID: 55) Password: FAKE1234\n"
                + "Doc: FAKE MRI head report 2026.10.14 (ID: 15) Password: FAKE1234\n");
    }

    @Test
    @DisplayName("should show a document's date whether it is held as yyyy-MM-dd, as EDocUtil gives it, or yyyy/MM/dd")
    void shouldShowDocumentDate_whenEitherDocumentDateFormat() {
        sentAttachments.addDocument(document("15", "FAKE MRI head report", "2026-10-14"));
        sentAttachments.addDocument(document("16", "FAKE Holter monitor report", "2026/11/02"));

        assertThat(lines("")).contains("Doc: FAKE MRI head report 2026.10.14 (ID: 15) \n")
                .contains("Doc: FAKE Holter monitor report 2026.11.02 (ID: 16) \n");
    }

    @Test
    @DisplayName("should name an eForm by its subject when it has one")
    void shouldUseSubject_whenEFormHasSubject() {
        sentAttachments.addEForm(eForm(55, "FAKE Referral letter", "FAKE Cardiology referral", date(2026, 7, 23)));

        assertThat(lines("")).startsWith("eForm: FAKE Cardiology referral 2026.07.23");
    }

    @Test
    @DisplayName("should list eForms and HRM reports newest first")
    void shouldListNewestFirst_whenSeveralEFormsAndHrmReports() {
        sentAttachments.addEForm(eForm(1, "FAKE Older eForm", null, date(2026, 1, 5)));
        sentAttachments.addEForm(eForm(2, "FAKE Newer eForm", null, date(2026, 9, 5)));
        sentAttachments.addHrmReport(hrmReport(3, "FAKE Older report", date(2025, 12, 1)));
        sentAttachments.addHrmReport(hrmReport(4, "FAKE Newer report", date(2026, 8, 1)));

        assertThat(lines("").split("\n")).extracting(line -> line.substring(0, line.indexOf(" 20")))
                .containsExactly("eForm: FAKE Newer eForm", "eForm: FAKE Older eForm",
                        "HRM: FAKE Newer report", "HRM: FAKE Older report");
    }

    @Test
    @DisplayName("should name a lab by its discipline without a label, and UNLABELLED without either")
    void shouldFallBackForLabName_whenLabelMissing() {
        sentAttachments.addLab(lab("88", null, "HAEM", date(2026, 11, 20)));
        sentAttachments.addLab(lab("89", "", "", date(2026, 11, 19)));

        assertThat(lines("")).isEqualTo("Lab: HAEM 2026.11.20 (ID: 88) \nLab: UNLABELLED 2026.11.19 (ID: 89) \n");
    }

    @Test
    @DisplayName("should show an HL7 lab's date from its date text when it is the only lab")
    void shouldShowLabDate_whenOnlyHl7LabAttached() {
        LabResultData lab = new LabResultData(LabResultData.HL7TEXT);
        lab.setSegmentID("32");
        lab.discipline = "URINALYSIS";
        lab.dateTime = "2023-06-09 09:49:00";
        sentAttachments.addLab(lab);

        assertThat(lines("")).isEqualTo("Lab: URINALYSIS 2023.06.09 (ID: 32) \n");
    }

    @Test
    @DisplayName("should leave out an encounter form's date when it was never edited")
    void shouldLeaveOutFormDate_whenNeverEdited() {
        sentAttachments.addForm(new PatientForm("FAKE Annual", 4, 3001, date(2026, 1, 18), null));

        assertThat(lines("")).isEqualTo("Form: FAKE Annual (ID: 4) \n");
    }

    @Test
    @DisplayName("should add nothing, not even the heading, when there are no attachments")
    void shouldAddNothing_whenNothingAdded() {
        StringBuilder note = new StringBuilder("Faxed document: FAKE MRI head report (ID: 15)\n\n");

        sentAttachments.appendAttachedFiles(note, "");

        assertThat(note).hasToString("Faxed document: FAKE MRI head report (ID: 15)\n\n");
    }

    @Test
    @DisplayName("should write the heading, the lines and a closing blank line after what the note already holds")
    void shouldWriteWholeSection_whenAttachmentsAdded() {
        StringBuilder note = new StringBuilder("Faxed eForm: FAKE Referral letter (ID: 55)\n\n");
        sentAttachments.addLab(lab("88", "FAKE CBC", "HAEM", date(2026, 11, 20)));

        sentAttachments.appendAttachedFiles(note, "");

        assertThat(note).hasToString("Faxed eForm: FAKE Referral letter (ID: 55)\n\n"
                + "***Attached Files***\n\nLab: FAKE CBC 2026.11.20 (ID: 88) \n\n");
    }

    @Test
    @DisplayName("should leave a date blank when it can't be read")
    void shouldLeaveDateBlank_whenUnreadable() {
        sentAttachments.addDocument(document("15", "FAKE MRI head report", "not a date"));

        assertThat(lines("")).isEqualTo("Doc: FAKE MRI head report  (ID: 15) \n");
    }

    @Test
    @DisplayName("should format the dates the same whatever time of day they carry")
    void shouldFormatDateOnly_whenTimeOfDayPresent() {
        Calendar lateEvening = new GregorianCalendar(2026, Calendar.JULY, 23, 23, 59);
        sentAttachments.addEForm(eForm(55, "FAKE Referral letter", null, lateEvening.getTime()));

        assertThat(lines("")).isEqualTo("eForm: FAKE Referral letter 2026.07.23 (ID: 55) \n");
    }
}
