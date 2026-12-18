package ca.openosp.openo.form.pdfservlet;

import ca.openosp.openo.commn.dao.PrescriptionDao;
import ca.openosp.openo.commn.model.DigitalSignature;
import ca.openosp.openo.commn.model.Prescription;
import ca.openosp.openo.commn.model.Provider;
import ca.openosp.openo.managers.DigitalSignatureManager;
import ca.openosp.openo.managers.SecurityInfoManager;
import ca.openosp.openo.utility.LoggedInInfo;
import com.itextpdf.text.Image;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link RxPdfSignature}: which signature the Rx PDF puts above the signature line.
 *
 * <p>The contract: the drawing made in the print window wins. Without one, the PDF uses the signature
 * saved with the posted prescription, only when the posted patient, the prescription's patient and the
 * signature's patient are the same and the user may read that patient's prescriptions. A signature
 * that can't be read means no image, never an error.</p>
 *
 * @since 2026-12-17
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RxPdfSignature")
@Tag("unit")
@Tag("fast")
class RxPdfSignatureUnitTest {

    private static final String PROVIDER_NO = "999998";
    private static final Integer SCRIPT_NO = 321;
    private static final Integer PATIENT = 1;
    private static final Integer OTHER_PATIENT = 2;
    private static final Integer SIGNATURE_ID = 144;

    @Mock
    private PrescriptionDao prescriptionDao;
    @Mock
    private DigitalSignatureManager digitalSignatureManager;
    @Mock
    private SecurityInfoManager securityInfoManager;

    private final LoggedInInfo loggedInInfo = new LoggedInInfo();
    private RxPdfSignature rxPdfSignature;
    private File drawing;

    @BeforeEach
    void setUp() {
        Provider provider = new Provider();
        provider.setProviderNo(PROVIDER_NO);
        loggedInInfo.setLoggedInProvider(provider);
        rxPdfSignature = new RxPdfSignature(prescriptionDao, digitalSignatureManager, securityInfoManager);
        drawing = new File(System.getProperty("java.io.tmpdir"), "signature_" + PROVIDER_NO + "1766000000000.jpg");
    }

    @AfterEach
    void removeDrawing() throws IOException {
        Files.deleteIfExists(drawing.toPath());
    }

    @Test
    @DisplayName("should use the drawing made in the window without looking up a saved signature")
    void shouldUseDrawing_whenOneWasMadeInTheWindow() throws IOException {
        Files.write(drawing.toPath(), png(4, 2));

        Image found = rxPdfSignature.find(loggedInInfo, drawing.getPath(), "321", "1");

        assertThat(found).isNotNull();
        assertThat(found.getWidth()).isEqualTo(4f);
        verifyNoInteractions(securityInfoManager, prescriptionDao, digitalSignatureManager);
    }

    @Test
    @DisplayName("should use the prescription's saved signature when nothing was drawn, as on a reprint")
    void shouldUseSavedSignature_whenNothingWasDrawn() throws IOException {
        allowRxRead();
        when(prescriptionDao.find(SCRIPT_NO)).thenReturn(prescription(PATIENT, SIGNATURE_ID));
        when(digitalSignatureManager.getDigitalSignature(SIGNATURE_ID)).thenReturn(signature(PATIENT, png(3, 5)));

        Image found = rxPdfSignature.find(loggedInInfo, "", "321", "1");

        assertThat(found).isNotNull();
        assertThat(found.getWidth()).isEqualTo(3f);
        verify(securityInfoManager).hasPrivilege(loggedInInfo, "_rx", "r", 1);
    }

    @Test
    @DisplayName("should read a saved signature stored with zero padding after the image")
    void shouldUseSavedSignature_whenStoredWithTrailingZeros() throws IOException {
        byte[] png = png(3, 5);
        byte[] padded = new byte[1024 * 256];
        System.arraycopy(png, 0, padded, 0, png.length);
        allowRxRead();
        when(prescriptionDao.find(SCRIPT_NO)).thenReturn(prescription(PATIENT, SIGNATURE_ID));
        when(digitalSignatureManager.getDigitalSignature(SIGNATURE_ID)).thenReturn(signature(PATIENT, padded));

        Image found = rxPdfSignature.find(loggedInInfo, null, "321", "1");

        assertThat(found).isNotNull();
        assertThat(found.getWidth()).isEqualTo(3f);
    }

    @ParameterizedTest
    @MethodSource("unreadableImages")
    @DisplayName("should give no image when the drawing can't be read")
    void shouldReturnNull_whenDrawingCannotBeRead(byte[] unreadable) throws IOException {
        Files.write(drawing.toPath(), unreadable);

        assertThat(rxPdfSignature.find(loggedInInfo, drawing.getPath(), "321", "1")).isNull();
        verifyNoInteractions(prescriptionDao);
    }

    @ParameterizedTest
    @MethodSource("unreadableImages")
    @DisplayName("should give no image when the saved signature can't be read")
    void shouldReturnNull_whenSavedSignatureCannotBeRead(byte[] unreadable) {
        allowRxRead();
        when(prescriptionDao.find(SCRIPT_NO)).thenReturn(prescription(PATIENT, SIGNATURE_ID));
        when(digitalSignatureManager.getDigitalSignature(SIGNATURE_ID)).thenReturn(signature(PATIENT, unreadable));

        assertThat(rxPdfSignature.find(loggedInInfo, null, "321", "1")).isNull();
    }

