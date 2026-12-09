package ca.openosp.openo.demographic.pageUtil;

import ca.openosp.openo.commn.dao.MeasurementDao;
import ca.openosp.openo.commn.dao.MeasurementTypeDao;
import ca.openosp.openo.casemgmt.service.CaseManagementManager;
import ca.openosp.openo.commn.dao.DemographicArchiveDao;
import ca.openosp.openo.commn.dao.DemographicContactDao;
import ca.openosp.openo.commn.dao.DemographicExtDao;
import ca.openosp.openo.commn.dao.Hl7TextInfoDao;
import ca.openosp.openo.commn.dao.Hl7TextMessageDao;
import ca.openosp.openo.commn.dao.PartialDateDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentCommentDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentToDemographicDao;
import ca.openosp.openo.casemgmt.dao.CaseManagementNoteDAO;
import ca.openosp.openo.managers.AllergyManager;
import ca.openosp.openo.managers.ConsultationManager;
import ca.openosp.openo.managers.DemographicManager;
import ca.openosp.openo.managers.LabManager;
import ca.openosp.openo.managers.EformDataManager;
import ca.openosp.openo.managers.FormsManager;
import ca.openosp.openo.managers.ProviderManager2;
import ca.openosp.openo.managers.SecurityInfoManager;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import cds.OmdCdsDocument;
import cds.PatientRecordDocument.PatientRecord;
import org.apache.struts2.ActionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Base for unit tests of {@link DemographicExportAction42Action}: registers mocks for the beans the action
 * looks up, binds a Struts action context, and gives each test a new action and an empty patient record.
 *
 * @since 2026-11-25
 */
abstract class DemographicExportActionUnitTestBase extends OpenOUnitTestBase {

    protected DemographicExportAction42Action action;
    protected PatientRecord patientRec;

    @BeforeEach
    void setUpExportAction() {
        createAndRegisterMock(DemographicArchiveDao.class);
        createAndRegisterMock(DemographicContactDao.class);
        createAndRegisterMock(PartialDateDao.class);
        createAndRegisterMock(HRMDocumentToDemographicDao.class);
        createAndRegisterMock(HRMDocumentDao.class);
        createAndRegisterMock(HRMDocumentCommentDao.class);
        createAndRegisterMock(CaseManagementManager.class);
        createAndRegisterMock(Hl7TextInfoDao.class);
        createAndRegisterMock(Hl7TextMessageDao.class);
        createAndRegisterMock(DemographicExtDao.class);
        createAndRegisterMock(SecurityInfoManager.class);
        createAndRegisterMock(EformDataManager.class);
        createAndRegisterMock(FormsManager.class);
        createAndRegisterMock(ConsultationManager.class);
        createAndRegisterMock(AllergyManager.class);
        createAndRegisterMock(DemographicManager.class);
        createAndRegisterMock(CaseManagementNoteDAO.class);
        createAndRegisterMock(LabManager.class);
        createAndRegisterMock(ProviderManager2.class);
        createAndRegisterMock(MeasurementDao.class);
        createAndRegisterMock(MeasurementTypeDao.class);
        ActionContext.of(new HashMap<String, Object>()).bind();

        action = new DemographicExportAction42Action();
        action.exportError = new ArrayList<String>();
        patientRec = OmdCdsDocument.Factory.newInstance().addNewOmdCds().addNewPatientRecord();
    }

    @AfterEach
    void tearDownExportAction() {
        ActionContext.clear();
    }
}
