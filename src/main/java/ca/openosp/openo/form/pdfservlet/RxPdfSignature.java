package ca.openosp.openo.form.pdfservlet;

import ca.openosp.openo.commn.dao.PrescriptionDao;
import ca.openosp.openo.commn.model.DigitalSignature;
import ca.openosp.openo.commn.model.Prescription;
import ca.openosp.openo.managers.DigitalSignatureManager;
import ca.openosp.openo.managers.SecurityInfoManager;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.MiscUtils;
import com.itextpdf.text.BadElementException;
import com.itextpdf.text.ExceptionConverter;
import com.itextpdf.text.Image;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;

/**
 * Finds the signature the Rx PDF puts above the signature line: the one drawn in the print window, else
 * the one saved with the prescription. The window shows the saved one on a reprint, so a fax or PDF
 * from a reprint carries the same signature as the window.
 *
 * <p>The saved signature is looked up from the prescription itself; the page never names it.</p>
 *
 * @since 2026-12-17
 */
final class RxPdfSignature {

    private static final Logger logger = MiscUtils.getLogger();

    private final PrescriptionDao prescriptionDao;
    private final DigitalSignatureManager digitalSignatureManager;
    private final SecurityInfoManager securityInfoManager;

    /**
     * @param prescriptionDao PrescriptionDao loads the prescription
     * @param digitalSignatureManager DigitalSignatureManager loads and decrypts the saved signature
     * @param securityInfoManager SecurityInfoManager checks the user may see the patient's prescriptions
     */
    RxPdfSignature(PrescriptionDao prescriptionDao, DigitalSignatureManager digitalSignatureManager,
                   SecurityInfoManager securityInfoManager) {
        this.prescriptionDao = prescriptionDao;
        this.digitalSignatureManager = digitalSignatureManager;
        this.securityInfoManager = securityInfoManager;
    }

    /**
     * Finds the signature for a prescription's PDF from what the print window posted.
     *
     * @param loggedInInfo LoggedInInfo the logged-in user
     * @param imgFile String the path of the drawing made in the window, or null or empty when none was
     * @param scriptId String the prescription's number
     * @param demographicNo String the patient's number
     * @return Image the signature, or null when there is none or it can't be read. A saved signature is
     *         only used when the prescription is this patient's and the user may see their prescriptions.
     */
    Image find(LoggedInInfo loggedInInfo, String imgFile, String scriptId, String demographicNo) {
        try {
            File drawn = DrawnSignatureFile.find(imgFile, loggedInInfo.getLoggedInProviderNo());
            if (drawn != null) {
                return Image.getInstance(drawn.getPath());
            }
            byte[] saved = savedSignature(loggedInInfo, scriptId, demographicNo);
            return saved == null ? null : Image.getInstance(saved);
        } catch (BadElementException | IOException | ExceptionConverter e) {
            // iText wraps some decoding errors, such as an unsupported PNG bit depth, in ExceptionConverter.
            // The PDF still prints without the image, signature line and footer included.
            logger.error("The prescription's signature image couldn't be read", e);
            return null;
        }
    }

    /**
     * Finds the signature drawn in an earlier print window for this prescription. Saving a drawing links
     * it to the prescription ({@code prescription.digital_signature_id}). On a reprint the window shows
     * that signature and hides the drawing box, so nothing is drawn and the window posts no drawing.
     *
     * @param loggedInInfo LoggedInInfo the logged-in user
     * @param scriptId String the prescription's number
     * @param demographicNo String the patient's number
     * @return byte[] the saved image, or null when the prescription has none, the prescription or its
     *         signature isn't this patient's, or the user may not read the patient's prescriptions
     */
    private byte[] savedSignature(LoggedInInfo loggedInInfo, String scriptId, String demographicNo) {
        Integer scriptNo = toId(scriptId);
        Integer patient = toId(demographicNo);
        if (scriptNo == null || patient == null
                || !securityInfoManager.hasPrivilege(loggedInInfo, "_rx", "r", patient)) {
            return null;
        }
        Prescription prescription = prescriptionDao.find(scriptNo);
        if (prescription == null || prescription.getDigitalSignatureId() == null
                || !patient.equals(prescription.getDemographicId())) {
            return null;
        }
        DigitalSignature signature = digitalSignatureManager.getDigitalSignature(prescription.getDigitalSignatureId());
        if (signature == null || !patient.equals(signature.getDemographicId())) {
            return null;
        }
        return signature.getSignatureImage();
    }

    private static Integer toId(String value) {
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }
}
