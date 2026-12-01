package ca.openosp.openo.managers;

import ca.openosp.openo.commn.dao.EncounterFormDao;
import ca.openosp.openo.commn.model.EncounterForm;
import ca.openosp.openo.encounter.data.EctFormData;
import ca.openosp.openo.encounter.data.EctFormData.PatientForm;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import ca.openosp.openo.utility.LoggedInInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.GregorianCalendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link FormsManagerImpl#getFormById(LoggedInInfo, Integer, Integer)}: it finds the patient's own
 * PDF-ready encounter form by its id, in any version, with its dates, so the Email Note can say when the form was
 * last edited.
 *
 * @since 2026-12-01
 */
@DisplayName("FormsManagerImpl getFormById")
@Tag("unit")
@Tag("fast")
@Tag("manager")
@Tag("form")
class FormsManagerGetFormByIdUnitTest extends OpenOUnitTestBase {

    private static final Integer DEMOGRAPHIC_NO = 3001;
    private static final String DEMOGRAPHIC = String.valueOf(DEMOGRAPHIC_NO);

    private final EncounterFormDao encounterFormDao = mock(EncounterFormDao.class);
    private final SecurityInfoManager securityInfoManager = mock(SecurityInfoManager.class);
    private final LoggedInInfo loggedInInfo = mock(LoggedInInfo.class);

    private MockedStatic<EctFormData> ectFormData;
    private FormsManagerImpl formsManager;

    @BeforeEach
    void setUp() {
        // EctFormData's static initializer fetches the EncounterFormDao, so register it before mocking the class
        registerMock(EncounterFormDao.class, encounterFormDao);
        ectFormData = mockStatic(EctFormData.class);

        when(securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)).thenReturn(true);
        // Annual is the one PDF-ready form; the Rourke form must never be read
        when(encounterFormDao.findAll()).thenReturn(new ArrayList<>(Arrays.asList(
                encounterForm("Rourke2020", "formRourke2020"), encounterForm("Annual", "formAnnual"))));

        formsManager = new FormsManagerImpl();
        ReflectionTestUtils.setField(formsManager, "encounterFormDao", encounterFormDao);
        ReflectionTestUtils.setField(formsManager, "securityInfoManager", securityInfoManager);
    }

    @AfterEach
    void tearDown() {
        ectFormData.close();
    }

    private static EncounterForm encounterForm(String formName, String formTable) {
        EncounterForm encounterForm = new EncounterForm();
        encounterForm.setFormName(formName);
        encounterForm.setFormTable(formTable);
        return encounterForm;
    }

    private static Date date(int year, int month, int day) {
        return new GregorianCalendar(year, month - 1, day, 17, 44, 10).getTime();
    }

    // The patient's Annual forms as EctFormData reads them from the form table, newest first
    private void annualForms(PatientForm... forms) {
        ectFormData.when(() -> EctFormData.getPatientForms(DEMOGRAPHIC, "formAnnual")).thenReturn(forms);
    }

    @Test
    @DisplayName("should return the patient's form with its name, table and dates")
    void shouldReturnFormWithDates_whenPatientHasThatForm() {
        annualForms(new PatientForm("ignored", 9, DEMOGRAPHIC_NO, date(2024, 5, 1), date(2024, 5, 6)));

        PatientForm form = formsManager.getFormById(loggedInInfo, 9, DEMOGRAPHIC_NO);

        assertThat(form).isNotNull();
        assertThat(form.getFormId()).isEqualTo("9");
        assertThat(form.getFormName()).isEqualTo("Annual");
        assertThat(form.getTable()).isEqualTo("formAnnual");
        assertThat(form.getEdited()).isEqualTo("06-05-2024 17:44:10");
    }

    @Test
    @DisplayName("should find an older version of the form, not only the newest")
    void shouldReturnOlderVersion_whenIdIsNotTheNewest() {
        annualForms(new PatientForm("ignored", 12, DEMOGRAPHIC_NO, date(2025, 1, 1), date(2025, 1, 2)),
                new PatientForm("ignored", 9, DEMOGRAPHIC_NO, date(2024, 5, 1), date(2024, 5, 6)));

        PatientForm form = formsManager.getFormById(loggedInInfo, 9, DEMOGRAPHIC_NO);

        assertThat(form.getFormId()).isEqualTo("9");
        assertThat(form.getEdited()).isEqualTo("06-05-2024 17:44:10");
    }

    @Test
    @DisplayName("should return null when the patient has no PDF-ready form with that id")
    void shouldReturnNull_whenPatientHasNoFormWithThatId() {
        annualForms(new PatientForm("ignored", 12, DEMOGRAPHIC_NO, date(2025, 1, 1), date(2025, 1, 2)));

        assertThat(formsManager.getFormById(loggedInInfo, 9, DEMOGRAPHIC_NO)).isNull();
    }

    @Test
    @DisplayName("should read only the PDF-ready forms' tables")
    void shouldReadOnlyPdfReadyForms_whenLookingUpForm() {
        annualForms();

        formsManager.getFormById(loggedInInfo, 9, DEMOGRAPHIC_NO);

        ectFormData.verify(() -> EctFormData.getPatientForms(anyString(), eq("formRourke2020")), never());
    }

    @Test
    @DisplayName("should refuse a user without the form read right")
    void shouldThrow_whenUserMayNotReadForms() {
        when(securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)).thenReturn(false);

        assertThatThrownBy(() -> formsManager.getFormById(loggedInInfo, 9, DEMOGRAPHIC_NO))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("_form");
        ectFormData.verify(() -> EctFormData.getPatientForms(anyString(), anyString()), never());
    }
}
