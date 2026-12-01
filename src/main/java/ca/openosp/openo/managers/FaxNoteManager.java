package ca.openosp.openo.managers;

import java.util.List;

import ca.openosp.openo.commn.model.EmailLog;
import ca.openosp.openo.commn.model.FaxJob;
import ca.openosp.openo.fax.core.FaxRecipient;
import ca.openosp.openo.managers.FaxManager.TransactionType;
import ca.openosp.openo.utility.LoggedInInfo;

/**
 * The Fax Note: the chart note the OSCAR Fax window adds when it queues a fax, the fax counterpart of the Email Note.
 * This manager writes the note and reads the fax it records back for the note's View.
 *
 * @since 2026-11-30
 */
public interface FaxNoteManager {

    /**
     * Adds a Fax Note to the patient's chart recording that a fax was queued from the OSCAR Fax window. Laid out like
     * the Email Note, it names what was faxed (a consultation request, an eForm or a document) and the cover page
     * comments, lists the attachments that went with it, then the technical information (the fax account it went
     * from, the recipient and copies, the cover page, when it was queued and the Fax ID of each recipient's fax) and
     * an internal comment.
     *
     * <p>The note is linked to each fax job, the recipient's first, which makes it a Fax Note: labelled, coloured and
     * read-only in the chart, with a View that reopens the fax window. The note and its links are saved together. It
     * isn't linked to what was faxed, since OpenO reads the newest note linked to a document as the document's
     * annotation.</p>
     *
     * @param loggedInInfo LoggedInInfo the current user's session information
     * @param transactionType TransactionType what was faxed: CONSULTATION, EFORM or DOCUMENT
     * @param transactionId int the consultation request, eForm data or document number
     * @param demographicNo int the patient whose chart gets the note
     * @param faxJobs List&lt;FaxJob&gt; the queued fax jobs, the recipient first and then each copy
     * @param coverPage boolean whether a cover page was added
     * @param coverPageComments String the cover page comments, which went to the recipients; ignored without a cover page
     * @param internalComment String a comment for the chart only, or null or blank for none
     * @throws RuntimeException if the user may not use the fax window or read the eForm or document
     * @throws SecurityException if the user may not open the patient's record
     * @throws IllegalStateException if what was faxed no longer exists or isn't filed to this patient, since the
     *                               window posts both numbers back and a document can be re-linked while it is open
     * @throws IllegalArgumentException for a FORM or RX transaction, which the fax window doesn't send
     * @since 2026-11-26
     */
    void addFaxNote(LoggedInInfo loggedInInfo, TransactionType transactionType, int transactionId, int demographicNo,
                    List<FaxJob> faxJobs, boolean coverPage, String coverPageComments, String internalComment);

    /**
     * Reads back the fax a Fax Note records, so its View can reopen the OSCAR Fax window with the same item, fax
     * account, recipient and copies. The cover page and comments aren't kept anywhere but the note's text, so the
     * window starts without them.
     *
     * @param loggedInInfo LoggedInInfo the current user's session information
     * @param noteId long the Fax Note's id
     * @return SentFax what was faxed, for which patient, from which fax account and to whom
     * @throws SecurityException if the user may not use the fax window, open the patient's record or read what was faxed
     * @throws IllegalArgumentException if the note doesn't exist or isn't a Fax Note
     * @throws IllegalStateException if what was faxed no longer exists or isn't filed to the note's patient
     * @since 2026-11-30
     */
    SentFax getSentFax(LoggedInInfo loggedInInfo, long noteId);

    /**
     * Whether the OSCAR Fax window adds its Fax Note after Send: only when every fax was queued, and unless staff
     * chose "Do not add to patient chart", as the email window does.
     *
     * @param faxJobs List&lt;FaxJob&gt; the fax jobs the window queued, the recipient first and then each copy
     * @param patientChartOption String the chart option the window posted, with the email window's values
     *                           ("doNotAddAsNote" or "addFullNote"); null charts, as the window's default does
     * @return boolean true to add the Fax Note
     * @since 2026-11-26
     */
    static boolean isFaxNoteWanted(List<FaxJob> faxJobs, String patientChartOption) {
        return !faxJobs.isEmpty()
                && faxJobs.stream().noneMatch(faxJob -> FaxJob.STATUS.ERROR.equals(faxJob.getStatus()))
                && !EmailLog.ChartDisplayOption.WITHOUT_NOTE.getValue().equals(patientChartOption);
    }

    /**
     * The fax a Fax Note records, as {@link #getSentFax(LoggedInInfo, long)} reads it back.
     *
     * @param transactionType TransactionType what was faxed: CONSULTATION, EFORM or DOCUMENT
     * @param transactionId int the consultation request, eForm data or document number
     * @param demographicNo int the patient it was faxed for
     * @param senderFaxNumber String the fax number of the clinic fax account it went from
     * @param recipient FaxRecipient the recipient, with the name as typed
     * @param copyToRecipients List&lt;FaxRecipient&gt; each copy, in the order they were sent
     * @since 2026-11-30
     */
    record SentFax(TransactionType transactionType, int transactionId, int demographicNo, String senderFaxNumber,
                   FaxRecipient recipient, List<FaxRecipient> copyToRecipients) {
    }
}
