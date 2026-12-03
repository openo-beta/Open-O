package ca.openosp.openo.managers;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.openosp.openo.casemgmt.model.CaseManagementNote;
import ca.openosp.openo.casemgmt.model.CaseManagementNoteLink;
import ca.openosp.openo.casemgmt.service.CaseManagementManager;
import ca.openosp.openo.commn.dao.ConsultationRequestDao;
import ca.openosp.openo.commn.dao.FaxClientLogDao;
import ca.openosp.openo.commn.dao.FaxConfigDao;
import ca.openosp.openo.commn.dao.FaxJobDao;
import ca.openosp.openo.commn.model.ConsultationRequest;
import ca.openosp.openo.commn.model.Document;
import ca.openosp.openo.commn.model.EFormData;
import ca.openosp.openo.commn.model.FaxClientLog;
import ca.openosp.openo.commn.model.FaxConfig;
import ca.openosp.openo.commn.model.FaxJob;
import ca.openosp.openo.documentManager.DocumentAttachmentManager;
import ca.openosp.openo.documentManager.SentAttachments;
import ca.openosp.openo.fax.core.FaxRecipient;
import ca.openosp.openo.managers.FaxManager.TransactionType;
import ca.openosp.openo.utility.DateUtils;
import ca.openosp.openo.utility.LoggedInInfo;

/**
 * Writes the Fax Note, laid out like the Email Note ({@code EmailNoteUtil}), and reads back the fax it records.
 *
 * @since 2026-11-30
 */
@Service
public class FaxNoteManagerImpl implements FaxNoteManager {

    // The right to read what the fax window sends, so a Fax Note's View only reopens what the user may see
    private static final Map<TransactionType, String> READ_RIGHTS = Map.of(
            TransactionType.CONSULTATION, "_con",
            TransactionType.EFORM, "_eform",
            TransactionType.DOCUMENT, "_edoc");

    @Autowired
    private SecurityInfoManager securityInfoManager;

    @Autowired
    private CaseManagementManager caseManagementManager;

    @Autowired
    private DocumentManager documentManager;

    @Autowired
    private DocumentAttachmentManager documentAttachmentManager;

    @Autowired
    private EformDataManager eformDataManager;

    @Autowired
    private ConsultationRequestDao consultationRequestDao;

    @Autowired
    private FaxConfigDao faxConfigDao;

    @Autowired
    private FaxJobDao faxJobDao;

    @Autowired
    private FaxClientLogDao faxClientLogDao;

    // The note and its links save outside this transaction (the case management DAOs don't join it), as for the
    // Email Note: a failed link leaves the note in the chart as a plain note
    @Override
    @Transactional
    public void addFaxNote(LoggedInInfo loggedInInfo, TransactionType transactionType, int transactionId, int demographicNo,
                           List<FaxJob> faxJobs, boolean coverPage, String coverPageComments, String internalComment) {
        // The right that opens the fax window; sending a consultation doesn't need the fax write right
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_fax", SecurityInfoManager.READ, null)) {
            throw new RuntimeException("missing required sec object (_fax)");
        }
        // The consultation fax doesn't check this itself
        if (!securityInfoManager.isAllowedAccessToPatientRecord(loggedInInfo, demographicNo)) {
            throw new SecurityException("missing access to the patient's record");
        }
        // A fax that couldn't be queued won't go out, so the note leaves it out
        List<FaxJob> queuedJobs = FaxNoteManager.queued(faxJobs);
        if (queuedJobs.isEmpty()) {
            throw new IllegalArgumentException("No fax was queued");
        }

        // Laid out like the Email Note; "Queued", since the fax hasn't been sent yet
        Date queued = new Date();
        StringBuilder note = new StringBuilder("Faxed ").append(faxedItemName(loggedInInfo, transactionType, transactionId, demographicNo))
                .append(" (ID: ").append(transactionId).append(")\n\n");
        if (coverPage && StringUtils.isNotBlank(coverPageComments)) {
            note.append("Cover page comments:\n").append(coverPageComments.trim()).append("\n\n");
        }

        sentAttachments(loggedInInfo, transactionType, transactionId, demographicNo).appendAttachedFiles(note, "");

