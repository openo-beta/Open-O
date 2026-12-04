package ca.openosp.openo.documentManager;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import ca.openosp.openo.commn.model.EFormData;
import ca.openosp.openo.encounter.data.EctFormData.PatientForm;
import ca.openosp.openo.hospitalReportManager.model.HRMDocument;
import ca.openosp.openo.lab.ca.on.LabResultData;
import ca.openosp.openo.util.StringUtils;
import ca.openosp.openo.utility.DateUtils;

/**
 * The eForms, documents, labs, HRM reports and encounter forms that went out with an email or a fax, as its chart
 * note lists them under "***Attached Files***".
 *
 * <p>The Email Note and the Fax Note share these lines, so both name an attachment the same way: one line each,
 * grouped as eForms, documents, labs, HRM reports and then encounter forms, for example
 * {@code Lab: CBC 2026.11.20 (ID: 88)}. Each group keeps the order the email note has always used.</p>
 *
 * @since 2026-11-30
 */
public class SentAttachments {

    private static final String DATE_FORMAT = "yyyy.MM.dd";

    private final List<EFormData> eForms = new ArrayList<>();
    private final List<EDoc> documents = new ArrayList<>();
    private final List<LabResultData> labs = new ArrayList<>();
    private final List<HRMDocument> hrmReports = new ArrayList<>();
    private final List<PatientForm> forms = new ArrayList<>();

    /**
     * Adds an eForm that was sent.
     *
     * @param eForm EFormData the eForm
     */
    public void addEForm(EFormData eForm) {
        eForms.add(eForm);
    }

    /**
     * Adds a document that was sent.
     *
     * @param document EDoc the document
     */
    public void addDocument(EDoc document) {
        documents.add(document);
    }

    /**
     * Adds a lab result that was sent.
     *
     * @param lab LabResultData the lab result
     */
    public void addLab(LabResultData lab) {
        labs.add(lab);
    }

    /**
     * Adds an HRM report that was sent.
     *
     * @param hrmReport HRMDocument the HRM report
     */
    public void addHrmReport(HRMDocument hrmReport) {
        hrmReports.add(hrmReport);
    }

    /**
     * Adds an encounter form that was sent.
     *
     * @param form PatientForm the encounter form
     */
    public void addForm(PatientForm form) {
        forms.add(form);
    }

    /**
     * Appends the note's "***Attached Files***" section: the heading, then one line per attachment ("eForm: ",
     * "Doc: ", "Lab: ", "HRM: " or "Form: ", then the name, the date and "(ID: n)"), then a blank line. Adds nothing
     * when there are no attachments.
     *
     * @param note StringBuilder the chart note being written
     * @param lineSuffix String text added to the end of every line, such as the email's attachment password; empty for none
     */
    public void appendAttachedFiles(StringBuilder note, String lineSuffix) {
        if (eForms.isEmpty() && documents.isEmpty() && labs.isEmpty() && hrmReports.isEmpty() && forms.isEmpty()) {
            return;
        }
        note.append("***Attached Files***\n\n");
        appendEForms(note, lineSuffix);
        appendDocuments(note, lineSuffix);
        appendLabs(note, lineSuffix);
        appendHrmReports(note, lineSuffix);
        appendForms(note, lineSuffix);
        note.append("\n");
    }

    private void appendEForms(StringBuilder note, String lineSuffix) {
        Collections.sort(eForms, Collections.reverseOrder(EFormData.FORM_DATE_COMPARATOR));
        for (EFormData eForm : eForms) {
            String name = StringUtils.isNullOrEmpty(eForm.getSubject()) ? eForm.getFormName() : eForm.getSubject();
            note.append("eForm: ").append(name).append(" ");
            note.append(formatDate(eForm.getFormDate())).append(" ");
            appendIdAndSuffix(note, eForm.getId(), lineSuffix);
        }
    }

    private void appendDocuments(StringBuilder note, String lineSuffix) {
        Collections.sort(documents, Collections.reverseOrder(EDoc.OBSERVATION_DATE_COMPARATOR));
        for (EDoc document : documents) {
            note.append("Doc: ").append(document.getDescription()).append(" ");
            // EDocUtil's lookups give yyyy-MM-dd; an EDoc given its date as a Date holds yyyy/MM/dd
            note.append(reformatDate(document.getObservationDate(), "yyyy-MM-dd", "yyyy/MM/dd")).append(" ");
            appendIdAndSuffix(note, document.getDocId(), lineSuffix);
        }
    }

    private void appendLabs(StringBuilder note, String lineSuffix) {
        Collections.sort(labs);
        for (LabResultData lab : labs) {
            String name = StringUtils.isNullOrEmpty(lab.getLabel()) ? lab.getDiscipline() : lab.getLabel();
            name = StringUtils.isNullOrEmpty(name) ? "UNLABELLED" : name;
            note.append("Lab: ").append(name).append(" ");
            // getDateObj reads an HL7 lab's date from its text; until then the date getDateObjFormated uses is empty
            note.append(formatDate(lab.getDateObj())).append(" ");
            appendIdAndSuffix(note, lab.getSegmentID(), lineSuffix);
        }
    }

    private void appendHrmReports(StringBuilder note, String lineSuffix) {
        Collections.sort(hrmReports, Collections.reverseOrder(HRMDocument.REPORT_DATE_COMPARATOR));
        for (HRMDocument hrmReport : hrmReports) {
            note.append("HRM: ").append(hrmReport.getDisplayName()).append(" ");
            note.append(formatDate(hrmReport.getReportDate())).append(" ");
            appendIdAndSuffix(note, hrmReport.getId(), lineSuffix);
        }
    }

    private void appendForms(StringBuilder note, String lineSuffix) {
        Collections.sort(forms, PatientForm.EDITED_DATE_COMPARATOR);
        for (PatientForm form : forms) {
            note.append("Form: ").append(form.getFormName()).append(" ");
            if (form.edited != null) {
                note.append(reformatDate(form.getEdited(), "dd-MM-yyyy HH:mm:ss")).append(" ");
            }
            appendIdAndSuffix(note, form.getFormId(), lineSuffix);
        }
    }

    private static void appendIdAndSuffix(StringBuilder note, Object id, String lineSuffix) {
        note.append("(ID: ").append(id).append(") ").append(lineSuffix).append("\n");
    }

    private static String formatDate(Date date) {
        return DateUtils.format(DATE_FORMAT, date, null);
    }

    // The source dates come as text in their own formats; one that none of them reads is left blank
    private static String reformatDate(String date, String... sourceFormats) {
        for (String sourceFormat : sourceFormats) {
            try {
                return formatDate(new SimpleDateFormat(sourceFormat).parse(date));
            } catch (ParseException e) {
                // try the next format
            }
        }
        return "";
    }
}
