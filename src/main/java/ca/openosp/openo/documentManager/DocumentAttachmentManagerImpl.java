//CHECKSTYLE:OFF
package ca.openosp.openo.documentManager;

import ca.openosp.openo.managers.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import ca.openosp.openo.commn.dao.ConsultDocsDao;
import ca.openosp.openo.commn.dao.ConsultationRequestDao;
import ca.openosp.openo.commn.dao.EFormDocsDao;
import ca.openosp.openo.commn.dao.TicklerDocsDao;
import ca.openosp.openo.commn.model.Document;
import ca.openosp.openo.commn.model.TicklerDocs;
import ca.openosp.openo.commn.model.ConsultDocs;
import ca.openosp.openo.commn.model.ConsultationRequest;
import ca.openosp.openo.commn.model.EFormData;
import ca.openosp.openo.commn.model.EFormDocs;
import ca.openosp.openo.hospitalReportManager.HRMUtil;
import ca.openosp.openo.hospitalReportManager.model.HRMDocument;
import ca.openosp.openo.commn.model.enumerator.DocumentType;
import ca.openosp.openo.documentManager.data.AttachmentLabResultData;
import ca.openosp.openo.documentManager.data.TicklerAttachmentData;
import ca.openosp.openo.documentManager.data.AttachmentSections;
import ca.openosp.openo.utility.DateUtils;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.PDFGenerationException;
import org.owasp.encoder.Encode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import ca.openosp.openo.eform.EFormUtil;
import ca.openosp.openo.encounter.data.EctFormData;
import ca.openosp.openo.lab.ca.all.Hl7textResultsData;
import ca.openosp.openo.lab.ca.on.CommonLabResultData;
import ca.openosp.openo.lab.ca.on.LabResultData;
import ca.openosp.openo.util.ConcatPDF;
import ca.openosp.openo.util.ConversionUtils;
import ca.openosp.openo.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Service
public class DocumentAttachmentManagerImpl implements DocumentAttachmentManager {
    @Autowired
    private ConsultDocsDao consultDocsDao;
    @Autowired
    private EFormDocsDao eFormDocsDao;
    @Autowired
    private ca.openosp.openo.commn.dao.DocumentDao documentDao;
    @Autowired
    private ca.openosp.openo.commn.dao.PatientLabRoutingDao patientLabRoutingDao;
    @Autowired
    private ca.openosp.openo.commn.dao.EFormDataDao eFormDataDao;
    @Autowired
    private TicklerDocsDao ticklerDocsDao;
    @Autowired
    private ca.openosp.openo.commn.dao.TicklerDao ticklerDao;
    @Autowired
    private ConsultationRequestDao consultationRequestDao;
    @Autowired
    private ConsultationManager consultationManager;
    @Autowired
    private DocumentManager documentManager;
    @Autowired
    private EformDataManager eformDataManager;
    @Autowired
    private FormsManager formsManager;
    @Autowired
    private LabManager labManager;
    @Autowired
    private NioFileManager nioFileManager;
    @Autowired
    private SecurityInfoManager securityInfoManager;

    // @Autowired
    // public void setEformDataManager(EformDataManager eformDataManager) {
    //     this.eformDataManager = eformDataManager;
    // }

    public List<String> getConsultAttachments(LoggedInInfo loggedInInfo, Integer requestId, DocumentType documentType, Integer demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_con", SecurityInfoManager.READ, demographicNo)) {
            throw new RuntimeException("missing required sec object (_con)");
        }