        note.append("***Technical Information***\n\n");
        technicalLine(note, "From", faxAccount(queuedJobs.get(0).getFax_line()));
        for (FaxJob faxJob : queuedJobs) {
            // The window's recipient comes first, then its copies
            technicalLine(note, faxJob == faxJobs.get(0) ? "To" : "Copy to", faxRecipient(faxJob));
        }
        technicalLine(note, "Cover page", coverPage ? "Yes" : "No");
        technicalLine(note, "Queued", DateUtils.format("hh:mm a", queued, null) + " on " + DateUtils.format("yyyy.MM.dd", queued, null));
        // Each recipient's fax job ID, in the same order, for finding the fax again
        technicalLine(note, queuedJobs.size() == 1 ? "Fax ID" : "Fax IDs",
                queuedJobs.stream().map(faxJob -> String.valueOf(faxJob.getId())).collect(Collectors.joining(", ")));

        if (StringUtils.isNotBlank(internalComment)) {
            note.append("\n***Internal Comment***\n\n").append(internalComment.trim()).append("\n");
        }

        note.append("\n[Queued for sending on ").append(DateUtils.format("dd-MMM-yyyy H:mm", queued, null));
        String queuedBy = caseManagementManager.getSignatureName(loggedInInfo.getLoggedInProvider());
        if (!queuedBy.isBlank()) {
            note.append(" by ").append(queuedBy);
        }
        note.append("]");

