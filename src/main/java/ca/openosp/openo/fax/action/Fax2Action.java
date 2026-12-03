//CHECKSTYLE:OFF
/**
 * Copyright (c) 2015-2019. The Pharmacists Clinic, Faculty of Pharmaceutical Sciences, University of British Columbia. All Rights Reserved.
 * This software is published under the GPL GNU General Public License.
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 * <p>
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * <p>
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA 02111-1307, USA.
 * <p>
 * This software was written for the
 * The Pharmacists Clinic
 * Faculty of Pharmaceutical Sciences
 * University of British Columbia
 * Vancouver, British Columbia, Canada
 */

package ca.openosp.openo.fax.action;

import org.apache.struts2.ActionSupport;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.logging.log4j.Logger;
import org.apache.struts2.ServletActionContext;
import ca.openosp.openo.commn.exception.DocumentNotSendableException;
import ca.openosp.openo.commn.model.FaxConfig;
import ca.openosp.openo.commn.model.FaxJob;
import ca.openosp.openo.commn.model.FaxJob.STATUS;
import ca.openosp.openo.documentManager.DocumentAttachmentManager;
import ca.openosp.openo.fax.dto.FaxJobParams;
import ca.openosp.openo.fax.core.FaxRecipient;
import ca.openosp.openo.managers.DocumentManager;
import ca.openosp.openo.managers.FaxManager;
import ca.openosp.openo.managers.FaxManager.TransactionType;
import ca.openosp.openo.managers.FaxNoteManager;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.MiscUtils;
import ca.openosp.openo.utility.PDFGenerationException;
import ca.openosp.openo.utility.SpringUtils;
import ca.openosp.openo.form.JSONUtil;
import ca.openosp.openo.managers.SecurityInfoManager;
import org.owasp.encoder.Encode;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.io.FilenameUtils;

public class Fax2Action extends ActionSupport {
    HttpServletRequest request = ServletActionContext.getRequest();
    HttpServletResponse response = ServletActionContext.getResponse();

    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final Logger logger = MiscUtils.getLogger();
    // Start of every reason a document can't be faxed
    private static final String DOCUMENT_NOT_FAXED = "This document cannot be faxed.\n\n";
    private final FaxManager faxManager = SpringUtils.getBean(FaxManager.class);
    private final DocumentManager documentManager = SpringUtils.getBean(DocumentManager.class);
    private final DocumentAttachmentManager documentAttachmentManager = SpringUtils.getBean(DocumentAttachmentManager.class);
    private final FaxNoteManager faxNoteManager = SpringUtils.getBean(FaxNoteManager.class);
    private final SecurityInfoManager securityInfoManager = SpringUtils.getBean(SecurityInfoManager.class);


    public String execute() {
        String method = request.getParameter("method");
        if ("queue".equals(method)) {
            return queue();
        } else if ("prepareFax".equals(method)) {
            return prepareFax();
        } else if ("reopenFax".equals(method)) {
            return reopenFax();
        } else if ("getPreview".equals(method)) {
            getPreview();
            return null;
        } else if ("getPageCount".equals(method)) {
            getPageCount();
            return null;
        }
        return cancel();
    }

