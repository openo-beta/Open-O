package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.PMmodule.dao.ProviderDao;
import ca.openosp.openo.casemgmt.print.OscarChartPrinter;
import ca.openosp.openo.commn.dao.DemographicCustDao;
import ca.openosp.openo.commn.dao.DemographicDao;
import ca.openosp.openo.commn.dao.DemographicExtDao;
import ca.openosp.openo.commn.dao.OscarAppointmentDao;
import ca.openosp.openo.commn.dao.PreventionDao;
import ca.openosp.openo.commn.model.Demographic;
import ca.openosp.openo.commn.model.Measurement;
import ca.openosp.openo.commn.model.MeasurementType;
import ca.openosp.openo.managers.SecurityInfoManager;
import ca.openosp.openo.managers.TicklerManager;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.SpringUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests how the PDF export reads the care elements (measurements) of a patient and prints them in the chart.
 *
 * @since 2026-12-08
 */
@DisplayName("PDF export of care elements")
@Tag("unit")
@Tag("fast")
class DemographicExportCareElementsUnitTest extends DemographicExportActionUnitTestBase {

    private final LoggedInInfo loggedInInfo = mock(LoggedInInfo.class);
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
    private final List<Measurement> measurements = new ArrayList<Measurement>();
    private SecurityInfoManager securityInfoManager;

    @BeforeEach
    void setUpMeasurements() {
        securityInfoManager = SpringUtils.getBean(SecurityInfoManager.class);
        when(securityInfoManager.hasPrivilege(any(), eq("_measurement"), eq(SecurityInfoManager.READ), eq(96))).thenReturn(true);
        when(DemographicExportAction42Action.measurementDao.findByDemographicId(96)).thenReturn(measurements);
        when(DemographicExportAction42Action.measurementTypeDao.findByType(anyString())).thenReturn(Collections.emptyList());
        typeName("BP", "Blood Pressure");
        typeName("WT", "Weight");
        typeName("HYPE", "Hypoglycemic Episodes");
    }

    @AfterEach
    void resetDaos() {
        reset(DemographicExportAction42Action.measurementDao, DemographicExportAction42Action.measurementTypeDao, securityInfoManager);
    }

    private void typeName(String type, String description) {
        MeasurementType measurementType = new MeasurementType();
        measurementType.setType(type);
        measurementType.setTypeDescription(description);
        when(DemographicExportAction42Action.measurementTypeDao.findByType(type)).thenReturn(Arrays.asList(measurementType));
    }

    private Measurement measurement(int id, String type, String value, String instruction, String observed, String comments) throws Exception {
        Measurement measurement = new Measurement();
        ReflectionTestUtils.setField(measurement, "id", id);
        measurement.setType(type);
        measurement.setDataField(value);
        measurement.setMeasuringInstruction(instruction);
        measurement.setDateObserved(observed == null ? null : dateFormat.parse(observed));
        measurement.setComments(comments);
        measurements.add(measurement);
        return measurement;
    }

    @Test
    @DisplayName("should keep only the care elements the XML export writes and sort by name, newest first")
    void shouldKeepCdsCareElementsAndSort_whenPatientHasMeasurements() throws Exception {
        measurement(1, "WT", "65", "in kg", "2025-01-01", "");
        measurement(2, "BP", "120/75", "sitting position", "2024-05-01", "");
        measurement(3, "BP", "130/80", "sitting position", "2026-02-01", "after walk");
        measurement(4, "HGB", "140", "", "2026-03-01", "");
        measurement(5, "HT", "170", "in cm", null, "");
        measurement(6, "WT", "143", "in lbs", "2025-02-01", "");
        measurement(7, "HYPE", "2", "", "2025-03-01", "");
        measurement(8, "HYPE", "two", "", "2025-04-01", "");
        measurement(9, null, "x", "", "2025-05-01", "");

        List<Measurement> careElements = action.careElements(loggedInInfo, 96);

        // HGB and a measurement without a type are not CDS care elements; a weight in lbs and an episode count that is not a number are left out of the XML too
        assertThat(careElements).extracting(Measurement::getId).containsExactly(3, 2, 5, 7, 1);
    }

    @Test
    @DisplayName("should look up a type without a description once and use its code as the name")
    void shouldLookUpTypeOnce_whenTypeHasNoDescription() throws Exception {
        // HT has no description in this test
        measurement(1, "HT", "170", "in cm", "2025-01-01", "");
        measurement(2, "HT", "171", "in cm", "2025-02-01", "");
        measurement(3, "HT", "172", "in cm", "2025-03-01", "");

        Map<String, String> names = action.measurementTypeNames(measurements);

        assertThat(names).containsEntry("HT", "HT");
        verify(DemographicExportAction42Action.measurementTypeDao, times(1)).findByType("HT");
    }

    @Test
    @DisplayName("should not read measurements when the user may not read them")
    void shouldRefuse_whenUserMayNotReadMeasurements() {
        when(securityInfoManager.hasPrivilege(any(), eq("_measurement"), eq(SecurityInfoManager.READ), eq(96))).thenReturn(false);

        assertThatThrownBy(() -> action.careElements(loggedInInfo, 96)).isInstanceOf(SecurityException.class);
        verify(DemographicExportAction42Action.measurementDao, never()).findByDemographicId(any());
    }

    @Test
    @DisplayName("should return no care elements when the patient has no measurements")
    void shouldReturnEmpty_whenNoMeasurements() {
        assertThat(action.careElements(loggedInInfo, 96)).isEmpty();
    }

    @Test
    @DisplayName("should print each care element as a row with its name, value, instructions, date and comments")
    void shouldPrintCareElementRows_whenMeasurementsGiven() throws Exception {
        createAndRegisterMock(ProviderDao.class);
        createAndRegisterMock(DemographicCustDao.class);
        createAndRegisterMock(DemographicDao.class);
        createAndRegisterMock(OscarAppointmentDao.class);
        createAndRegisterMock(PreventionDao.class);
        createAndRegisterMock(DemographicExtDao.class);
        createAndRegisterMock(TicklerManager.class);
        Demographic patient = new Demographic();
        patient.setDemographicNo(96);
        Map<String, String> names = new HashMap<String, String>();
        names.put("BP", "Blood Pressure");
        List<Measurement> rows = Arrays.asList(
                measurement(3, "BP", "130/80", "sitting position", "2026-02-01", "after walk"),
                measurement(5, "ZZZ", "7", "per day", null, null));
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();

        OscarChartPrinter printer = new OscarChartPrinter(patient, pdf);
        printer.printCareElements(rows, names);
        printer.printCareElements(Collections.emptyList(), names);
        printer.finish();

        String text;
        try (PDDocument document = PDDocument.load(pdf.toByteArray())) {
            text = new PDFTextStripper().getText(document);
        }
        // section headings are printed in capitals
        assertThat(text).contains("CARE ELEMENTS", "Care Element", "Value", "Instructions", "Date Observed", "Comments");
        assertThat(text).contains("Blood Pressure (BP)", "130/80", "sitting position", "2026-02-01", "after walk");
        assertThat(text).contains("ZZZ", "per day");
        // the empty list prints no second section
        assertThat(text.split("CARE ELEMENTS", -1)).hasSize(2);
    }
}