        Long noteId = caseManagementManager.saveSignedNote(loggedInInfo, demographicNo, note.toString());
        // One link per queued fax job, the recipient's first; the links make it a Fax Note and let View reopen the fax
        for (FaxJob faxJob : queuedJobs) {
            caseManagementManager.saveNoteLink(new CaseManagementNoteLink(CaseManagementNoteLink.FAX, Long.valueOf(faxJob.getId()), noteId));
        }
    }

    @Override
    public SentFax getSentFax(LoggedInInfo loggedInInfo, long noteId) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_fax", SecurityInfoManager.READ, null)) {
            throw new SecurityException("missing required sec object (_fax)");
        }

        CaseManagementNote note = caseManagementManager.getNote(String.valueOf(noteId));
        if (note == null) {
            throw new IllegalArgumentException("Note " + noteId + " doesn't exist");
        }
        int demographicNo = Integer.parseInt(note.getDemographic_no());
        if (!securityInfoManager.isAllowedAccessToPatientRecord(loggedInInfo, demographicNo)) {
            throw new SecurityException("missing access to the patient's record");
        }

        List<FaxJob> faxJobs = faxJobsOf(noteId);
        if (faxJobs.isEmpty()) {
            throw new IllegalArgumentException("Note " + noteId + " isn't a Fax Note");
        }
        for (FaxJob faxJob : faxJobs) {
            requireSamePatient(faxJob.getDemographicNo(), demographicNo, "Fax " + faxJob.getId());
        }

        // Each fax window logs what it faxed against every fax job it queued
        FaxJob sent = faxJobs.get(0);
        FaxClientLog faxClientLog = faxClientLogDao.findClientLogbyFaxId(sent.getId());
        if (faxClientLog == null || faxClientLog.getTransactionType() == null) {
            throw new IllegalStateException("Fax " + sent.getId() + " has no record of what was faxed");
        }
        TransactionType transactionType = TransactionType.valueOf(faxClientLog.getTransactionType());
        int transactionId = faxClientLog.getRequestId();

        // Reopening shows what was faxed, so the user must be able to read it, and it must still be this patient's
        String readRight = READ_RIGHTS.get(transactionType);
        if (readRight == null) {
            throw new IllegalArgumentException("The fax window doesn't send " + transactionType + " faxes");
        }
        if (!securityInfoManager.hasPrivilege(loggedInInfo, readRight, SecurityInfoManager.READ, demographicNo)) {
            throw new SecurityException("missing required sec object (" + readRight + ")");
        }
        faxedItemName(loggedInInfo, transactionType, transactionId, demographicNo);

        List<FaxRecipient> copyToRecipients = new ArrayList<>();
        for (FaxJob copy : faxJobs.subList(1, faxJobs.size())) {
            copyToRecipients.add(sentTo(copy));
        }
        return new SentFax(transactionType, transactionId, demographicNo, sent.getFax_line(), sentTo(sent), copyToRecipients);
    }

    // One "label: value" line of the note's technical information
    private static void technicalLine(StringBuilder note, String label, String value) {
        note.append(label).append(": ").append(value).append("\n");
    }

    // The fax jobs a Fax Note links to, in the order they were linked: the recipient's first, then each copy
    private List<FaxJob> faxJobsOf(long noteId) {
        List<Integer> faxJobIds = new ArrayList<>();
        for (CaseManagementNoteLink link : caseManagementManager.getLinkByNote(noteId)) {
            if (CaseManagementNoteLink.FAX.equals(link.getTableName())) {
                faxJobIds.add(link.getTableId().intValue());
            }
        }
        if (faxJobIds.isEmpty()) {
            return List.of();
        }
        Map<Integer, FaxJob> faxJobsById = new HashMap<>();
        for (FaxJob faxJob : faxJobDao.findByIds(faxJobIds)) {
            faxJobsById.put(faxJob.getId(), faxJob);
        }
        List<FaxJob> faxJobs = new ArrayList<>();
        for (Integer faxJobId : faxJobIds) {
            FaxJob faxJob = faxJobsById.get(faxJobId);
            if (faxJob == null) {
                throw new IllegalStateException("Fax " + faxJobId + " no longer exists");
            }
            faxJobs.add(faxJob);
        }
        return faxJobs;
    }

    // The attachments the fax went with: a document goes on its own
    private SentAttachments sentAttachments(LoggedInInfo loggedInInfo, TransactionType transactionType, int transactionId, int demographicNo) {
        switch (transactionType) {
            case CONSULTATION:
                return documentAttachmentManager.listConsultationAttachments(loggedInInfo, String.valueOf(transactionId), String.valueOf(demographicNo));
            case EFORM:
                return documentAttachmentManager.listEFormAttachments(loggedInInfo, String.valueOf(transactionId), String.valueOf(demographicNo));
            default:
                return new SentAttachments();
        }
    }

    // The fax window labels each account "name (number)"; the number alone when the account has no name
    private String faxAccount(String faxNumber) {
        FaxConfig faxConfig = faxConfigDao.getConfigByNumber(faxNumber);
        if (faxConfig == null || StringUtils.isBlank(faxConfig.getAccountName())) {
            return faxNumber;
        }
        return faxConfig.getAccountName().trim() + " (" + faxNumber + ")";
    }

    // Names what was faxed, once it's known to still exist and be filed to this patient: the window posts both numbers back
    private String faxedItemName(LoggedInInfo loggedInInfo, TransactionType transactionType, int transactionId, int demographicNo) {
        switch (transactionType) {
            case CONSULTATION:
                ConsultationRequest consultation = consultationRequestDao.find(transactionId);
                if (consultation == null) {
                    throw new IllegalStateException("Consultation request " + transactionId + " no longer exists");
                }
                requireSamePatient(consultation.getDemographicId(), demographicNo, "Consultation request " + transactionId);
                return "consultation request";
            case EFORM:
                EFormData eForm = eformDataManager.findByFdid(loggedInInfo, transactionId);
                if (eForm == null) {
                    throw new IllegalStateException("eForm " + transactionId + " no longer exists");
                }
                requireSamePatient(eForm.getDemographicId(), demographicNo, "eForm " + transactionId);
                return "eForm: " + eForm.getFormName();
            case DOCUMENT:
                Document document = documentManager.getDocument(loggedInInfo, transactionId);
                if (document == null) {
                    throw new IllegalStateException("Document " + transactionId + " no longer exists");
                }
                // A document can be re-linked to another patient while the fax window is open
                requireSamePatient(documentManager.getLinkedDemographicNo(loggedInInfo, transactionId), demographicNo,
                        "Document " + transactionId);
                return "document: " + document.getDocdesc();
            default:
                throw new IllegalArgumentException("The fax window doesn't send " + transactionType + " faxes");
        }
    }

    private static void requireSamePatient(Integer filedTo, int demographicNo, String faxedItem) {
        if (filedTo == null || filedTo != demographicNo) {
            throw new IllegalStateException(faxedItem + " isn't filed to the patient the fax was sent for");
        }
    }

    // Fax2Action.queue stores the recipient's name HTML-encoded, so give it back as typed
    private static FaxRecipient sentTo(FaxJob faxJob) {
        return new FaxRecipient(StringUtils.trimToEmpty(StringEscapeUtils.unescapeHtml4(faxJob.getRecipient())), faxJob.getDestination());
    }

    private static String faxRecipient(FaxJob faxJob) {
        FaxRecipient recipient = sentTo(faxJob);
        return recipient.getName().isEmpty() ? recipient.getFax() : recipient.getName() + " (" + recipient.getFax() + ")";
    }
}