    @SuppressWarnings("unused")
    public String cancel() {
        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        String faxForward = transactionType;

        faxManager.flush(loggedInInfo, faxFilePath);




        if (TransactionType.CONSULTATION.name().equalsIgnoreCase(transactionType)) {
            try {
                response.sendRedirect(request.getContextPath() + "/oscarEncounter/ViewRequest.do?de=" + demographicNo + "&requestId=" + transactionId);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            return NONE;
        } else if (TransactionType.EFORM.name().equalsIgnoreCase(transactionType)) {
            try {
                response.sendRedirect(request.getContextPath() + "/eform/efmshowform_data.jsp?fdid=" + transactionId + "&parentAjaxId=eforms");
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            return NONE;
        }

        // DOCUMENT maps to close.html: a document fax opens in its own popup
        return faxForward;
    }

    /**
     * Validates all input parameters for security before processing the fax request.
     * Implements comprehensive input validation to prevent security vulnerabilities including:
     * - Path traversal attacks
     * - SQL injection
     * - Invalid patient access
     * - Malformed fax numbers
     *
     * @param loggedInInfo the logged-in user information
     * @throws SecurityException if validation fails or user lacks required privileges
     */
    private void validateFaxInputs(LoggedInInfo loggedInInfo) {
        // Validate fax privilege
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_fax", "w", null)) {
            throw new SecurityException("User lacks required fax privileges");
        }

        // Validate demographic number and access
        if (demographicNo != null) {
            if (demographicNo < 0) {
                throw new SecurityException("Invalid demographic number: must be non-negative");
            }
            // Verify user has access to this patient's record
            if (!securityInfoManager.isAllowedAccessToPatientRecord(loggedInInfo, demographicNo)) {
                logger.warn("Unauthorized access attempt to demographic " + demographicNo + " by provider " + loggedInInfo.getLoggedInProviderNo());
                throw new SecurityException("Unauthorized access to patient record");
            }
        }

        // Validate fax file path to prevent path traversal attacks
        faxManager.validateFilePath(faxFilePath);

        // Validate recipient fax number format (required)
        if (recipientFaxNumber == null || recipientFaxNumber.trim().isEmpty()) {
            addActionError("Recipient fax number is required");
            throw new SecurityException("Recipient fax number is required");
        }
        faxManager.validateFaxNumber(recipientFaxNumber, "recipient fax number");

        // Validate sender fax number format (optional)
        faxManager.validateFaxNumber(senderFaxNumber, "sender fax number");

        // Sanitize recipient name to prevent injection attacks
        if (recipient != null && !recipient.trim().isEmpty()) {
            // Check for potential injection patterns
            if (recipient.contains("<script") || recipient.contains("javascript:") || recipient.contains("onerror=")) {
                logger.error("Potential XSS attempt in recipient name: " + recipient);
                throw new SecurityException("Invalid characters in recipient name");
            }
        }

        // Validate copyToRecipients array if present
        // Note: copyToRecipients contains JSON strings like: "name":"Test","fax":"1234567890"
        if (copyToRecipients != null && copyToRecipients.length > 0) {
            for (int i = 0; i < copyToRecipients.length; i++) {
                String copyRecipient = copyToRecipients[i];
                if (copyRecipient != null && !copyRecipient.trim().isEmpty()) {
                    // Parse JSON to extract fax number for validation
                    try {
                        String jsonString = "{" + copyRecipient + "}";
                        ObjectNode json = (ObjectNode) objectMapper.readTree(jsonString);
                        String faxNumber = json.has("fax") ? json.get("fax").asText() : null;
                        if (faxNumber != null && !faxNumber.trim().isEmpty()) {
                            faxManager.validateFaxNumber(faxNumber, "copy-to recipient fax number [" + i + "]");
                        }
                    } catch (Exception e) {
                        logger.error("Failed to parse copy-to recipient JSON at index " + i + ": " + copyRecipient, e);
                        throw new SecurityException("Invalid copy-to recipient format at index " + i);
                    }
                }
            }
        }
    }

    /**
     * Set up fax parameters for this fax to be sent with the next timed
     * batch process.
     * This action assumes that the fax has already been produced and reviewed
     * by the user. A document is checked again with the rule the window was
     * opened with, since it may have been deleted or moved to another
     * patient's chart since.
     *
     * @return String "preview" for the fax result page; "popupError" when the document can no longer be sent
     * @throws SecurityException if the user may not fax, open the patient's record or read the document
     */
    @SuppressWarnings("unused")
    public String queue() {

        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);

        // Validate all inputs before processing
        validateFaxInputs(loggedInInfo);

        TransactionType transactionType = TransactionType.valueOf(getTransactionType().toUpperCase());

        if (transactionType == TransactionType.DOCUMENT) {
            try {
                documentManager.checkSendable(loggedInInfo, documentManager.getDocument(loggedInInfo, transactionId), demographicNo);
            } catch (DocumentNotSendableException e) {
                // The window closes, so its pages go as on Cancel
                faxManager.flush(loggedInInfo, faxFilePath);
                request.setAttribute("errorMessage", DOCUMENT_NOT_FAXED + e.getMessage());
                return "popupError";
            }
        }

        // Sanitize text inputs to prevent injection attacks
        String sanitizedRecipient = recipient != null ? Encode.forHtml(recipient) : null;
        String sanitizedComments = comments != null ? Encode.forHtml(comments) : null;

        // Build fax job parameters using builder pattern
        FaxJobParams params = FaxJobParams.builder()
                .faxFilePath(faxFilePath)
                .recipient(sanitizedRecipient)
                .recipientFaxNumber(recipientFaxNumber)
                .senderFaxNumber(senderFaxNumber)
                .demographicNo(demographicNo)
                .comments(sanitizedComments)
                .coverpage(coverpage)
                .copyToRecipients(copyToRecipients)
                .build();

        List<FaxJob> faxJobList = faxManager.createAndSaveFaxJob(loggedInInfo, params.toMap());

        boolean success = true;
        for (FaxJob faxJob : faxJobList) {
            faxManager.logFaxJob(loggedInInfo, faxJob, transactionType, transactionId);

            /*
             * only one error will derail the entire fax job.
             */
            if (STATUS.ERROR.equals(faxJob.getStatus())) {
                success = false;
            }
        }

        if (FaxNoteManager.isFaxNoteWanted(faxJobList, patientChartOption)) {
            boolean charted = addFaxNote(loggedInInfo, transactionType, faxJobList);
            // The note leaves out the faxes that failed, so the result page says it lists only the queued ones
            if (charted && !success) {
                request.setAttribute("faxNoteListsQueuedOnly", true);
            }
        }

        request.setAttribute("faxSuccessful", success);
        request.setAttribute("faxJobList", faxJobList);

        return "preview";
    }

