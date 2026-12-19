package ca.openosp.openo.fax.action;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;

import javax.servlet.http.HttpServletRequest;

import ca.openosp.openo.commn.model.EFormData;
import ca.openosp.openo.commn.model.FaxConfig;
import ca.openosp.openo.documentManager.EDoc;
import ca.openosp.openo.documentManager.EDocUtil;
import ca.openosp.openo.encounter.data.EctFormData;
import ca.openosp.openo.fax.core.FaxRecipient;
import ca.openosp.openo.lab.ca.on.CommonLabResultData;
import ca.openosp.openo.lab.ca.on.LabResultData;
import ca.openosp.openo.managers.ConsultationManager;
import ca.openosp.openo.managers.FaxManager.TransactionType;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.SpringUtils;

/**
 * Sets up the OSCAR Fax window ({@code fax/CoverPage.jsp}) for a consultation request. A consultation's
 * "Submit and Fax" and a Fax Note's View both open it, so it is put together in one place. The pages are built at
 * Send, so the window lists the attachments by name.
 *
 * @since 2026-11-30
 */
public final class ConsultationFaxWindow {

    private ConsultationFaxWindow() {
    }

    /**
     * Sets the request attributes the fax window reads for a consultation request: the fax accounts, the account to
     * send from, the letterhead fax number, the copies, and the consultation's attachments by name. The recipient
     * isn't set here: "Submit and Fax" posts it from the consultation form.
     *
     * @param request HttpServletRequest the request forwarded to the fax window
     * @param loggedInInfo LoggedInInfo the current user's session information
     * @param requestId String the consultation request id
     * @param demographicNo String the patient's demographic number
     * @param accounts List&lt;FaxConfig&gt; the active fax accounts to choose from
     * @param faxAccount String the id of the fax account to select, or null for the first
     * @param letterheadFax String the fax number shown on the letterhead
     * @param copyToRecipients Collection&lt;FaxRecipient&gt; the copies, in the order they go out
     */
    public static void prepare(HttpServletRequest request, LoggedInInfo loggedInInfo, String requestId, String demographicNo,
                               List<FaxConfig> accounts, String faxAccount, String letterheadFax,
                               Collection<FaxRecipient> copyToRecipients) {
        // fax number that will display on the letterhead
        request.setAttribute("letterheadFax", letterheadFax);
        // fax account that will be used to send the fax
        request.setAttribute("faxAccount", faxAccount);
        request.setAttribute("documents", attachmentNames(loggedInInfo, requestId, demographicNo));
        request.setAttribute("copyToRecipients", copyToRecipients);
        request.setAttribute("reqId", requestId);
        request.setAttribute("demographicNo", demographicNo);
        request.setAttribute("accounts", accounts);
        request.setAttribute("transactionType", TransactionType.CONSULTATION.name());
        request.setAttribute("transType", "consultRequest");
    }

    // One name per attachment for the window's "Attachments" list: documents, labs, encounter forms, eForms, then HRM reports
    private static List<String> attachmentNames(LoggedInInfo loggedInInfo, String requestId, String demographicNo) {
        ConsultationManager consultationManager = SpringUtils.getBean(ConsultationManager.class);
        List<String> documents = new ArrayList<String>();

        List<EDoc> attachedDocumentList = EDocUtil.listDocs(loggedInInfo, demographicNo, requestId, EDocUtil.ATTACHED);
        CommonLabResultData commonLabResultData = new CommonLabResultData();
        List<LabResultData> attachedLabList = commonLabResultData.populateLabResultsData(loggedInInfo, demographicNo, requestId, CommonLabResultData.ATTACHED);

        List<EctFormData.PatientForm> attachedFormsList = consultationManager.getAttachedForms(loggedInInfo, Integer.parseInt(requestId), Integer.parseInt(demographicNo));

        List<EFormData> attachedEFormsList = consultationManager.getAttachedEForms(requestId);

        ArrayList<HashMap<String, ? extends Object>> attachedHRMDocumentsList = consultationManager.getAttachedHRMDocuments(loggedInInfo, demographicNo, requestId);

        if (attachedDocumentList != null) {
            for (EDoc documentItem : attachedDocumentList) {
                String description = documentItem.getDescription();
                if (description == null || description.isEmpty()) {
                    description = documentItem.getFileName();
                }
                documents.add(description);
            }
        }

        if (attachedLabList != null) {
            for (LabResultData labResultData : attachedLabList) {
                documents.add(labResultData.getDisciplineDisplayString());
            }
        }

        if (attachedFormsList != null && !attachedFormsList.isEmpty()) {
            for (EctFormData.PatientForm attachedForm : attachedFormsList) {
                documents.add(attachedForm.formName);
            }
        }

        if (attachedEFormsList != null && !attachedEFormsList.isEmpty()) {
            for (EFormData attachedEForm : attachedEFormsList) {
                documents.add(attachedEForm.getFormName());
            }
        }

        if (attachedHRMDocumentsList != null && !attachedHRMDocumentsList.isEmpty()) {
            for (HashMap<String, ? extends Object> attachedHRMDocument : attachedHRMDocumentsList) {
                documents.add(attachedHRMDocument.get("name") + "");
            }
        }
        return documents;
    }
}