        List<String> consultAttachments = new ArrayList<>();
        List<ConsultDocs> consultDocs = consultDocsDao.findByRequestIdDocType(requestId, documentType.getType());
        for (ConsultDocs consultDocs1 : consultDocs) {
            consultAttachments.add(String.valueOf(consultDocs1.getDocumentNo()));
        }
        return consultAttachments;
    }

    public List<String> getEFormAttachments(LoggedInInfo loggedInInfo, Integer fdid, DocumentType documentType, Integer demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_eform", SecurityInfoManager.READ, demographicNo)) {
            throw new RuntimeException("missing required sec object (_eform)");
        }

        List<String> eFormAttachments = new ArrayList<>();
        List<EFormDocs> eFormDocs = eFormDocsDao.findByFdidIdDocType(fdid, documentType.getType());
        for (EFormDocs eFormDocs1 : eFormDocs) {
            eFormAttachments.add(String.valueOf(eFormDocs1.getDocumentNo()));
        }
        return eFormAttachments;
    }

    public List<EctFormData.PatientForm> getFormsAttachedToEForms(LoggedInInfo loggedInInfo, Integer fdid, DocumentType documentType, Integer demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_eform", SecurityInfoManager.READ, demographicNo)) {
            throw new RuntimeException("missing required sec object (_eform)");
        }

        List<EctFormData.PatientForm> attachedForms = new ArrayList<>();
        List<String> attachedFormIds = getEFormAttachments(loggedInInfo, fdid, documentType, demographicNo);
        List<EctFormData.PatientForm> allForms = formsManager.getEncounterFormsbyDemographicNumber(loggedInInfo, demographicNo, true, true);
        for (String formId : attachedFormIds) {
            for (EctFormData.PatientForm form : allForms) {
                if (!form.getFormId().equals(formId)) {
                    continue;
                }
                attachedForms.add(form);
            }
        }

        return attachedForms;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, String> getFormNamesByFormId(LoggedInInfo loggedInInfo, Integer demographicNo) {
        if (demographicNo == null) {
            return Collections.emptyMap();
        }
        return getFormNamesByDemographic(loggedInInfo, Collections.singletonList(demographicNo))
                .getOrDefault(demographicNo, Collections.emptyMap());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Integer, Map<String, String>> getFormNamesByDemographic(LoggedInInfo loggedInInfo,
                                                                       Collection<Integer> demographicNos) {
        // FormsManager throws when "_form" read is missing, which would abort whatever list is
        // being rendered. Degrade to unresolved names instead, checking the same way it does.
        if (demographicNos == null || demographicNos.isEmpty()
                || !securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)) {
            return Collections.emptyMap();
        }

        // getAllVersions must stay true: an attached form stops being the patient's latest as soon
        // as a newer one of the same type is created, and it still has to resolve.
        Map<Integer, List<EctFormData.PatientForm>> formsByDemographic =
                formsManager.getEncounterFormsByDemographicNumbers(loggedInInfo, demographicNos, true, true);

        Map<Integer, Map<String, String>> formNamesByDemographic = new HashMap<>();
        for (Map.Entry<Integer, List<EctFormData.PatientForm>> entry : formsByDemographic.entrySet()) {
            formNamesByDemographic.put(entry.getKey(), toFormNamesByFormId(entry.getValue()));
        }
        return formNamesByDemographic;
    }

    /**
     * Keys one patient's forms by form id, dropping ids claimed by more than one form type.
     */
    private Map<String, String> toFormNamesByFormId(List<EctFormData.PatientForm> forms) {
        Map<String, String> formNames = new HashMap<>();
        Set<String> ambiguousFormIds = new HashSet<>();
        for (EctFormData.PatientForm form : forms) {
            // A repeated id means two form types claim it and the attachment cannot say which.
            // Dropping both is safer than linking to another form's record.
            if (formNames.put(form.getFormId(), form.getFormName()) != null) {
                ambiguousFormIds.add(form.getFormId());
            }
        }
        formNames.keySet().removeAll(ambiguousFormIds);
        return formNames;
    }

    /**
     * This method is responsible for lab version sorting and is intended for use in the attachment window (attachDocument.jsp).
     * In other parts of the application, developers should utilize CommonLabResultData.populateLabResultsData() to access all available lab data.
     */
    public List<AttachmentLabResultData> getAllLabsSortedByVersions(LoggedInInfo loggedInInfo, String demographicNo) {
        CommonLabResultData commonLabResultData = new CommonLabResultData();
        List<LabResultData> allLabs = commonLabResultData.populateLabResultsData(loggedInInfo, "", demographicNo, "", "", "", "U");
        Collections.sort(allLabs);

        List<String> allLabVersionIds = new ArrayList<>();
        List<AttachmentLabResultData> allLabsSortedByVersions = new ArrayList<>();

        Map<String, LabResultData> labMap = new HashMap<>();
        for (LabResultData lab : allLabs) {
            labMap.put(lab.getSegmentID(), lab);
        }

        /*
         * Explaining this code with an example:
         * Let's assume the 'allLabs' variable contains these lab IDs [1, 2, 3, 4, 5, 6, 7, 8, 9, 10].
         * Among these IDs, ID 2 is the latest version, and 3, 4, and 5 are older versions of that.
         * Similarly, 6 is the latest version, and 1, 7, 8, and 9 are older versions of that.
         * Lab ID 10 doesn't have any version.
         *
         * First, I iterate through the 'allLabs' using a for loop.
         */
        for (LabResultData lab : allLabs) {
            if (allLabVersionIds.contains(lab.getSegmentID())) {
                continue;
            }

            AttachmentLabResultData attachmentLabResultData = new AttachmentLabResultData(lab.getSegmentID(), getDisplayLabName(lab), lab.getDateObj());

            /*
             * Then, if, for example, I pass lab ID 1, it will give all its related labs in the correct version order.
             * By 'correct order,' I mean it will return this array [7, 9, 8, 1, 6].
             * This array will be in version order, where the first is the oldest and the last is the latest.
             */
            String[] matchingLabIds = Hl7textResultsData.getMatchingLabs(lab.getSegmentID()).split(",");


            /*
             * Here, I add the latest lab (6) to 'allLabsSortedByVersions' after attaching its versions (7, 9, 8, and 1) to the latest lab.
             */
            for (int i = matchingLabIds.length - 2; i >= 0; i--) {
                LabResultData versionLab = labMap.get(matchingLabIds[i]);
                if (versionLab != null) {
                    attachmentLabResultData.getLabVersionIds().put(versionLab.getSegmentID(), DateUtils.formatDate(versionLab.getDateObj(), null));
                }

                /*
                 * Then, I add those version labs (7, 9, and 8) into the 'allLabVersionIds' array so that they can be skipped.
                 * At the start of the for loop, I use `if (allLabVersionIds.contains(lab.getSegmentID())) { continue; }` to ensure that labs already included in 'allLabVersionIds' are skipped during the iteration.
                 */
                allLabVersionIds.add(matchingLabIds[i]);
            }
            allLabsSortedByVersions.add(attachmentLabResultData);
        }
        return allLabsSortedByVersions;
    }

    /**
     * This method is intended for use in the attachment window (attachDocument.jsp) and is designed to retrieve a list of eForms except one.
     * In other parts of the application, developers are encouraged to use EFormUtil.listPatientEformsCurrent() to access all available eForms.
     * The reason for this function is to ensure a user cannot attach an eForm to itself.
     */
    public List<EFormData> getAllEFormsExpectFdid(LoggedInInfo loggedInInfo, Integer demographicNo, Integer fdid) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_eform", SecurityInfoManager.READ, demographicNo)) {
            throw new RuntimeException("missing required sec object (_eform)");
        }

        List<EFormData> allEForms = EFormUtil.listPatientEformsCurrent(demographicNo, true);
        Iterator<EFormData> iterator = allEForms.iterator();
        while (iterator.hasNext()) {
            EFormData eForm = iterator.next();
            if (fdid.equals(eForm.getId())) {
                iterator.remove();
            }
        }

        return allEForms;
    }

    public void attachToConsult(LoggedInInfo loggedInInfo, DocumentType documentType, String[] attachments, String providerNo, Integer requestId, Integer demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_con", SecurityInfoManager.WRITE, demographicNo)) {
            throw new RuntimeException("missing required sec object (_con)");
        }

        DocumentAttach documentAttach = new DocumentAttach();
        documentAttach.attachToConsult(attachments, documentType, providerNo, requestId);
    }

    /*
     * @param editOnOcean When editOnOcean is set to false, it signifies a normal consult request, performing just attach or detach operations on the consult request form.
     * When editOnOcean is set to true, it signifies that the attach or detach operation is being performed on a consult request created by OceanMD.
     * In this case, it will do two things:
     * 1. Attach or detach attachments from the consult request.
     * 2. Add those new attachments to the 'EreferAttachment' table, so Oscar can sent those attachment to OceanMD.
     * By doing this, the user will not have to manually upload new attachments to e-refer. They will be automatically fetched.
     */
    public void attachToConsult(LoggedInInfo loggedInInfo, DocumentType documentType, String[] attachments, String providerNo, Integer requestId, Integer demographicNo, Boolean editOnOcean) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_con", SecurityInfoManager.WRITE, demographicNo)) {
            throw new RuntimeException("missing required sec object (_con)");
        }

        DocumentAttach documentAttach = new DocumentAttach(demographicNo, editOnOcean);
        documentAttach.attachToConsult(attachments, documentType, providerNo, requestId);
    }

    public void attachToEForm(LoggedInInfo loggedInInfo, DocumentType documentType, String[] attachments, String providerNo, Integer fdid, Integer demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_eform", SecurityInfoManager.WRITE, demographicNo)) {
            throw new RuntimeException("missing required sec object (_eform)");
        }

        DocumentAttach documentAttach = new DocumentAttach();
        documentAttach.attachToEForm(attachments, documentType, providerNo, fdid);
    }

    /**
     * Retrieves a list of document IDs attached to a specific tickler.
     *
     * Tickler counterpart of {@link #getConsultAttachments} and {@link #getEFormAttachments}. Security
     * checks ensure the user has read access to tickler data for the specified patient.
     *
     * @param loggedInInfo LoggedInInfo the current user's session information
     * @param ticklerId Integer the unique identifier of the tickler
     * @param documentType DocumentType the type of documents to retrieve (e.g., DOC, LAB, EFORM, HRM, FORM)
     * @param demographicNo Integer the patient's demographic number for security validation
     * @return List&lt;String&gt; a list of document IDs as strings attached to the tickler
     * @throws RuntimeException if the user lacks the required "_tickler" read privilege
     */
    @Override
    public List<String> getTicklerAttachments(LoggedInInfo loggedInInfo, Integer ticklerId, DocumentType documentType, Integer demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_tickler", SecurityInfoManager.READ, demographicNo)) {
            throw new RuntimeException("missing required sec object (_tickler)");
        }

        List<String> ticklerAttachments = new ArrayList<>();
        List<TicklerDocs> ticklerDocs = ticklerDocsDao.findByTicklerIdDocType(ticklerId, documentType.getType());
        for (TicklerDocs ticklerDocs1 : ticklerDocs) {
            ticklerAttachments.add(String.valueOf(ticklerDocs1.getDocumentNo()));
        }
        return ticklerAttachments;
    }

    /**
     * Retrieves every attachment on a tickler with its display name and viewer URL resolved.
     * Patient-wide lookups (labs, HRM, forms) are loaded lazily, only when that type is attached.
     *
     * @param loggedInInfo LoggedInInfo the current user's session information
     * @param ticklerId Integer the unique identifier of the tickler
     * @param demographicNo Integer the patient's demographic number for security validation
     * @return List&lt;TicklerAttachmentData&gt; all attachments with display names (empty if none)
     * @throws RuntimeException if the user lacks the required "_tickler" read privilege
     */
    @Override
    public List<TicklerAttachmentData> getTicklerAttachmentDetails(LoggedInInfo loggedInInfo, Integer ticklerId, Integer demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_tickler", SecurityInfoManager.READ, demographicNo)) {
            throw new RuntimeException("missing required sec object (_tickler)");
        }

        List<TicklerAttachmentData> attachmentDetails = new ArrayList<>();
        Map<String, String> labNamesBySegmentId = null;
        Map<Integer, String> labTypesByLabNo = null;
        ArrayList<HashMap<String, ? extends Object>> allHrmDocuments = null;
        Map<String, String> formNamesByFormId = null;
        String providerNo = loggedInInfo.getLoggedInProviderNo();

        List<TicklerDocs> ticklerDocs = ticklerDocsDao.findByTicklerId(ticklerId);
        for (TicklerDocs ticklerDoc : ticklerDocs) {
            DocumentType documentType = DocumentType.fromType(ticklerDoc.getDocType());
            if (documentType == null) {
                continue;
            }
            String documentId = String.valueOf(ticklerDoc.getDocumentNo());
            String displayName = null;
            String labType = null;
            String formName = null;
            boolean pdfDocument = false;

            switch (documentType) {
                case DOC:
                    Document document = documentDao.getDocument(documentId);
                    if (document != null) {
                        displayName = document.getDocdesc();
                        pdfDocument = DocumentViewUrl.isPdfContentType(document.getContenttype());
                    }
                    break;
                case LAB:
                    if (labNamesBySegmentId == null) {
                        labNamesBySegmentId = buildLabNamesBySegmentId(loggedInInfo, demographicNo);
                    }
                    displayName = labNamesBySegmentId.get(documentId);
                    if (labTypesByLabNo == null) {
                        labTypesByLabNo = loadLabTypesByLabNo(ticklerDocs);
                    }
                    labType = labTypesByLabNo.get(ticklerDoc.getDocumentNo());
                    break;
                case EFORM:
                    EFormData eForm = eFormDataDao.find(ticklerDoc.getDocumentNo());
                    if (eForm != null) {
                        displayName = eForm.getFormName();
                    }
                    break;
                case HRM:
                    if (allHrmDocuments == null) {
                        allHrmDocuments = HRMUtil.listHRMDocuments(loggedInInfo, "report_date", false, String.valueOf(demographicNo), false);
                    }
                    for (HashMap<String, ? extends Object> hrmDocument : allHrmDocuments) {
                        if (documentId.equals(String.valueOf(hrmDocument.get("id")))) {
                            displayName = String.valueOf(hrmDocument.get("name"));
                            break;
                        }
                    }
                    break;
                case FORM:
                    if (formNamesByFormId == null) {
                        formNamesByFormId = getFormNamesByFormId(loggedInInfo, demographicNo);
                    }
                    formName = formNamesByFormId.get(documentId);
                    displayName = formName;
                    break;
            }

            if (StringUtils.isNullOrEmpty(displayName)) {
                displayName = documentType.getName() + " #" + documentId;
            }
            String viewUrl = buildTicklerAttachmentViewUrl(documentType, documentId, labType, formName, pdfDocument,
                    demographicNo, providerNo);
            attachmentDetails.add(new TicklerAttachmentData(documentType, documentId, displayName, viewUrl));
        }
        return attachmentDetails;
    }

    /**
     * Maps each lab attached to a tickler to its sub-type (MDS/CML/HL7/BC) in one batched lookup.
     */
    private Map<Integer, String> loadLabTypesByLabNo(List<TicklerDocs> ticklerDocs) {
        List<Integer> labNos = new ArrayList<>();
        for (TicklerDocs ticklerDoc : ticklerDocs) {
            if (DocumentType.LAB.getType().equals(ticklerDoc.getDocType())) {
                labNos.add(ticklerDoc.getDocumentNo());
            }
        }
        Map<Integer, String> labTypes = new HashMap<>();
        for (ca.openosp.openo.commn.model.PatientLabRouting routing : patientLabRoutingDao.findByLabNos(labNos)) {
            labTypes.putIfAbsent(routing.getLabNo(), routing.getLabType());
        }
        return labTypes;
    }

    /**
     * Builds the context-relative URL of the viewer for one tickler attachment, using the same
     * viewers as the tickler list. Labs are routed by sub-type, falling back to the BC viewer.
     * A PDF document opens in the EMR document viewer, as it does from the eChart; any other
     * document opens as the raw file (see {@link DocumentViewUrl}).
     *
     * @return String the viewer URL, or null for a form whose name no longer resolves, since
     *         encounter forms span many tables and the id alone cannot address one
     */
    private String buildTicklerAttachmentViewUrl(DocumentType documentType, String documentId, String labType,
                                                 String formName, boolean pdfDocument, Integer demographicNo,
                                                 String providerNo) {
        String id = Encode.forUriComponent(documentId);
        String providerParams = "&providerNo=" + Encode.forUriComponent(String.valueOf(providerNo))
                + "&searchProviderNo=" + Encode.forUriComponent(String.valueOf(providerNo)) + "&status=";
        switch (documentType) {
            case DOC:
                return DocumentViewUrl.forDocument(documentId, pdfDocument, providerNo);
            case EFORM:
                return "/eform/efmshowform_data.jsp?fdid=" + id;
            case HRM:
                return "/hospitalReportManager/Display.do?id=" + id + "&segmentID=" + id;
            case FORM:
                if (StringUtils.isNullOrEmpty(formName)) {
                    return null;
                }
                return "/form/forwardshortcutname.do?formname=" + Encode.forUriComponent(formName)
                        + "&demographic_no=" + Encode.forUriComponent(String.valueOf(demographicNo)) + "&formId=" + id;
            case LAB:
                if (LabResultData.MDS.equals(labType)) {
                    return "/oscarMDS/SegmentDisplay.jsp?segmentID=" + id + providerParams;
                }
                if (LabResultData.CML.equals(labType)) {
                    return "/lab/CA/ON/CMLDisplay.jsp?segmentID=" + id + providerParams;
                }
                if (LabResultData.HL7TEXT.equals(labType)) {
                    return "/lab/CA/ALL/labDisplay.jsp?segmentID=" + id + providerParams;
                }
                return "/lab/CA/BC/labDisplay.jsp?segmentID=" + id + providerParams;
            default:
                return null;
        }
    }

    /**
     * Maps every lab segment id to its display name; older versions are prefixed "vN"
     * to match the attachment picker's labels.
     */
    private Map<String, String> buildLabNamesBySegmentId(LoggedInInfo loggedInInfo, Integer demographicNo) {
        Map<String, String> labNames = new HashMap<>();
        for (AttachmentLabResultData lab : getAllLabsSortedByVersions(loggedInInfo, String.valueOf(demographicNo))) {
            labNames.put(lab.getSegmentID(), lab.getLabName());
            int totalVersions = lab.getLabVersionIds().size();
            int index = 0;
            for (String versionSegmentId : lab.getLabVersionIds().keySet()) {
                labNames.put(versionSegmentId, "v" + (totalVersions - index) + " " + lab.getLabName());
                index++;
            }
        }
        return labNames;
    }

    /**
     * Attaches documents to a tickler.
     *
     * Tickler counterpart of {@link #attachToConsult} and {@link #attachToEForm}. Synchronises the supplied
     * set of document IDs with the tickler's existing attachments of the given type, persisting new
     * attachments and soft-deleting those no longer present.
     *
     * @param loggedInInfo LoggedInInfo the current user's session information
     * @param documentType DocumentType the type of documents being attached
     * @param attachments String[] an array of document IDs to attach to the tickler
     * @param providerNo String the provider number performing the attachment operation
     * @param ticklerId Integer the unique identifier of the tickler
     * @param demographicNo Integer the patient's demographic number for security validation
     * @throws RuntimeException if the user lacks the required "_tickler" write privilege
     */
    @Override
    public void attachToTickler(LoggedInInfo loggedInInfo, DocumentType documentType, String[] attachments, String providerNo, Integer ticklerId, Integer demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_tickler", SecurityInfoManager.WRITE, demographicNo)) {
            throw new RuntimeException("missing required sec object (_tickler)");
        }

        DocumentAttach documentAttach = new DocumentAttach();
        documentAttach.attachToTickler(attachments, documentType, providerNo, ticklerId);
    }

    public Path concatPDF(ArrayList<Object> pdfDocumentList) throws PDFGenerationException {
        Path path = null;
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            ConcatPDF.concat(pdfDocumentList, outputStream);
            path = nioFileManager.saveTempFile("combinedPDF_" + new Date().getTime(), outputStream);
            flattenPDFFormFields(path);
        } catch (IOException e) {
            throw new PDFGenerationException("An error occurred while concatenating PDF.", e);
        }
        return path;
    }

    public Path concatPDF(List<Path> pdfDocuments) throws PDFGenerationException {
        ArrayList<Object> pdfDocumentList = new ArrayList<>();
        for (Path pdfDocument : pdfDocuments) {
            pdfDocumentList.add(pdfDocument.toString());
        }
        return concatPDF(pdfDocumentList);
    }

    public Path renderDocument(HttpServletRequest request, HttpServletResponse response, DocumentType documentType) throws PDFGenerationException {
        return renderDocument(null, request, response, documentType, 0);
    }

    /**
     * This renderDocument method is written to render EForms, Docs, HRMs and Labs.
     *
     * @param loggedInInfo The LoggedInInfo object.
     * @param documentType The type of the document to be rendered.
     * @param documentId   The documentId integer.
     * @return The Path to the rendered document.
     */
    public Path renderDocument(LoggedInInfo loggedInInfo, DocumentType documentType, Integer documentId) throws PDFGenerationException {
        return renderDocument(loggedInInfo, null, null, documentType, documentId);
    }

    public Path renderConsultationFormWithAttachments(HttpServletRequest request, HttpServletResponse response) throws PDFGenerationException {
        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        String requestId = (String) request.getAttribute("reqId");
        String demographicId = (String) request.getAttribute("demographicId");
        Path consultationFormPDFPath = consultationManager.renderConsultationForm(request);

        List<EFormData> attachedEForms = consultationManager.getAttachedEForms(requestId);
        List<EDoc> attachedEDocs = EDocUtil.listDocs(loggedInInfo, demographicId, requestId, EDocUtil.ATTACHED);
        CommonLabResultData labResultData = new CommonLabResultData();
        List<LabResultData> attachedLabs = labResultData.populateLabResultsData(loggedInInfo, demographicId, requestId, CommonLabResultData.ATTACHED);
        ArrayList<HashMap<String, ? extends Object>> attachedHRMs = consultationManager.getAttachedHRMDocuments(loggedInInfo, demographicId, requestId);
        List<EctFormData.PatientForm> attachedForms = consultationManager.getAttachedForms(loggedInInfo, Integer.parseInt(requestId), Integer.parseInt(demographicId));

        ArrayList<Object> pdfDocumentList = new ArrayList<>();
        pdfDocumentList.add(consultationFormPDFPath.toString());
        attachEFormPDFs(loggedInInfo, attachedEForms, pdfDocumentList);
        attachEDocPDFs(loggedInInfo, attachedEDocs, pdfDocumentList);
        attachLabPDFs(loggedInInfo, attachedLabs, pdfDocumentList);
        attachHRMPDFs(loggedInInfo, attachedHRMs, pdfDocumentList);
        attachFormPDFs(request, response, attachedForms, pdfDocumentList);

        return concatPDF(pdfDocumentList);
    }

    public Path renderEFormWithAttachments(HttpServletRequest request, HttpServletResponse response) throws PDFGenerationException {
        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        String fdid = (String) request.getAttribute("fdid");
        String demographicId = (String) request.getAttribute("demographicId");
        Path eFormPath = eformDataManager.createEformPDF(loggedInInfo, Integer.parseInt(fdid));

        List<EFormData> attachedEForms = EFormUtil.listPatientEformsCurrentAttachedToEForm(fdid);
        List<EDoc> attachedEDocs = EDocUtil.listDocsAttachedToEForm(loggedInInfo, demographicId, fdid, EDocUtil.ATTACHED);
        CommonLabResultData labResultData = new CommonLabResultData();
        List<LabResultData> attachedLabs = labResultData.populateLabResultsDataEForm(loggedInInfo, demographicId, fdid, CommonLabResultData.ATTACHED);
        ArrayList<HashMap<String, ? extends Object>> attachedHRMs = eformDataManager.getHRMDocumentsAttachedToEForm(loggedInInfo, fdid, demographicId);
        List<EctFormData.PatientForm> attachedForms = eformDataManager.getFormsAttachedToEForm(loggedInInfo, fdid, demographicId);

        ArrayList<Object> pdfDocumentList = new ArrayList<>();
        pdfDocumentList.add(eFormPath.toString());
        attachEFormPDFs(loggedInInfo, attachedEForms, pdfDocumentList);
        attachEDocPDFs(loggedInInfo, attachedEDocs, pdfDocumentList);
        attachLabPDFs(loggedInInfo, attachedLabs, pdfDocumentList);
        attachHRMPDFs(loggedInInfo, attachedHRMs, pdfDocumentList);
        attachFormPDFs(request, response, attachedForms, pdfDocumentList);

        return concatPDF(pdfDocumentList);
    }

    @Override
    public SentAttachments listConsultationAttachments(LoggedInInfo loggedInInfo, String requestId, String demographicNo) {
        // The same lookups as renderConsultationFormWithAttachments
        SentAttachments sentAttachments = new SentAttachments();
        consultationManager.getAttachedEForms(requestId).forEach(sentAttachments::addEForm);
        EDocUtil.listDocs(loggedInInfo, demographicNo, requestId, EDocUtil.ATTACHED).forEach(sentAttachments::addDocument);
        new CommonLabResultData().populateLabResultsData(loggedInInfo, demographicNo, requestId, CommonLabResultData.ATTACHED)
                .forEach(sentAttachments::addLab);
        addHrmReports(loggedInInfo, consultationManager.getAttachedHRMDocuments(loggedInInfo, demographicNo, requestId), sentAttachments);
        consultationManager.getAttachedForms(loggedInInfo, Integer.parseInt(requestId), Integer.parseInt(demographicNo))
                .forEach(sentAttachments::addForm);
        return sentAttachments;
    }

    @Override
    public SentAttachments listEFormAttachments(LoggedInInfo loggedInInfo, String fdid, String demographicNo) {
        // The same lookups as renderEFormWithAttachments
        SentAttachments sentAttachments = new SentAttachments();
        EFormUtil.listPatientEformsCurrentAttachedToEForm(fdid).forEach(sentAttachments::addEForm);
        EDocUtil.listDocsAttachedToEForm(loggedInInfo, demographicNo, fdid, EDocUtil.ATTACHED).forEach(sentAttachments::addDocument);
        new CommonLabResultData().populateLabResultsDataEForm(loggedInInfo, demographicNo, fdid, CommonLabResultData.ATTACHED)
                .forEach(sentAttachments::addLab);
        addHrmReports(loggedInInfo, eformDataManager.getHRMDocumentsAttachedToEForm(loggedInInfo, fdid, demographicNo), sentAttachments);
        eformDataManager.getFormsAttachedToEForm(loggedInInfo, fdid, demographicNo).forEach(sentAttachments::addForm);
        return sentAttachments;
    }

    // The attached HRM reports come as display maps; the note names each report as the email note does
    private static void addHrmReports(LoggedInInfo loggedInInfo, List<HashMap<String, ? extends Object>> attachedHrmReports,
                                      SentAttachments sentAttachments) {
        for (HashMap<String, ? extends Object> attachedHrmReport : attachedHrmReports) {
            HRMDocument hrmReport = HRMUtil.getHRMDocumentById(loggedInInfo, (Integer) attachedHrmReport.get("id"));
            if (hrmReport != null) {
                sentAttachments.addHrmReport(hrmReport);
            }
        }
    }

    public Integer saveEFormAsEDoc(HttpServletRequest request, HttpServletResponse response) throws PDFGenerationException {
        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        String fdid = (String) request.getAttribute("fdid");
        String demographicId = (String) request.getAttribute("demographicId");
        Path eFormPath = renderEFormWithAttachments(request, response);
        return eformDataManager.saveEFormWithAttachmentsAsEDoc(loggedInInfo, fdid, demographicId, eFormPath);
    }

    public String convertPDFToBase64(Path renderedDocument) throws PDFGenerationException {
        String base64 = "";
        if (renderedDocument == null) {
            return base64;
        }
        try {
            byte[] bytes = Files.readAllBytes(renderedDocument);
            base64 = Base64.getEncoder().encodeToString(bytes);
        } catch (IOException e) {
            throw new PDFGenerationException("An error occurred while processing the PDF file", e);
        }
        return base64 != null ? base64 : "";
    }

    private Path renderDocument(LoggedInInfo loggedInInfo, HttpServletRequest request, HttpServletResponse response, DocumentType documentType, Integer documentId) throws PDFGenerationException {
        Path path = null;
        switch (documentType) {
            case DOC:
                path = documentManager.renderDocument(loggedInInfo, String.valueOf(documentId));
                break;
            case LAB:
                path = labManager.renderLab(loggedInInfo, documentId);
                break;
            case EFORM:
                path = eformDataManager.createEformPDF(loggedInInfo, documentId);
                break;
            case HRM:
                path = HRMUtil.renderHRM(loggedInInfo, documentId);
                break;
            case FORM:
                EctFormData.PatientForm patientForm = null;
                path = formsManager.renderForm(request, response, patientForm);
                break;
        }
        return path;
    }

    private void attachEFormPDFs(LoggedInInfo loggedInInfo, List<EFormData> attachedEForms, ArrayList<Object> pdfDocumentList) throws PDFGenerationException {
        for (EFormData eForm : attachedEForms) {
            Path path = renderDocument(loggedInInfo, DocumentType.EFORM, eForm.getId());
            pdfDocumentList.add(path.toString());
        }
    }

    private void attachEDocPDFs(LoggedInInfo loggedInInfo, List<EDoc> attachedEDocs, ArrayList<Object> pdfDocumentList) throws PDFGenerationException {
        for (EDoc eDoc : attachedEDocs) {
            Path path = documentManager.renderDocument(loggedInInfo, eDoc);
            pdfDocumentList.add(path.toString());
        }
    }

    private void attachLabPDFs(LoggedInInfo loggedInInfo, List<LabResultData> attachedLabs, ArrayList<Object> pdfDocumentList) throws PDFGenerationException {
        for (LabResultData lab : attachedLabs) {
            Path path = renderDocument(loggedInInfo, DocumentType.LAB, Integer.parseInt(lab.getSegmentID()));
            pdfDocumentList.add(path.toString());
        }
    }

    private void attachHRMPDFs(LoggedInInfo loggedInInfo, ArrayList<HashMap<String, ? extends Object>> attachedHRMs, ArrayList<Object> pdfDocumentList) throws PDFGenerationException {
        for (HashMap<String, ?> hrm : attachedHRMs) {
            Path path = renderDocument(loggedInInfo, DocumentType.HRM, (Integer) hrm.get("id"));
            pdfDocumentList.add(path.toString());
        }
    }

    private void attachFormPDFs(HttpServletRequest request, HttpServletResponse response, List<EctFormData.PatientForm> attachedForms, ArrayList<Object> pdfDocumentList) throws PDFGenerationException {
        for (EctFormData.PatientForm form : attachedForms) {
            Path path = formsManager.renderForm(request, response, form);
            pdfDocumentList.add(path.toString());
        }
    }

    private String getDisplayLabName(LabResultData labResultData) {
        String label = labResultData.getLabel() != null ? labResultData.getLabel() : "";
        String discipline = labResultData.getDiscipline() != null ? labResultData.getDiscipline() : "";
        String labTitle = !"".equals(label) ? label.substring(0, Math.min(label.length(), 40)) : discipline.substring(0, Math.min(discipline.length(), 40));
        return StringUtils.isNullOrEmpty(labTitle) ? "UNLABELLED" : labTitle;
    }

    public void flattenPDFFormFields(Path pdfPath) throws PDFGenerationException {
        try (PDDocument document = PDDocument.load(pdfPath.toFile())) {
            PDAcroForm acroForm = document.getDocumentCatalog().getAcroForm();
            if (acroForm != null) {
                acroForm.flatten();
            }
            document.save(pdfPath.toString());
        } catch (IOException e) {
            throw new PDFGenerationException("Error while flattening the " + pdfPath.getFileName() + " file. " + e.getMessage(), e);
        }
    }

    @Override
    public boolean validateDocumentsBelongToPatient(LoggedInInfo loggedInInfo, Integer demographicNo, String[] documents) {
        // Use Set to automatically deduplicate IDs — duplicate entries would cause size-based validation to fail incorrectly
        Set<Integer> docIds = new HashSet<>();
        Set<Integer> labIds = new HashSet<>();
        Set<Integer> eformIds = new HashSet<>();
        Set<Integer> hrmIds = new HashSet<>();

        for (String doc : documents) {
            if (doc == null || doc.length() < 2) continue;
            char type = doc.charAt(0);
            try {
                int id = Integer.parseInt(doc.substring(1));
                switch (type) {
                    case 'D': docIds.add(id); break;
                    case 'L': labIds.add(id); break;
                    case 'E': eformIds.add(id); break;
                    case 'H': hrmIds.add(id); break;
                }
            } catch (NumberFormatException e) {
                return false;
            }
        }

        if (!docIds.isEmpty()) {
            List<Integer> found = documentDao.findValidAttachmentDocNos(demographicNo, new ArrayList<>(docIds));
            if (!found.containsAll(docIds)) return false;
        }
        if (!labIds.isEmpty()) {
            List<Integer> found = patientLabRoutingDao.findLabNosForDemographic(demographicNo, new ArrayList<>(labIds));
            if (!found.containsAll(labIds)) return false;
        }
        if (!eformIds.isEmpty()) {
            List<Integer> found = eFormDataDao.findFdidsForDemographic(demographicNo, new ArrayList<>(eformIds));
            if (!found.containsAll(eformIds)) return false;
        }
        if (!hrmIds.isEmpty()) {
            List<Integer> found = HRMUtil.findHRMDocumentIdsForPatient(demographicNo, new ArrayList<>(hrmIds));
            if (!found.containsAll(hrmIds)) return false;
        }

        return true;
    }

    @Override
    public void mergeAttachedIntoSections(LoggedInInfo loggedInInfo, List<EDoc> attachedDocs, List<EFormData> attachedEForms, AttachmentSections sections) {
        if (attachedDocs != null) {
            mergeAttachedDocs(loggedInInfo.getLoggedInProviderNo(), attachedDocs, sections);
        }
        if (attachedEForms != null) {
            mergeAttachedEForms(attachedEForms, sections);
        }
    }

    private void mergeAttachedDocs(String currentProviderNo, List<EDoc> attachedDocs, AttachmentSections sections) {
        for (EDoc attachedDoc : attachedDocs) {
            sections.recordAttachedDocument(attachedDoc.getDocId());
            sections.sectionFor(attachedDoc).addToTopIfAbsent(attachedDoc);
            if (attachedDoc.isPrivateProviderDoc() && !attachedDoc.isOwnedBy(currentProviderNo)) {
                sections.recordForeignPrivateDoc(attachedDoc.getDocId());
            }
        }
    }

    private void mergeAttachedEForms(List<EFormData> attachedEForms, AttachmentSections sections) {
        for (EFormData attachedEForm : attachedEForms) {
            sections.recordAttachedEForm(attachedEForm.getId());
            sections.getEForms().addToTopIfAbsent(attachedEForm);
        }
    }

    @Override
    public List<EDoc> getAttachedDocsForConsult(LoggedInInfo loggedInInfo, String demographicNo, String requestId) {
        if (!consultBelongsTo(requestId, demographicNo)) return Collections.emptyList();
        return EDocUtil.listDocs(loggedInInfo, demographicNo, requestId, EDocUtil.ATTACHED);
    }

    @Override
    public List<EDoc> getAttachedDocsForEForm(LoggedInInfo loggedInInfo, String demographicNo, String fdid) {
        if (!eFormBelongsTo(fdid, demographicNo)) return Collections.emptyList();
        return EDocUtil.listDocsAttachedToEForm(loggedInInfo, demographicNo, fdid, EDocUtil.ATTACHED);
    }

    @Override
    public List<EFormData> getAttachedEFormsForConsult(String demographicNo, String requestId) {
        if (!consultBelongsTo(requestId, demographicNo)) return Collections.emptyList();
        return EFormUtil.listPatientEformsCurrentAttachedToConsult(requestId);
    }

    @Override
    public List<EFormData> getAttachedEFormsForEForm(String demographicNo, String fdid) {
        if (!eFormBelongsTo(fdid, demographicNo)) return Collections.emptyList();
        return EFormUtil.listPatientEformsCurrentAttachedToEForm(fdid);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EDoc> getAttachedDocsForTickler(LoggedInInfo loggedInInfo, String demographicNo, Integer ticklerId) {
        List<String> docIds = getTicklerAttachmentIds(loggedInInfo, demographicNo, ticklerId, DocumentType.DOC);
        List<EDoc> attachedDocs = new ArrayList<>();
        for (String docId : docIds) {
            EDoc doc = loadEDoc(docId);
            // getDoc returns an empty EDoc when the document row no longer exists
            if (doc != null && doc.getDocId() != null) {
                attachedDocs.add(doc);
            }
        }
        return attachedDocs;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EFormData> getAttachedEFormsForTickler(LoggedInInfo loggedInInfo, String demographicNo, Integer ticklerId) {
        List<String> fdids = getTicklerAttachmentIds(loggedInInfo, demographicNo, ticklerId, DocumentType.EFORM);
        Integer demographicId = ConversionUtils.fromIntString(demographicNo);
        List<EFormData> attachedEForms = new ArrayList<>();
        for (String fdid : fdids) {
            int fdidValue = ConversionUtils.fromIntString(fdid);
            EFormData eForm = eFormDataDao.find(fdidValue);
            if (eForm != null && Objects.equals(eForm.getDemographicId(), demographicId)) {
                attachedEForms.add(eForm);
            }
        }
        return attachedEForms;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EctFormData.PatientForm> getAttachedFormsForTickler(LoggedInInfo loggedInInfo, String demographicNo, Integer ticklerId) {
        List<String> formIds = getTicklerAttachmentIds(loggedInInfo, demographicNo, ticklerId, DocumentType.FORM);
        if (formIds.isEmpty()
                || !securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)) {
            return Collections.emptyList();
        }

        Integer demographicId = ConversionUtils.fromIntString(demographicNo);
        // getAllVersions must stay true: the attached version is usually no longer the latest
        List<EctFormData.PatientForm> allVersions = formsManager
                .getEncounterFormsByDemographicNumbers(loggedInInfo, Collections.singletonList(demographicId), true, true)
                .getOrDefault(demographicId, Collections.emptyList());

        Map<String, List<EctFormData.PatientForm>> versionsById = new HashMap<>();
        for (EctFormData.PatientForm form : allVersions) {
            versionsById.computeIfAbsent(form.getFormId(), id -> new ArrayList<>()).add(form);
        }

        List<EctFormData.PatientForm> attachedForms = new ArrayList<>();
        for (String formId : formIds) {
            List<EctFormData.PatientForm> matches = versionsById.get(formId);
            // Skip ids shared by two form types: the stored id alone can't say which one is attached
            if (matches != null && matches.size() == 1) {
                attachedForms.add(matches.get(0));
            }
        }
        return attachedForms;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EctFormData.PatientForm> mergeAttachedForms(List<EctFormData.PatientForm> currentForms,
                                                             List<EctFormData.PatientForm> attachedForms) {
        List<EctFormData.PatientForm> merged = currentForms == null ? new ArrayList<>() : new ArrayList<>(currentForms);
        if (attachedForms == null || attachedForms.isEmpty()) {
            return merged;
        }

        Set<String> listedIds = new HashSet<>();
        for (EctFormData.PatientForm form : merged) {
            listedIds.add(form.getFormId());
        }

        for (EctFormData.PatientForm attachedForm : attachedForms) {
            if (!listedIds.add(attachedForm.getFormId())) {
                continue;
            }
            // Place the attached version after the last listed entry of the same form, so the
            // older version sits beneath the latest one it was superseded by
            int insertAt = merged.size();
            for (int i = merged.size() - 1; i >= 0; i--) {
                if (Objects.equals(merged.get(i).getFormName(), attachedForm.getFormName())) {
                    insertAt = i + 1;
                    break;
                }
            }
            merged.add(insertAt, attachedForm);
        }
        return merged;
    }

    /**
     * Returns the ids of a tickler's attachments of one type, after checking the "_tickler" read
     * privilege and that the tickler belongs to the patient. Empty when either check fails.
     */
    private List<String> getTicklerAttachmentIds(LoggedInInfo loggedInInfo, String demographicNo, Integer ticklerId,
                                                 DocumentType documentType) {
        Integer demographicId = ConversionUtils.fromIntString(demographicNo);
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_tickler", SecurityInfoManager.READ, demographicId)) {
            throw new RuntimeException("missing required sec object (_tickler)");
        }
        if (!ticklerBelongsTo(ticklerId, demographicNo)) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        for (TicklerDocs ticklerDoc : ticklerDocsDao.findByTicklerIdDocType(ticklerId, documentType.getType())) {
            ids.add(String.valueOf(ticklerDoc.getDocumentNo()));
        }
        return ids;
    }

    /**
     * Loads one document as an EDoc. Package-private so unit tests can stub it, since
     * {@link EDocUtil} resolves its DAOs statically.
     *
     * @param docId String the document number
     * @return EDoc the document, with a null doc id when it doesn't exist
     */
    EDoc loadEDoc(String docId) {
        return EDocUtil.getDoc(docId);
    }

    // The tickler attachment queries filter by tickler id only, so without this check a request
    // pairing one patient with another patient's tickler would list its attachments.
    // Package-private for unit tests.
    boolean ticklerBelongsTo(Integer ticklerId, String demographicNo) {
        if (ticklerId == null) return false;
        ca.openosp.openo.commn.model.Tickler tickler = ticklerDao.find(ticklerId);
        return tickler != null && Objects.equals(tickler.getDemographicNo(), ConversionUtils.fromIntString(demographicNo));
    }

    // The attached-item queries filter by consult/eForm id only, so without this check a
    // request pairing one patient with another patient's consult or eForm would list its attachments.
    // Package-private for unit tests.
    boolean consultBelongsTo(String requestId, String demographicNo) {
        if (requestId == null) return false;
        ConsultationRequest consult = consultationRequestDao.find(ConversionUtils.fromIntString(requestId));
        return consult != null && Objects.equals(consult.getDemographicId(), ConversionUtils.fromIntString(demographicNo));
    }

    boolean eFormBelongsTo(String fdid, String demographicNo) {
        if (fdid == null) return false;
        EFormData eForm = eFormDataDao.find(ConversionUtils.fromIntString(fdid));
        return eForm != null && Objects.equals(eForm.getDemographicId(), ConversionUtils.fromIntString(demographicNo));
    }
}