    /** iText reports the first as an IOException and the second as an ExceptionConverter. */
    static Stream<Named<byte[]>> unreadableImages() throws IOException {
        byte[] badBitDepth = png(3, 5);
        // The PNG header's bit depth byte; PNG allows 1, 2, 4, 8 and 16
        badBitDepth[24] = 3;
        return Stream.of(
                Named.of("bytes that aren't an image", new byte[]{1, 2, 3}),
                Named.of("a PNG whose header has an invalid bit depth", badBitDepth));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "32a", "3 21", "99999999999"})
    @DisplayName("should not look anything up when the prescription number isn't a number")
    void shouldReturnNull_whenScriptIdIsNotANumber(String scriptId) {
        assertThat(rxPdfSignature.find(loggedInInfo, null, scriptId, "1")).isNull();
        verifyNoInteractions(securityInfoManager, prescriptionDao, digitalSignatureManager);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "99999999999"})
    @DisplayName("should not look anything up when the patient number isn't a number")
    void shouldReturnNull_whenDemographicNoIsNotANumber(String demographicNo) {
        assertThat(rxPdfSignature.find(loggedInInfo, null, "321", demographicNo)).isNull();
        verifyNoInteractions(securityInfoManager, prescriptionDao, digitalSignatureManager);
    }

    @Test
    @DisplayName("should not load the prescription when the user may not read the patient's prescriptions")
    void shouldReturnNull_whenUserLacksRxReadPrivilege() {
        when(securityInfoManager.hasPrivilege(loggedInInfo, "_rx", "r", 1)).thenReturn(false);

        assertThat(rxPdfSignature.find(loggedInInfo, null, "321", "1")).isNull();
        verifyNoInteractions(prescriptionDao, digitalSignatureManager);
    }

    @Test
    @DisplayName("should give no image when the prescription doesn't exist")
    void shouldReturnNull_whenPrescriptionNotFound() {
        allowRxRead();
        when(prescriptionDao.find(SCRIPT_NO)).thenReturn(null);

        assertThat(rxPdfSignature.find(loggedInInfo, null, "321", "1")).isNull();
        verifyNoInteractions(digitalSignatureManager);
    }

    @Test
    @DisplayName("should give no image when the prescription was never signed")
    void shouldReturnNull_whenPrescriptionHasNoSignature() {
        allowRxRead();
        when(prescriptionDao.find(SCRIPT_NO)).thenReturn(prescription(PATIENT, null));

        assertThat(rxPdfSignature.find(loggedInInfo, null, "321", "1")).isNull();
        verifyNoInteractions(digitalSignatureManager);
    }

    @Test
    @DisplayName("should not load the signature when the prescription is another patient's")
    void shouldReturnNull_whenPrescriptionBelongsToAnotherPatient() {
        allowRxRead();
        when(prescriptionDao.find(SCRIPT_NO)).thenReturn(prescription(OTHER_PATIENT, SIGNATURE_ID));

        assertThat(rxPdfSignature.find(loggedInInfo, null, "321", "1")).isNull();
        verify(digitalSignatureManager, never()).getDigitalSignature(anyInt());
    }

    @Test
    @DisplayName("should give no image when the linked signature is another patient's")
    void shouldReturnNull_whenSignatureBelongsToAnotherPatient() throws IOException {
        allowRxRead();
        when(prescriptionDao.find(SCRIPT_NO)).thenReturn(prescription(PATIENT, SIGNATURE_ID));
        when(digitalSignatureManager.getDigitalSignature(SIGNATURE_ID)).thenReturn(signature(OTHER_PATIENT, png(3, 5)));

        assertThat(rxPdfSignature.find(loggedInInfo, null, "321", "1")).isNull();
    }

    @Test
    @DisplayName("should give no image when the linked signature is gone")
    void shouldReturnNull_whenSignatureNotFound() {
        allowRxRead();
        when(prescriptionDao.find(SCRIPT_NO)).thenReturn(prescription(PATIENT, SIGNATURE_ID));
        when(digitalSignatureManager.getDigitalSignature(SIGNATURE_ID)).thenReturn(null);

        assertThat(rxPdfSignature.find(loggedInInfo, null, "321", "1")).isNull();
    }

    private void allowRxRead() {
        when(securityInfoManager.hasPrivilege(loggedInInfo, "_rx", "r", 1)).thenReturn(true);
    }

    private static Prescription prescription(Integer patient, Integer signatureId) {
        Prescription prescription = new Prescription();
        prescription.setDemographicId(patient);
        prescription.setDigitalSignatureId(signatureId);
        return prescription;
    }

    private static DigitalSignature signature(Integer patient, byte[] image) {
        DigitalSignature signature = new DigitalSignature();
        signature.setDemographicId(patient);
        signature.setSignatureImage(image);
        return signature;
    }

    /** A blank PNG, as the signature pad saves. */
    private static byte[] png(int width, int height) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB), "png", out);
        return out.toByteArray();
    }
}