    // The fax is already queued, so a failed chart note must not look like a failed fax; the result page warns of it.
    // Returns whether the note was added.
    private boolean addFaxNote(LoggedInInfo loggedInInfo, TransactionType transactionType, List<FaxJob> faxJobList) {
        try {
            faxNoteManager.addFaxNote(loggedInInfo, transactionType, transactionId, demographicNo, faxJobList,
                    Boolean.parseBoolean(coverpage), comments, internalComment);
            return true;
        } catch (RuntimeException e) {
            logger.error(transactionType + " " + transactionId + " was queued for faxing, but adding its chart note failed", e);
            request.setAttribute("faxNoteFailed", true);
            return false;
        }
    }


    /**
     * Get a preview image of the entire fax document.
     */
    @SuppressWarnings("unused")
    public void getPreview() {

        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        String faxFilePath = request.getParameter("faxFilePath");
        String pageNumber = request.getParameter("pageNumber");
        String showAs = request.getParameter("showAs");
        Path outfile = null;
        int page = 1;
        String jobId = request.getParameter("jobId");
        if (jobId != null && !jobId.isEmpty() && !jobId.matches("^[0-9]+$")) {
            try {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid jobId");
            } catch (IOException e) {
                logger.error("Unable to send error response for invalid jobId", e);
            }
            return;
        }
        FaxJob faxJob = null;

        if (jobId != null && !jobId.isEmpty()) {
            faxJob = faxManager.getFaxJob(loggedInInfo, Integer.parseInt(jobId));
        }

        if (faxJob != null) {
            faxFilePath = faxJob.getFile_name();
        }

        if (pageNumber != null && !pageNumber.isEmpty()) {
            page = Integer.parseInt(pageNumber);
        }

        /*
         * Displaying the entire PDF using the default browser's view before faxing an EForm (in CoverPage.jsp),
         * and when viewing it in the fax records (Manage Faxes), it is shown as images.
         */
        if (faxFilePath != null && !faxFilePath.isEmpty()) {
            if (showAs != null && showAs.equals("image")) {
                // The faxManager.getFaxPreviewImage method already handles path validation
                outfile = faxManager.getFaxPreviewImage(loggedInInfo, faxFilePath, page);
                if (outfile != null && outfile.getFileName() != null) {
                    response.setContentType("image/png");
                    String sanitizedFilename = FilenameUtils.getName(outfile.getFileName().toString());
                    // Encode filename to prevent HTTP response splitting by removing any control characters
                    String encodedFilename = URLEncoder.encode(sanitizedFilename, StandardCharsets.UTF_8)
                            .replaceAll("\\+", "%20"); // Replace + with %20 for spaces in filenames
                    response.setHeader("Content-Disposition", "attachment; filename=\"" + encodedFilename + "\"");
                }
            } else {
                // Validate and resolve the PDF path using FaxManager
                try {
                    outfile = faxManager.resolveAndValidateFilePath(faxFilePath);
                    response.setContentType("application/pdf");
                } catch (SecurityException e) {
                    logger.error("Security validation failed for file path: " + faxFilePath, e);
                    try {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied");
                    } catch (IOException ex) {
                        logger.error("Error sending error response", ex);
                    }
                    return;
                } catch (IOException e) {
                    logger.error("File not found or error processing file path: " + faxFilePath, e);
                    try {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND, "File not found");
                    } catch (IOException ex) {
                        logger.error("Error sending error response", ex);
                    }
                    return;
                }
            }
        }

        if (outfile != null) {
            try (InputStream inputStream = Files.newInputStream(outfile);
                 BufferedInputStream bfis = new BufferedInputStream(inputStream);
                 ServletOutputStream outs = response.getOutputStream()) {

                int data;
                while ((data = bfis.read()) != -1) {
                    outs.write(data);
                }
                outs.flush();
            } catch (IOException e) {
                logger.error("Error reading or writing file", e);
            }
        }
    }

    /**
     * Prepare a PDF of the given parameters an then return a path to
     * the for the user to review and add a cover page before sending final.
     */
    @SuppressWarnings("unused")
    public String prepareFax() {
        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        // Fax recipient info carried forward from the page that opened the window
        return showFaxWindow(loggedInInfo, faxManager.getFaxGatewayAccounts(loggedInInfo),
                TransactionType.valueOf(getTransactionType().toUpperCase()), transactionId, demographicNo,
                recipient, recipientFaxNumber, letterheadFax);
    }

    // Builds the eForm's or document's pages and shows them in the fax window, addressed as given
    private String showFaxWindow(LoggedInInfo loggedInInfo, List<FaxConfig> accounts, TransactionType transactionType,
                                 Integer transactionId, Integer demographicNo, String recipientName,
                                 String recipientFaxNumber, String letterheadFax) {
        String actionForward = ERROR;
        Path pdfPath = null;

        /*
         * No fax accounts - No Fax.
         * This document is saved in a temporary directory as a PDF.
         */
        if (!accounts.isEmpty()) {
            if (transactionType.equals(TransactionType.EFORM)) {
                request.setAttribute("fdid", String.valueOf(transactionId));
                request.setAttribute("demographicId", String.valueOf(demographicNo));

                try {
                    pdfPath = documentAttachmentManager.renderEFormWithAttachments(request, response);
                } catch (PDFGenerationException e) {
                    logger.error(e.getMessage(), e);
                    String errorMessage = "This eForm (and attachments, if applicable) cannot be faxed. \\n\\n" + e.getMessage();
                    request.setAttribute("errorMessage", errorMessage);
                    return "eFormError";
                }
            } else if (transactionType.equals(TransactionType.DOCUMENT)) {
                try {
                    pdfPath = faxManager.renderDocument(loggedInInfo, transactionId, demographicNo);
                } catch (PDFGenerationException e) {
                    // The message can hold the document description, so log only the cause
                    logger.warn("Document " + transactionId + " could not be faxed", e.getCause());
                    request.setAttribute("errorMessage", DOCUMENT_NOT_FAXED + e.getMessage());
                    return "popupError";
                }
            }
        } else {
            request.setAttribute("message", "No active fax accounts found.");
        }

        if (pdfPath != null) {
            List<Path> documents = new ArrayList<>();
            documents.add(pdfPath);
            request.setAttribute("accounts", accounts);
            request.setAttribute("demographicNo", demographicNo);
            request.setAttribute("documents", documents);
            request.setAttribute("transactionType", transactionType.name());
            request.setAttribute("transactionId", transactionId);
            request.setAttribute("faxFilePath", pdfPath);
            request.setAttribute("letterheadFax", letterheadFax);
            request.setAttribute("professionalSpecialistName", recipientName);
            request.setAttribute("fax", recipientFaxNumber);
            actionForward = "preview";
        }

        return actionForward;
    }

    /**
     * Reopens the OSCAR Fax window from a Fax Note's View in the chart, as the Email Note's View reopens the email:
     * the same consultation request, eForm or document, fax account, recipient and copies, ready to send again. The
     * pages are built from the item as it is now, with its saved attachments, as when it was first faxed. The cover
     * page, its comments and the chart options start as on a new fax (the comments with the clinic's
     * DEFAULT_FAX_COVERPAGE_COMMENT, if set), since only the note's text keeps what was sent. Sending charts a new
     * Fax Note.
     *
     * @return String "preview" for the fax window; "popupError" when the fax can no longer be reopened or a document's
     *         pages can't be built; "eFormError" when an eForm's can't; "error" when no fax account is active
     * @throws SecurityException if the user may not use the fax window, open the patient's record or read what was faxed
     * @since 2026-11-30
     */
    @SuppressWarnings("unused")
    public String reopenFax() {
        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);

        FaxNoteManager.SentFax sentFax;
        try {
            sentFax = faxNoteManager.getSentFax(loggedInInfo, Long.parseLong(request.getParameter("noteId")));
        } catch (IllegalArgumentException | IllegalStateException e) {
            // Not a Fax Note, or what was faxed has since been deleted or moved; the details are for the log only
            logger.warn("A Fax Note's fax could not be reopened", e);
            request.setAttribute("errorMessage",
                    "This fax can't be reopened. What was faxed may have been deleted or moved to another patient's chart.");
            return "popupError";
        }

        List<FaxConfig> accounts = faxManager.getFaxGatewayAccounts(loggedInInfo);
        // Select the fax account it went from, if it is still active
        String faxAccount = accounts.stream()
                .filter(account -> account.getFaxNumber().equals(sentFax.senderFaxNumber()))
                .map(account -> String.valueOf(account.getId()))
                .findFirst()
                .orElse(null);
        FaxRecipient recipient = sentFax.recipient();

        if (sentFax.transactionType() != TransactionType.CONSULTATION) {
            request.setAttribute("faxAccount", faxAccount);
            request.setAttribute("copyToRecipients", sentFax.copyToRecipients());
            return showFaxWindow(loggedInInfo, accounts, sentFax.transactionType(), sentFax.transactionId(),
                    sentFax.demographicNo(), recipient.getName(), recipient.getFax(), sentFax.senderFaxNumber());
        }

        // A consultation's pages are built at Send, as from its "Submit and Fax"
        if (accounts.isEmpty()) {
            request.setAttribute("message", "No active fax accounts found.");
            return ERROR;
        }
        ConsultationFaxWindow.prepare(request, loggedInInfo, String.valueOf(sentFax.transactionId()),
                String.valueOf(sentFax.demographicNo()), accounts, faxAccount, sentFax.senderFaxNumber(),
                sentFax.copyToRecipients());
        request.setAttribute("professionalSpecialistName", recipient.getName());
        request.setAttribute("fax", recipient.getFax());
        return "preview";
    }

    /**
     * Get the actual number of pages in this PDF document.
     */
    @SuppressWarnings("unused")
    public void getPageCount() {

        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        String jobId = request.getParameter("jobId");
        int pageCount = 0;

        if (jobId != null && !jobId.isEmpty()) {
            pageCount = faxManager.getPageCount(loggedInInfo, Integer.parseInt(jobId));
        }

        ObjectNode jsonObject = objectMapper.createObjectNode();
        jsonObject.put("jobId", jobId);
        jsonObject.put("pageCount", pageCount);

        JSONUtil.jsonResponse(response, jsonObject);
    }

    private String faxFilePath;
    private Integer transactionId;
    private Integer demographicNo;
    private String transactionType;
    private String recipient;
    private String recipientFaxNumber;
    private String letterheadFax;
    private String senderFaxNumber;
    private String comments;
    private String coverpage;
    private String[] copyToRecipients;
    private String patientChartOption;
    private String internalComment;

    public String getFaxFilePath() {
        return faxFilePath;
    }

    public void setFaxFilePath(String faxFilePath) {
        this.faxFilePath = faxFilePath;
    }

    public Integer getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(Integer transactionId) {
        this.transactionId = transactionId;
    }

    public Integer getDemographicNo() {
        return demographicNo;
    }

    public void setDemographicNo(Integer demographicNo) {
        this.demographicNo = demographicNo;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(String transactionType) {
        this.transactionType = transactionType;
    }

    public String getRecipient() {
        return recipient;
    }

    public void setRecipient(String recipient) {
        this.recipient = recipient;
    }

    public String getRecipientFaxNumber() {
        return recipientFaxNumber;
    }

    public void setRecipientFaxNumber(String recipientFaxNumber) {
        this.recipientFaxNumber = recipientFaxNumber;
    }

    public String getLetterheadFax() {
        return letterheadFax;
    }

    public void setLetterheadFax(String letterheadFax) {
        this.letterheadFax = letterheadFax;
    }

    public String getSenderFaxNumber() {
        return senderFaxNumber;
    }

    public void setSenderFaxNumber(String senderFaxNumber) {
        this.senderFaxNumber = senderFaxNumber;
    }

    public String getComments() {
        return comments;
    }

    public void setComments(String comments) {
        this.comments = comments;
    }

    public String getCoverpage() {
        return coverpage;
    }

    public void setCoverpage(String coverpage) {
        this.coverpage = coverpage;
    }

    public String[] getCopyToRecipients() {
        return copyToRecipients;
    }

    public void setCopyToRecipients(String[] copyToRecipients) {
        this.copyToRecipients = copyToRecipients;
    }

    /**
     * Gets the chart option the fax window posted, with the email window's values.
     *
     * @return String "doNotAddAsNote" to leave the chart alone, "addFullNote" to add the Fax Note, or null when none was
     *         posted, which also adds it
     * @since 2026-11-26
     */
    public String getPatientChartOption() {
        return patientChartOption;
    }

    /**
     * Sets the chart option the fax window posts, with the email window's values.
     *
     * @param patientChartOption String "doNotAddAsNote" to leave the chart alone, otherwise "addFullNote"
     */
    public void setPatientChartOption(String patientChartOption) {
        this.patientChartOption = patientChartOption;
    }

    /**
     * Gets the internal comment the fax window adds to its chart note; it isn't faxed.
     *
     * @return String the comment, or null or blank when there is none
     * @since 2026-11-26
     */
    public String getInternalComment() {
        return internalComment;
    }

    /**
     * Sets the internal comment the fax window adds to its chart note; it isn't faxed.
     *
     * @param internalComment String the comment, or blank for none
     */
    public void setInternalComment(String internalComment) {
        this.internalComment = internalComment;
    }
}
