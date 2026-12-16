//CHECKSTYLE:OFF
/**
 * Copyright (c) 2001-2002. Department of Family Medicine, McMaster University. All Rights Reserved.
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
 * Department of Family Medicine
 * McMaster University
 * Hamilton
 * Ontario, Canada
 */
package ca.openosp.openo.demographic.pageUtil;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.dom.DOMSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;

import org.apache.commons.codec.binary.Base64;
import org.apache.commons.lang3.RandomStringUtils;
import org.apache.commons.text.WordUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.apache.commons.lang3.time.DateUtils;
import org.apache.logging.log4j.Logger;
import org.apache.xmlbeans.XmlOptions;
import ca.openosp.openo.PMmodule.dao.ProviderDao;
import ca.openosp.openo.casemgmt.dao.CaseManagementNoteDAO;
import com.itextpdf.text.DocumentException;
import ca.openosp.openo.casemgmt.model.CaseManagementIssue;
import ca.openosp.openo.casemgmt.model.CaseManagementNote;
import ca.openosp.openo.casemgmt.model.CaseManagementNoteExt;
import ca.openosp.openo.casemgmt.model.CaseManagementNoteLink;
import ca.openosp.openo.casemgmt.print.OscarChartPrinter;
import ca.openosp.openo.casemgmt.service.CaseManagementManager;
import ca.openosp.openo.commn.dao.MeasurementDao;
import ca.openosp.openo.commn.dao.MeasurementTypeDao;
import ca.openosp.openo.commn.model.Measurement;
import ca.openosp.openo.commn.model.MeasurementType;
import ca.openosp.openo.commn.dao.AbstractCodeSystemDao;
import ca.openosp.openo.commn.dao.ContactDao;
import ca.openosp.openo.commn.dao.DemographicArchiveDao;
import ca.openosp.openo.commn.dao.DemographicContactDao;
import ca.openosp.openo.commn.dao.DemographicDao;
import ca.openosp.openo.commn.dao.DemographicExtDao;
import ca.openosp.openo.commn.dao.DemographicPharmacyDao;
import ca.openosp.openo.commn.dao.DrugReasonDao;
import ca.openosp.openo.commn.dao.DxresearchDAO;
import ca.openosp.openo.commn.dao.EpisodeDao;
import ca.openosp.openo.commn.dao.Hl7TextInfoDao;
import ca.openosp.openo.commn.dao.Hl7TextMessageDao;
import ca.openosp.openo.commn.dao.OscarAppointmentDao;
import ca.openosp.openo.commn.dao.PartialDateDao;
import ca.openosp.openo.commn.dao.PharmacyInfoDao;
import ca.openosp.openo.commn.dao.ProfessionalSpecialistDao;
import ca.openosp.openo.commn.exception.PatientDirectiveException;
import ca.openosp.openo.commn.model.AbstractCodeSystemModel;
import ca.openosp.openo.commn.model.Allergy;
import ca.openosp.openo.commn.model.Appointment;
import ca.openosp.openo.commn.model.Contact;
import ca.openosp.openo.commn.model.Demographic;
import ca.openosp.openo.commn.model.DemographicArchive;
import ca.openosp.openo.commn.model.DemographicContact;
import ca.openosp.openo.commn.model.DemographicPharmacy;
import ca.openosp.openo.commn.model.DrugReason;
import ca.openosp.openo.commn.model.Dxresearch;
import ca.openosp.openo.commn.model.Episode;
import ca.openosp.openo.commn.model.Hl7TextInfo;
import ca.openosp.openo.commn.model.Hl7TextMessage;
import ca.openosp.openo.commn.model.PartialDate;
import ca.openosp.openo.commn.model.PharmacyInfo;
import ca.openosp.openo.commn.model.ProfessionalSpecialist;
import ca.openosp.openo.commn.model.Provider;
import ca.openosp.openo.hospitalReportManager.HRMReport;
import ca.openosp.openo.hospitalReportManager.HRMReportParser;
import ca.openosp.openo.hospitalReportManager.HRMUtil;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentCommentDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentToDemographicDao;
import ca.openosp.openo.hospitalReportManager.dao.HRMDocumentToProviderDao;
import ca.openosp.openo.hospitalReportManager.model.HRMDocument;
import ca.openosp.openo.hospitalReportManager.model.HRMDocumentComment;
import ca.openosp.openo.hospitalReportManager.model.HRMDocumentToDemographic;
import ca.openosp.openo.hospitalReportManager.model.HRMDocumentToProvider;
import ca.openosp.openo.encounter.data.EctFormData;
import ca.openosp.openo.consultations.ConsultationRequestSearchFilter;
import ca.openosp.openo.managers.AllergyManager;
import ca.openosp.openo.managers.ConsultationManager;
import ca.openosp.openo.managers.LabManager;
import ca.openosp.openo.managers.DemographicManager;
import ca.openosp.openo.managers.EformDataManager;
import ca.openosp.openo.managers.FormsManager;
import ca.openosp.openo.managers.ProviderManager2;
import ca.openosp.openo.managers.SecurityInfoManager;
import ca.openosp.openo.webserv.rest.to.model.ConsultationRequestSearchResult;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.MiscUtils;
import ca.openosp.openo.utility.PathValidationUtils;
import ca.openosp.openo.utility.SpringUtils;
import ca.openosp.openo.utility.WebUtils;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;

import cds.AlertsAndSpecialNeedsDocument.AlertsAndSpecialNeeds;
import cds.AllergiesAndAdverseReactionsDocument.AllergiesAndAdverseReactions;
import cds.AppointmentsDocument.Appointments;
import cds.CareElementsDocument.CareElements;
import cds.ClinicalNotesDocument.ClinicalNotes;
import cds.DemographicsDocument;
import cds.DemographicsDocument.Demographics;
import cds.DemographicsDocument.Demographics.Enrolment.EnrolmentHistory;
import cds.DemographicsDocument.Demographics.Enrolment.EnrolmentHistory.EnrolledToPhysician;
import cds.DemographicsDocument.Demographics.PreferredPharmacy;
import cds.FamilyHistoryDocument.FamilyHistory;
import cds.ImmunizationsDocument.Immunizations;
import cds.LaboratoryResultsDocument.LaboratoryResults;
import cds.MedicationsAndTreatmentsDocument.MedicationsAndTreatments;
import cds.OmdCdsDocument;
import cds.PastHealthDocument.PastHealth;
import cds.PatientRecordDocument.PatientRecord;
import cds.PersonalHistoryDocument;
import cds.ProblemListDocument.ProblemList;
import cds.ReportsDocument.Reports;
import cds.ReportsDocument.Reports.OBRContent;
import cds.ReportsDocument.Reports.ReportReviewed;
import cds.RiskFactorsDocument.RiskFactors;
import cdsDt.AdverseReactionType;
import cdsDt.EnrollmentStatus;
import cdsDt.PersonNamePurposeCode;
import cdsDt.PersonNameSimple;
import cdsDt.PhoneNumber;
import cdsDt.ResidualInformation;
import cdsDt.ResidualInformation.DataElement;
import cdsDt.ResultNormalAbnormalFlag;
import cdsDt.YnIndicator;
import cdsDt.YnIndicatorsimple.Enum;
import ca.openosp.OscarProperties;
import ca.openosp.openo.appt.ApptStatusData;
import ca.openosp.openo.documentManager.EDoc;
import ca.openosp.openo.documentManager.EDocUtil;
import ca.openosp.openo.clinic.ClinicData;
import ca.openosp.openo.demographic.data.DemographicData;
import ca.openosp.openo.demographic.data.DemographicRelationship;
import ca.openosp.openo.encounter.oscarMeasurements.data.ImportExportMeasurements;
import ca.openosp.openo.encounter.oscarMeasurements.data.Measurements;
import ca.openosp.openo.lab.ca.all.pageUtil.LabPDFCreator;
import ca.openosp.openo.lab.ca.all.parsers.Factory;
import ca.openosp.openo.lab.ca.all.parsers.MessageHandler;
import ca.openosp.openo.lab.ca.all.parsers.PATHL7Handler;
import ca.openosp.openo.lab.ca.all.upload.ProviderLabRouting;
import ca.openosp.openo.prevention.PreventionData;
import ca.openosp.openo.providers.data.ProviderData;
import ca.openosp.openo.report.data.DemographicSets;
import ca.openosp.openo.report.data.RptDemographicQueryBuilder;
import ca.openosp.openo.report.data.RptDemographicQueryLoader;
import ca.openosp.openo.report.pageUtil.RptDemographicReport2Form;
import ca.openosp.openo.prescript.data.RxPatientData;
import ca.openosp.openo.prescript.data.RxPrescriptionData;
import ca.openosp.openo.util.ConversionUtils;
import ca.openosp.openo.util.StringUtils;
import ca.openosp.openo.util.UtilDateUtilities;

import org.apache.struts2.ActionSupport;
import org.apache.struts2.ServletActionContext;

/**
 * @author Ronnie Cheng
 */
public class DemographicExportAction42Action extends ActionSupport {
    HttpServletRequest request = ServletActionContext.getRequest();
    HttpServletResponse response = ServletActionContext.getResponse();


    private static final Logger logger = MiscUtils.getLogger();
    private static final DemographicArchiveDao demoArchiveDao = (DemographicArchiveDao) SpringUtils.getBean(DemographicArchiveDao.class);
    private static final DemographicContactDao contactDao = (DemographicContactDao) SpringUtils.getBean(DemographicContactDao.class);
    private static final PartialDateDao partialDateDao = (PartialDateDao) SpringUtils.getBean(PartialDateDao.class);
    static final HRMDocumentToDemographicDao hrmDocToDemographicDao = (HRMDocumentToDemographicDao) SpringUtils.getBean(HRMDocumentToDemographicDao.class);
    private static final HRMDocumentDao hrmDocDao = (HRMDocumentDao) SpringUtils.getBean(HRMDocumentDao.class);
    private static final HRMDocumentCommentDao hrmDocCommentDao = (HRMDocumentCommentDao) SpringUtils.getBean(HRMDocumentCommentDao.class);
    private static final CaseManagementManager cmm = (CaseManagementManager) SpringUtils.getBean(CaseManagementManager.class);
    static final EformDataManager eformManager = SpringUtils.getBean(EformDataManager.class);
    static final ProviderManager2 providerManager = SpringUtils.getBean(ProviderManager2.class);
    static final FormsManager formsManager = SpringUtils.getBean(FormsManager.class);
    static final ConsultationManager consultationManager = SpringUtils.getBean(ConsultationManager.class);
    static final AllergyManager allergyManager = SpringUtils.getBean(AllergyManager.class);
    static final DemographicManager demographicManager = SpringUtils.getBean(DemographicManager.class);
    static final CaseManagementNoteDAO caseManagementNoteDao = SpringUtils.getBean(CaseManagementNoteDAO.class);
    static final LabManager labManager = SpringUtils.getBean(LabManager.class);

    static String[] cppIssues = {"MedHistory", "OMeds", "SocHistory", "FamHistory", "Reminders", "Concerns", "RiskFactors"};
    // the export category checkboxes of the export page
    // values of the exportStatus cookie when the export fails; the export page shows a message for each
    static final String EXPORT_ERROR_FOLDER = "error_folder";
    static final String EXPORT_ERROR_NO_PATIENT = "error_no_patient";
    static final String EXPORT_ERROR_ZIP = "error_zip";
    static final String EXPORT_ERROR_SESSION = "error_session";
    static final String EXPORT_ERROR_ENCRYPT = "error_encrypt";
    static final String EXPORT_ERROR_NO_PGP = "error_no_pgp";

    static final String[] EXPORT_CATEGORIES = {"exPersonalHistory", "exFamilyHistory", "exPastHealth", "exProblemList",
            "exRiskFactors", "exAllergiesAndAdverseReactions", "exMedicationsAndTreatments", "exImmunizations",
            "exLaboratoryResults", "exAppointments", "exClinicalNotes", "exReportsReceived", "exAlertsAndSpecialNeeds",
            "exCareElements"};
    static final MeasurementDao measurementDao = SpringUtils.getBean(MeasurementDao.class);
    static final MeasurementTypeDao measurementTypeDao = SpringUtils.getBean(MeasurementTypeDao.class);
    private static final Hl7TextInfoDao hl7TxtInfoDao = (Hl7TextInfoDao) SpringUtils.getBean(Hl7TextInfoDao.class);
    private static final Hl7TextMessageDao hl7TxtMssgDao = (Hl7TextMessageDao) SpringUtils.getBean(Hl7TextMessageDao.class);
    private static final DemographicExtDao demographicExtDao = (DemographicExtDao) SpringUtils.getBean(DemographicExtDao.class);
    private static final String PATIENTID = "Patient";
    private static final String ALERT = "Alert";
    private static final String ALLERGY = "Allergy";
    private static final String APPOINTMENT = "Appointment";
    private static final String CAREELEMENTS = "Care";
    private static final String CLINICALNOTE = "Clinical";
    private static final String PERSONALHISTORY = "Personal";
    private static final String FAMILYHISTORY = "Family";
    private static final String IMMUNIZATION = "Immunization";
    private static final String LABS = "Labs";
    private static final String MEDICATION = "Medication";
    private static final String PASTHEALTH = "Past";
    private static final String PROBLEMLIST = "Problem";
    private static final String REPORTBINARY = "Binary";
    private static final String REPORTTEXT = "Text";
    private static final long MAX_EMBEDDED_REPORT_BYTES = 10L * 1024 * 1024;
    // the CDS schema email type, at most 50 characters; the schema pattern is written here without nested repeats so a long non-match stays fast
    private static final Pattern CDS_EMAIL_PATTERN = Pattern.compile("[.a-zA-Z0-9_-]+@[a-zA-Z0-9_-]+(\\.[a-zA-Z0-9_-]+)+");
    private static final int CDS_EMAIL_MAX_LENGTH = 50;
    private static final Pattern BASE64_PATTERN = Pattern.compile("^(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?$");
    private static final String RISKFACTOR = "Risk";
    // CDS schema limits of a lab result value (text120) and of TestResultsInformationReportedByTheLab (text32K)
    static final int LAB_RESULT_VALUE_MAX_LENGTH = 120;
    static final int LAB_RESULT_INFORMATION_MAX_LENGTH = 32768;
    // the folder name start of a temporary print, see NioFileManagerImpl.saveTempFile
    private static final String RENDER_TEMP_FOLDER_PREFIX = "tempPDF";
    // the measurement types the XML export writes as care elements; weight and hypoglycemic episodes have their own check in isCdsCareElement
    private static final Set<String> CDS_CARE_ELEMENT_TYPES = Set.of("HT", "WT", "WAIS", "WC", "BP", "POSK", "SKST", "SMBG", "DMME",
            "SMCD", "MCCN", "MCCE", "MCCS", "MCCO", "EYEE", "FTE", "FTLS", "CGSD", "HYPE");
    public static final int CMS4 = 0;
    public static final int E2E = 1;
    public static final int PDF = 2;

    private SecurityInfoManager securityInfoManager = SpringUtils.getBean(SecurityInfoManager.class);

    Integer exportNo = 0;
    ArrayList<String> exportError = null;
    // separate report files of the patient being exported, moved to the zip list once the patient XML is named
    final ArrayList<File> patientSeparateFiles = new ArrayList<File>();

    // new map for caching redundant provider db calls
    private final Map<String, Provider> providerCache = new HashMap<>();
    HashMap<String, Integer> entries = new HashMap<String, Integer>();
    OscarProperties oscarProperties = OscarProperties.getInstance();


    @Override
    public String execute() throws Exception {
        String strEditable = oscarProperties.getProperty("ENABLE_EDIT_APPT_STATUS");

        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);

        if (!securityInfoManager.hasPrivilege(LoggedInInfo.getLoggedInInfoFromSession(request), "_demographic", "r", null)) {
            throw new SecurityException("missing required security object (_demographic)");
        }

        if (!securityInfoManager.hasPrivilege(LoggedInInfo.getLoggedInInfoFromSession(request), "_demographicExport", "r", null)) {
            throw new SecurityException("missing required security object (_demographicExport)");
        }

        String setName = this.getPatientSet();
        String templateOption = this.getTemplate();

        boolean exPersonalHistory = WebUtils.isChecked(request, "exPersonalHistory");
        boolean exFamilyHistory = WebUtils.isChecked(request, "exFamilyHistory");
        boolean exPastHealth = WebUtils.isChecked(request, "exPastHealth");
        boolean exProblemList = WebUtils.isChecked(request, "exProblemList");
        boolean exRiskFactors = WebUtils.isChecked(request, "exRiskFactors");
        boolean exAllergiesAndAdverseReactions = WebUtils.isChecked(request, "exAllergiesAndAdverseReactions");
        boolean exMedicationsAndTreatments = WebUtils.isChecked(request, "exMedicationsAndTreatments");
        boolean exImmunizations = WebUtils.isChecked(request, "exImmunizations");
        boolean exLaboratoryResults = WebUtils.isChecked(request, "exLaboratoryResults");
        boolean exAppointments = WebUtils.isChecked(request, "exAppointments");
        boolean exClinicalNotes = WebUtils.isChecked(request, "exClinicalNotes");
        boolean exReportsReceived = WebUtils.isChecked(request, "exReportsReceived");
        boolean exAlertsAndSpecialNeeds = WebUtils.isChecked(request, "exAlertsAndSpecialNeeds");
        boolean exCareElements = WebUtils.isChecked(request, "exCareElements");

        String providerNoMRP = this.getProviderNo();

        List<String> list = new ArrayList<String>();
        if (demographicNo == null) {
            list = new DemographicSets().getDemographicSet(setName);
            if (list.isEmpty() && !setName.isEmpty() && !"-1".equals(setName)) {
                Date asofDate = new Date();
                RptDemographicReport2Form frm = new RptDemographicReport2Form();
                frm.setSavedQuery(setName);
                RptDemographicQueryLoader demoL = new RptDemographicQueryLoader();
                frm = demoL.queryLoader(frm);
                frm.addDemoIfNotPresent();
                frm.setAsofDate(UtilDateUtilities.DateToString(asofDate));
                RptDemographicQueryBuilder demoQ = new RptDemographicQueryBuilder();
                ArrayList<ArrayList<String>> list2 = demoQ.buildQuery(loggedInInfo, frm, UtilDateUtilities.DateToString(asofDate));
                for (ArrayList<String> listDemo : list2) {
                    list.add(listDemo.get(0));
                }
            }
            if (list.isEmpty() && !providerNoMRP.isEmpty() && !"-1".equals(providerNoMRP)) {
                DemographicDao demographicDao = SpringUtils.getBean(DemographicDao.class);
                List<Integer> demographicNos = demographicDao.getDemographicNosByProvider(providerNoMRP, true);
                for (Integer dn : demographicNos) {
                    list.add(String.valueOf(dn));
                }
            }

        } else {
            list.add(demographicNo);
        }

        String ffwd = "fail";
        String tmpDir = oscarProperties.getProperty("TMP_DIR") + File.separator + RandomStringUtils.random(8, true, false);


        // Sharing Center - holds the ID that will 'potentially' be exported.
        int documentExportId = 0;

        int template = 0;
        try {
            template = Integer.parseInt(templateOption);
        } catch (Exception e) {
            MiscUtils.getLogger().error("Bad template Option");
        }

        switch (template) {

            /*
             * New PDF output method.
             * Code written under deadline pressure. Please help clean.
             */
            case PDF:
                ffwd = exportPdf(loggedInInfo, list, tmpDir, setName, providerNoMRP);
                break;

            case CMS4:
                if (!new File(tmpDir).mkdir() || !Util.checkDir(tmpDir)) {
                    logger.debug("Error! Cannot write to TMP_DIR - Check oscar.properties or dir permissions. (" + tmpDir + ")");
                    setExportStatusCookie(response, EXPORT_ERROR_FOLDER);
                } else {
                    XmlOptions options = new XmlOptions();
                    options.put(XmlOptions.SAVE_PRETTY_PRINT);
                    options.put(XmlOptions.SAVE_PRETTY_PRINT_INDENT, 3);
                    options.put(XmlOptions.SAVE_AGGRESSIVE_NAMESPACES);

                    HashMap<String, String> suggestedPrefix = new HashMap<String, String>();
                    suggestedPrefix.put("cds_dt", "cdsd");
                    options.setSaveSuggestedPrefixes(suggestedPrefix);
                    options.setSaveOuter();

                    ArrayList<File> files = new ArrayList<File>();
                    ArrayList<String> dirs = new ArrayList<String>();
                    // reports too large to embed, zipped into the same folder as their patient XML
                    ArrayList<File> separateFiles = new ArrayList<File>();
                    ArrayList<String> separateDirs = new ArrayList<String>();
                    exportError = new ArrayList<String>();
                    for (String demoNo : list) {
                        patientSeparateFiles.clear();
                        if (StringUtils.empty(demoNo)) {
                            exportError.add("Error! No Demographic Number");
                            continue;
                        }

                        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");


                        // DEMOGRAPHICS
                        DemographicData d = new DemographicData();

                        Demographic demographic = null;
                        try {
                            demographic = d.getDemographic(LoggedInInfo.getLoggedInInfoFromSession(request), demoNo);
                        } catch (PatientDirectiveException e) {
                            exportError.add("Unable to export patient " + demoNo + " due to Patient Directive");
                            continue;
                        }

                        if (demographic.getPatientStatus() != null && demographic.getPatientStatus().equals("Contact-only"))
                            continue;

                        HashMap<String, String> demoExt = new HashMap<String, String>();
                        demoExt.putAll(demographicExtDao.getAllValuesForDemo(Integer.parseInt(demoNo)));

                        OmdCdsDocument omdCdsDoc = OmdCdsDocument.Factory.newInstance();
                        OmdCdsDocument.OmdCds omdCds = omdCdsDoc.addNewOmdCds();
                        PatientRecord patientRec = omdCds.addNewPatientRecord();
                        Demographics demo = patientRec.addNewDemographics();

                        demo.setUniqueVendorIdSequence(demoNo);
                        entries.put(PATIENTID + exportNo, Integer.valueOf(demoNo));

                        cdsDt.PersonNameStandard personName = demo.addNewNames();
                        cdsDt.PersonNameStandard.LegalName legalName = personName.addNewLegalName();
                        cdsDt.PersonNameStandard.LegalName.FirstName firstName = legalName.addNewFirstName();
                        cdsDt.PersonNameStandard.LegalName.LastName lastName = legalName.addNewLastName();
                        legalName.setNamePurpose(cdsDt.PersonNamePurposeCode.L);

                        String name = StringUtils.noNull(demographic.getFirstName());
                        if (StringUtils.filled(name)) {
                            firstName.setPart(name);
                            firstName.setPartType(cdsDt.PersonNamePartTypeCode.GIV);
//				firstName.setPartQualifier(cdsDt.PersonNamePartQualifierCode.BR);
                        } else {
                            exportError.add("Error! No First Name for Patient " + demoNo);
                        }
                        name = StringUtils.noNull(demographic.getLastName());
                        if (StringUtils.filled(name)) {
                            lastName.setPart(name);
                            lastName.setPartType(cdsDt.PersonNamePartTypeCode.FAMC);
//				lastName.setPartQualifier(cdsDt.PersonNamePartQualifierCode.BR);
                        } else {
                            exportError.add("Error! No Last Name for Patient " + demoNo);
                        }

                        name = StringUtils.noNull(demographic.getMiddleNames());
                        if (StringUtils.filled(name)) {
                            cdsDt.PersonNameStandard.OtherNames otherNames = personName.addNewOtherNames();
                            otherNames.setNamePurpose(PersonNamePurposeCode.L);
                            cdsDt.PersonNameStandard.OtherNames.OtherName otherName = otherNames.addNewOtherName();
                            otherName.setPart(name);
                            otherName.setPartType(cdsDt.PersonNamePartTypeCode.GIV);
                            otherName.setPartQualifier(cdsDt.PersonNamePartQualifierCode.CL);
                        }


                        String title = demographic.getTitle();
                        if (StringUtils.filled(title)) {
                            if (title.equalsIgnoreCase("DR")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.DR);
                            if (title.equalsIgnoreCase("MISS"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MISS);
                            if (title.equalsIgnoreCase("MADAM"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MADAM);
                            if (title.equalsIgnoreCase("MME")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MME);
                            if (title.equalsIgnoreCase("MLLE"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MLLE);
                            if (title.equalsIgnoreCase("MAJOR"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MAJOR);
                            if (title.equalsIgnoreCase("MAYOR"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MAYOR);
                            if (title.equalsIgnoreCase("BRO")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.BRO);
                            if (title.equalsIgnoreCase("CAPT"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.CAPT);
                            if (title.equalsIgnoreCase("Chief"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.CHIEF);
                            if (title.equalsIgnoreCase("Cst")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.CST);
                            if (title.equalsIgnoreCase("Corp"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.CORP);
                            if (title.equalsIgnoreCase("FR")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.FR);
                            if (title.equalsIgnoreCase("HON")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.HON);
                            if (title.equalsIgnoreCase("LT")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.LT);


                            if (title.equalsIgnoreCase("MISS"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MISS);
                            if (title.equalsIgnoreCase("MR")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MR);
                            if (title.equalsIgnoreCase("MRS")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MRS);
                            if (title.equalsIgnoreCase("MS")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MS);
                            if (title.equalsIgnoreCase("MSSR"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.MSSR);
                            if (title.equalsIgnoreCase("PROF"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.PROF);
                            if (title.equalsIgnoreCase("REEVE"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.REEVE);
                            if (title.equalsIgnoreCase("REV")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.REV);
                            if (title.equalsIgnoreCase("RT_HON"))
                                personName.setNamePrefix(cdsDt.PersonNamePrefixCode.RT_HON);
                            if (title.equalsIgnoreCase("SEN")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.SEN);
                            if (title.equalsIgnoreCase("SGT")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.SGT);
                            if (title.equalsIgnoreCase("SR")) personName.setNamePrefix(cdsDt.PersonNamePrefixCode.SR);
                        }

                        String lang = demographic.getOfficialLanguage();
                        if (StringUtils.filled(lang)) {
                            if (lang.equalsIgnoreCase("English"))
                                demo.setPreferredOfficialLanguage(cdsDt.OfficialSpokenLanguageCode.ENG);
                            else if (lang.equalsIgnoreCase("French"))
                                demo.setPreferredOfficialLanguage(cdsDt.OfficialSpokenLanguageCode.FRE);
                        } else {
                            exportError.add("Error! No Preferred Official Language for Patient " + demoNo);
                        }

                        lang = demographic.getSpokenLanguage();
                        if (StringUtils.filled(lang) && Util.convertLanguageToCode(lang) != null) {
                            demo.setPreferredSpokenLanguage(Util.convertLanguageToCode(lang));
                        }

                        String sex = demographic.getSex();
                        if (cdsDt.Gender.Enum.forString(sex) != null) {
                            demo.setGender(cdsDt.Gender.Enum.forString(sex));
                        } else {
                            demo.setGender(cdsDt.Gender.U);
                            exportError.add("Error! No Gender for Patient " + demoNo);
                        }

                        String sin = demographic.getSin().replaceAll("\\-", "");
                        if (StringUtils.filled(sin) && sin.length() == 9) {
                            demo.setSIN(sin);
                        }


                        List<DemographicArchive> DAs = demoArchiveDao.findRosterStatusHistoryByDemographicNo(Integer.valueOf(demoNo));
                        Collections.reverse(DAs);

                        List<Enrolment> enList = new ArrayList<Enrolment>();
                        Enrolment en = null;
                        for (DemographicArchive da : DAs) {

                            if (!"".equals(da.getRosterStatus())) {
                                //no previous record
                                if (en == null) {
                                    en = new Enrolment();
                                    en.status = da.getRosterStatus();
                                    en.enrolledTo = da.getRosterEnrolledTo();
                                    en.date = da.getRosterDate();
                                    en.terminationDate = da.getRosterTerminationDate();
                                    en.terminationReason = da.getRosterTerminationReason();
                                } else {
                                    //is it the same record?
                                    if (sameEnrolment(da, en)) {
                                        //update the record
                                        en.status = da.getRosterStatus();
                                        en.enrolledTo = da.getRosterEnrolledTo();
                                        en.date = da.getRosterDate();
                                        en.terminationDate = da.getRosterTerminationDate();
                                        en.terminationReason = da.getRosterTerminationReason();
                                    } else {
                                        enList.add(en);
                                        en = new Enrolment();
                                        en.status = da.getRosterStatus();
                                        en.enrolledTo = da.getRosterEnrolledTo();
                                        en.date = da.getRosterDate();
                                        en.terminationDate = da.getRosterTerminationDate();
                                        en.terminationReason = da.getRosterTerminationReason();
                                    }
                                }
                            }
                        }

                        if (!"".equals(demographic.getRosterStatus())) {
                            if (sameEnrolment(demographic, en)) {
                                en.status = demographic.getRosterStatus();
                                en.enrolledTo = demographic.getRosterEnrolledTo();
                                en.date = demographic.getRosterDate();
                                en.terminationDate = demographic.getRosterTerminationDate();
                                en.terminationReason = demographic.getRosterTerminationReason();
                            } else {
                                if (en != null) enList.add(en);
                                en = new Enrolment();
                                en.status = demographic.getRosterStatus();
                                en.enrolledTo = demographic.getRosterEnrolledTo();
                                en.date = demographic.getRosterDate();
                                en.terminationDate = demographic.getRosterTerminationDate();
                                en.terminationReason = demographic.getRosterTerminationReason();
                            }
                        }
                        if (en != null) {
                            enList.add(en);
                        }

                        if (enList.size() > 0) {
                            DemographicsDocument.Demographics.Enrolment demoEnrolment = demo.addNewEnrolment();
                            for (int x = 0; x < enList.size(); x++) {
                                EnrolmentHistory ehx = demoEnrolment.addNewEnrolmentHistory();
                                Enrolment enrolment = enList.get(x);

                                if (enrolment.enrolledTo != null) {
                                    ProviderDao providerDao = SpringUtils.getBean(ProviderDao.class);
                                    Provider p = providerDao.getProvider(enrolment.enrolledTo);
                                    if (p != null) {  //could be null for Enrollment Status TERMINATED, patient added to roster in error
                                        EnrolledToPhysician etp = ehx.addNewEnrolledToPhysician();
                                        PersonNameSimple pns = etp.addNewName();
                                        pns.setFirstName(p.getFirstName());
                                        pns.setLastName(p.getLastName());
                                        etp.setOHIPPhysicianId(p.getOhipNo());
                                    }
                                }
                                ehx.setEnrollmentDate(Util.calDate(enrolment.date));


                                if (enrolment.terminationDate != null) {
                                    ehx.setEnrollmentTerminationDate(Util.calDate(enrolment.terminationDate));
                                    ehx.setTerminationReason(cdsDt.TerminationReasonCode.Enum.forString(enrolment.terminationReason));
                                    ehx.setEnrollmentStatus(EnrollmentStatus.X_0);
                                } else {
                                    ehx.setEnrollmentStatus(EnrollmentStatus.X_1);
                                }
                            }
                        }


                        //Person Status (Patient Status)
                        String patientStatus = StringUtils.noNull(demographic.getPatientStatus());
                        Demographics.PersonStatusCode personStatusCode = demo.addNewPersonStatusCode();
                        if (StringUtils.empty(patientStatus)) {
                            patientStatus = "";
                            exportError.add("Error! No Person Status Code for Patient " + demoNo);
                        }
                        if (patientStatus.equalsIgnoreCase("AC"))
                            personStatusCode.setPersonStatusAsEnum(cdsDt.PersonStatus.A);
                        else if (patientStatus.equalsIgnoreCase("IN"))
                            personStatusCode.setPersonStatusAsEnum(cdsDt.PersonStatus.I);
                        else if (patientStatus.equalsIgnoreCase("DE"))
                            personStatusCode.setPersonStatusAsEnum(cdsDt.PersonStatus.D);
                        else {
                            if ("MO".equalsIgnoreCase(patientStatus)) patientStatus = "Moved";
                            else if ("FI".equalsIgnoreCase(patientStatus)) patientStatus = "Fired";
                            personStatusCode.setPersonStatusAsPlainText(patientStatus);
                        }
                        String patientStatusDate = "";
                        if (demographic.getPatientStatusDate() != null)
                            patientStatusDate = formatter.format(demographic.getPatientStatusDate());
                        if (StringUtils.filled(patientStatusDate))
                            demo.setPersonStatusDate(Util.calDate(patientStatusDate));

                        //patient notes
                        String demoNotes = d.getDemographicNotes(demoNo);
                        String demoAlertNote = d.getDemographicAlerts(demoNo);

                        if (StringUtils.filled(demoNotes)) {
                            demo.setNoteAboutPatient(demoNotes);
                        }

                        if (StringUtils.filled(demoAlertNote)) {
                            String existing = StringUtils.filled(demo.getNoteAboutPatient()) ? "\n" + demo.getNoteAboutPatient() : "";
                            demo.setNoteAboutPatient("[alert]: " + demoAlertNote + existing);
                        }

                        String dob = StringUtils.noNull(DemographicData.getDob(demographic, "-"));
                        demo.setDateOfBirth(Util.calDate(dob));
                        if ("".equals(dob)) {
                            exportError.add("Error! No Date Of Birth for Patient " + demoNo);
                        } else if (UtilDateUtilities.StringToDate(dob) == null) {
                            exportError.add("Not exporting invalid Date of Birth for Patient " + demoNo);
                        }

                        String chartNo = demographic.getChartNo();
                        if (StringUtils.filled(chartNo)) demo.setChartNumber(chartNo);

                        String remainingEmails = exportEmail(demographic.getEmail(), demo::setEmail, "Patient " + demoNo);

                        String existingNote = StringUtils.filled(demo.getNoteAboutPatient()) ? demo.getNoteAboutPatient() + "\n" : "";
                        if (StringUtils.filled(remainingEmails)) {
                            demo.setNoteAboutPatient(existingNote + "\nEmail: " + remainingEmails);
                        }

                        String providerNo = demographic.getProviderNo();
                        if (StringUtils.filled(providerNo)) {
                            Demographics.PrimaryPhysician pph = demo.addNewPrimaryPhysician();
                            ProviderData prvd = new ProviderData(providerNo);
                            if (StringUtils.filled(prvd.getOhip_no()) && prvd.getOhip_no().length() <= 6)
                                pph.setOHIPPhysicianId(prvd.getOhip_no());
                            Util.writeNameSimple(pph.addNewName(), prvd.getFirst_name(), prvd.getLast_name());
                            String cpso = prvd.getPractitionerNo();
                            if (cpso != null && cpso.length() == 5) pph.setPrimaryPhysicianCPSO(cpso);
                        }

                        if (StringUtils.filled(demographic.getHin())) {
                            cdsDt.HealthCard healthCard = demo.addNewHealthCard();

                            healthCard.setNumber(demographic.getHin());
                            if (Util.setProvinceCode(demographic.getHcType()) != null)
                                healthCard.setProvinceCode(Util.setProvinceCode(demographic.getHcType()));
                            else healthCard.setProvinceCode(cdsDt.HealthCardProvinceCode.X_70); //Asked, unknown
                            if (healthCard.getProvinceCode() == null) {
                                exportError.add("Error! No Health Card Province Code for Patient " + demoNo);
                            }
                            if (StringUtils.filled(demographic.getVer())) healthCard.setVersion(demographic.getVer());
                            String HCRenewDate = "";
                            if (demographic.getHcRenewDate() != null)
                                HCRenewDate = formatter.format(demographic.getHcRenewDate());
                            if (UtilDateUtilities.StringToDate(HCRenewDate) != null) {
                                healthCard.setExpirydate(Util.calDate(HCRenewDate));
                            }
                        }
                        if (StringUtils.filled(demographic.getAddress())) {
                            cdsDt.Address addr = demo.addNewAddress();
                            cdsDt.AddressStructured address = addr.addNewStructured();

                            addr.setAddressType(cdsDt.AddressType.M);
                            address.setLine1(demographic.getAddress());
                            if (StringUtils.filled(demographic.getCity()) || StringUtils.filled(demographic.getProvince()) || StringUtils.filled(demographic.getPostal())) {
                                address.setCity(StringUtils.noNull(demographic.getCity()));
                                address.setCountrySubdivisionCode(Util.setCountrySubDivCode(demographic.getProvince()));
                                address.addNewPostalZipCode().setPostalCode(StringUtils.noNull(demographic.getPostal()).replace(" ", ""));
                            }
                        }

                        if (StringUtils.filled(demographic.getResidentialAddress())) {
                            cdsDt.Address addr = demo.addNewAddress();
                            cdsDt.AddressStructured address = addr.addNewStructured();

                            addr.setAddressType(cdsDt.AddressType.R);
                            address.setLine1(demographic.getResidentialAddress());
                            if (StringUtils.filled(demographic.getResidentialCity()) || StringUtils.filled(demographic.getResidentialProvince()) || StringUtils.filled(demographic.getResidentialPostal())) {
                                address.setCity(StringUtils.noNull(demographic.getResidentialCity()));
                                address.setCountrySubdivisionCode(Util.setCountrySubDivCode(demographic.getResidentialProvince()));
                                address.addNewPostalZipCode().setPostalCode(StringUtils.noNull(demographic.getResidentialPostal()).replace(" ", ""));
                            }
                        }

                        boolean phoneExtTooLong = false;
                        if (phoneNoValid(demographic.getPhone())) {
                            phoneExtTooLong = addPhone(demographic.getPhone(), demoExt.get("hPhoneExt"), cdsDt.PhoneNumberType.R, demo.addNewPhoneNumber());
                            if (phoneExtTooLong) {
                                exportError.add("Home phone extension too long - trimmed for Patient " + demoNo);
                            }
                        }

                        if (phoneNoValid(demographic.getPhone2())) {
                            phoneExtTooLong = addPhone(demographic.getPhone2(), demoExt.get("wPhoneExt"), cdsDt.PhoneNumberType.W, demo.addNewPhoneNumber());
                            if (phoneExtTooLong) {
                                exportError.add("Work phone extension too long, export trimmed for Patient " + demoNo);
                            }
                        }

                        if (phoneNoValid(demoExt.get("demo_cell"))) {
                            addPhone(demoExt.get("demo_cell"), null, cdsDt.PhoneNumberType.C, demo.addNewPhoneNumber());
                        }
                        demoExt = null;

                        if (oscarProperties.isPropertyActive("NEW_CONTACTS_UI")) {
                            addDemographicContacts(loggedInInfo, demoNo, demo);
                        } else {
                            addDemographicRelationships(loggedInInfo, demoNo, demo);
                        }

                        DemographicPharmacyDao demographicPharmacyDao = SpringUtils.getBean(DemographicPharmacyDao.class);
                        PharmacyInfoDao pharmacyInfoDao = SpringUtils.getBean(PharmacyInfoDao.class);

                        List<DemographicPharmacy> dpList = demographicPharmacyDao.findByDemographicId(demographic.getDemographicNo());
                        if (dpList.size() > 0) {
                            DemographicPharmacy dp = dpList.get(0);
                            PharmacyInfo pi = pharmacyInfoDao.find(dp.getPharmacyId());
                            if (pi != null) {
                                PreferredPharmacy preferredPharmacy = demo.addNewPreferredPharmacy();
                                if(!StringUtils.isNullOrEmpty(pi.getPhone1())) {
                                    PhoneNumber pn =  preferredPharmacy.addNewPhoneNumber();
                                    addPhone(pi.getPhone1(), "", cdsDt.PhoneNumberType.W,pn);
                                }

                                if (StringUtils.filled(pi.getFax())) {
                                    cdsDt.PhoneNumber pharmacyFax = preferredPharmacy.addNewFaxNumber();
                                    pharmacyFax.setPhoneNumberType(cdsDt.PhoneNumberType.W);
                                    pharmacyFax.setPhoneNumber(pi.getFax());
                                }


                                cdsDt.Address addr = preferredPharmacy.addNewAddress();
                                cdsDt.AddressStructured address = addr.addNewStructured();

                                addr.setAddressType(cdsDt.AddressType.R);
                                if (!StringUtils.isNullOrEmpty(pi.getAddress())) {
                                    address.setLine1(StringUtils.maxLenString(pi.getAddress(), 50, 49, ""));
                                }
                                if (StringUtils.filled(pi.getCity()) || StringUtils.filled(pi.getProvince()) || StringUtils.filled(pi.getPostalCode())) {
                                    if (!StringUtils.isNullOrEmpty(pi.getCity())) {
                                        address.setCity(StringUtils.maxLenString(StringUtils.noNull(pi.getCity()), 80, 79, ""));
                                    }
                                    if ("true".equals(OscarProperties.getInstance().getProperty("iso3166.2.enabled", "false"))) {
                                        if (!StringUtils.isNullOrEmpty(pi.getProvince())) {
                                            address.setCountrySubdivisionCode(pi.getProvince());
                                        }
                                    } else {
                                        //TODO: A better fix is needed here!!!  Only valid 2 character province codes should be stored
                                        //      in the database.  For instance, "AB" rather than "Alberta", "Atla." or "Alb.", etc.
                                        if (StringUtils.filled(pi.getProvince())) {
                                            String prov = pi.getProvince().trim();
                                            if (prov.length() == 2) { // ON, BC, etc.
                                                address.setCountrySubdivisionCode(Util.setCountrySubDivCode(prov.toUpperCase()));
                                            } else if (Arrays.asList("ONTARIO", "ONT", "ONT.").contains(prov.toUpperCase())) {
                                                address.setCountrySubdivisionCode(Util.setCountrySubDivCode("ON"));
                                            } else {
                                                exportError.add("Preferred pharmacy countrySubdivisionCode '" + prov +
                                                        "' for Patient ID '" + demoNo + "' may not conform to ISO 3166-2.");
                                                // Omit call to Util.setCountrySubDivCode(); prov isn't a 2-character Canadian province code
                                                address.setCountrySubdivisionCode(prov);
                                            }
                                        }
                                        // END OF HACK.
                                    }
                                    if (!StringUtils.isNullOrEmpty(pi.getPostalCode())) {
                                        address.addNewPostalZipCode().setPostalCode(StringUtils.noNull(pi.getPostalCode()).replace(" ", ""));
                                    }
                                }


                                if (StringUtils.filled(pi.getEmail()) && pi.getEmail().contains("@")) {
                                    String pharmacyEmail = toCdsEmail(pi.getEmail());
                                    if (pharmacyEmail != null) {
                                        preferredPharmacy.setEmailAddress(pharmacyEmail);
                                    } else {
                                        exportError.add("Warning! Preferred pharmacy email of Patient " + demoNo + " is not a valid email address, not exported");
                                    }
                                }
                                preferredPharmacy.setName(pi.getName());

                            }
                        }

                        addReferringAndFamilyDoctor(loggedInInfo, demographic.getDemographicNo(), demo);

                        List<CaseManagementNote> lcmn = cmm.getNotes(demoNo);

                        //find all "header"; cms4 only
                        List<CaseManagementNote> headers = new ArrayList<CaseManagementNote>();
                        for (CaseManagementNote cmn : lcmn) {
                            if (cmn.getNote() != null && cmn.getNote().startsWith("imported.cms4.2011.06") && cmm.getLinkByNote(cmn.getId()).isEmpty())
                                headers.add(cmn);
                        }

                        for (CaseManagementNote cmn : lcmn) {
                            String famHist = "", socHist = "", medHist = "", concerns = "", reminders = "", riskFactors = "", encounter = "", annotation = "", summary = "";
                            Set<CaseManagementIssue> sisu = cmn.getIssues();
                            boolean systemIssue = false;
                            for (CaseManagementIssue isu : sisu) {
                                String _issue = isu.getIssue() != null ? isu.getIssue().getCode() : "";
                                if (_issue.equals("SocHistory")) {
                                    systemIssue = true;
                                    socHist = cmn.getNote();
                                    break;
                                } else if (_issue.equals("FamHistory")) {
                                    systemIssue = true;
                                    famHist = cmn.getNote();
                                    break;
                                } else if (_issue.equals("MedHistory")) {
                                    systemIssue = true;
                                    medHist = cmn.getNote();
                                    break;
                                } else if (_issue.equals("Concerns")) {
                                    systemIssue = true;
                                    concerns = cmn.getNote();
                                    break;
                                } else if (_issue.equals("Reminders")) {
                                    systemIssue = true;
                                    reminders = cmn.getNote();
                                    break;
                                } else if (_issue.equals("RiskFactors")) {
                                    systemIssue = true;
                                    riskFactors = cmn.getNote();
                                    break;
                                } else continue;
                            }
                            if (!systemIssue && cmm.getLinkByNote(cmn.getId()).isEmpty()) { //this is not an annotation
                                encounter = cmn.getNote();
                                if (encounter.startsWith("imported.cms4.2011.06") || encounter.startsWith("imported.cms5.2017.06"))
                                    continue; //this is a "header", cms4 only
                            }

                            annotation = getNonDumpNote(CaseManagementNoteLink.CASEMGMTNOTE, cmn.getId(), null);
                            List<CaseManagementNoteExt> cmeList = cmm.getExtByNote(cmn.getId());


                            if (exPersonalHistory) {
                                // PERSONAL HISTORY (SocHistory)
                                if (StringUtils.filled(socHist)) {
                                    summary = Util.addSummary("Personal History", socHist);
                                    for (CaseManagementIssue isu : sisu) {
                                        String codeSystem = isu.getIssue().getType();
                                        if (!codeSystem.equals("system")) {
                                            summary = Util.addSummary(summary, "Diagnosis", isu.getIssue().getDescription());
                                        }
                                    }
                                    addOneEntry(PERSONALHISTORY);
                                    boolean bSTARTDATE = false, bRESOLUTIONDATE = false;
                                    for (CaseManagementNoteExt cme : cmeList) {
                                        if (cme.getKeyVal().equals(CaseManagementNoteExt.STARTDATE)) {
                                            if (bSTARTDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.STARTDATE, Util.readPartialDate(cme));
                                            }
                                            bSTARTDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.RESOLUTIONDATE)) {
                                            if (bRESOLUTIONDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.RESOLUTIONDATE, Util.readPartialDate(cme));
                                            }
                                            bRESOLUTIONDATE = true;
                                        }
                                    }
                                    summary = Util.addSummary(summary, "Notes", annotation);
                                    PersonalHistoryDocument.PersonalHistory personalHistory = patientRec.addNewPersonalHistory();
                                    ResidualInformation residualInformation = Util.fillResidualInfoSummary(summary);
                                    if (residualInformation != null) {
                                        personalHistory.addNewResidualInfo().set(residualInformation);
                                    }
                                }
                            }
                            if (exFamilyHistory) {
                                // FAMILY HISTORY (FamHistory)
                                if (StringUtils.filled(famHist)) {
                                    FamilyHistory fHist = patientRec.addNewFamilyHistory();
                                    if (famHist.length() > 250) {
                                        addResidualInformation(fHist.addNewResidualInfo(), "string", "ProblemDiagnosisProcedureDescription", famHist);
                                    }
                                    fHist.setProblemDiagnosisProcedureDescription(StringUtils.maxLenString(famHist, 250, 23, "... (see residual)"));


                                    summary = Util.addSummary("Problem Description", famHist);

                                    boolean diagnosisAssigned = false;
                                    for (CaseManagementIssue isu : sisu) {
                                        String codeSystem = isu.getIssue().getType();
                                        if (!codeSystem.equals("system")) {
                                            if (diagnosisAssigned) {
                                                summary = Util.addSummary(summary, "Diagnosis", isu.getIssue().getDescription());
                                            } else {
                                                cdsDt.StandardCoding diagnosis = fHist.addNewDiagnosisProcedureCode();
                                                diagnosis.setStandardCodingSystem(codeSystem);
                                                String code = codeSystem.equalsIgnoreCase("icd9") ? Util.formatIcd9(isu.getIssue().getCode()) : isu.getIssue().getCode();
                                                diagnosis.setStandardCode(code);
                                                diagnosis.setStandardCodeDescription(isu.getIssue().getDescription());
                                                summary = Util.addSummary(summary, "Diagnosis", diagnosis.getStandardCodeDescription());
                                                diagnosisAssigned = true;
                                            }
                                        }
                                    }
                                    addOneEntry(FAMILYHISTORY);
                                    boolean bSTARTDATE = false, bTREATMENT = false, bAGEATONSET = false, bRELATIONSHIP = false, bLIFESTAGE = false;
                                    for (CaseManagementNoteExt cme : cmeList) {
                                        if (cme.getKeyVal().equals(CaseManagementNoteExt.STARTDATE)) {
                                            if (bSTARTDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                Util.putPartialDate(fHist.addNewStartDate(), cme);
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.STARTDATE, Util.readPartialDate(cme));
                                            }
                                            bSTARTDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.TREATMENT)) {
                                            if (bTREATMENT) continue;
                                            if (StringUtils.filled(cme.getValue())) {
                                                fHist.setTreatment(cme.getValue());
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.TREATMENT, cme.getValue());
                                            }
                                            bTREATMENT = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.AGEATONSET)) {
                                            if (bAGEATONSET) continue;
                                            if (StringUtils.filled(cme.getValue())) {
                                                if (StringUtils.isNumeric(cme.getValue())) {
                                                    fHist.setAgeAtOnset(BigInteger.valueOf(Long.valueOf(cme.getValue())));
                                                    summary = Util.addSummary(summary, CaseManagementNoteExt.AGEATONSET, cme.getValue());
                                                } else {
                                                    exportError.add("Family History: Age of Onset: Not numeric: " + cme.getValue());
                                                }
                                            }
                                            bAGEATONSET = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.RELATIONSHIP)) {
                                            if (bRELATIONSHIP) continue;
                                            if (StringUtils.filled(cme.getValue())) {
                                                fHist.setRelationship(cme.getValue());
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.RELATIONSHIP, cme.getValue());
                                            }
                                            bRELATIONSHIP = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.LIFESTAGE)) {
                                            if (bLIFESTAGE) continue;
                                            if ("NICTA".contains(cme.getValue()) && cme.getValue().length() == 1) {
                                                fHist.setLifeStage(cdsDt.LifeStage.Enum.forString(cme.getValue()));
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.LIFESTAGE, cme.getValue());
                                            }
                                            bLIFESTAGE = true;
                                        }
                                    }
                                    if (StringUtils.filled(annotation)) {
                                        fHist.setNotes(annotation);
                                        summary = Util.addSummary(summary, "Notes", annotation);
                                    }
                                    //fHist.setCategorySummaryLine(summary);
                                }
                            }
                            if (exPastHealth) {
                                // PAST HEALTH (MedHistory)
                                if (StringUtils.filled(medHist)) {
                                    PastHealth pHealth = patientRec.addNewPastHealth();
                                    summary = Util.addSummary("Problem Description", medHist);

                                    boolean diagnosisAssigned = false;
                                    for (CaseManagementIssue isu : sisu) {
                                        String codeSystem = isu.getIssue().getType();
                                        if (!codeSystem.equals("system")) {
                                            if (diagnosisAssigned) {
                                                summary = Util.addSummary(summary, "Diagnosis", isu.getIssue().getDescription());
                                            } else {
                                                cdsDt.StandardCoding diagnosis = pHealth.addNewDiagnosisProcedureCode();

                                                diagnosis.setStandardCodingSystem(codeSystem);
                                                String code = codeSystem.equalsIgnoreCase("icd9") ? Util.formatIcd9(isu.getIssue().getCode()) : isu.getIssue().getCode();
                                                diagnosis.setStandardCode(code);
                                                diagnosis.setStandardCodeDescription(isu.getIssue().getDescription());
                                                summary = Util.addSummary(summary, "Diagnosis", diagnosis.getStandardCodeDescription());
                                                diagnosisAssigned = true;
                                            }
                                        }
                                    }
                                    addOneEntry(PASTHEALTH);
                                    boolean bSTARTDATE = false, bRESOLUTIONDATE = false, bPROCEDUREDATE = false, bLIFESTAGE = false, bPROBLEMSTATUS = false;
                                    for (CaseManagementNoteExt cme : cmeList) {
                                        if (cme.getKeyVal().equals(CaseManagementNoteExt.STARTDATE)) {
                                            if (bSTARTDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                Util.putPartialDate(pHealth.addNewOnsetOrEventDate(), cme);
                                                summary = Util.addSummary(summary, "Onset/Event Date", Util.readPartialDate(cme));
                                            }
                                            bSTARTDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.RESOLUTIONDATE)) {
                                            if (bRESOLUTIONDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                Util.putPartialDate(pHealth.addNewResolvedDate(), cme);
                                                summary = Util.addSummary(summary, "Resolved Date", Util.readPartialDate(cme));
                                            }
                                            bRESOLUTIONDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.PROCEDUREDATE)) {
                                            if (bPROCEDUREDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                Util.putPartialDate(pHealth.addNewProcedureDate(), cme);
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.PROCEDUREDATE, Util.readPartialDate(cme));
                                            }
                                            bPROCEDUREDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.LIFESTAGE)) {
                                            if (bLIFESTAGE) continue;
                                            if ("NICTA".contains(cme.getValue()) && cme.getValue().length() == 1) {
                                                pHealth.setLifeStage(cdsDt.LifeStage.Enum.forString(cme.getValue()));
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.LIFESTAGE, cme.getValue());
                                            }
                                            bLIFESTAGE = true;

                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.PROBLEMSTATUS)) {
                                            if (bPROBLEMSTATUS) continue;
                                            if (StringUtils.filled(cme.getValue())) {
                                                pHealth.setProblemStatus(cme.getValue());
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.PROBLEMSTATUS, cme.getValue());
                                            }
                                            bPROBLEMSTATUS = true;
                                        }
                                    }
                                    if (medHist.length() > 250) {
                                        addResidualInformation(pHealth.addNewResidualInfo(), "string", "PastHealthProblemDescriptionOrProcedures", medHist);
                                    }
                                    pHealth.setPastHealthProblemDescriptionOrProcedures(StringUtils.maxLenString(medHist, 250, 230, "... (see residual)"));

                                    if (StringUtils.filled(annotation)) {
                                        pHealth.setNotes(annotation);
                                        summary = Util.addSummary(summary, "Notes", annotation);
                                    }
                                    //	pHealth.setCategorySummaryLine(summary);

                                }
                            }

                            if (exProblemList) {
                                // PROBLEM LIST (Concerns)
                                if (StringUtils.filled(concerns)) {
                                    ProblemList pList = patientRec.addNewProblemList();
                                    if (concerns.length() > 250) {
                                        addResidualInformation(pList.addNewResidualInfo(), "string", "ProblemDiagnosisDescription", concerns);
                                    }
                                    pList.setProblemDiagnosisDescription(StringUtils.maxLenString(concerns, 250, 230, "... (see residual)"));
                                    summary = Util.addSummary("Problem Diagnosis", concerns);

                                    boolean diagnosisAssigned = false;
                                    for (CaseManagementIssue isu : sisu) {
                                        String codeSystem = isu.getIssue().getType();
                                        if (!codeSystem.equals("system")) {
                                            if (diagnosisAssigned) {
                                                summary = Util.addSummary(summary, "Diagnosis", isu.getIssue().getDescription());
                                            } else {
                                                cdsDt.StandardCoding diagnosis = pList.addNewDiagnosisCode();
                                                diagnosis.setStandardCodingSystem(codeSystem);
                                                String code = codeSystem.equalsIgnoreCase("icd9") ? Util.formatIcd9(isu.getIssue().getCode()) : isu.getIssue().getCode();
                                                diagnosis.setStandardCode(code);
                                                diagnosis.setStandardCodeDescription(isu.getIssue().getDescription());
                                                summary = Util.addSummary(summary, "Diagnosis", diagnosis.getStandardCodeDescription());
                                                diagnosisAssigned = true;
                                            }
                                        }
                                    }
                                    addOneEntry(PROBLEMLIST);
                                    boolean bPROBLEMDESC = false, bSTARTDATE = false, bRESOLUTIONDATE = false, bPROBLEMSTATUS = false, bLIFESTAGE = false;
                                    for (CaseManagementNoteExt cme : cmeList) {
                                        if (cme.getKeyVal().equals(CaseManagementNoteExt.PROBLEMDESC)) {
                                            if (bPROBLEMDESC) continue;
                                            if (StringUtils.filled(cme.getValue())) {
                                                pList.setProblemDescription(cme.getValue());
                                                summary = Util.addSummary(summary, "Problem Description", cme.getValue());
                                            }
                                            bPROBLEMDESC = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.STARTDATE)) {
                                            if (bSTARTDATE) continue;
                                            Util.putPartialDate(pList.addNewOnsetDate(), cme);
                                            summary = Util.addSummary(summary, "Onset Date", Util.readPartialDate(cme));
                                            if (cme.getDateValue() == null) {
                                                exportError.add("Error! No Onset Date for Problem List for Patient " + demoNo);
                                            }
                                            bSTARTDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.RESOLUTIONDATE)) {
                                            if (bRESOLUTIONDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                Util.putPartialDate(pList.addNewResolutionDate(), cme);
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.RESOLUTIONDATE, Util.readPartialDate(cme));
                                            }
                                            bRESOLUTIONDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.LIFESTAGE)) {
                                            if (bLIFESTAGE) continue;
                                            if ("NICTA".contains(cme.getValue()) && cme.getValue().length() == 1) {
                                                pList.setLifeStage(cdsDt.LifeStage.Enum.forString(cme.getValue()));
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.LIFESTAGE, cme.getValue());
                                            }
                                            bLIFESTAGE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.PROBLEMSTATUS)) {
                                            if (bPROBLEMSTATUS) continue;
                                            if (StringUtils.filled(cme.getValue())) {
                                                pList.setProblemStatus(cme.getValue());
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.PROBLEMSTATUS, cme.getValue());
                                            }
                                            bPROBLEMSTATUS = true;
                                        }
                                    }

                                    annotation = getNonDumpNote(CaseManagementNoteLink.CASEMGMTNOTE, cmn.getId(), null);
                                    if (StringUtils.filled(annotation)) {
                                        pList.setNotes(annotation);
                                        summary = Util.addSummary(summary, "Notes", annotation);
                                    }
                                    //pList.setCategorySummaryLine(summary);
                                }
                            }
                            if (exRiskFactors) {
                                // RISK FACTORS
                                if (StringUtils.filled(riskFactors)) {
                                    RiskFactors rFact = patientRec.addNewRiskFactors();

                                    if (riskFactors.length() > 120) riskFactors = riskFactors.substring(0, 120);
                                    rFact.setRiskFactor(riskFactors);

                                    summary = Util.addSummary("Risk Factor", riskFactors);
                                    addOneEntry(RISKFACTOR);

                                    boolean bSTARTDATE = false, bRESOLUTIONDATE = false, bAGEATONSET = false, bEXPOSUREDETAIL = false, bLIFESTAGE = false;
                                    for (CaseManagementNoteExt cme : cmeList) {
                                        if (cme.getKeyVal().equals(CaseManagementNoteExt.STARTDATE)) {
                                            if (bSTARTDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                Util.putPartialDate(rFact.addNewStartDate(), cme);
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.STARTDATE, Util.readPartialDate(cme));
                                            }
                                            bSTARTDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.RESOLUTIONDATE)) {
                                            if (bRESOLUTIONDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                Util.putPartialDate(rFact.addNewEndDate(), cme);
                                                summary = Util.addSummary(summary, "End Date", Util.readPartialDate(cme));
                                            }
                                            bRESOLUTIONDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.AGEATONSET)) {
                                            if (bAGEATONSET) continue;
                                            if (StringUtils.filled(cme.getValue())) {
                                                rFact.setAgeOfOnset(BigInteger.valueOf(Long.valueOf(cme.getValue())));
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.AGEATONSET, cme.getValue());
                                            }
                                            bAGEATONSET = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.LIFESTAGE)) {
                                            if (bLIFESTAGE) continue;
                                            if ("NICTA".contains(cme.getValue()) && cme.getValue().length() == 1) {
                                                rFact.setLifeStage(cdsDt.LifeStage.Enum.forString(cme.getValue()));
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.LIFESTAGE, cme.getValue());
                                            }
                                            bLIFESTAGE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.EXPOSUREDETAIL)) {
                                            if (bEXPOSUREDETAIL) continue;
                                            if (StringUtils.filled(cme.getValue())) {
                                                rFact.setExposureDetails(cme.getValue());
                                                summary = Util.addSummary(summary, CaseManagementNoteExt.EXPOSUREDETAIL, cme.getValue());
                                            }
                                            bEXPOSUREDETAIL = true;
                                        }
                                    }
                                    if (StringUtils.filled(annotation)) {
                                        rFact.setNotes(annotation);
                                        summary = Util.addSummary(summary, "Notes", annotation);
                                    }
                                    for (CaseManagementIssue isu : sisu) {
                                        String codeSystem = isu.getIssue().getType();
                                        if (!codeSystem.equals("system")) {
                                            summary = Util.addSummary(summary, "Diagnosis", isu.getIssue().getDescription());
                                        }
                                    }

                                    ResidualInformation residualInformation = Util.fillResidualInfoSummary(summary);
                                    if (residualInformation != null) {
                                        rFact.addNewResidualInfo().set(residualInformation);
                                    }
                                    //	rFact.setCategorySummaryLine(summary);
                                }
                            }

                            if (exClinicalNotes) {
                                // CLINCAL NOTES
                                if (StringUtils.filled(encounter)) {
                                    ClinicalNotes cNote = patientRec.addNewClinicalNotes();
                                    for (CaseManagementIssue isu : sisu) {
                                        String codeSystem = isu.getIssue().getType();
                                        if (!codeSystem.equals("system")) {
                                            encounter = Util.addLine(encounter, "Diagnosis: ", isu.getIssue().getDescription());
                                        }
                                    }
                                    cNote.setMyClinicalNotesContent(encounter);
                                    cNote.setNoteType("Physician Progress Note");
                                    addOneEntry(CLINICALNOTE);

                                    Date createDate = cmn.getCreate_date();
                                    String uuid;
                                    for (CaseManagementNote header : headers) {
                                        uuid = header.getNote().substring("imported.cms4.2011.06".length());
                                        if (uuid.equals(cmn.getUuid())) {
                                            createDate = header.getCreate_date();
                                        }
                                    }

                                    //entered datetime
					/*	if (createDate!=null) {
							cNote.addNewEnteredDateTime().setFullDateTime(Util.calDateTZD(createDate));
						}
					 */
                                    //event datetime
                                    if (cmn.getObservation_date() != null) {
                                        cNote.addNewEventDateTime().setFullDateTime(Util.calDateTZD(cmn.getObservation_date()));
                                    }

                                    List<CaseManagementNote> cmn_same = cmm.getNotesByUUID(cmn.getUuid());
                                    for (CaseManagementNote cm_note : cmn_same) {

                                        //participating providers
                                        if (StringUtils.filled(cm_note.getProviderNo()) && !Util.isVerified(cm_note)) {
                                            //participant info
                                            ClinicalNotes.ParticipatingProviders pProvider = cNote.addNewParticipatingProviders();
                                            ProviderData prvd = new ProviderData(cm_note.getProviderNo());
                                            Util.writeNameSimple(pProvider.addNewName(), StringUtils.noNull(prvd.getFirst_name()), StringUtils.noNull(prvd.getLast_name()));
                                            if (StringUtils.filled(prvd.getOhip_no()) && prvd.getOhip_no().length() <= 6)
                                                pProvider.setOHIPPhysicianId(prvd.getOhip_no());

                                            //note created datetime
                                            cdsDt.DateTimeFullOrPartial noteCreatedDateTime = pProvider.addNewDateTimeNoteCreated();
                                            if (cmn.getUpdate_date() != null)
                                                noteCreatedDateTime.setFullDateTime(Util.calDateTZD(cm_note.getUpdate_date()));
                                            else noteCreatedDateTime.setFullDateTime(Util.calDateTZD(new Date()));
                                        }

                                        //reviewing providers
                                        if (StringUtils.filled(cm_note.getSigning_provider_no()) && Util.isVerified(cm_note)) {
                                            //reviewer info
                                            ClinicalNotes.NoteReviewer noteReviewer = cNote.addNewNoteReviewer();
                                            ProviderData prvd = new ProviderData(cm_note.getSigning_provider_no());
                                            Util.writeNameSimple(noteReviewer.addNewName(), prvd.getFirst_name(), prvd.getLast_name());
                                            if (StringUtils.filled(prvd.getOhip_no()) && prvd.getOhip_no().length() <= 6)
                                                noteReviewer.setOHIPPhysicianId(prvd.getOhip_no());

                                            //note reviewed datetime
                                            cdsDt.DateTimeFullOrPartial noteReviewedDateTime = noteReviewer.addNewDateTimeNoteReviewed();
                                            if (cm_note.getUpdate_date() != null)
                                                noteReviewedDateTime.setFullDateTime(Util.calDateTZD(cm_note.getUpdate_date()));
                                            else
                                                noteReviewer.addNewDateTimeNoteReviewed().setFullDateTime(Util.calDateTZD(new Date()));
                                        }
                                    }
                                }
                            }

                            if (exAlertsAndSpecialNeeds) {
                                // ALERTS AND SPECIAL NEEDS (Reminders)
                                if (StringUtils.filled(reminders)) {
                                    AlertsAndSpecialNeeds alerts = patientRec.addNewAlertsAndSpecialNeeds();
                                    if (reminders.length() > 250) {
                                        addResidualInformation(alerts.addNewResidualInfo(), "string", "AlertDescription", reminders);
                                    }
                                    alerts.setAlertDescription(StringUtils.maxLenString(reminders, 1000, 980, "... (see residual)"));

                                    addOneEntry(ALERT);

                                    summary = Util.addSummary("Alert Description", reminders);
                                    boolean bSTARTDATE = false, bRESOLUTIONDATE = false;
                                    for (CaseManagementNoteExt cme : cmeList) {
                                        if (cme.getKeyVal().equals(CaseManagementNoteExt.STARTDATE)) {
                                            if (bSTARTDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                Util.putPartialDate(alerts.addNewDateActive(), cme);
                                                summary = Util.addSummary(summary, "Date Active", Util.readPartialDate(cme));
                                            }
                                            bSTARTDATE = true;
                                        } else if (cme.getKeyVal().equals(CaseManagementNoteExt.RESOLUTIONDATE)) {
                                            if (bRESOLUTIONDATE) continue;
                                            if (cme.getDateValue() != null) {
                                                Util.putPartialDate(alerts.addNewEndDate(), cme);
                                                summary = Util.addSummary(summary, "End Date", Util.readPartialDate(cme));
                                            }
                                            bRESOLUTIONDATE = true;
                                        }
                                    }
                                    if (StringUtils.filled(annotation)) {
                                        if (annotation.length() > 250) {
                                            addResidualInformation(alerts.addNewResidualInfo(), "string", "Notes", annotation);
                                        }
                                        alerts.setNotes(StringUtils.maxLenString(annotation, 1000, 980, "... (see residual)"));
                                        summary = Util.addSummary(summary, "Notes", annotation);
                                    }
                                    //alerts.setCategorySummaryLine(summary);
                                }
                            }
                        }

                        if (exProblemList) {
                            //disease registry
                            DxresearchDAO dxDao = SpringUtils.getBean(DxresearchDAO.class);
                            List<Dxresearch> dxItems = dxDao.getDxResearchItemsByPatient(demographic.getDemographicNo());
                            for (Dxresearch dx : dxItems) {
                                if (dx.getStatus() == 'A' || dx.getStatus() == 'C') {    //active
                                    ProblemList pList = patientRec.addNewProblemList();
                                    //pList.setProblemDiagnosisDescription("");
                                    if (dx.getStartDate() != null) {
                                        Util.putPartialDate(pList.addNewOnsetDate(), dx.getStartDate(), "yyyy-MM-dd");
                                    }
                                    if (dx.getStatus() == 'C') {
                                        Util.putPartialDate(pList.addNewResolutionDate(), dx.getUpdateDate(), "yyyy-MM-dd");
                                    }
                                    cdsDt.StandardCoding diagnosis = pList.addNewDiagnosisCode();
                                    diagnosis.setStandardCodingSystem(dx.getCodingSystem());
                                    String code = dx.getCodingSystem().equalsIgnoreCase("icd9") ? Util.formatIcd9(dx.getDxresearchCode()) : dx.getDxresearchCode();
                                    diagnosis.setStandardCode(code);

                                    AbstractCodeSystemDao dao = null;
                                    try {
                                        dao = (AbstractCodeSystemDao) SpringUtils.getBean(Class.forName("ca.openosp.openo.commn.dao." + org.apache.commons.lang3.StringUtils.capitalize(dx.getCodingSystem()) + "Dao"));
                                    } catch (ClassNotFoundException e) {
                                        logger.warn("DAO class not found for coding system: " + dx.getCodingSystem(), e);
                                    }
                                    if (dao != null) {
                                        AbstractCodeSystemModel result = dao.findByCode(dx.getDxresearchCode());
                                        if (result != null) {
                                            diagnosis.setStandardCodeDescription(result.getDescription());
                                        }
                                    }
                                    //pList.setProblemDescription(arg0);
                                    //pList.setProblemStatus(arg0);
                                    addOneEntry(PROBLEMLIST);

                                }
                            }
                        }

                        if (exProblemList) {
                            EpisodeDao episodeDao = SpringUtils.getBean(EpisodeDao.class);
                            List<Episode> episodes = episodeDao.findAll(demographic.getDemographicNo());
                            for (Episode episode : episodes) {
                                ProblemList pList = patientRec.addNewProblemList();
                                //pList.setProblemDiagnosisDescription("");
                                if (episode.getStartDate() != null) {
                                    Util.putPartialDate(pList.addNewOnsetDate(), episode.getStartDate(), "yyyy-MM-dd");
                                }
                                if (episode.getEndDate() != null) {
                                    Util.putPartialDate(pList.addNewResolutionDate(), episode.getEndDate(), "yyyy-MM-dd");
                                }
                                cdsDt.StandardCoding diagnosis = pList.addNewDiagnosisCode();
                                diagnosis.setStandardCodingSystem(episode.getCodingSystem());
                                String code = episode.getCodingSystem().equalsIgnoreCase("icd9") ? Util.formatIcd9(episode.getCode()) : episode.getCode();
                                diagnosis.setStandardCode(code);

                                AbstractCodeSystemDao dao = (AbstractCodeSystemDao) SpringUtils.getBean(WordUtils.uncapitalize(episode.getCodingSystem()) + "Dao");
                                if (dao != null) {
                                    AbstractCodeSystemModel result = dao.findByCode(episode.getCode());
                                    if (result != null) {
                                        diagnosis.setStandardCodeDescription(result.getDescription());
                                    }
                                }
                                //pList.setProblemDescription(arg0);
                                //pList.setProblemStatus(arg0);
                                addOneEntry(PROBLEMLIST);
                            }
                        }
                        if (exAllergiesAndAdverseReactions) {
                            // ALLERGIES & ADVERSE REACTIONS
                            Allergy[] allergies = RxPatientData.getPatient(loggedInInfo, demoNo).getActiveAllergies();
                            String dateFormat = null, annotation = null;
                            for (int j = 0; j < allergies.length; j++) {
                                AllergiesAndAdverseReactions alr = patientRec.addNewAllergiesAndAdverseReactions();
                                Allergy allergy = allergies[j];
                                String aSummary = "";
                                addOneEntry(ALLERGY);

                                String allergyDescription = allergy.getDescription();
                                if (StringUtils.filled(allergyDescription)) {
                                    alr.setOffendingAgentDescription(allergyDescription);
                                    aSummary = Util.addSummary("Offending Agent Description", allergyDescription);
                                }
                                String regionalId = allergy.getRegionalIdentifier();
                                if (StringUtils.filled(regionalId) && !regionalId.trim().equalsIgnoreCase("null")) {
                                    cdsDt.DrugCode drugCode = alr.addNewCode();
                                    drugCode.setCodeType("DIN");
                                    drugCode.setCodeValue(regionalId);
                                    aSummary = Util.addSummary(aSummary, "DIN", regionalId);
                                }
                                String typeCode = String.valueOf(allergy.getTypeCode());
                                if (StringUtils.filled(typeCode)) {
                                    if (typeCode.equals("0")) {
                                        //alr.setReactionType(cdsDt.AdverseReactionType.AL);
                                        alr.setPropertyOfOffendingAgent(cdsDt.PropertyOfOffendingAgent.ND);
                                    } else {
                                        //alr.setReactionType(cdsDt.AdverseReactionType.AR);
                                        if (typeCode.equals("13")) {
                                            alr.setPropertyOfOffendingAgent(cdsDt.PropertyOfOffendingAgent.DR);
                                        } else {
                                            alr.setPropertyOfOffendingAgent(cdsDt.PropertyOfOffendingAgent.UK);
                                        }
                                    }
                                    aSummary = Util.addSummary(aSummary, "Property of Offending Agent", alr.getPropertyOfOffendingAgent().toString());
                                }
                                String allergyReaction = allergy.getReaction();
                                if (StringUtils.filled(allergyReaction)) {
                                    if (allergyReaction.length() > 120) {
                                        addResidualInformation(alr.addNewResidualInfo(), "string", "Reaction", allergyReaction);
                                    }
                                    alr.setReaction(StringUtils.maxLenString(allergyReaction, 120, 100, "... (see residual)"));
                                    aSummary = Util.addSummary(aSummary, "Reaction", allergyReaction);
                                }
                                String severity = allergy.getSeverityOfReaction();

                                if (StringUtils.filled(severity)) {
                                    if (severity.equals("1")) {
                                        alr.setSeverity(cdsDt.AdverseReactionSeverity.MI);
                                    } else if (severity.equals("2")) {
                                        alr.setSeverity(cdsDt.AdverseReactionSeverity.MO);
                                    } else if (severity.equals("3")) {
                                        alr.setSeverity(cdsDt.AdverseReactionSeverity.LT);
                                    } else if (severity.equals("5")) {
                                        alr.setSeverity(cdsDt.AdverseReactionSeverity.NO);
                                    }
                                    if (alr.getSeverity() != null)
                                        aSummary = Util.addSummary(aSummary, "Adverse Reaction Severity", alr.getSeverity().toString());
                                }

                                if (!StringUtils.isNullOrEmpty(allergy.getDrugrefId())) {
                                    alr.setReactionType(AdverseReactionType.AR);
                                } else {
                                    alr.setReactionType(AdverseReactionType.AL);
                                }


                                if (allergy.getStartDate() != null) {
                                    dateFormat = partialDateDao.getFormat(PartialDate.ALLERGIES, allergies[j].getAllergyId(), PartialDate.ALLERGIES_STARTDATE);
                                    Util.putPartialDate(alr.addNewStartDate(), allergy.getStartDate(), dateFormat);
                                    aSummary = Util.addSummary(aSummary, "Start Date", partialDateDao.getDatePartial(allergy.getStartDate(), dateFormat));
                                }
                                if (allergy.getLifeStage() != null && "NICTA".contains(allergy.getLifeStage()) && allergy.getLifeStage().length() == 1) {
                                    alr.setLifeStage(cdsDt.LifeStage.Enum.forString(allergy.getLifeStage()));
                                    aSummary = Util.addSummary(aSummary, "Life Stage at Onset", allergy.getLifeStageDesc());
                                }

                                if (allergies[j].getEntryDate() != null) {
                                    dateFormat = partialDateDao.getFormat(PartialDate.ALLERGIES, allergies[j].getAllergyId(), PartialDate.ALLERGIES_ENTRYDATE);
                                    Util.putPartialDate(alr.addNewRecordedDate(), allergies[j].getEntryDate(), dateFormat);
                                    aSummary = Util.addSummary(aSummary, "Recorded Date", partialDateDao.getDatePartial(allergies[j].getEntryDate(), dateFormat));
                                }

                                annotation = getNonDumpNote(CaseManagementNoteLink.ALLERGIES, (long) allergies[j].getAllergyId(), null);
                                if (StringUtils.filled(annotation)) {
                                    alr.setNotes(annotation);
                                    aSummary = Util.addSummary(aSummary, "Notes", annotation);
                                }

                                if (StringUtils.empty(aSummary)) {
                                    exportError.add("Error! No Category Summary Line (Allergies & Adverse Reactions) for Patient " + demoNo + " (" + (j + 1) + ")");
                                }
                                //alr.setCategorySummaryLine(aSummary);
                            }
                        }


                        // IMMUNIZATIONS & PASTHEALTH (Preventive tests)
                        ArrayList<Map<String, Object>> prevList = PreventionData.getPreventionData(loggedInInfo, Integer.valueOf(demoNo));
                        String phSummary, imSummary;
                        int cnt = 0;

                        for (Map<String, Object> prevMap : prevList) {
                            HashMap<String, Object> extraData = new HashMap<String, Object>();
                            extraData.putAll(PreventionData.getPreventionById((String) prevMap.get("id")));

                            String prevType = (String) prevMap.get("type");
                            if (Util.isNonImmunizationPrevention(prevType)) {
                                if (exPastHealth) {
                                    phSummary = null;
                                    PastHealth pHealth = patientRec.addNewPastHealth();

                                    String preventionDate = (String) prevMap.get("prevention_date");
                                    if (UtilDateUtilities.StringToDate(preventionDate) != null) {
                                        pHealth.addNewProcedureDate().setFullDate(Util.calDate(preventionDate));
                                        phSummary = Util.addSummary(phSummary, "Date", preventionDate);
                                    }

                                    String description = prevType;
                                    phSummary = Util.addSummary("Procedure", prevType);

                                    String refused = (String) prevMap.get("refused");
                                    if (StringUtils.filled(refused) && !refused.equals("0")) {
                                        if (refused.equals("1")) refused = "Refused";
                                        if (refused.equals("2")) refused = "Ineligible";
                                        description = Util.addLine(description, refused);
                                    }

                                    String extra = (String) extraData.get("result");
                                    if (StringUtils.filled(extra)) {
                                        description = Util.addLine(description, "Result:", extra);
                                        phSummary = Util.addSummary(phSummary, "Result", extra);
                                    }
                                    extra = (String) extraData.get("reason");
                                    if (StringUtils.filled(extra)) {
                                        description = Util.addLine(description, "Reason:", extra);
                                        phSummary = Util.addSummary(phSummary, "Reason", extra);
                                    }
                                    pHealth.setPastHealthProblemDescriptionOrProcedures(description);

                                    extra = (String) extraData.get("comments");
                                    if (StringUtils.filled(extra)) {
                                        pHealth.setNotes(extra);
                                        phSummary = Util.addSummary(phSummary, "Comments", extra);
                                    }
                                    pHealth.setNotes(phSummary);
                                }
                            } else if (exImmunizations) {
                                imSummary = null;
                                cnt++;
                                Immunizations immu = patientRec.addNewImmunizations();

                                if (StringUtils.filled((String) extraData.get("manufacture")))
                                    immu.setManufacturer((String) extraData.get("manufacture"));
                                if (StringUtils.filled((String) extraData.get("lot")))
                                    immu.setLotNumber((String) extraData.get("lot"));
                                if (StringUtils.filled((String) extraData.get("din"))) {
                                    cdsDt.Code immuCode = immu.addNewImmunizationCode();
                                    immuCode.setCodingSystem("DIN");
                                    immuCode.setValue((String) extraData.get("din"));
                                    imSummary = Util.addSummary(imSummary, "DIN", (String) extraData.get("din"));
                                }
                                if (StringUtils.filled((String) extraData.get("route")))
                                    immu.setRoute((String) extraData.get("route"));
                                if (StringUtils.filled((String) extraData.get("location")))
                                    immu.setSite((String) extraData.get("location"));
                                if (StringUtils.filled((String) extraData.get("dose")))
                                    immu.setDose((String) extraData.get("dose"));
                                if (StringUtils.filled((String) extraData.get("comments")))
                                    immu.setNotes((String) extraData.get("comments"));

                                prevType = Util.getImmunizationType(prevType);
                                if (cdsDt.ImmunizationType.Enum.forString(prevType) != null) {
                                    immu.setImmunizationType(cdsDt.ImmunizationType.Enum.forString(prevType));
                                } else {
                                    exportError.add("Error! No matching type for Immunization " + prevMap.get("type") + " for Patient " + demoNo + " (" + (cnt) + ")");
                                }

                                if (StringUtils.filled((String) extraData.get("name"))) {
                                    immu.setImmunizationName((String) extraData.get("name"));
                                } else {
                                    exportError.add("Warning! Name for immunization not defined " + prevType + " for Patient " + demoNo + " (" + (cnt) + ")");
                                    if (StringUtils.filled(prevType)) {
                                        immu.setImmunizationName(prevType);
                                        imSummary = Util.addSummary("Immunization Name", prevType);
                                    } else immu.setImmunizationName("");
                                }
                                addOneEntry(IMMUNIZATION);

                                String refused = (String) prevMap.get("refused");
                                if (StringUtils.empty(refused)) {
                                    immu.addNewRefusedFlag();
                                    exportError.add("Error! No Refused Flag for Patient " + demoNo + " (" + (cnt) + ")");
                                } else {
                                    immu.addNewRefusedFlag().setBoolean(Util.convert10toboolean(refused));
                                    imSummary = Util.addSummary(imSummary, "Refused Flag", Util.convert10toboolean(refused) ? "Y" : "N");
                                }

                                String preventionDate = (String) prevMap.get("prevention_date");
                                if (UtilDateUtilities.StringToDate(preventionDate) != null) {
                                    immu.addNewDate().setFullDate(Util.calDate(preventionDate));
                                    imSummary = Util.addSummary(imSummary, "Date", preventionDate);
                                } else { // partial date
                                    String dateFormat = partialDateDao.getFormat(PartialDate.PREVENTION, Integer.parseInt((String) prevMap.get("id")), PartialDate.PREVENTION_PREVENTIONDATE);
                                    String sdfFormat = getSimpleDateFormatFromPatientDateFormat(dateFormat);
                                    if (UtilDateUtilities.StringToDate(preventionDate, sdfFormat) != null) {
                                        Date prevDate = UtilDateUtilities.StringToDate(preventionDate, sdfFormat);
                                        Util.putPartialDate(immu.addNewDate(), prevDate, dateFormat);
                                        imSummary = Util.addSummary(imSummary, "Date", partialDateDao.getDatePartial(prevDate, dateFormat));
                                    } else {
                                        logger.error("Failed to export immunization date.");
                                    }
                                }

                                imSummary = Util.addSummary(imSummary, "Manufacturer", immu.getManufacturer());
                                imSummary = Util.addSummary(imSummary, "Lot No", immu.getLotNumber());
                                imSummary = Util.addSummary(imSummary, "Route", immu.getRoute());
                                imSummary = Util.addSummary(imSummary, "Site", immu.getSite());
                                imSummary = Util.addSummary(imSummary, "Dose", immu.getDose());
                                imSummary = Util.addSummary(imSummary, "Notes", immu.getNotes());

                                if (StringUtils.empty(imSummary)) {
                                    exportError.add("Error! No Category Summary Line (Immunization) for Patient " + demoNo + " (" + (cnt) + ")");
                                }

                                ResidualInformation residualInformation = Util.fillResidualInfoSummary(imSummary);
                                if (residualInformation != null) {
                                    immu.addNewResidualInfo().set(residualInformation);
                                }
                                //	immu.setCategorySummaryLine(StringUtils.noNull(imSummary));
                            }
                        }

                        if (exMedicationsAndTreatments) {
                            // MEDICATIONS & TREATMENTS
                            RxPrescriptionData prescriptData = new RxPrescriptionData();
                            RxPrescriptionData.Prescription[] arr = null;
                            String annotation = null;
                            arr = prescriptData.getPrescriptionsByPatientForExport(Integer.parseInt(demoNo));
                            for (int p = 0; p < arr.length; p++) {
                                MedicationsAndTreatments medi = patientRec.addNewMedicationsAndTreatments();
                                String mSummary = "";
                                if (arr[p].getWrittenDate() != null) {
                                    String dateFormat = partialDateDao.getFormat(PartialDate.DRUGS, arr[p].getDrugId(), PartialDate.DRUGS_WRITTENDATE);
                                    Util.putPartialDate(medi.addNewPrescriptionWrittenDate(), arr[p].getWrittenDate(), dateFormat);
                                    mSummary = Util.addSummary("Prescription Written Date", partialDateDao.getDatePartial(arr[p].getWrittenDate(), dateFormat));
                                }
                                if (arr[p].getRxDate() != null) {
                                    //medi.addNewStartDate().setFullDate(Util.calDate(arr[p].getRxDate()));
                                    //mSummary = Util.addSummary(mSummary,"Start Date",UtilDateUtilities.DateToString(arr[p].getRxDate(),"yyyy-MM-dd"));
                                    String dateFormat = partialDateDao.getFormat(PartialDate.DRUGS, arr[p].getDrugId(), PartialDate.DRUGS_STARTDATE);
                                    Util.putPartialDate(medi.addNewStartDate(), arr[p].getRxDate(), dateFormat);
                                    mSummary = Util.addSummary("Start Date", partialDateDao.getDatePartial(arr[p].getRxDate(), dateFormat));
                                }
                                String regionalId = arr[p].getRegionalIdentifier();
                                if (StringUtils.filled(regionalId)) {
                                    medi.setDrugIdentificationNumber(regionalId);
                                    mSummary = Util.addSummary(mSummary, "DIN", regionalId);
                                }
                                String drugName = arr[p].getBrandName();
                                if (StringUtils.filled(drugName)) {
                                    if (drugName.length() > 120) {
                                        addResidualInformation(medi.addNewResidualInfo(), "string", "DrugName", drugName);
                                    }
                                    medi.setDrugName(StringUtils.maxLenString(drugName, 120, 100, "... (see residual)"));
                                    mSummary = Util.addSummary(mSummary, "Drug Name", drugName);
                                } else {
                                    drugName = arr[p].getCustomName();
                                    if (StringUtils.filled(drugName)) {
                                        medi.setDrugName(drugName);
                                        String description = arr[p].getCustomName() + " " + arr[p].getSpecialInstruction();
                                        if (description.length() > 2000) {
                                            medi.setDrugDescription(new String(arr[p].getCustomName() + " (see residuals) " + arr[p].getSpecialInstruction()).substring(0, 2000));
                                            //set residual
                                            ResidualInformation ri = medi.addNewResidualInfo();
                                            DataElement de = ri.addNewDataElement();
                                            de.setName("Drug Description");
                                            de.setDataType("string");
                                            de.setContent(description);
                                        } else {
                                            medi.setDrugDescription(description);
                                        }
                                        mSummary = Util.addSummary(mSummary, "Drug Description", drugName);
                                    } else {
                                        exportError.add("Error! No medication name for Patient " + demoNo + " (" + (p + 1) + ")");
                                    }
                                }
                                addOneEntry(MEDICATION);

                                DrugReasonDao drugReasonDao = (DrugReasonDao) SpringUtils.getBean(DrugReasonDao.class);
                                List<DrugReason> drugReasons = drugReasonDao.getReasonsForDrugID(arr[p].getDrugId(), true);
                                if (drugReasons.size() > 0 && StringUtils.filled(drugReasons.get(0).getCode()))
                                    medi.setProblemCode(drugReasons.get(0).getCode());

                                if (StringUtils.filled(arr[p].getDosage())) {
                                    String[] strength = arr[p].getDosage().split(" ");

                                    cdsDt.DrugMeasure drugM = medi.addNewStrength();
                                    if (Util.leadingNumWithFraction(strength[0]).equals(strength[0])) {//amount & unit separated by space
                                        drugM.setAmount(strength[0]);
                                        if (strength.length > 1) drugM.setUnitOfMeasure(strength[1]);
                                        else drugM.setUnitOfMeasure("unit"); //UnitOfMeasure cannot be null

                                    } else {//amount & unit not separated, probably e.g. 50mg / 2tablet
                                        if (strength.length > 1 && strength[1].equals("/")) {
                                            if (strength.length > 2) {
                                                String unit1 = Util.leadingNumWithFraction(strength[2]).equals("") ? "1" : Util.leadingNumWithFraction(strength[2]);
                                                String unit2 = Util.trailingTxt(strength[2]).equals("") ? "unit" : Util.trailingTxt(strength[2]);

                                                drugM.setAmount(Util.leadingNumWithFraction(strength[0]) + "/" + unit1);
                                                drugM.setUnitOfMeasure(Util.trailingTxt(strength[0]) + "/" + unit2);
                                            }
                                        } else {
                                            drugM.setAmount(Util.leadingNumWithFraction(strength[0]));
                                            drugM.setUnitOfMeasure(Util.trailingTxt(strength[0]));
                                        }
                                    }
                                    mSummary = Util.addSummary(mSummary, "Strength", drugM.getAmount() + " " + drugM.getUnitOfMeasure());
                                }

                                String drugForm = arr[p].getDrugForm();
                                if (StringUtils.filled(drugForm)) {
                                    medi.setForm(drugForm);
                                    mSummary = Util.addSummary(mSummary, "Form", drugForm);
                                }

                                //Process dosage export
                                Float dosageValue = arr[p].getTakeMin();
                                if (dosageValue == 0) { //takemin=0, try takemax
                                    dosageValue = arr[p].getTakeMax();
                                }
                                String drugUnit = StringUtils.noNull(arr[p].getUnit());

                                if (drugUnit.equalsIgnoreCase(getDosageUnit(arr[p].getDosage()))) {
                                    //drug unit should not be same as dosage unit
                                    //check drug form to see if it matches the following list

                                    if (StringUtils.containsIgnoreCase(drugForm, "capsule")) drugUnit = "capsule";
                                    else if (StringUtils.containsIgnoreCase(drugForm, "drop")) drugUnit = "drop";
                                    else if (StringUtils.containsIgnoreCase(drugForm, "dosing")) drugUnit = "dosing";
                                    else if (StringUtils.containsIgnoreCase(drugForm, "grobule")) drugUnit = "grobule";
                                    else if (StringUtils.containsIgnoreCase(drugForm, "granule")) drugUnit = "granule";
                                    else if (StringUtils.containsIgnoreCase(drugForm, "patch")) drugUnit = "patch";
                                    else if (StringUtils.containsIgnoreCase(drugForm, "pellet")) drugUnit = "pellet";
                                    else if (StringUtils.containsIgnoreCase(drugForm, "pill")) drugUnit = "pill";
                                    else if (StringUtils.containsIgnoreCase(drugForm, "tablet")) drugUnit = "tablet";

                                    if (drugUnit.equals(arr[p].getUnit())) {
                                        //drugUnit not changed by the above
                                        //export dosage as "take * dosageValue"
                                        dosageValue *= getDosageValue(arr[p].getDosage());
                                    }
                                }

                                //export dosage
                                medi.setDosage(dosageValue.toString());
                                if (StringUtils.filled(drugUnit)) medi.setDosageUnitOfMeasure(drugUnit);
                                mSummary = Util.addSummary(mSummary, "Dosage", dosageValue + " " + drugUnit);

                                if (StringUtils.filled(arr[p].getSpecialInstruction()) && medi.getDrugDescription() != null) {
                                    String[] parts = arr[p].getSpecial().split("\n");
                                    if (parts.length == 4) {
                                        medi.setPrescriptionInstructions(parts[1]);
                                        mSummary = Util.addSummary(mSummary, "Prescription Instructions", parts[1]);
                                    }
                                }
                                if (StringUtils.filled(arr[p].getSpecialInstruction()) && medi.getDrugDescription() == null) {
                                    medi.setPrescriptionInstructions(arr[p].getSpecialInstruction());
                                    mSummary = Util.addSummary(mSummary, "Prescription Instructions", arr[p].getSpecialInstruction());
                                }

                                if (StringUtils.filled(arr[p].getRoute())) {
                                    medi.setRoute(arr[p].getRoute());
                                    mSummary = Util.addSummary(mSummary, "Route", arr[p].getRoute());
                                }
                                if (StringUtils.filled(arr[p].getFreqDisplay())) {
                                    medi.setFrequency(arr[p].getFreqDisplay());
                                    mSummary = Util.addSummary(mSummary, "Frequency", arr[p].getFreqDisplay());
                                }
                                String duration = arr[p].getDuration();
                                if (StringUtils.filled(duration)) {
                                    String durunit = StringUtils.noNull(arr[p].getDurationUnit());
                                    Integer fctr = 1;
                                    if (durunit.equalsIgnoreCase("W")) fctr = 7;
                                    else if (durunit.equalsIgnoreCase("M")) fctr = 30;
                                    else if (durunit.equalsIgnoreCase("Y")) fctr = 365;

                                    if (NumberUtils.isDigits(duration)) {
                                        duration = String.valueOf(Integer.parseInt(duration) * fctr);
                                        medi.setDuration(duration);
                                        mSummary = Util.addSummary(mSummary, "Duration", duration + " Day(s)");
                                    }
                                }
                                if (StringUtils.filled(arr[p].getQuantity())) {
                                    medi.setQuantity(arr[p].getQuantity());
                                    mSummary = Util.addSummary(mSummary, "Quantity", arr[p].getQuantity());
                                }

                                if (arr[p].getNosubs()) medi.setSubstitutionNotAllowed("Y");
                                else medi.setSubstitutionNotAllowed("N");
                                mSummary = Util.addSummary(mSummary, "Substitution not Allowed", arr[p].getNosubs() ? "Yes" : "No");

                                if (StringUtils.filled(medi.getDrugName()) || StringUtils.filled(medi.getDrugIdentificationNumber())) {
                                    medi.setNumberOfRefills(String.valueOf(arr[p].getRepeat()));
                                    mSummary = Util.addSummary(mSummary, "Number of Refills", String.valueOf(arr[p].getRepeat()));
                                }
                                if (StringUtils.filled(arr[p].getETreatmentType())) {
                                    medi.setTreatmentType(arr[p].getETreatmentType());
                                    mSummary = Util.addSummary(mSummary, "Treatment Type", arr[p].getETreatmentType());
                                }
                                if (StringUtils.filled(arr[p].getRxStatus())) {
                                    medi.setPrescriptionStatus(arr[p].getRxStatus());
                                    mSummary = Util.addSummary(mSummary, "Prescription Status", arr[p].getRxStatus());
                                }
                                if (StringUtils.filled(arr[p].getDispenseInterval())) {
                                    medi.setDispenseInterval(String.valueOf(arr[p].getDispenseInterval()));
                                    mSummary = Util.addLine(mSummary, "Dispense Interval", arr[p].getDispenseInterval().toString());
                                }
                                if (arr[p].getRefillDuration() != null) {
                                    medi.setRefillDuration(String.valueOf(arr[p].getRefillDuration()));
                                    mSummary = Util.addSummary(mSummary, "Refill Duration", arr[p].getRefillDuration().toString());
                                }
                                if (arr[p].getRefillQuantity() != null) {
                                    medi.setRefillQuantity(String.valueOf(arr[p].getRefillQuantity()));
                                    mSummary = Util.addSummary(mSummary, "Refill Quantity", arr[p].getRefillQuantity().toString());
                                }

                                Boolean isLongTerm = arr[p].getLongTerm();
                                String longTerm = "No";
                                if (isLongTerm == null) {
                                    longTerm = "Unknown";
                                } else if (isLongTerm) {
                                    longTerm = "Yes";
                                }
                                if (isLongTerm != null) {
                                    medi.addNewLongTermMedication().setBoolean(arr[p].isLongTerm());
                                }
                                mSummary = Util.addSummary(mSummary, "Long Term Medication", longTerm);

                                Boolean isPastMed = arr[p].getPastMed();
                                String pastMed = "No";
                                if (isPastMed == null) {
                                    pastMed = "Unknown";
                                } else if (isPastMed) {
                                    pastMed = "Yes";
                                }
                                //TODO change the library class so that it can handle null values.
                                if (isPastMed != null) {
                                    medi.addNewPastMedications().setBoolean(arr[p].isPastMed());
                                }
                                mSummary = Util.addSummary(mSummary, "Past Medcation", pastMed);

                                if (arr[p].getPatientCompliance() != null) {
                                    YnIndicator pc = medi.addNewPatientCompliance();
                                    Enum patientCompliance = arr[p].getPatientCompliance() ? cdsDt.YnIndicatorsimple.Y : cdsDt.YnIndicatorsimple.N;
                                    pc.setYnIndicatorsimple(patientCompliance);
                                    mSummary = Util.addSummary(mSummary, "Patient Compliance", arr[p].getPatientCompliance().toString());
                                }

                                String outsideProviderName = arr[p].getOutsideProviderName();
                                if (StringUtils.filled(outsideProviderName)) {
                                    MedicationsAndTreatments.PrescribedBy pcb = medi.addNewPrescribedBy();
                                    String ohip = arr[p].getOutsideProviderOhip();
                                    if (ohip != null && ohip.trim().length() <= 6)
                                        pcb.setOHIPPhysicianId(ohip.trim());
                                    Util.writeNameSimple(pcb.addNewName(), outsideProviderName);
                                    mSummary = Util.addSummary(mSummary, "Prescribed by", StringUtils.noNull(outsideProviderName));
                                } else {
                                    String prescribeProvider = arr[p].getProviderNo();
                                    if (StringUtils.filled(prescribeProvider)) {
                                        MedicationsAndTreatments.PrescribedBy pcb = medi.addNewPrescribedBy();
                                        ProviderData prvd = new ProviderData(prescribeProvider);
                                        String ohip = prvd.getOhip_no();
                                        if (ohip != null && ohip.trim().length() <= 6)
                                            pcb.setOHIPPhysicianId(ohip.trim());
                                        Util.writeNameSimple(pcb.addNewName(), prvd.getFirst_name(), prvd.getLast_name());
                                        mSummary = Util.addSummary(mSummary, "Prescribed by", StringUtils.noNull(prvd.getFirst_name()) + " " + StringUtils.noNull(prvd.getLast_name()));
                                    }
                                }

                                // TODO: Can this be null for Y,N,unknown?
                                String data = arr[p].isNonAuthoritative() ? "Y" : "N";
                                medi.setNonAuthoritativeIndicator(data);
                                mSummary = Util.addSummary(mSummary, "Non-Authoritative", data);

                                if (StringUtils.filled(String.valueOf(arr[p].getDrugId()))) {
                                    medi.setPrescriptionIdentifier(String.valueOf(arr[p].getDrugId()));
                                    mSummary = Util.addSummary(mSummary, "Prescription Identifier", medi.getPrescriptionIdentifier());
                                }

                                if (StringUtils.filled(String.valueOf(arr[p].getPriorRxProtocol()))) { // PriorRxProtocol should be Prior Prescription Reference
                                    medi.setPriorPrescriptionReferenceIdentifier(arr[p].getPriorRxProtocol());
                                    mSummary = Util.addSummary(mSummary, "Prior Prescription Reference Identifier", medi.getPriorPrescriptionReferenceIdentifier());
                                }

                                if (StringUtils.filled(arr[p].getProtocol())) {
                                    medi.setProtocolIdentifier(arr[p].getProtocol());
                                    mSummary = Util.addSummary(mSummary, "Prior Prescription Reference Identifier", arr[p].getProtocol());
                                }

                                if (StringUtils.filled(arr[p].getComment())) {
                                    medi.setNotes(arr[p].getComment());
                                    mSummary = Util.addSummary(mSummary, "Notes", arr[p].getComment());
                                } else { // can't have more than one note.
                                    annotation = getNonDumpNote(CaseManagementNoteLink.DRUGS, (long) arr[p].getDrugId(), null);
                                    if (StringUtils.filled(annotation)) {
                                        medi.setNotes(annotation);
                                        mSummary = Util.addSummary(mSummary, "Notes", annotation);
                                    }
                                }

                                if (StringUtils.empty(mSummary))
                                    exportError.add("Error! No Category Summary Line (Medications & Treatments) for Patient " + demoNo + " (" + (p + 1) + ")");
                                //	medi.setCategorySummaryLine(mSummary);
                            }
                            arr = null;
                        }

                        if (exLaboratoryResults) {
                            // LABORATORY RESULTS

                            //get lab readings from hl7 tables
                            List<Object[]> infos = hl7TxtInfoDao.findByDemographicId(Integer.valueOf(demoNo));
                            for (Object[] info : infos) {
                                Hl7TextInfo hl7TxtInfo = (Hl7TextInfo) info[0];
                                Hl7TextMessage hl7TextMessage = hl7TxtMssgDao.find(hl7TxtInfo.getLabNumber());
                                if (hl7TextMessage == null) continue;

                                String hl7Body = new String(Base64.decodeBase64(hl7TextMessage.getBase64EncodedeMessage()));
                                if (!StringUtils.filled(hl7Body)) continue;

                                MessageHandler h = Factory.getHandler(hl7TextMessage.getType(), hl7Body);
                                if (h == null) continue;

                                // a lab that only carries files (PDF) goes to Reports, its OBX values are not lab results
                                boolean embeddedContent = h.isEmbeddedContent();
                                String testNameReportedByLab = null;
                                String comments = null;
                                for (int i = 0; i < h.getOBRCount(); i++) {
                                    for (int j = 0; j < h.getOBXCount(i); j++) {
                                        String result = getLabResult(h, i, j);
                                        comments = null;
                                        testNameReportedByLab = h.getOBXName(i, j);
                                        for (int k = 0; k < h.getOBXCommentCount(i, j); k++) {
                                            comments = Util.addLine(comments, h.getOBXComment(i, j, k));
                                        }

                                        // an ED observation is a file even when the lab also has normal results;
                                        // one without a file still exports its comments as a lab result
                                        if ((embeddedContent || "ED".equals(h.getOBXValueType(i, j))) && StringUtils.filled(result)) {
                                            exportEmbeddedLabReport(patientRec.addNewReports(), h, testNameReportedByLab, result, comments, i, j, demoNo, hl7TxtInfo.getLabNumber(), tmpDir);
                                        } else if (StringUtils.filled(result) || StringUtils.filled(comments)) {
                                           exportLabResult(patientRec, hl7TextMessage, hl7TxtInfo, h, testNameReportedByLab, result, comments, demoNo, i, j);
                                        }
                                    }

                                    if (!h.getMsgType().equals("PFHT")) {
                                        testNameReportedByLab = null;
                                        for (int k=0; k < h.getOBRCommentCount(i); k++) {
                                            if (h.getOBXName(i, 0).equals("")) { testNameReportedByLab = h.getOBRName(i); }
                                            comments = h.getOBRComment(i, k);
                                            if (StringUtils.filled(comments)) {
                                                comments = comments.replace("<br />", "\\.br\\");
                                            }
                                            exportLabResult(patientRec, hl7TextMessage, hl7TxtInfo, h, testNameReportedByLab, "-", comments, demoNo, i, 0);
                                        }
                                    }
                                }
                            }

				/*
				//get lab readings from measurements table
				List<LabMeasurements> labMeaList = ImportExportMeasurements.getLabMeasurements(demoNo);
				for (LabMeasurements labMea : labMeaList) {
					LaboratoryResults labResults = patientRec.addNewLaboratoryResults();
					exportLabResult(labMea, labResults, demoNo);

					String lab_no = labMea.getExtVal("lab_no");
					if (StringUtils.filled(lab_no)) {
						Hl7TextMessage hl7TextMessage = hl7TxtMssgDao.find(Integer.valueOf(lab_no));
						String hl7Body = new String(Base64.decodeBase64(hl7TextMessage.getBase64EncodedeMessage()));
						MessageHandler h = Factory.getHandler(hl7TextMessage.getType(), hl7Body);
						for (int i=0; i<h.getOBRCount(); i++) {
							for (int j=0; j<h.getOBXCount(i); j++) {
								if (StringUtils.filled(h.getOBXResult(i, j))) continue; //skip entries with result

								String commentAsResult = null;
								for (int k=0; k<h.getOBXCommentCount(i, j); k++) {
									commentAsResult = Util.addLine(commentAsResult, h.getOBXComment(i, j, k));
								}

								if (StringUtils.filled(commentAsResult)) {
									HashMap<String,String> labMeaValues = new HashMap<String,String>();

									labMeaValues.put("identifier", h.getOBXIdentifier(i, j));
									labMeaValues.put("name", h.getOBXName(i, j));
									labMeaValues.put("labname", h.getPatientLocation());
									labMeaValues.put("datetime", h.getTimeStamp(i, j));
									labMeaValues.put("abnormal", h.getOBXAbnormalFlag(i, j));
									labMeaValues.put("measureData", commentAsResult);
									labMeaValues.put("unit", h.getOBXUnits(i, j));
									labMeaValues.put("accession", h.getAccessionNum());
									labMeaValues.put("range", h.getOBXReferenceRange(i, j));
									labMeaValues.put("request_datetime", h.getRequestDate(i));
									labMeaValues.put("olis_status", h.getOBXResultStatus(i, j));
									labMeaValues.put("lab_no", lab_no);
									labMeaValues.put("other_id", i+"-"+j);

									LaboratoryResults labResults2 = patientRec.addNewLaboratoryResults();
									exportLabResult(labMeaValues, labResults2, demoNo);
								}
							}
						}
					}
				}
				*/
                        }

                        if (exAppointments) {
                            // APPOINTMENTS
                            OscarAppointmentDao appointmentDao = SpringUtils.getBean(OscarAppointmentDao.class);
                            List<Object[]> results = appointmentDao.export_appt(Integer.parseInt(demoNo));
                            Appointment ap = null;
                            for (int j = 0; j < results.size(); j++) {
                                ap = (Appointment) results.get(j)[0];
                                Provider p = (Provider) results.get(j)[1];

                                Appointments aptm = patientRec.addNewAppointments();
                                cdsDt.DateFullOrPartial apDate = aptm.addNewAppointmentDate();
                                apDate.setFullDate(Util.calDate(ap.getAppointmentDate()));
                                if (ap.getAppointmentDate() == null) {
                                    exportError.add("Error! No Appointment Date (" + j + ") for Patient " + demoNo);
                                }

                                String startTime = ConversionUtils.toTimeString(ap.getStartTime());
                                aptm.setAppointmentTime(Util.calDateTZD(ap.getStartTime()));
                                addOneEntry(APPOINTMENT);
                                if (UtilDateUtilities.StringToDate(startTime, "HH:mm:ss") == null) {
                                    exportError.add("Error! No Appointment Time (" + (j + 1) + ") for Patient " + demoNo);
                                }

                                long dLong = (ap.getEndTime().getTime() - ap.getStartTime().getTime()) / 60000 + 1;
                                BigInteger duration = BigInteger.valueOf(dLong); //duration in minutes
                                if (duration.doubleValue() > 0) {
                                    aptm.setDuration(duration);
                                }

                                if (StringUtils.filled(ap.getStatus())) {
                                    ApptStatusData asd = new ApptStatusData();
                                    asd.setApptStatus(ap.getStatus());
                                    String msg = null;
                                    if (strEditable != null && strEditable.equalsIgnoreCase("yes"))
                                        msg = asd.getTitle();
                                    else
                                        msg = getText(asd.getTitle());

                                    if (StringUtils.filled(msg)) {
                                        aptm.setAppointmentStatus(msg);
                                    } else {
                                        exportError.add("Error! No matching message for appointment status code: " + ap.getStatus());
                                    }
                                }
                                if (StringUtils.filled(ap.getReason())) {
                                    aptm.setAppointmentPurpose(ap.getReason());
                                }
                                if (StringUtils.filled(p.getFirstName()) || StringUtils.filled(p.getLastName())) {
                                    Appointments.Provider prov = aptm.addNewProvider();

                                    if (StringUtils.filled(p.getOhipNo()) && p.getOhipNo().length() <= 6)
                                        prov.setOHIPPhysicianId(p.getOhipNo());
                                    Util.writeNameSimple(prov.addNewName(), p.getFirstName(), p.getLastName());
                                }
                                if (StringUtils.filled(ap.getNotes())) {
                                    aptm.setAppointmentNotes(ap.getNotes());
                                }
                            }
                        }

                        if (exReportsReceived) {
                            // REPORTS RECEIVED
                            ArrayList<EDoc> edoc_list = EDocUtil.listDemoDocs(loggedInInfo, demoNo);
                            for (int j = 0; j < edoc_list.size(); j++) {
                                exportDocumentReport(patientRec, edoc_list.get(j), demoNo, j, tmpDir);
                            }

                            //HRM reports
                            List<HRMDocumentToDemographic> hrmDocToDemographics = hrmDocToDemographicDao.findByDemographicNo(demoNo);
                            for (HRMDocumentToDemographic hrmDocToDemographic : hrmDocToDemographics) {
                                String hrmDocumentId = hrmDocToDemographic.getHrmDocumentId() + "";
                                List<HRMDocument> hrmDocs = hrmDocDao.findById(Integer.valueOf(hrmDocumentId));
                                for (HRMDocument hrmDoc : hrmDocs) {
                                    String reportFile = hrmDoc.getReportFile();
                                    if (StringUtils.empty(reportFile)) continue;

                                    File hrmFile = new File(reportFile);

                                    //check the DOCUMENT_DIR
                                    if (!hrmFile.exists()) {
                                        String place = OscarProperties.getInstance().getDocumentDirectory();
                                        reportFile = place + File.separator + reportFile;
                                        hrmFile = new File(reportFile);
                                    }

                                    if (!hrmFile.exists()) {
                                        exportError.add("Error! HRM report file '" + reportFile + "' does not exist! HRM report not exported.");
                                        logger.error("Error! HRM report file '" + reportFile + "' does not exist! HRM report not exported.");
                                        continue;
                                    }

                                    ReadHRMFile hrm = new ReadHRMFile(reportFile);
                                    for (int i = 0; i < hrm.getReportsReceivedTotal(); i++) {
                                        Reports rpr = patientRec.addNewReports();

                                        //Message Unique ID
                                        if (hrm.getTransactionMessageUniqueID(i) != null)
                                            rpr.setMessageUniqueID(hrm.getTransactionMessageUniqueID(i));

                                        HashMap<String, String> reportAuthor = hrm.getReportAuthorPhysician(i);
                                        HashMap<String, Object> reportContent = hrm.getReportContent(i);
                                        HashMap<String, String> reportStrings = hrm.getReportStrings(i);
                                        HashMap<String, Calendar> reportDates = hrm.getReportDates(i);

                                        if (reportAuthor != null) {
                                            if (StringUtils.filled(reportAuthor.get("firstname")) && StringUtils.filled(reportAuthor.get("lastname"))) {
                                                cdsDt.PersonNameSimple author = rpr.addNewSourceAuthorPhysician().addNewAuthorName();
                                                if (StringUtils.filled(reportAuthor.get("firstname")))
                                                    author.setFirstName(reportAuthor.get("firstname"));
                                                if (StringUtils.filled(reportAuthor.get("lastname")))
                                                    author.setLastName(reportAuthor.get("lastname"));
                                            } else {
                                                if (StringUtils.filled(reportAuthor.get("firstname"))) {
                                                    rpr.addNewSourceAuthorPhysician().setAuthorFreeText(reportAuthor.get("firstname"));
                                                }
                                                if (StringUtils.filled(reportAuthor.get("lastname"))) {
                                                    rpr.addNewSourceAuthorPhysician().setAuthorFreeText(reportAuthor.get("lastname"));
                                                }
                                            }

                                        }

                                        if (reportContent != null) {
                                            if (reportContent.get("textcontent") != null) {
                                                cdsDt.ReportContent content = rpr.addNewContent();
                                                content.setTextContent((String) reportContent.get("textcontent"));
                                            } else if (reportContent.get("media") != null) {
                                                cdsDt.ReportContent content = rpr.addNewContent();
                                                content.setMedia((byte[]) reportContent.get("media"));
                                            }
                                        }

                                        String reviewerId = null;
                                        Calendar reviewDate = null;

                                        if (reportStrings != null) {
                                            //Format
                                            if (reportStrings.get("format") != null) {
                                                if (reportStrings.get("format").equalsIgnoreCase("Text")) {
                                                    rpr.setFormat(cdsDt.ReportFormat.TEXT);
                                                } else {
                                                    rpr.setFormat(cdsDt.ReportFormat.BINARY);
                                                }
                                            } else {
                                                if (rpr.getContent().getMedia() != null)
                                                    rpr.setFormat(cdsDt.ReportFormat.BINARY);
                                                else rpr.setFormat(cdsDt.ReportFormat.TEXT);
                                                exportError.add("Error! No Format for HRM report! Patient " + demoNo + " (" + (i + 1) + ")");
                                            }

                                            //Class
                                            if (reportStrings.get("class") != null) {
                                                rpr.setClass1(cdsDt.ReportClass.Enum.forString(formatHrmEnum(reportStrings.get("class"))));

                                            } else {
                                                rpr.setClass1(cdsDt.ReportClass.OTHER_LETTER);
                                                exportError.add("Error! No Class for HRM report! Export as 'Other Letter'. Patient " + demoNo + " (" + (i + 1) + ")");
                                            }

                                            //Media
                                            if (reportStrings.get("media") != null) {
                                                rpr.setMedia(cdsDt.ReportMedia.Enum.forString(formatHrmEnum(reportStrings.get("media"))));
                                            }

                                            //Subclass
                                            if (reportStrings.get("subclass") != null) {
                                                rpr.setSubClass(reportStrings.get("subclass"));
                                            }

                                            //File extension & version
                                            if (reportStrings.get("fileextension&version") != null) {
                                                rpr.setFileExtensionAndVersion(reportStrings.get("fileextension&version"));
                                            }

                                            //HRM Result Status
                                            if (reportStrings.get("resultstatus") != null) {
                                                rpr.setHRMResultStatus(reportStrings.get("resultstatus"));
                                            }

                                            //Sending Facility ID
                                            if (reportStrings.get("sendingfacility") != null) {
                                                rpr.setSendingFacilityId(reportStrings.get("sendingfacility"));
                                            }

                                            //Sending Facility Report Number
                                            if (reportStrings.get("sendingfacilityreportnumber") != null) {
                                                rpr.setSendingFacilityReport(reportStrings.get("sendingfacilityreportnumber"));
                                            } else {
                                                if (hrmDoc.getSourceFacilityReportNo() != null) {
                                                    rpr.setSendingFacilityReport(hrmDoc.getSourceFacilityReportNo());
                                                }
                                            }

                                            //Reviewing OHIP Physician ID
                                            reviewerId = reportStrings.get("reviewingohipphysicianid");
                                        }

                                        //report dates
                                        if (reportDates != null) {
                                            if (reportDates.get("eventdatetime") != null) {
                                                rpr.addNewEventDateTime().setFullDateTime(reportDates.get("eventdatetime"));
                                            }
                                            if (reportDates.get("receiveddatetime") != null) {
                                                rpr.addNewReceivedDateTime().setFullDateTime(reportDates.get("receiveddatetime"));
                                            }
                                            reviewDate = reportDates.get("revieweddatetime");
                                        }

                                        //Source Facility
                                        if (hrmDoc.getSourceFacility() != null) {
                                            rpr.setSourceFacility(hrmDoc.getSourceFacility());
                                        }

                                        ProviderDao providerDao = SpringUtils.getBean(ProviderDao.class);
                                        HRMDocumentToProviderDao hrmDocumentToProviderDao = SpringUtils.getBean(HRMDocumentToProviderDao.class);
                                        for (HRMDocumentToProvider hrmDocumentToProvider : hrmDocumentToProviderDao.findByHrmDocumentId(Integer.parseInt(hrmDocumentId))) {
                                            if (hrmDocumentToProvider.getSignedOff() != null && hrmDocumentToProvider.getSignedOff() == 1) {
                                                ReportReviewed reviewed = rpr.addNewReportReviewed();
                                                providerCache.computeIfAbsent(hrmDocumentToProvider.getProviderNo(), id -> providerManager.getProvider(loggedInInfo, id));
                                                Provider provider = providerCache.get(hrmDocumentToProvider.getProviderNo());
                                                PersonNameSimple pns = reviewed.addNewName();
                                                pns.setLastName(provider.getLastName());
                                                pns.setFirstName(provider.getFirstName());
                                                reviewed.setReviewingOHIPPhysicianId(provider.getOhipNo());
                                                Calendar reviewCal = Calendar.getInstance();
                                                reviewCal.setTime(hrmDocumentToProvider.getSignedOffTimestamp());
                                                reviewed.addNewDateTimeReportReviewed().setFullDate(reviewCal);
                                            }
                                        }
							/*
							//reviewing info
							if (reviewerId!=null && reviewDate!=null) {
								ReportReviewed reviewed = rpr.addNewReportReviewed();
								reviewed.addNewName();
								reviewed.setReviewingOHIPPhysicianId(reviewerId);
								reviewed.addNewDateTimeReportReviewed().setFullDate(reviewDate);
							}*/

                                        //Notes
                                        List<HRMDocumentComment> comments = hrmDocCommentDao.getCommentsForDocument(Integer.parseInt(hrmDocumentId));
                                        String notes = null;
                                        for (HRMDocumentComment comment : comments) {
                                            notes = Util.addLine(notes, comment.getComment());
                                        }
                                        if (StringUtils.filled(notes)) rpr.setNotes(notes);

                                        //OBR Content
                                        for (int j = 0; j < hrm.getReportOBRContentTotal(i); j++) {
                                            HashMap<String, String> obrStrings = hrm.getReportOBRStrings(i, j);
                                            Calendar obrObservationDateTime = hrm.getReportOBRObservationDateTime(i, j);

                                            OBRContent obrContent = rpr.addNewOBRContent();

                                            if (obrStrings != null) {

                                                //Accompanying Description
                                                if (obrStrings.get("accompanyingdescription") != null) {
                                                    obrContent.setAccompanyingDescription(obrStrings.get("accompanyingdescription"));
                                                }

                                                //Accompanying Mnemonic
                                                if (obrStrings.get("accompanyingmnemonic") != null) {
                                                    obrContent.setAccompanyingMnemonic(obrStrings.get("accompanyingmnemonic"));
                                                }

                                                //Accompanying Subclass
                                                if (obrStrings.get("accompanyingsubclass") != null) {
                                                    obrContent.setAccompanyingSubClass(obrStrings.get("accompanyingsubclass"));
                                                }
                                            }

                                            //OBR Observation Datetime
                                            if (obrObservationDateTime != null) {
                                                obrContent.addNewObservationDateTime().setFullDateTime(obrObservationDateTime);
                                            }
                                        }
                                    }
                                }
                            }

                            //eForms
                            exportEformReports(patientRec, loggedInInfo, demoNo, tmpDir);

                            //consultation requests
                            exportConsultationReports(patientRec, loggedInInfo, demoNo, tmpDir);

                            //patient forms such as AR and WCB
                            exportPatientFormReports(patientRec, loggedInInfo, demoNo, tmpDir);
                        }

                        if (exCareElements) {
                            //CARE ELEMENTS
                            List<Measurements> measList = ImportExportMeasurements.getMeasurements(demoNo);
                            CareElements careElm = null;
                            if (measList.size() > 0) careElm = patientRec.addNewCareElements();
                            for (Measurements meas : measList) {
                                if (meas.getType().equals("HT")) { //Height in cm
                                    cdsDt.Height height = careElm.addNewHeight();
                                    height.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Height (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    height.setHeight(meas.getDataField());
                                    height.setHeightUnit(cdsDt.Height.HeightUnit.CM);
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("WT") && StringUtils.noNull(meas.getMeasuringInstruction()).toLowerCase().startsWith("in kg")) { //Weight in kg
                                    cdsDt.Weight weight = careElm.addNewWeight();
                                    weight.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Weight (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    weight.setWeight(meas.getDataField());
                                    weight.setWeightUnit(cdsDt.Weight.WeightUnit.KG);
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("WAIS") || meas.getType().equals("WC")) { //Waist Circumference in cm
                                    cdsDt.WaistCircumference waist = careElm.addNewWaistCircumference();
                                    waist.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Waist Circumference (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    waist.setWaistCircumference(meas.getDataField());
                                    waist.setWaistCircumferenceUnit(cdsDt.WaistCircumference.WaistCircumferenceUnit.CM);
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("BP")) { //Blood Pressure
                                    cdsDt.BloodPressure bloodp = careElm.addNewBloodPressure();
                                    bloodp.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Blood Pressure (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    String[] sdbp = meas.getDataField().split("/");
                                    bloodp.setSystolicBP(sdbp[0]);
                                    bloodp.setDiastolicBP(sdbp[1]);
                                    bloodp.setBPUnit(cdsDt.BloodPressure.BPUnit.MM_HG);
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("POSK")) { //Packs of Cigarettes per day
                                    cdsDt.SmokingPacks smokp = careElm.addNewSmokingPacks();
                                    smokp.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Smoking Packs (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    try {
                                        smokp.setPerDay(new BigDecimal(meas.getDataField()));
                                    } catch (Exception e) {
                                        exportError.add("Error! Smoking Packs data null/invalid (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("SKST")) { //Smoking Status
                                    cdsDt.SmokingStatus smoks = careElm.addNewSmokingStatus();
                                    smoks.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Smoking Status (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    smoks.setStatus(Util.yn(meas.getDataField()));
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("SMBG")) { //Self Monitoring Blood Glucose
                                    cdsDt.SelfMonitoringBloodGlucose bloodg = careElm.addNewSelfMonitoringBloodGlucose();
                                    bloodg.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Self-monitoring Blood Glucose (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    bloodg.setSelfMonitoring(Util.yn(meas.getDataField()));
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("DMME")) { //Diabetes Education
                                    cdsDt.DiabetesEducationalSelfManagement des = careElm.addNewDiabetesEducationalSelfManagement();
                                    des.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Educational Self-management (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    des.setEducationalTrainingPerformed(Util.yn(meas.getDataField()));
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("SMCD")) { //Self Management Challenges
                                    cdsDt.DiabetesSelfManagementChallenges dsc = careElm.addNewDiabetesSelfManagementChallenges();
                                    dsc.setCodeValue(cdsDt.DiabetesSelfManagementChallenges.CodeValue.X_44941_3);
                                    dsc.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Self-management Challenges (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    dsc.setChallengesIdentified(Util.yn(meas.getDataField()));
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("MCCN")) { //Motivation Counseling Completed Nutrition
                                    cdsDt.DiabetesMotivationalCounselling dmc = careElm.addNewDiabetesMotivationalCounselling();
                                    dmc.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Motivational Counselling on Nutrition (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    dmc.setCounsellingPerformed(cdsDt.DiabetesMotivationalCounselling.CounsellingPerformed.NUTRITION);
                                    if (Util.yn(meas.getDataField()) == cdsDt.YnIndicatorsimple.N) {
                                        exportError.add("Patient " + demoNo + " didn't do Diabetes Counselling (Nutrition) on " + UtilDateUtilities.DateToString(meas.getDateObserved(), "yyyy-MM-dd"));
                                    }
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("MCCE")) { //Motivation Counseling Completed Exercise
                                    cdsDt.DiabetesMotivationalCounselling dmc = careElm.addNewDiabetesMotivationalCounselling();
                                    dmc.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Motivational Counselling on Exercise (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    dmc.setCounsellingPerformed(cdsDt.DiabetesMotivationalCounselling.CounsellingPerformed.EXERCISE);
                                    if (Util.yn(meas.getDataField()) == cdsDt.YnIndicatorsimple.N) {
                                        exportError.add("Patient " + demoNo + " didn't do Diabetes Counselling (Exercise) on " + UtilDateUtilities.DateToString(meas.getDateObserved(), "yyyy-MM-dd"));
                                    }
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("MCCS")) { //Motivation Counseling Completed Smoking Cessation
                                    cdsDt.DiabetesMotivationalCounselling dmc = careElm.addNewDiabetesMotivationalCounselling();
                                    dmc.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Motivational Counselling on Smoking Cessation (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    dmc.setCounsellingPerformed(cdsDt.DiabetesMotivationalCounselling.CounsellingPerformed.SMOKING_CESSATION);
                                    if (Util.yn(meas.getDataField()) == cdsDt.YnIndicatorsimple.N) {
                                        exportError.add("Patient " + demoNo + " didn't do Diabetes Counselling (Smoking Cessation) on " + UtilDateUtilities.DateToString(meas.getDateObserved(), "yyyy-MM-dd"));
                                    }
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("MCCO")) { //Motivation Counseling Completed Other
                                    cdsDt.DiabetesMotivationalCounselling dmc = careElm.addNewDiabetesMotivationalCounselling();
                                    dmc.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Motivational Counselling on Other Matters (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    dmc.setCounsellingPerformed(cdsDt.DiabetesMotivationalCounselling.CounsellingPerformed.OTHER);
                                    if (Util.yn(meas.getDataField()) == cdsDt.YnIndicatorsimple.N) {
                                        exportError.add("Patient " + demoNo + " didn't do Diabetes Counselling (Other) on " + UtilDateUtilities.DateToString(meas.getDateObserved(), "yyyy-MM-dd"));
                                    }
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("EYEE")) { //Dilated Eye Exam
                                    cdsDt.DiabetesComplicationScreening dcs = careElm.addNewDiabetesComplicationsScreening();
                                    dcs.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Complication Screening on Eye Exam (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    dcs.setExamCode(cdsDt.DiabetesComplicationScreening.ExamCode.X_32468_1);
                                    if (Util.yn(meas.getDataField()) == cdsDt.YnIndicatorsimple.N) {
                                        exportError.add("Patient " + demoNo + " didn't do Diabetes Complications Screening (Retinal Exam) on " + UtilDateUtilities.DateToString(meas.getDateObserved(), "yyyy-MM-dd"));
                                    }
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("FTE")) { //Foot Exam
                                    cdsDt.DiabetesComplicationScreening dcs = careElm.addNewDiabetesComplicationsScreening();
                                    dcs.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Complication Screening on Foot Exam (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    dcs.setExamCode(cdsDt.DiabetesComplicationScreening.ExamCode.X_11397_7);
                                    if (Util.yn(meas.getDataField()) == cdsDt.YnIndicatorsimple.N) {
                                        exportError.add("Patient " + demoNo + " didn't do Diabetes Complications Screening (Foot Exam) on " + UtilDateUtilities.DateToString(meas.getDateObserved(), "yyyy-MM-dd"));
                                    }
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("FTLS")) { // Foot Exam Test Loss of Sensation (Neurological Exam)
                                    cdsDt.DiabetesComplicationScreening dcs = careElm.addNewDiabetesComplicationsScreening();
                                    dcs.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Complication Screening on Neurological Exam (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    dcs.setExamCode(cdsDt.DiabetesComplicationScreening.ExamCode.X_67536_3);
                                    if (Util.yn(meas.getDataField()) == cdsDt.YnIndicatorsimple.N) {
                                        exportError.add("Patient " + demoNo + " didn't do Diabetes Complications Screening (Neurological Exam) on " + UtilDateUtilities.DateToString(meas.getDateObserved(), "yyyy-MM-dd"));
                                    }
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("CGSD")) { //Collaborative Goal Setting
                                    cdsDt.DiabetesSelfManagementCollaborative dsco = careElm.addNewDiabetesSelfManagementCollaborative();
                                    dsco.setDate(Util.calDate(meas.getDateObserved()));
                                    if (meas.getDateObserved() == null) {
                                        exportError.add("Error! No Date for Diabetes Self-management Collaborative Goal Setting (id=" + meas.getId() + ") for Patient " + demoNo);
                                    }
                                    dsco.setCodeValue(cdsDt.DiabetesSelfManagementCollaborative.CodeValue.X_44943_9);
                                    String documentedGoals = meas.getDataField();
                                    if (!StringUtils.empty(meas.getComments())) {
                                        documentedGoals = StringUtils.empty(documentedGoals)
                                            ? meas.getComments()
                                            : documentedGoals + " - " + meas.getComments();
                                    }
                                    dsco.setDocumentedGoals(documentedGoals);
                                    addOneEntry(CAREELEMENTS);
                                } else if (meas.getType().equals("HYPE")) { //Hypoglycemic Episodes
                                    if (StringUtils.isInteger(meas.getDataField().trim())) {
                                        cdsDt.HypoglycemicEpisodes he = careElm.addNewHypoglycemicEpisodes();
                                        he.setDate(Util.calDate(meas.getDateObserved()));
                                        if (meas.getDateObserved() == null) {
                                            exportError.add("Error! No Date for Hypoglycemic Episodes (id=" + meas.getId() + ") for Patient " + demoNo);
                                        }
                                        he.setNumOfReportedEpisodes(new BigInteger(meas.getDataField().trim()));
                                        addOneEntry(CAREELEMENTS);
                                    } else {
                                        exportError.add("Failed to export an entry for Hypoglycemic Episodes: " + meas.getDataField());
                                    }
                                }
                            }
                        }
                        exportNo++;


                        //export file to temp directory
                        try {
                            File directory = new File(tmpDir);
                            if (!directory.exists() || !directory.isDirectory()) {
                                //this would never happen
                                throw new Exception("Temporary Export Directory does not exist!");
                            }

                            //Standard format for xml exported file : PatientFN_PatientLN_PatientUniqueID_DOB (DOB: ddmmyyyy)
                            String expFile = demographic.getFirstName() + "_" + demographic.getLastName();
                            expFile += "_" + demoNo;
                            expFile += "_" + demographic.getDateOfBirth() + demographic.getMonthOfBirth() + demographic.getYearOfBirth();
                            files.add(PathValidationUtils.validatePath(expFile + ".xml", directory));
                            dirs.add(getProviderName(loggedInInfo, demographic.getProviderNo()));
                            for (File separateFile : patientSeparateFiles) {
                                separateFiles.add(separateFile);
                                separateDirs.add(dirs.get(dirs.size() - 1));
                            }
                        } catch (Exception e) {
                            logger.error("Error", e);
                        }
                        try (FileWriter fw = new FileWriter(files.get(files.size() - 1))) {
                            logger.info("Saving export document for demographic " + demoNo);
                            omdCdsDoc.save(fw, options);
                            fw.flush();

                            //omdCdsDoc.save(files.get(files.size()-1), options);

                        } catch (OutOfMemoryError oome) {
                            logger.error("Out of memory while saving export for demographic " + demoNo + ". Document may be too large.", oome);
                            throw new Exception("Export file is too large to process. Please contact support or try exporting with fewer records.");
                        } catch (IOException ex) {
                            logger.error("Error", ex);
                            throw new Exception("Cannot write .xml file(s) to export directory.\n Please check directory permissions.");
                        }
                    }

                    // Validate export against xsd
                    for (File f : files) {
                        Boolean valid = validateExport(f);
                        if (!valid) {
                            String msg = "Exported file " + f.getName() + " fails OntarioMD XSD validation";
                            logger.warn(msg);
                            exportError.add(msg);
                        } else {
                            logger.info("Exported file " + f.getName() + " is valid");
                        }

                    }

                    if (files.isEmpty()) {
                        logger.warn("no files to export");
                        return "fail";
                    }

                    //create ReadMe.txt & ExportEvent.log
                    files.add(makeReadMe(dirs, files));
                    dirs.add("");
                    files.add(makeExportLog(files.get(0).getParentFile()));
                    dirs.add("");
                    files.addAll(separateFiles);
                    dirs.addAll(separateDirs);

                    //zip all export files
//
//	if (setName!=null) zipName = "export_"+setName.replace(" ","")+"_"+UtilDateUtilities.getToday("yyyyMMddHHmmss")+".pgp";
                    String zipName = exportZipName(loggedInInfo, files.get(0).getName().replace(".xml", ".zip"), setName, providerNoMRP);
                    if (!Util.zipFiles(files, dirs, zipName, tmpDir)) {
                        logger.debug("Error! Failed to zip export files");
                    }

                    ffwd = encryptAndDownload(zipName, tmpDir);

                    // Sharing Center functionality removed

                    //Remove zip & export files from temp dir
                    Util.cleanFile(zipName, tmpDir);
                    Util.cleanFiles(files);
                    Util.cleanFile(tmpDir);
                }
                break;

            // Remove unused E2E tools.
//		case E2E:
//			if (!Util.checkDir(tmpDir)) {
//				logger.debug("Error! Cannot write to TMP_DIR - Check oscar.properties or dir permissions.");
//			} else {
//				ArrayList<File> files = new ArrayList<File>();
//				StringBuilder exportLog = new StringBuilder();
//				for (String demoNo : list) {
//					if (StringUtils.empty(demoNo)) {
//						String msg = "Error! No Demographic Number";
//						logger.error(msg);
//						exportLog.append(msg);
//						continue;
//					}
//
//					// Populate Clinical Document
//					ClinicalDocument clinicalDocument = E2ECreator.createEmrConversionDocument(Integer.parseInt(demoNo));
//					if(clinicalDocument == null) {
//						String msg = "[Demo ".concat(demoNo).concat("] Not active or failed to populate");
//						logger.info(msg);
//						exportLog.append(msg);
//						continue;
//					}
//
//					// Output Clinical Document as String
//					String output = EverestUtils.generateDocumentToString(clinicalDocument, true);
//
//					//export file to temp directory
//					try {
//						File directory = new File(tmpDir);
//						if(!directory.exists()){
//							throw new Exception("Temporary Export Directory does not exist!");
//						}
//
//						//Standard format for xml exported file : Demographic_PatientUniqueID
//						String expFile = "Demographic_".concat(demoNo);
//						files.add(new File(directory, expFile+".xml"));
//					} catch(Exception e) {
//						logger.error("Error", e);
//					}
////					BufferedWriter out = null;
//					try(BufferedWriter out = new BufferedWriter(new FileWriter(files.get(files.size()-1)))) {
//						out.write(output);
//					} catch (IOException e) {
//						logger.error("Error", e);
//						throw new Exception("Cannot write .xml file(s) to export directory.\nPlease check directory permissions.");
//					}
//				}
//
//				// Create Export Log
//				try {
//					File exportLogFile = new File(files.get(0).getParentFile(), "ExportEvent.log");
//					BufferedWriter out = new BufferedWriter(new FileWriter(exportLogFile));
//					String pidRange = "Patient ID Range: ".concat(list.get(0));
//					pidRange = pidRange.concat("-").concat(list.get(list.size()-1));
//
//					out.write(pidRange.concat(System.getProperty("line.separator")));
//					out.write(System.getProperty("line.separator"));
//					if(exportLog.toString().length() == 0) {
//						out.write("Export contains no errors".concat(System.getProperty("line.separator")));
//					} else {
//						out.write(exportLog.toString());
//					}
//					out.close();
//
//					files.add(exportLogFile);
//				} catch (IOException e) {
//					logger.error("Error", e);
//					throw new Exception("Cannot write .xml file(s) to export directory.\nPlease check directory permissions.");
//				}
//
//				// Zip all export files
//				String zipName = files.get(0).getName().replace(".xml", ".zip");
//				if (setName!=null) zipName = "export_"+setName.replace(" ","")+"_"+UtilDateUtilities.getToday("yyyyMMddHHmmss")+".zip";
//				//	if (setName!=null) zipName = "export_"+setName.replace(" ","")+"_"+UtilDateUtilities.getToday("yyyyMMddHHmmss")+".pgp";
//				if (!Util.zipFiles(files, zipName, tmpDir)) {
//					logger.debug("Error! Failed to zip export files");
//				}
//
//				// Apply PGP if installed
//				if (pgpReady.equals("Yes")) {
//					//PGP encrypt zip file
//					PGPEncrypt pgp = new PGPEncrypt();
//					if (pgp.encrypt(zipName, tmpDir)) {
//						Util.downloadFile(zipName+".pgp", tmpDir, response);
//						Util.cleanFile(zipName+".pgp", tmpDir);
//						ffwd = "success";
//					} else {
//						request.getSession().setAttribute("pgp_ready", "No");
//					}
//				} else {
//					logger.info("Warning: PGP Encryption NOT available - unencrypted file exported!");
//					Util.downloadFile(zipName, tmpDir, response);
//					ffwd = "success";
//				}
//
//				// Remove zip & export files from temp dir
//				Util.cleanFile(zipName, tmpDir);
//				Util.cleanFiles(files);
//			}
//			break;
            default:
                break;
        }

        return ffwd;
    }

    File makeReadMe(ArrayList<String> dirs, ArrayList<File> fs) throws IOException {
        ClinicData clinicData = new ClinicData();
        File readMe = new File(fs.get(0).getParentFile(), "ReadMe.txt");
        BufferedWriter out = new BufferedWriter(new FileWriter(readMe));
        out.write("Physician Group               : ");
        out.write(clinicData.getClinicName());
        out.newLine();
        out.write("Contact Information           : ");
        out.write(clinicData.getClinicAddress() + ", " + clinicData.getClinicCity() + ", " + clinicData.getClinicProvince() + ", " + clinicData.getClinicPostal() + ". " + clinicData.getClinicPhone());
        out.newLine();
        out.write("CMS Vendor, Product & Version : ");
        String vendor = oscarProperties.getProperty("Vendor_Product");
        if (StringUtils.empty(vendor)) {
            exportError.add("Error! Vendor_Product not defined in oscar.properties");
        } else {
            out.write(vendor);
        }
        out.newLine();
        out.write("Application Support Contact   : ");
        String support = oscarProperties.getProperty("Support_Contact");
        if (StringUtils.empty(support)) {
            exportError.add("Error! Support_Contact not defined in oscar.properties");
        } else {
            out.write(support);
        }
        out.newLine();
        out.write("Date and Time stamp           : ");
        out.write(UtilDateUtilities.getToday("yyyy-MM-dd hh:mm:ss aa"));
        out.newLine();
        out.write("Total patients files extracted per physician:");
        out.newLine();
        Map<String, Integer> fileCount = new HashMap<>();
        for (String dir : dirs) {
            if (fileCount.containsKey(dir)) {
                fileCount.put(dir, fileCount.get(dir) + 1);
            } else {
                fileCount.put(dir, 1);
            }
        }
        for (Map.Entry<String, Integer> entry : fileCount.entrySet()) {
            // the key is First_Last_OHIP, or empty for a patient without an MRP
            String[] name = entry.getKey().split("_");
            String doctor = name.length > 1 ? name[0] + " " + name[1] : "No MRP";
            out.write("	" + doctor + ": " + entry.getValue());
            out.newLine();
        }
        out.write("Number of errors				   : ");
        out.write(String.valueOf(exportError.size()));
        if (exportError.size() > 0) out.write(" (See ExportEvent.log for detail)");
        out.newLine();
        out.write("Patient ID range				   : ");
        out.write(getIDInExportFilename(fs.get(0).getName()));
        out.write("-");
        out.write(getIDInExportFilename(fs.get(fs.size() - 1).getName()));
        out.newLine();
        out.close();

        return readMe;
    }

    File makeExportLog(File dir) throws IOException {
        String[][] keyword = new String[2][16];
        keyword[0][0] = PATIENTID;
        keyword[1][0] = "ID";
        keyword[0][1] = " " + PERSONALHISTORY;
        keyword[1][1] = " History";
        keyword[0][2] = " " + FAMILYHISTORY;
        keyword[1][2] = " History";
        keyword[0][3] = " " + PASTHEALTH;
        keyword[1][3] = " Health";
        keyword[0][4] = " " + PROBLEMLIST;
        keyword[1][4] = " List";
        keyword[0][5] = " " + RISKFACTOR;
        keyword[1][5] = " Factor";
        keyword[0][6] = " " + ALLERGY;
        keyword[0][7] = " " + MEDICATION;
        keyword[0][8] = " " + IMMUNIZATION;
        keyword[0][9] = " " + LABS;
        keyword[0][10] = " " + APPOINTMENT;
        keyword[0][11] = " " + CLINICALNOTE;
        keyword[1][11] = " Note";
        keyword[0][12] = "	Report	";
        keyword[1][12] = " " + REPORTTEXT;
        keyword[1][13] = " " + REPORTBINARY;
        keyword[0][14] = " " + CAREELEMENTS;
        keyword[1][14] = " Elements";
        keyword[0][15] = " " + ALERT;

        for (int i = 0; i < keyword[0].length; i++) {
            if (keyword[0][i].contains("Report")) {
                keyword[0][i + 1] = "Report2";
                i++;
                continue;
            }
            if (keyword[1][i] == null) keyword[1][i] = " ";
            if (keyword[0][i].length() > keyword[1][i].length())
                keyword[1][i] = fillUp(keyword[1][i], ' ', keyword[0][i].length());
            if (keyword[0][i].length() < keyword[1][i].length())
                keyword[0][i] = fillUp(keyword[0][i], ' ', keyword[1][i].length());
        }

        File exportLog = new File(dir, "ExportEvent.log");
        BufferedWriter out = new BufferedWriter(new FileWriter(exportLog));
        int tableWidth = 0;
        for (int i = 0; i < keyword.length; i++) {
            for (int j = 0; j < keyword[i].length; j++) {
                out.write(keyword[i][j] + " |");
                if (keyword[i][j].trim().equals("Report")) j++;
                if (i == 1) tableWidth += keyword[i][j].length() + 2;
            }
            out.newLine();
        }
        out.write(fillUp("", '-', tableWidth));
        out.newLine();

        //general log data
        if (exportNo == 0) exportNo = 1;
        for (int i = 0; i < exportNo; i++) {

            for (int j = 0; j < keyword[0].length; j++) {
                String category = keyword[0][j].trim();
                if (category.contains("Report")) category = keyword[1][j].trim();
                Integer occurs = entries.get(category + i);
                if (occurs == null) occurs = 0;
                out.write(fillUp(occurs.toString(), ' ', keyword[1][j].length()));
                out.write(" |");
            }
            out.newLine();
            out.write(fillUp("", '-', tableWidth));
            out.newLine();
        }
        out.newLine();
        out.newLine();
        out.newLine();

        //error log
        out.write("Errors/Notes");
        out.newLine();
        out.write(fillUp("", '-', tableWidth));
        out.newLine();

        //write any error that has occurred
        if (exportError.size() > 0) {
            out.write(exportError.get(0));
            out.newLine();
            for (int j = 1; j < exportError.size(); j++) {
                out.write("	 ");
                out.write(exportError.get(j));
                out.newLine();
            }
            out.write(fillUp("", '-', tableWidth));
            out.newLine();
        }
        out.write(fillUp("", '-', tableWidth));
        out.newLine();

        out.close();
        exportNo = 0;
        return exportLog;
    }


    //------------------------------------------------------------

    private boolean sameEnrolment(Demographic demographic, Enrolment en) {
        if (en != null && en.date != null && demographic.getRosterDate() != null) {
            //if(demographic.getRosterStatus().equals(en.status)) {
            if (DateUtils.isSameDay(demographic.getRosterDate(), en.date)) {
                if (demographic.getRosterEnrolledTo() != null && demographic.getRosterEnrolledTo().equals(en.enrolledTo)) {
                    return true;
                }
            }
            //}
        }
        return false;
    }

    private boolean sameEnrolment(DemographicArchive demographic, Enrolment en) {
        if (en != null && en.date != null && demographic.getRosterDate() != null) {
            //if(demographic.getRosterStatus().equals(en.status)) {
            if (DateUtils.isSameDay(demographic.getRosterDate(), en.date)) {
                if (demographic.getRosterEnrolledTo() != null && demographic.getRosterEnrolledTo().equals(en.enrolledTo)) {
                    return true;
                }
            }
            //}
        }
        return false;
    }

    private String getIDInExportFilename(String filename) {
        if (filename == null) return null;

        //PatientFN_PatientLN_PatientUniqueID_DOB
        String[] sects = filename.split("_");
        if (sects.length >= 4) return sects[sects.length - 2]; // PatientFN/PatientLN might contain an '_'.

        return "";
    }

    private String cutExt(String filename) {
        if (StringUtils.empty(filename)) return "";
        String[] parts = filename.split("[.]");
        if (parts.length > 1) return "." + parts[parts.length - 1];
        else return "";
    }

    private String fillUp(String tobefilled, char c, int size) {
        if (size >= tobefilled.length()) {
            int fill = size - tobefilled.length();
            for (int i = 0; i < fill; i++) tobefilled += c;
        }
        return tobefilled;
    }

    private void addOneEntry(String category) {
        if (StringUtils.empty(category)) return;

        Integer n = entries.get(category + exportNo);
        n = n == null ? 1 : n + 1;
        entries.put(category + exportNo, n);
    }

    private String getNonDumpNote(Integer tableName, Long tableId, String otherId) {
        String note = null;

        List<CaseManagementNoteLink> cmll;
        if (StringUtils.empty(otherId))
            cmll = cmm.getLinkByTableIdDesc(tableName, tableId);
        else
            cmll = cmm.getLinkByTableIdDesc(tableName, tableId, otherId);

        for (CaseManagementNoteLink cml : cmll) {
            CaseManagementNote n = cmm.getNote(cml.getNoteId().toString());
            if (n.getNote() != null && !n.getNote().startsWith("imported.cms4.2011.06")) {//not from dumpsite
                note = n.getNote();
                break;
            }
        }
        return note;
    }

    private String formatHrmEnum(String hrmEnum) {
        if (StringUtils.empty(hrmEnum)) return null;

        hrmEnum = hrmEnum.replace("_", " ");
        hrmEnum = hrmEnum.toLowerCase();

        String hrmEnumF = hrmEnum.substring(0, 1).toUpperCase();
        for (int i = 1; i < hrmEnum.length(); i++) {
            hrmEnumF += hrmEnum.substring(i, i + 1);
            if (hrmEnum.substring(i, i + 1).equals(" ") && (i + 1) < hrmEnum.length()) {
                hrmEnumF += hrmEnum.substring(i + 1, i + 2).toUpperCase();
                i++;
            }
        }

        //if (hrmEnumF.equals("Medical Records Report")) hrmEnumF = "Medical Record Report"; //HRM & CDS class names not match
        return hrmEnumF;
    }

    protected void addReferringAndFamilyDoctor(LoggedInInfo loggedInInfo, Integer demoNo, Demographics demo) {
        ProfessionalSpecialistDao professionalSpecialistDao = SpringUtils.getBean(ProfessionalSpecialistDao.class);
        ContactDao cDao = SpringUtils.getBean(ContactDao.class);


        List<DemographicContact> demoContacts = contactDao.findByDemographicNoAndCategory(demoNo, "professional");
        for (DemographicContact dc : demoContacts) {
            if ("Referring Doctor".equals(dc.getRole())) {
                if (dc.getType() == DemographicContact.TYPE_PROFESSIONALSPECIALIST) {
                    ProfessionalSpecialist ps = professionalSpecialistDao.find(Integer.parseInt(dc.getContactId()));
                    if (ps != null) {
                        PersonNameSimple pns = demo.addNewReferredPhysician();
                        pns.setFirstName(ps.getFirstName());
                        pns.setLastName(ps.getLastName());
                    }
                }
                if (dc.getType() == DemographicContact.TYPE_CONTACT) {
                    Contact c = cDao.find(Integer.parseInt(dc.getContactId()));
                    PersonNameSimple pns = demo.addNewReferredPhysician();
                    pns.setFirstName(c.getFirstName());
                    pns.setLastName(c.getLastName());
                }

            }
            if ("Family Doctor".equals(dc.getRole())) {
                if (dc.getType() == DemographicContact.TYPE_PROFESSIONALSPECIALIST) {
                    ProfessionalSpecialist ps = professionalSpecialistDao.find(Integer.parseInt(dc.getContactId()));
                    if (ps != null) {
                        PersonNameSimple pns = demo.addNewFamilyPhysician();
                        pns.setFirstName(ps.getFirstName());
                        pns.setLastName(ps.getLastName());
                    }
                }
                if (dc.getType() == DemographicContact.TYPE_CONTACT) {
                    Contact c = cDao.find(Integer.parseInt(dc.getContactId()));
                    PersonNameSimple pns = demo.addNewFamilyPhysician();
                    pns.setFirstName(c.getFirstName());
                    pns.setLastName(c.getLastName());
                }

            }
        }
    }

    private void addDemographicContacts(LoggedInInfo loggedInInfo, String demoNo, Demographics demo) {
        List<DemographicContact> demoContacts = contactDao.findByDemographicNoAndCategory(Integer.valueOf(demoNo), "personal");
        DemographicContact demoContact;

        //create a list of contactIds
        String[] contactId = new String[demoContacts.size()];
        for (int j = 0; j < demoContacts.size(); j++) {
            demoContact = demoContacts.get(j);
            if (demoContact != null) contactId[j] = demoContact.getContactId();
        }

        LoopContacts:
        for (int j = 0; j < demoContacts.size(); j++) {
            if (StringUtils.filled(contactId[j])) {
                //if this contact is a duplicate, skip
                //multiple contact purposes are processed later
                for (int k = 0; k < j; k++) {
                    if (contactId[j].equals(contactId[k])) {
                        continue LoopContacts;
                    }
                }
                demoContact = demoContacts.get(j);
                if (demoContact == null) continue;

                Demographics.Contact contact = demo.addNewContact();

                String ec = null, sdm = null, rel = null, contactNote = null;
                //process multiple contact purposes
                for (int k = j; k < demoContacts.size(); k++) {
                    demoContact = demoContacts.get(k);
                    if (demoContact == null) continue;
                    if (!contactId[j].equals(demoContact.getContactId())) continue;

                    rel = demoContact.getRole();
                    if (StringUtils.empty(ec)) ec = demoContact.getEc();
                    if (StringUtils.empty(sdm)) sdm = demoContact.getSdm();

                    fillContactPurpose(rel, contact);
                    contactNote = Util.addLine(contactNote, demoContact.getNote());

                }
                if ("true".equalsIgnoreCase(ec)) {
                    contact.addNewContactPurpose().setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.EC);
                }
                if ("true".equalsIgnoreCase(sdm)) {
                    contact.addNewContactPurpose().setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.SDM);
                }
                if (StringUtils.filled(contactNote)) contact.setNote(contactNote);

                String remainingEmails = fillContactInfo(loggedInInfo, contact, contactId[j], demoNo, j, demoContact.getType());
				if (StringUtils.filled(remainingEmails)) {
					String existingNote = StringUtils.filled(contact.getNote()) ? contact.getNote() + "\n" : "";
					contact.setNote(existingNote + "\nEmail: " + remainingEmails);
				}
            }
        }
    }


    private void addDemographicRelationships(LoggedInInfo loggedInInfo, String demoNo, Demographics demo) {
        DemographicRelationship demographicRelationship = new DemographicRelationship();
        List<Map<String, String>> demographicRelationships = demographicRelationship.getDemographicRelationships(demoNo);
        Map<String, String> demoRel;

        //create a list of contactIds
        String[] contactId = new String[demographicRelationships.size()];
        for (int j = 0; j < demographicRelationships.size(); j++) {
            demoRel = demographicRelationships.get(j);
            if (demoRel != null) contactId[j] = demoRel.get("demographic_no");
        }

        LoopContacts:
        for (int j = 0; j < demographicRelationships.size(); j++) {
            if (StringUtils.filled(contactId[j])) {
                //if this contact is a duplicate, skip
                //multiple contact purposes are processed later
                for (int k = 0; k < j; k++) {
                    if (contactId[j].equals(contactId[k])) {
                        continue LoopContacts;
                    }
                }
                demoRel = demographicRelationships.get(j);
                if (demoRel == null) continue;

                Demographics.Contact contact = demo.addNewContact();

                String ec = null, sdm = null, rel = null, contactNote = null;
                //process multiple contact purposes
                for (int k = j; k < demographicRelationships.size(); k++) {
                    demoRel = demographicRelationships.get(k);
                    if (demoRel == null) continue;
                    if (!contactId[j].equals(demoRel.get("demographic_no"))) continue;

                    rel = demoRel.get("relation");
                    if (StringUtils.empty(ec) || "0".equals(ec)) ec = demoRel.get("emergency_contact");
                    if (StringUtils.empty(sdm) || "0".equals(sdm)) sdm = demoRel.get("sub_decision_maker");

                    fillContactPurpose(rel, contact);
                    contactNote = Util.addLine(contactNote, demoRel.get("notes"));

                }
                if ("1".equals(ec)) {
                    contact.addNewContactPurpose().setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.EC);
                }
                if ("1".equals(sdm)) {
                    contact.addNewContactPurpose().setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.SDM);
                }
                if (StringUtils.filled(contactNote)) contact.setNote(contactNote);

                String remainingEmails = fillContactInfo(loggedInInfo, contact, contactId[j], demoNo, j, DemographicContact.TYPE_DEMOGRAPHIC);
				if (StringUtils.filled(remainingEmails)) {
					String existingNote = StringUtils.filled(contact.getNote()) ? contact.getNote() + "\n" : "";
					contact.setNote(existingNote + "\nEmails: " + remainingEmails);
				}
            }
        }
    }

    private String fillContactInfo(LoggedInInfo loggedInInfo, Demographics.Contact contact, String contactId, String demoNo, int index, int type) {
        String remainingEmails = "";
        if (type == DemographicContact.TYPE_DEMOGRAPHIC) {
            Demographic relDemo = new DemographicData().getDemographic(loggedInInfo, contactId);
            HashMap<String, String> relDemoExt = new HashMap<String, String>();
            relDemoExt.putAll(demographicExtDao.getAllValuesForDemo(Integer.parseInt(contactId)));

            Util.writeNameSimple(contact.addNewName(), relDemo.getFirstName(), relDemo.getLastName());
            if (StringUtils.empty(relDemo.getFirstName())) {
                exportError.add("Error! No First Name for contact (" + index + ") for Patient " + demoNo);
            }
            if (StringUtils.empty(relDemo.getLastName())) {
                exportError.add("Error! No Last Name for contact (" + index + ") for Patient " + demoNo);
            }

            remainingEmails = exportEmail(relDemo.getEmail(), contact::setEmailAddress, "contact (" + (index + 1) + ") of Patient " + demoNo);

            boolean phoneExtTooLong = false;
            if (phoneNoValid(relDemo.getPhone())) {
                phoneExtTooLong = addPhone(relDemo.getPhone(), relDemoExt.get("hPhoneExt"), cdsDt.PhoneNumberType.R, contact.addNewPhoneNumber());
                if (phoneExtTooLong) {
                    exportError.add("Home phone extension too long, export trimmed for contact (" + (index + 1) + ") of Patient " + demoNo);
                }
            }

            if (phoneNoValid(relDemo.getPhone2())) {
                phoneExtTooLong = addPhone(relDemo.getPhone2(), relDemoExt.get("wPhoneExt"), cdsDt.PhoneNumberType.W, contact.addNewPhoneNumber());
                if (phoneExtTooLong) {
                    exportError.add("Work phone extension too long, export trimmed for contact (" + (index + 1) + ") of Patient " + demoNo);
                }
            }

            if (phoneNoValid(relDemoExt.get("demo_cell"))) {
                addPhone(relDemoExt.get("demo_cell"), null, cdsDt.PhoneNumberType.C, contact.addNewPhoneNumber());
            }
        }

        if (type == DemographicContact.TYPE_CONTACT) {
            ContactDao cDao = SpringUtils.getBean(ContactDao.class);
            Contact c = cDao.find(Integer.parseInt(contactId));
            if (c != null) {
                Util.writeNameSimple(contact.addNewName(), c.getFirstName(), c.getLastName());
                if (StringUtils.empty(c.getFirstName())) {
                    exportError.add("Error! No First Name for contact (" + index + ") for Patient " + demoNo);
                }
                if (StringUtils.empty(c.getLastName())) {
                    exportError.add("Error! No Last Name for contact (" + index + ") for Patient " + demoNo);
                }

                remainingEmails = exportEmail(c.getEmail(), contact::setEmailAddress, "contact (" + (index + 1) + ") of Patient " + demoNo);

                boolean phoneExtTooLong = false;
                if (phoneNoValid(c.getPhone())) {
                    phoneExtTooLong = addPhone(c.getPhone(), "", cdsDt.PhoneNumberType.R, contact.addNewPhoneNumber());
                    if (phoneExtTooLong) {
                        exportError.add("Home phone extension too long, export trimmed for contact (" + (index + 1) + ") of Patient " + demoNo);
                    }
                }

                if (phoneNoValid(c.getWorkPhone())) {
                    phoneExtTooLong = addPhone(c.getWorkPhone(), c.getWorkPhoneExtension(), cdsDt.PhoneNumberType.W, contact.addNewPhoneNumber());
                    if (phoneExtTooLong) {
                        exportError.add("Work phone extension too long, export trimmed for contact (" + (index + 1) + ") of Patient " + demoNo);
                    }
                }

                if (phoneNoValid(c.getCellPhone())) {
                    addPhone(c.getCellPhone(), null, cdsDt.PhoneNumberType.C, contact.addNewPhoneNumber());
                }
            } else {
                exportError.add("Contact not found in DB");
            }

        }
        return remainingEmails;
    }

    private void fillContactPurpose(String rel, Demographics.Contact contact) {
        if (StringUtils.filled(rel)) {
            cdsDt.PurposeEnumOrPlainText contactPurpose = contact.addNewContactPurpose();
            if (rel.equals("Next of Kin"))
                contactPurpose.setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.NK);
            else if (rel.equals("Administrative Staff"))
                contactPurpose.setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.AS);
            else if (rel.equals("Care Giver"))
                contactPurpose.setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.CG);
            else if (rel.equals("Power of Attorney"))
                contactPurpose.setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.PA);
            else if (rel.equals("Insurance"))
                contactPurpose.setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.IN);
            else if (rel.equals("Guarantor"))
                contactPurpose.setPurposeAsEnum(cdsDt.PurposeEnumOrPlainText.PurposeAsEnum.GT);
            else contactPurpose.setPurposeAsPlainText(rel);
        }
    }

    private boolean phoneNoValid(String phoneNo) {
        phoneNo = Util.onlyNum(phoneNo);
        if (StringUtils.filled(phoneNo) && phoneNo.length() >= 7)
            return true;
        else
            return false;
    }

    private boolean addPhone(String phoneNo, String phoneExt, cdsDt.PhoneNumberType.Enum phoneNoType, cdsDt.PhoneNumber cdsDtPhoneNumber) {
        boolean extensionTooLong = false;

        cdsDtPhoneNumber.setPhoneNumber(Util.onlyNum(phoneNo));
        cdsDtPhoneNumber.setPhoneNumberType(phoneNoType);
        if (!StringUtils.isNullOrEmpty(phoneExt)) {
            if (phoneExt.length() > 5) {
                phoneExt = phoneExt.substring(0, 5);
                extensionTooLong = true;
            }
            cdsDtPhoneNumber.setExtension(phoneExt);
        }
        return extensionTooLong;
    }

	/*
	private void exportLabResult(LabMeasurements labMea, LaboratoryResults labResults, String demoNo) {
		HashMap<String,String> labMeaValues = new HashMap<String,String>();

		labMeaValues.put("identifier", labMea.getExtVal("identifier"));
		labMeaValues.put("name_internal", labMea.getExtVal("name_internal"));
		labMeaValues.put("name", labMea.getExtVal("name"));
		labMeaValues.put("labname", labMea.getExtVal("labname"));
		labMeaValues.put("datetime", labMea.getExtVal("datetime"));
		labMeaValues.put("abnormal", labMea.getExtVal("abnormal"));
		labMeaValues.put("measureData", labMea.getMeasure().getDataField());
		labMeaValues.put("unit", labMea.getExtVal("unit"));
		labMeaValues.put("accession", labMea.getExtVal("accession"));
		labMeaValues.put("comments", labMea.getExtVal("comments"));
		labMeaValues.put("range", labMea.getExtVal("range"));
		labMeaValues.put("minimum", labMea.getExtVal("minimum"));
		labMeaValues.put("maximum", labMea.getExtVal("maximum"));
		labMeaValues.put("request_datetime", labMea.getExtVal("request_datetime"));
		labMeaValues.put("olis_status", labMea.getExtVal("olis_status"));
		labMeaValues.put("lab_no", labMea.getExtVal("lab_no"));
		labMeaValues.put("other_id", labMea.getExtVal("other_id"));

		exportLabResult(labMeaValues, labResults, demoNo);
	}
	*/

    private void exportLabResult(PatientRecord patientRec, Hl7TextMessage hl7TextMessage, Hl7TextInfo hl7TxtInfo, MessageHandler h, String name, String result, String comments, String demoNo, int i, int j) {
		HashMap<String,String> labMeaValues = new HashMap<String,String>();
		labMeaValues.put("labType", hl7TextMessage.getType());
		labMeaValues.put("identifier", h.getOBXIdentifier(i, j));
		labMeaValues.put("name", name);
		labMeaValues.put("labname", h.getPatientLocation());
		labMeaValues.put("datetime", h.getTimeStamp(i, j));
		labMeaValues.put("abnormal", h.getOBXAbnormalFlag(i, j));
		labMeaValues.put("unit", h.getOBXUnits(i, j));
		labMeaValues.put("accession", h.getAccessionNum());
		if ( !"-".equals(h.getOBXReferenceRange(i, j)) ) {
			labMeaValues.put("range", h.getOBXReferenceRange(i, j));
		}
		labMeaValues.put("request_datetime", h.getRequestDate(i));
		labMeaValues.put("olis_status", h.getOBXResultStatus(i, j));
		labMeaValues.put("lab_no", String.valueOf(hl7TxtInfo.getLabNumber()));
		labMeaValues.put("blocked", h.isTestResultBlocked(i, j) ? "BLOCKED" : "");
		labMeaValues.put("other_id", i+"-"+j);
		
		if (StringUtils.filled(result)) {
			labMeaValues.put("measureData", result);
			labMeaValues.put("comments", comments);
		} else {
			labMeaValues.put("measureData", comments);
		}
		
		String range = labMeaValues.get("range");
		if( StringUtils.filled(range)) {
			String rangeLimits[] = range.split("-");
			if( rangeLimits.length == 2 ) {
				labMeaValues.put("minimum", rangeLimits[0]);
				labMeaValues.put("maximum", rangeLimits[1]);
			}
		}

		LaboratoryResults labResults = patientRec.addNewLaboratoryResults();
		exportLabResult(labMeaValues, labResults, demoNo);
	}

    /**
     * Writes one document of the patient as a CDS Report. A document too large to embed is copied next to
     * the patient XML and named in FilePath. A document that cannot be read or fails while its Report is
     * built is left out with an error in the export log, and the rest of the export goes on.
     *
     * @param patientRec PatientRecord the patient record the Report is added to
     * @param edoc EDoc the document
     * @param demoNo String the patient number, used to name a separate file
     * @param j int the position of the document in the patient's list, used in log messages
     * @param tmpDir String the export folder
     */
    void exportDocumentReport(PatientRecord patientRec, EDoc edoc, String demoNo, int j, String tmpDir) {
        File f = new File(edoc.getFilePath());
        if (!f.exists()) {
            exportError.add("Error! Document \"" + f.getName() + "\" does not exist!");
        } else {
            String contentType = Util.mimeToExt(edoc.getContentType());
            if (StringUtils.empty(contentType)) {
                contentType = cutExt(edoc.getFileName());
            }
            if (StringUtils.empty(contentType)) {
                contentType = "txt";
                exportError.add("Warning! No File Extension or Version info for Document \"" + edoc.getFileName() + "\" Defaulting to \"txt\"");
            }

            // a document too large to embed is copied next to the patient XML instead
            File separateFile = null;
            byte[] b = null;
            try {
                if (isTooLargeToEmbed(f.length())) {
                    String docName = edoc.getDocId() != null ? edoc.getDocId() : String.valueOf(j + 1);
                    separateFile = writeSeparateReportFile(tmpDir, demoNo + "_doc_" + docName + (contentType.startsWith(".") ? "" : ".") + contentType, f, null);
                } else {
                    b = Files.readAllBytes(f.toPath());
                }
            } catch (IOException e) {
                logger.error("Could not read document " + edoc.getDocId() + " for export", e);
                exportError.add("Error! Document \"" + f.getName() + "\" could not be read, not exported");
                return;
            }

            // one document that fails is left out with an error, the rest of the export goes on
            int reportIndex = patientRec.sizeOfReportsArray();
            // counted in the export log only once the report is complete
            String reportCategory;
            try {
                Reports rpr = patientRec.addNewReports();
                if (edoc.getType() != null) {
                    cdsDt.ReportMedia.Enum mediaEnum = cdsDt.ReportMedia.Enum.forString(formatHrmEnum(edoc.getType()));
                    if (mediaEnum != null) {
                        rpr.setMedia(mediaEnum);
                    }
                }
                if (separateFile != null) {
                    rpr.setFilePath(separateFile.getName());
                    rpr.setFormat(cdsDt.ReportFormat.BINARY);
                    reportCategory = REPORTBINARY;
                } else if (edoc.getContentType() != null && edoc.getContentType().startsWith("text")) {
                    rpr.addNewContent().setTextContent(new String(b));
                    rpr.setFormat(cdsDt.ReportFormat.TEXT);
                    reportCategory = REPORTTEXT;
                } else {
                    rpr.addNewContent().setMedia(b);
                    rpr.setFormat(cdsDt.ReportFormat.BINARY);
                    reportCategory = REPORTBINARY;
                }

                rpr.setFileExtensionAndVersion(contentType);

                String docClass = edoc.getDocClass();
                if (cdsDt.ReportClass.Enum.forString(docClass) != null) {
                    rpr.setClass1(cdsDt.ReportClass.Enum.forString(docClass));
                } else {
//                    exportError.add("Warning! No Known Class Type for Document \"" + edoc.getFileName() + "\"");
                    rpr.setClass1(cdsDt.ReportClass.OTHER_LETTER);
                }
                String docSubClass = edoc.getDocSubClass();
                if (StringUtils.filled(docSubClass)) {
                    rpr.setSubClass(docSubClass);
                }
                String obsDateStr = edoc.getObservationDate(); // TODO Should this actually be "edoc.getContentDateTime()"
                Date observationDate = UtilDateUtilities.StringToDate(obsDateStr, "yyyy/MM/dd");
                if (observationDate != null) {
                    rpr.addNewEventDateTime().setFullDateTime(Util.calDateTZD(observationDate));
                } else {
                    exportError.add("Not exporting invalid Event Date (Reports) for Patient " + demoNo + " (" + (j + 1) + ")");
                }
                String dateTimeStamp = edoc.getDateTimeStamp();
                if (UtilDateUtilities.StringToDate(dateTimeStamp, "yyyy-MM-dd HH:mm:ss") != null) {
                    rpr.addNewReceivedDateTime().setFullDateTime(Util.calDate(dateTimeStamp));
                } else {
                    exportError.add("Not exporting invalid Received DateTime (Reports) for Patient " + demoNo + " (" + (j + 1) + ")");
                }
                Date reviewDateTime = edoc.getReviewDateTimeDate();
                if (reviewDateTime != null) {
                    ReportReviewed reportReviewed = rpr.addNewReportReviewed();
                    reportReviewed.addNewDateTimeReportReviewed().setFullDate(Util.calDate(reviewDateTime));
                    Util.writeNameSimple(reportReviewed.addNewName(), edoc.getReviewerName());
                    String ohipNo = StringUtils.noNull(edoc.getReviewerOhip());
                    if (ohipNo.length() <= 6) reportReviewed.setReviewingOHIPPhysicianId(ohipNo);
                }

                if (StringUtils.filled(edoc.getSource())) {
                    Util.writeNameSimple(rpr.addNewSourceAuthorPhysician().addNewAuthorName(), edoc.getSource());
                }
                if (StringUtils.filled(edoc.getSourceFacility()))
                    rpr.setSourceFacility(edoc.getSourceFacility());

                if (edoc.getDocId() != null) {
                    String annotation = getNonDumpNote(CaseManagementNoteLink.DOCUMENT, Long.valueOf(edoc.getDocId()), null);
                    if (StringUtils.filled(annotation)) rpr.setNotes(annotation);
                }
                if (separateFile != null) addSeparateReportFile(separateFile);
                addOneEntry(reportCategory);
            } catch (Exception e) {
                logger.error("Could not export document " + edoc.getDocId(), e);
                exportError.add("Error! Document \"" + f.getName() + "\" could not be exported: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
                if (patientRec.sizeOfReportsArray() > reportIndex) patientRec.removeReports(reportIndex);
                if (separateFile != null) separateFile.delete();
            }
        }
    }

    /**
     * Writes the first email of an email field into a CDS email element, cleaned by
     * {@link #toCdsEmail(String)}. The other emails are returned for the note. An email that cannot be made
     * valid is not written, since the patient XML would fail the OMD schema; it is returned for the note too.
     *
     * @param email String the email field, may be null
     * @param setter Consumer&lt;String&gt; sets the CDS email element
     * @param owner String who the email belongs to, for the export log
     * @return String the emails that go to the note, empty when none
     */
    String exportEmail(String email, Consumer<String> setter, String owner) {
        if (StringUtils.empty(email)) return "";
        // separators before the first email would leave an empty first entry
        String[] emails = email.trim().replaceFirst("^[,;\\s]+", "").split("[,;\\s]+");
        if (emails.length == 0 || emails[0].isEmpty()) return "";

        String cdsEmail = toCdsEmail(emails[0]);
        if (cdsEmail == null) {
            exportError.add("Warning! Email of " + owner + " is not a valid email address, kept in the note");
            return String.join(", ", emails);
        }
        setter.accept(cdsEmail);
        return String.join(", ", Arrays.copyOfRange(emails, 1, emails.length));
    }

    /**
     * Validates an email and rewrites it to the format the OMD schema accepts, or returns null when it cannot.
     * A domain is cut at its first invalid character, and its last part after the dot is cut at its first
     * character that is not a letter. The part before @ is never changed, since a changed name would be
     * another person's address.
     *
     * @param email String the email to validate and rewrite
     * @return String the email the OMD schema accepts, or null
     */
    String toCdsEmail(String email) {
        if (email == null) return null;
        email = email.trim();
        if (isCdsEmail(email) && hasLetterTopLevelDomain(email)) return email;

        int atIndex = email.indexOf('@');
        if (atIndex <= 0) return null;
        String localPart = email.substring(0, atIndex);
        String domainPart = email.substring(atIndex + 1);

        // for the domain part, find the first invalid character and truncate there
        int invalidCharIndex = 0;
        while (invalidCharIndex < domainPart.length() && isEmailDomainChar(domainPart.charAt(invalidCharIndex))) invalidCharIndex++;
        domainPart = domainPart.substring(0, invalidCharIndex);

        // the domain ends with letters only after the last dot
        int lastDotIndex = domainPart.lastIndexOf('.');
        if (lastDotIndex > 0 && lastDotIndex < domainPart.length() - 1) {
            int nonLetterIndex = lastDotIndex + 1;
            while (nonLetterIndex < domainPart.length() && isAsciiLetter(domainPart.charAt(nonLetterIndex))) nonLetterIndex++;
            domainPart = domainPart.substring(0, nonLetterIndex);
        }

        String reconstructed = localPart + "@" + domainPart;
        return isCdsEmail(reconstructed) && hasLetterTopLevelDomain(reconstructed) ? reconstructed : null;
    }

    /**
     * Returns the part of a lab PDF file name that tells the lab apart. The accession number gets the lab number
     * added, since cleaning the file name can make two accession numbers equal (for example "A/B" and "A-B").
     *
     * @param key String the accession number, or "noAccessionNum_" and the lab number
     * @param lab Hl7TextInfo the lab
     * @return String the key for the file name
     */
    private String labFileKey(String key, Hl7TextInfo lab) {
        return key.startsWith("noAccessionNum_") ? key : key + "_" + lab.getLabNumber();
    }

    private boolean hasLetterTopLevelDomain(String email) {
        String domainPart = email.substring(email.indexOf('@') + 1);
        String tld = domainPart.substring(domainPart.lastIndexOf('.') + 1);
        if (tld.isEmpty()) return false;
        // an international top level domain is written as "xn--" and letters or digits
        if (tld.toLowerCase().startsWith("xn--") && tld.length() > 4) return true;
        for (int i = 0; i < tld.length(); i++) {
            if (!isAsciiLetter(tld.charAt(i))) return false;
        }
        return true;
    }

    private boolean isCdsEmail(String email) {
        return email.length() <= CDS_EMAIL_MAX_LENGTH && CDS_EMAIL_PATTERN.matcher(email).matches();
    }

    private boolean isEmailDomainChar(char c) {
        return isAsciiLetter(c) || (c >= '0' && c <= '9') || c == '.' || c == '-' || c == '_';
    }

    private boolean isAsciiLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    /**
     * One part of a patient's PDF export, such as the chart or the labs.
     */
    interface PdfExportPart {
        void export() throws Exception;
    }

    /**
     * Exports the given patients as PDF files, then zips, encrypts and downloads them like the XML export.
     * The export folder holds patient PDFs, so it is deleted afterwards even when the export stops on an error.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param list List<String> the numbers of the patients to export
     * @param tmpDir String the export folder, created and deleted here
     * @param setName String the exported patient set, or empty
     * @param providerNoMRP String the provider whose patients are exported, or empty
     * @return String the struts result: "success" when the zip was downloaded, "none" when the user's session ended, else "fail"
     * @throws Exception if the export folder cannot be checked
     */
    String exportPdf(LoggedInInfo loggedInInfo, List<String> list, String tmpDir, String setName, String providerNoMRP) throws Exception {
        try {
            return writePdfExport(loggedInInfo, list, tmpDir, setName, providerNoMRP);
        } finally {
            deleteExportFolder(tmpDir);
        }
    }

    /**
     * Writes the PDF files of the given patients into the export folder, one folder per patient, then zips,
     * encrypts and downloads them.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param list List<String> the numbers of the patients to export
     * @param tmpDir String the export folder, created here
     * @param setName String the exported patient set, or empty
     * @param providerNoMRP String the provider whose patients are exported, or empty
     * @return String the struts result: "success" when the zip was downloaded, "none" when the user's session ended, else "fail"
     * @throws Exception if the export folder cannot be checked
     */
    private String writePdfExport(LoggedInInfo loggedInInfo, List<String> list, String tmpDir, String setName, String providerNoMRP) throws Exception {
        String ffwd = "fail";
        exportError = new ArrayList<String>();
        if (!new File(tmpDir).mkdir() || !Util.checkDir(tmpDir)) {
            logger.debug("Error! Cannot write to TMP_DIR - Check oscar.properties or dir permissions. (" + tmpDir + ")");
            setExportStatusCookie(response, EXPORT_ERROR_FOLDER);
        } else {
            Set<String> ticked = new HashSet<String>();
            for (String category : EXPORT_CATEGORIES) {
                if (WebUtils.isChecked(request, category)) ticked.add(category);
            }
            // names the zip after the first exported patient, like the XML export
            String firstPatientFile = null;
            for (String demoNo : list) {
                if (isSessionEnded()) return stopExportOnEndedSession();
                if (StringUtils.empty(demoNo)) {
                    exportError.add("Error! No Demographic Number");
                    continue;
                }
                Demographic demographic;
                try {
                    demographic = demographicManager.getDemographic(loggedInInfo, demoNo);
                } catch (PatientDirectiveException e) {
                    exportError.add("Unable to export patient " + demoNo + " due to Patient Directive");
                    continue;
                }
                if (demographic == null) {
                    exportError.add("Error! No Demographic found for " + demoNo);
                    continue;
                }
                if ("Contact-only".equals(demographic.getPatientStatus())) continue;

                // patient folder
                // create patient folder lastname_firstname_hin_dob_demographicNo
                String patientFolderName = demographic.getLastName() + "_" +
                        demographic.getFirstName() + "_" +
                        demographic.getHin() + "_" +
                        demographic.getFormattedDob() + "_" +
                        demographic.getDemographicNo();
                // characters not allowed in Windows or Linux file names become "-"
                patientFolderName = patientFolderName.replaceAll("[/\\\\:*?\"<>|]", "-");
                Path patientFolderPath;
                try {
                    patientFolderPath = PathValidationUtils.validatePath(patientFolderName, new File(tmpDir)).toPath();
                } catch (SecurityException e) {
                    exportError.add("Error! No valid folder name for Patient " + demoNo);
                    continue;
                }
                try {
                    Files.createDirectories(patientFolderPath);
                } catch (IOException e) {
                    // the folder path holds the patient's name and health number, so only the patient number and the error type are logged
                    logger.error("Failed to create the PDF export folder for patient " + demoNo + ": " + e.getClass().getSimpleName());
                    exportError.add("Error! Could not create the export folder for Patient " + demoNo);
                    continue;
                }

                // one part that fails is noted in the export log, the rest of the patient is still exported
                exportPdfPart(demoNo, "chart", () -> echartToPDF(loggedInInfo, demographic, patientFolderPath, ticked));
                if (ticked.contains("exReportsReceived")) {
                    exportPdfPart(demoNo, "eForms", () -> eformToPDF(loggedInInfo, demoNo, createExportSubFolder(patientFolderPath, "eforms", demoNo)));
                    exportPdfPart(demoNo, "consultation requests", () -> consultRequestToPDF(loggedInInfo, demoNo, createExportSubFolder(patientFolderPath, "consultationRequests", demoNo)));
                    exportPdfPart(demoNo, "forms", () -> formsToPDF(loggedInInfo, demoNo, createExportSubFolder(patientFolderPath, "patientForms", demoNo)));
                    exportPdfPart(demoNo, "documents", () -> copyPDFDocuments(loggedInInfo, demographic, patientFolderPath));
                    exportPdfPart(demoNo, "HRM reports", () -> hrmToPDF(loggedInInfo, demoNo, patientFolderPath));
                }
                if (ticked.contains("exLaboratoryResults")) {
                    exportPdfPart(demoNo, "labs", () -> labsToPDF(loggedInInfo, demographic, patientFolderPath));
                }

                // a patient counts as exported only when at least one of its files was written
                if (firstPatientFile == null && hasExportedFile(patientFolderPath)) {
                    firstPatientFile = demographic.getFirstName() + "_" + demographic.getLastName() + "_" + demoNo + "_"
                            + demographic.getDateOfBirth() + demographic.getMonthOfBirth() + demographic.getYearOfBirth();
                }
            }

            // the last patient's consult and form PDFs also need the session
            if (isSessionEnded()) return stopExportOnEndedSession();
            if (firstPatientFile == null) {
                logger.warn("PDF export: no patient was exported");
                setExportStatusCookie(response, EXPORT_ERROR_NO_PATIENT);
            } else {
                try {
                    ffwd = zipAndDownloadPdfExport(loggedInInfo, tmpDir, firstPatientFile, setName, providerNoMRP);
                } catch (Exception e) {
                    logger.error("Could not zip the PDF export: " + e.getClass().getSimpleName());
                    setExportStatusCookie(response, EXPORT_ERROR_ZIP);
                }
            }
        }
        return ffwd;
    }

    /**
     * Tells whether a patient's export folder holds at least one file. Empty folders are not zipped.
     *
     * @param patientFolderPath Path the patient's PDF export folder
     * @return boolean true when the folder or one of its subfolders holds a file
     */
    private boolean hasExportedFile(Path patientFolderPath) {
        try (Stream<Path> paths = Files.walk(patientFolderPath)) {
            return paths.anyMatch(Files::isRegularFile);
        } catch (IOException e) {
            logger.error("Could not read a PDF export folder: " + e.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * Tells whether the user's session has ended, for example because the same user logged in somewhere else.
     * Consult request and form PDFs are printed with the session's user, so without the session they fail.
     *
     * @return boolean true when the request has no session or no logged in user any more
     */
    boolean isSessionEnded() {
        HttpSession session = request.getSession(false);
        return session == null || LoggedInInfo.getLoggedInInfoFromSession(session) == null;
    }

    /**
     * Stops the PDF export when the user's session has ended, so the user does not get a zip that looks complete
     * but misses the consult request and form PDFs. No page is sent back: without a session the export page
     * would send the browser to the logout page, which deletes the cookie that tells the page why the export stopped.
     *
     * @return String the struts result NONE, which sends no page
     */
    private String stopExportOnEndedSession() {
        logger.warn("PDF export stopped: the user's session ended during the export");
        setExportStatusCookie(response, EXPORT_ERROR_SESSION);
        return NONE;
    }

    /**
     * Runs one part of a patient's PDF export. A part that fails, for example because the user may not read labs,
     * is noted in the export log and the rest of the patient is still exported.
     *
     * @param demoNo String the patient number
     * @param name String the name of the part for the export log, such as "labs"
     * @param part PdfExportPart the part to export
     */
    void exportPdfPart(String demoNo, String name, PdfExportPart part) {
        try {
            part.export();
        } catch (Exception e) {
            // the exception message can hold the patient's name or health number, so only its type is logged
            logger.error("Could not export the " + name + " of patient " + demoNo + " to PDF: " + e.getClass().getSimpleName());
            exportError.add("Error! The " + name + " of Patient " + demoNo + " could not be exported");
        }
    }

    /**
     * Zips the PDF export folder with its subfolders and an ExportEvent.log, then encrypts and downloads the zip
     * like the XML export.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param tmpDir String the export folder
     * @param firstPatientFile String the file name of the first exported patient, used to name the zip
     * @param setName String the exported patient set, or empty
     * @param providerNoMRP String the provider whose patients are exported, or empty
     * @return String the struts result: "success" when the zip was downloaded, else "fail"
     * @throws Exception if the export files cannot be listed or zipped
     */
    String zipAndDownloadPdfExport(LoggedInInfo loggedInInfo, String tmpDir, String firstPatientFile, String setName, String providerNoMRP) throws Exception {
        writePdfExportLog(new File(tmpDir));

        // each file keeps its folder inside the zip, so the patient folders and their subfolders stay as they are
        ArrayList<File> files = new ArrayList<File>();
        ArrayList<String> dirs = new ArrayList<String>();
        Path root = Paths.get(tmpDir);
        try (Stream<Path> paths = Files.walk(root)) {
            paths.filter(Files::isRegularFile).sorted().forEach(path -> {
                files.add(path.toFile());
                dirs.add(root.relativize(path.getParent()).toString().replace(File.separatorChar, '/'));
            });
        }

        String zipName = exportZipName(loggedInInfo, firstPatientFile + "_pdf.zip", setName, providerNoMRP);
        if (!Util.zipFiles(files, dirs, zipName, tmpDir)) {
            logger.error("Error! Failed to zip the PDF export files");
            setExportStatusCookie(response, EXPORT_ERROR_ZIP);
            return "fail";
        }
        return encryptAndDownload(zipName, tmpDir);
    }

    /**
     * Writes ExportEvent.log with the errors and notes of the PDF export into the given folder.
     *
     * @param dir File the export folder
     * @throws IOException if the log cannot be written
     */
    void writePdfExportLog(File dir) throws IOException {
        List<String> lines = new ArrayList<String>();
        lines.add("PDF export");
        lines.add("");
        lines.add("Errors/Notes");
        lines.add("------------");
        if (exportError.isEmpty()) {
            lines.add("None");
        } else {
            lines.addAll(exportError);
        }
        Files.write(new File(dir, "ExportEvent.log").toPath(), lines, StandardCharsets.UTF_8);
    }

    /**
     * Deletes the export folder with everything in it.
     *
     * @param tmpDir String the export folder, inside TMP_DIR
     */
    void deleteExportFolder(String tmpDir) {
        File folder = new File(tmpDir);
        if (!folder.exists()) return;
        try {
            PathValidationUtils.validateExistingPath(folder, new File(oscarProperties.getProperty("TMP_DIR")));
        } catch (SecurityException e) {
            logger.error("Export folder is outside TMP_DIR, not deleted");
            return;
        }
        // deepest first, so each folder is empty when it is deleted
        try (Stream<Path> paths = Files.walk(folder.toPath())) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException e) {
                    logger.error("Could not delete an export file: " + e.getClass().getSimpleName());
                }
            });
        } catch (IOException e) {
            logger.error("Could not list the export folder for deletion: " + e.getClass().getSimpleName());
        }
    }

    /**
     * Encrypts the export zip with PGP and downloads it. Without PGP the zip is downloaded unencrypted only when
     * demographic.export.encryptedOnly is not true. Sets the export status cookie the export page waits for.
     *
     * @param zipName String the zip file name in the export folder
     * @param tmpDir String the export folder
     * @return String the struts result: "success" when the file was downloaded, else "fail"
     * @throws Exception if the PGP encryption fails to run
     */
    private String encryptAndDownload(String zipName, String tmpDir) throws Exception {
        String ffwd;
        if (pgpReady.equals("Yes")) {
            //PGP encrypt zip file
            PGPEncrypt pgp = new PGPEncrypt();
            boolean encrypted;
            try {
                encrypted = pgp.encrypt(zipName, tmpDir);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.error("Interrupted while encrypting the export");
                encrypted = false;
            }
            if (encrypted) {

                // Set success cookie before download so JS knows export completed
                setExportStatusCookie(response, "success");
                Util.downloadFile(zipName + ".pgp", tmpDir, response);
                Util.cleanFile(zipName + ".pgp", tmpDir);
                ffwd = "success";

            } else {
                setExportStatusCookie(response, EXPORT_ERROR_ENCRYPT);
                request.getSession().setAttribute("pgp_ready", "No");
                ffwd = "fail";
            }
        } else {

            if (!"true".equals(OscarProperties.getInstance().getProperty("demographic.export.encryptedOnly", "false"))) {
                logger.info("Warning: PGP Encryption NOT available - unencrypted file exported!");

                // Set success cookie before download so JS knows export completed
                setExportStatusCookie(response, "success");
                Util.downloadFile(zipName, tmpDir, response);
                ffwd = "success";
            } else {
                setExportStatusCookie(response, EXPORT_ERROR_NO_PGP);
                request.getSession().setAttribute("pgp_ready", "No");
                ffwd = "fail";
            }


        }
        return ffwd;
    }

    /**
     * Names the export zip: after the patient set or the provider when one of them is exported, else the given name.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param defaultName String the zip name when neither a set nor a provider is exported
     * @param setName String the exported patient set, or empty
     * @param providerNoMRP String the provider whose patients are exported, or empty
     * @return String the zip file name, safe to use as a file name
     */
    private String exportZipName(LoggedInInfo loggedInInfo, String defaultName, String setName, String providerNoMRP) {
        String zipName = defaultName;
        if (setName != null && !setName.isEmpty() && !setName.equals("-1"))
            zipName = "export_" + setName.replace(" ", "") + "_" + UtilDateUtilities.getToday("yyyyMMddHHmmss") + ".zip";
        if (providerNoMRP != null && !providerNoMRP.isEmpty() && !providerNoMRP.equals("-1")) {
            String name = getProviderName(loggedInInfo, providerNoMRP);
            zipName = "export_" + name + "_" + UtilDateUtilities.getToday("yyyyMMddHHmmss") + ".zip";
        }
        // Sanitize zipName to prevent path traversal
        return MiscUtils.sanitizeFileName(zipName);
    }

    /**
     * Creates a folder inside the patient's PDF export folder, if it does not exist yet.
     *
     * @param patientFolderPath Path the patient's PDF export folder
     * @param name String the name of the folder to create
     * @param demoNo String the patient number, for the log
     * @return File the folder
     */
    private File createExportSubFolder(Path patientFolderPath, String name, String demoNo) {
        Path directory = patientFolderPath.resolve(name);
        if (!Files.isDirectory(directory)) {
            try {
                Files.createDirectory(directory);
            } catch (IOException e) {
                // the folder path holds the patient's name and health number, so neither the path nor the
                // exception (its message repeats the path) is logged, only the folder name and the error type
                logger.error("Failed to create export directory " + name + " for patient " + demoNo + ": " + e.getClass().getSimpleName());
            }
        }
        return directory.toFile();
    }

    /**
     * Prints the patient's chart to &lt;demographicNo&gt;_echart.pdf in the patient folder: the master record, then
     * each section whose export category is ticked (appointments, CPP, allergies, medications, preventions, disease
     * registry, notes), and the ticklers, admissions and issues, which have no export category.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demographic Demographic the patient
     * @param patientFolderPath Path the patient's PDF export folder
     * @param ticked Set&lt;String&gt; the names of the ticked export category checkboxes, such as "exAppointments"
     * @throws IOException if the PDF cannot be written
     */
    private void echartToPDF(LoggedInInfo loggedInInfo, Demographic demographic, Path patientFolderPath, Set<String> ticked) throws IOException {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            OscarChartPrinter printer = new OscarChartPrinter(demographic, baos);
            int demographicNumber = demographic.getDemographicNo();
            printer.setNewPage(true);
            printer.printDocHeaderFooter();

            printer.printMasterRecord();
            printer.printPreferredPharmacy(preferredPharmacy(demographic.getDemographicNo()));
            if (ticked.contains("exAppointments")) printer.printAppointmentHistory();
            printer.setNewPage(true);

            if (ticked.contains("exPersonalHistory")) printCppItem(loggedInInfo, printer, "Social History", "SocHistory", demographicNumber);
            if (ticked.contains("exPastHealth")) printCppItem(loggedInInfo, printer, "Medical History", "MedHistory", demographicNumber);
            if (ticked.contains("exProblemList")) printCppItem(loggedInInfo, printer, "Ongoing Concerns", "Concerns", demographicNumber);
            if (ticked.contains("exAlertsAndSpecialNeeds")) printCppItem(loggedInInfo, printer, "Reminders", "Reminders", demographicNumber);
            if (ticked.contains("exFamilyHistory")) printCppItem(loggedInInfo, printer, "Family History", "FamHistory", demographicNumber);
            if (ticked.contains("exRiskFactors")) printCppItem(loggedInInfo, printer, "Risk Factors", "RiskFactors", demographicNumber);
            if (ticked.contains("exMedicationsAndTreatments")) printCppItem(loggedInInfo, printer, "Other Medications", "OMeds", demographicNumber);
            printer.setNewPage(true);

            if (ticked.contains("exAllergiesAndAdverseReactions")) {
                List<Allergy> allergies = allergyManager.getActiveAllergies(loggedInInfo, demographic.getDemographicNo());
                if (!allergies.isEmpty()) {
                    printer.printAllergies(allergies);
                }
            }
            if (ticked.contains("exMedicationsAndTreatments")) printer.printRx(loggedInInfo, String.valueOf(demographicNumber));

            if (ticked.contains("exImmunizations")) printer.printPreventions();
            if (ticked.contains("exCareElements")) {
                List<Measurement> careElements = null;
                try {
                    careElements = careElements(loggedInInfo, demographicNumber);
                } catch (SecurityException e) {
                    // the user may not read measurements: the rest of the chart is still printed
                    exportError.add("Error! The care elements of Patient " + demographicNumber + " could not be exported");
                }
                if (careElements != null) printer.printCareElements(careElements, measurementTypeNames(careElements));
            }
            printer.printTicklers(loggedInInfo);
            if (ticked.contains("exProblemList")) printer.printDiseaseRegistry();

            printer.printCurrentAdmissions();
            printer.printPastAdmissions();

            printer.printCurrentIssues();

            if (ticked.contains("exClinicalNotes")) {
                List<CaseManagementNote> notes = cmm.getNotes(demographicNumber + "");
                notes = filterOutCpp(notes);
                if (!notes.isEmpty()) {
                    printer.addSectionHeading("Encounter Notes");
                    printer.printNotes(notes, true);
                }
            }
            printer.finish();

            byte[] pdfBytes = baos.toByteArray();
            Path exportPath = patientFolderPath.resolve(demographic.getDemographicNo() + "_echart.pdf");
            Files.write(exportPath, pdfBytes);

        } catch (DocumentException e) {
            logger.error("Error while converting chart to PDF", e);
            exportError.add("Error! The chart of Patient " + demographic.getDemographicNo() + " could not be printed to PDF, not exported");
        }

    }

    /**
     * The care elements of a patient: the measurements the XML export writes as CDS care elements, such as blood pressure or height.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demographicNo int the patient
     * @return List&lt;Measurement&gt; the care elements, by name and then newest first
     * @throws SecurityException if the user may not read measurements
     */
    List<Measurement> careElements(LoggedInInfo loggedInInfo, int demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_measurement", SecurityInfoManager.READ, demographicNo)) {
            throw new SecurityException("missing required sec object (_measurement)");
        }
        List<Measurement> measurements = new ArrayList<>(measurementDao.findByDemographicId(demographicNo));
        measurements.removeIf(measurement -> !isCdsCareElement(measurement));

        Map<String, String> names = measurementTypeNames(measurements);
        measurements.sort(Comparator.comparing((Measurement m) -> names.getOrDefault(m.getType(), StringUtils.noNull(m.getType())), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Measurement::getDateObserved, Comparator.nullsLast(Comparator.reverseOrder())));
        return measurements;
    }

    /**
     * Whether the XML export writes the measurement as a CDS care element: its type is one of CDS_CARE_ELEMENT_TYPES,
     * a weight is in kg, and hypoglycemic episodes are a whole number.
     *
     * @param measurement Measurement the measurement
     * @return boolean true if the XML export writes it as a care element
     */
    static boolean isCdsCareElement(Measurement measurement) {
        String type = measurement.getType();
        if (!CDS_CARE_ELEMENT_TYPES.contains(type)) return false;
        if ("WT".equals(type)) return StringUtils.noNull(measurement.getMeasuringInstruction()).toLowerCase().startsWith("in kg");
        if ("HYPE".equals(type)) return StringUtils.isInteger(StringUtils.noNull(measurement.getDataField()).trim());
        return true;
    }

    /**
     * The name of each measurement type in the list, such as "Blood Pressure" for "BP".
     *
     * @param measurements List&lt;Measurement&gt; the measurements
     * @return Map&lt;String, String&gt; the type description by type code; a type without one has its code as the name
     */
    Map<String, String> measurementTypeNames(List<Measurement> measurements) {
        Map<String, String> names = new HashMap<>();
        for (Measurement measurement : measurements) {
            String type = measurement.getType();
            if (type == null || names.containsKey(type)) continue;
            List<MeasurementType> measurementTypes = measurementTypeDao.findByType(type);
            if (!measurementTypes.isEmpty() && StringUtils.filled(measurementTypes.get(0).getTypeDescription())) {
                names.put(type, measurementTypes.get(0).getTypeDescription());
            } else {
                // the code is kept as the name, so the type is looked up only once
                names.put(type, type);
            }
        }
        return names;
    }

    /**
     * Prints each lab of the patient to labs/ in the patient's PDF export folder, one PDF per accession number.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demographic Demographic the patient
     * @param patientFolderPath Path the patient's PDF export folder
     * @return LinkedHashMap&lt;String, Hl7TextInfo&gt; the printed labs by accession number
     */
    private LinkedHashMap<String, Hl7TextInfo> labsToPDF(LoggedInInfo loggedInInfo, Demographic demographic, Path patientFolderPath) {
        String demoNo = String.valueOf(demographic.getDemographicNo());
        List<Hl7TextInfo> labResults = labManager.getHl7TextInfo(loggedInInfo, demographic.getDemographicNo());
        LinkedHashMap<String, Hl7TextInfo> accessionMap = new LinkedHashMap<>();
        for (Hl7TextInfo hl7TextInfo : labResults) {
            if (hl7TextInfo.getAccessionNumber() == null || hl7TextInfo.getAccessionNumber().equals("")) {
                // labs without an accession number each keep their own entry
                accessionMap.put("noAccessionNum_" + hl7TextInfo.getLabNumber(), hl7TextInfo);
            } else {
                if (!accessionMap.containsKey(hl7TextInfo.getAccessionNumber())) accessionMap.put(hl7TextInfo.getAccessionNumber(), hl7TextInfo);
            }
        }
        if (accessionMap.isEmpty()) return accessionMap;

        File labDirectory = createExportSubFolder(patientFolderPath, "labs", demoNo);
        for (Map.Entry<String, Hl7TextInfo> entry : accessionMap.entrySet()) {
            Hl7TextInfo result = entry.getValue();
            String labFileName = (demographic.getLastName() + "_" + demographic.getFirstName() + "_" + demographic.getHin() + "_" + demographic.getDemographicNo() + "_" + demographic.getFormattedDob() + "_" + labFileKey(entry.getKey(), result) + ".pdf")
                    .replaceAll("[/\\\\:*?\"<>|]", "-");
            File labFile = null;
            try {
                labFile = PathValidationUtils.validatePath(labFileName, labDirectory);
                try (OutputStream fos = Files.newOutputStream(labFile.toPath())) {
                    LabPDFCreator pdfCreator = new LabPDFCreator(fos, result.getLabNumber() + "", loggedInInfo.getLoggedInProviderNo());
                    pdfCreator.printPdf();
                }
            } catch (Exception e) {
                logger.error("Failed to print lab " + result.getLabNumber() + " of patient " + demoNo + " to PDF: " + e.getClass().getSimpleName());
                exportError.add("Error! A lab of Patient " + demoNo + " could not be printed to PDF, not exported");
                // a lab that fails halfway leaves a broken PDF behind
                if (labFile != null) labFile.delete();
            }
        }
        return accessionMap;
    }

    /**
     * Gives the patient's preferred pharmacy, the first active one, as the XML export does.
     *
     * @param demographicNo Integer the patient number
     * @return PharmacyInfo the preferred pharmacy, or null when the patient has none
     */
    private PharmacyInfo preferredPharmacy(Integer demographicNo) {
        DemographicPharmacyDao demographicPharmacyDao = SpringUtils.getBean(DemographicPharmacyDao.class);
        PharmacyInfoDao pharmacyInfoDao = SpringUtils.getBean(PharmacyInfoDao.class);
        List<DemographicPharmacy> pharmacies = demographicPharmacyDao.findByDemographicId(demographicNo);
        if (pharmacies.isEmpty()) {
            return null;
        }
        return pharmacyInfoDao.find(pharmacies.get(0).getPharmacyId());
    }

    /**
     * Prints each HRM report of the patient to hrm/ in the patient's PDF export folder. A report that is a file
     * other than a PDF or an image, such as a Word document, is saved as that file.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demoNo String the patient number
     * @param patientFolderPath Path the patient's PDF export folder
     * @throws SecurityException if the user may not read HRM reports
     */
    void hrmToPDF(LoggedInInfo loggedInInfo, String demoNo, Path patientFolderPath) {
        List<HRMDocumentToDemographic> hrmLinks = hrmDocToDemographicDao.findByDemographicNo(demoNo);
        if (hrmLinks.isEmpty()) return;

        File hrmDirectory = createExportSubFolder(patientFolderPath, "hrm", demoNo);
        for (HRMDocumentToDemographic hrmLink : hrmLinks) {
            Integer hrmId = hrmLink.getHrmDocumentId();
            Path printed = null;
            try {
                printed = HRMUtil.renderHRM(loggedInInfo, hrmId);
                if (Files.size(printed) == 0) {
                    throw new IOException("empty HRM print");
                }
                String extension = ".pdf";
                if (!isPdf(printed)) {
                    // a binary report that is not a PDF or an image is printed as the original file
                    HRMReport report = HRMReportParser.parseReport(loggedInInfo, hrmId);
                    extension = hrmFileExtension(report);
                    exportError.add("Warning! HRM report " + hrmId + " of Patient " + demoNo + " is not a PDF, exported as the original " + extension + " file");
                }
                File exportFile = PathValidationUtils.validatePath(demoNo + "_hrm_" + hrmId + extension, hrmDirectory);
                Files.move(printed, exportFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (SecurityException e) {
                // the user may not read HRM reports: the whole part is noted once in the export log
                throw e;
            } catch (Exception e) {
                logger.error("Failed to print HRM report " + hrmId + " of patient " + demoNo + " to PDF: " + e.getClass().getSimpleName());
                exportError.add("Error! HRM report " + hrmId + " of Patient " + demoNo + " could not be printed to PDF, not exported");
            } finally {
                deleteRenderedFile(printed);
            }
        }
    }

    private boolean isPdf(Path file) throws IOException {
        byte[] start = new byte[4];
        try (InputStream in = Files.newInputStream(file)) {
            return in.read(start) == 4 && new String(start, StandardCharsets.US_ASCII).equals("%PDF");
        }
    }

    /**
     * The file extension of an HRM report's original file, with one leading dot. The HRM file may give it
     * without the dot, such as "docx".
     *
     * @param report HRMReport the parsed HRM report, or null
     * @return String the extension, such as ".docx", or ".bin" when the report names none
     */
    static String hrmFileExtension(HRMReport report) {
        String extension = report == null ? null : StringUtils.noNull(report.getFileExtension()).trim();
        if (StringUtils.empty(extension) || extension.equals(".")) return ".bin";
        return extension.startsWith(".") ? extension : "." + extension;
    }

    /**
     * Deletes a PDF printed to a temporary folder, if it is still there, and the empty temporary folder
     * the printer made for it. The eForm, consultation, form and HRM printers make one folder per print.
     *
     * @param printed Path the printed file, or null
     */
    private void deleteRenderedFile(Path printed) {
        if (printed == null) return;
        try {
            Files.deleteIfExists(printed);
            Path folder = printed.getParent();
            // only the printer's own folder (NioFileManagerImpl.saveTempFile), and only when it is empty
            if (folder != null && folder.getFileName().toString().startsWith(RENDER_TEMP_FOLDER_PREFIX)) {
                Files.deleteIfExists(folder);
            }
        } catch (DirectoryNotEmptyException e) {
            // another file is still in the folder, it is left as it is
        } catch (IOException e) {
            logger.error("Could not delete a temporary print: " + e.getClass().getSimpleName());
        }
    }

    /**
     * Copies each document of the patient to documents/ in the patient's PDF export folder.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demographic Demographic the patient
     * @param patientFolderPath Path the patient's PDF export folder
     * @return List&lt;EDoc&gt; the documents of the patient
     * @throws IOException if a document cannot be copied
     */
    private List<EDoc> copyPDFDocuments(LoggedInInfo loggedInInfo, Demographic demographic, Path patientFolderPath) throws IOException {
        ArrayList<EDoc> edoc_list = EDocUtil.listDemoDocs(loggedInInfo, demographic.getDemographicNo() + "");
        for (EDoc edoc : edoc_list) {
            // fetch document, copy to new document directory
            Path documentDirectory = createExportSubFolder(patientFolderPath, "documents", String.valueOf(demographic.getDemographicNo())).toPath();
            if (edoc.getFilePath() == null) {
                exportError.add("Error! Document file path does not exist! " + edoc.getFileName());
            } else {
                Path filePath = Paths.get(edoc.getFilePath());
                Path target = documentDirectory.resolve(filePath.getFileName());
                if (Files.exists(target)) {
                    // another document of the patient points to the same stored file, which is already copied
                    continue;
                }
                if (Files.exists(filePath)) {
                    // one document that fails is left out with an error, the rest of the export goes on
                    try {
                        Files.copy(filePath, target);
                    } catch (IOException e) {
                        logger.error("Could not copy document " + edoc.getDocId() + " of patient " + demographic.getDemographicNo() + ": " + e.getClass().getSimpleName());
                        exportError.add("Error! Document \"" + filePath.getFileName() + "\" could not be copied, not exported");
                        // a copy that fails halfway can leave a broken file behind
                        try {
                            Files.deleteIfExists(target);
                        } catch (IOException deleteError) {
                            logger.error("Could not remove the broken copy of document " + edoc.getDocId() + " of patient " + demographic.getDemographicNo() + ": " + deleteError.getClass().getSimpleName());
                        }
                    }
                } else {
                    exportError.add("Error! Document \"" + filePath.getFileName() + "\" does not exist!");
                }
            }
        }
        return edoc_list;
    }

    private List<CaseManagementNote> filterOutCpp(Collection<CaseManagementNote> notes) {
        List<CaseManagementNote> filteredNotes = new ArrayList<CaseManagementNote>();
        for (CaseManagementNote note : notes) {
            boolean skip = false;
            for (CaseManagementIssue issue : note.getIssues()) {
                for (int x = 0; x < cppIssues.length; x++) {
                    if (issue.getIssue().getCode().equals(cppIssues[x])) {
                        skip = true;
                    }
                }
            }
            if (!skip) {
                filteredNotes.add(note);
            }
        }
        return filteredNotes;
    }

    private void printCppItem(LoggedInInfo loggedInInfo, OscarChartPrinter printer, String header, String issueCode, int demographicNo) throws DocumentException {
//		Collection<CaseManagementNote> notes = cmm.getNotes(loggedInInfo, demographicNo, new String[] {issueCode});
        Collection<CaseManagementNote> notes = caseManagementNoteDao.findNotesByDemographicAndIssueCode(demographicNo, new String[]{issueCode});
        if (!notes.isEmpty()) {
            printer.printCPPItem(header, notes);
            printer.printBlankLine();
        }
    }

    /**
     * Prints every current eForm of the patient to PDF and adds it as a Report. Each PDF is a separate file next
     * to the patient XML, named in the report FilePath (OntarioMD Implementation Guide 15.1).
     *
     * @param patientRec PatientRecord the patient record the Reports are added to
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demoNo String the patient number
     * @param tmpDir String the export folder
     */
    @SuppressWarnings("unchecked")
    void exportEformReports(PatientRecord patientRec, LoggedInInfo loggedInInfo, String demoNo, String tmpDir) {
        List<Object[]> eformPDFList = eformToPDF(loggedInInfo, demoNo, new File(tmpDir));

        // map each eform into the CDS XML as a report
        for (Object[] result : eformPDFList) {
            Map<String, Object> eform = (Map<String, Object>) result[0];
            File exportFile = (File) result[1];
            int fdid = (int) eform.get("id");

            Reports reports = patientRec.addNewReports();
            reports.setFormat(cdsDt.ReportFormat.BINARY);
            reports.setClass1(cdsDt.ReportClass.OTHER_LETTER);
            // the CDS report sub class holds at most 60 characters
            String formName = (String) eform.get("formName");
            if (StringUtils.filled(formName)) {
                reports.setSubClass(formName.length() > 60 ? formName.substring(0, 60) : formName);
            }
            reports.setFileExtensionAndVersion("PDF");
            reports.setMessageUniqueID(fdid + "");

            String eformAuthorId = (String) eform.get("providerNo");
            Provider eformAuthor = null;
            if (StringUtils.filled(eformAuthorId)) {
                eformAuthor = providerCache.computeIfAbsent(eformAuthorId, id -> providerManager.getProvider(loggedInInfo, id));
            }
            if (eformAuthor != null) {
                String eformAuthorFirstName = eformAuthor.getFirstName();
                String eformAuthorLastName = eformAuthor.getLastName();

                if (StringUtils.filled(eformAuthorFirstName) && StringUtils.filled(eformAuthorLastName)) {
                    PersonNameSimple author = reports.addNewSourceAuthorPhysician().addNewAuthorName();
                    author.setFirstName(eformAuthorFirstName);
                    author.setLastName(eformAuthorLastName);
                } else {
                    if (StringUtils.filled(eformAuthorFirstName)) {
                        reports.addNewSourceAuthorPhysician().setAuthorFreeText(eformAuthorFirstName);
                    }
                    if (StringUtils.filled(eformAuthorLastName)) {
                        reports.addNewSourceAuthorPhysician().setAuthorFreeText(eformAuthorLastName);
                    }
                }
            }

            // the form date and form time are separate columns; combine them in the local time zone
            java.sql.Date eformRequestDate = (java.sql.Date) eform.get("formDate");
            java.sql.Time eformRequestTime = (java.sql.Time) eform.get("formTime");
            if (eformRequestDate != null) {
                LocalDateTime requestDateTime = eformRequestTime != null
                        ? LocalDateTime.of(eformRequestDate.toLocalDate(), eformRequestTime.toLocalTime())
                        : eformRequestDate.toLocalDate().atStartOfDay();
                reports.addNewSentDateTime().setFullDateTime(Util.calDateTZD(Date.from(requestDateTime.atZone(ZoneId.systemDefault()).toInstant())));
            }

            String subject = (String) eform.get("subject");
            if (StringUtils.filled(subject)) {
                reports.setNotes(subject);
            }

            reports.setFilePath(exportFile.getName());
            patientSeparateFiles.add(exportFile);
            addOneEntry(REPORTBINARY);
        }
    }

    /**
     * Prints every current eForm of the patient to a PDF file in the given folder.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demoNo String the patient number
     * @param directory File the folder the PDFs are written to
     * @return List&lt;Object[]&gt; one {eForm data map, PDF file} pair per printed eForm
     */
    List<Object[]> eformToPDF(LoggedInInfo loggedInInfo, String demoNo, File directory) {
        List<Map<String, Object>> eforms;
        try {
            eforms = eformManager.findCurrentByDemographicIdNoData(loggedInInfo, Integer.parseInt(demoNo));
        } catch (RuntimeException e) {
            // for example the user may not read eForms; the rest of the patient is still exported
            logger.error("Could not read the eForms of patient " + demoNo + ": " + e.getClass().getSimpleName());
            exportError.add("Error! eForms of Patient " + demoNo + " could not be read, not exported");
            return new ArrayList<>();
        }
        List<Object[]> eformPDFList = new ArrayList<>(); // [eform, exportFile]
        if (eforms == null || eforms.isEmpty()) return eformPDFList;

        /*
         * create a PDF from each eForm and collect the
         * new path for each PDF.
         */
        ExecutorService executor = Executors.newFixedThreadPool(
                Math.min(eforms.size(), Runtime.getRuntime().availableProcessors() * 2));

        List<Future<Object[]>> futures = new ArrayList<>();

        for (Map<String, Object> eform : eforms) {
            futures.add(executor.submit(() -> {
                int fdid = (int) eform.get("id");
                Path eformPDFPath = eformManager.printEformPDF(loggedInInfo, fdid);
                try {
                    File exportFile = PathValidationUtils.validatePath(demoNo + "_eform_" + fdid + ".pdf", directory);
                    Files.move(eformPDFPath, exportFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    return new Object[]{eform, exportFile};
                } finally {
                    deleteRenderedFile(eformPDFPath);
                }
            }));
        }
        executor.shutdown();

        // check each thread for completion
        for (Future<Object[]> future : futures) {
            try {
                eformPDFList.add(future.get());
            } catch (ExecutionException e) {
                logger.error("Failed to generate eForm PDF", e.getCause());
                exportError.add("Error! An eForm of Patient " + demoNo + " could not be printed to PDF, not exported");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.error("Interrupted while generating eForm PDFs", e);
                exportError.add("Error! An eForm of Patient " + demoNo + " could not be printed to PDF, not exported");
            }
        }

        return eformPDFList;
    }

    /**
     * Prints every consultation request of the patient to PDF and adds it as a Report. Each PDF is a separate file
     * next to the patient XML, named in the report FilePath (OntarioMD Implementation Guide 15.1).
     *
     * @param patientRec PatientRecord the patient record the Reports are added to
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demoNo String the patient number
     * @param tmpDir String the export folder
     */
    void exportConsultationReports(PatientRecord patientRec, LoggedInInfo loggedInInfo, String demoNo, String tmpDir) {
        List<Object[]> consultationRequestPDFList = consultRequestToPDF(loggedInInfo, demoNo, new File(tmpDir));

        for (Object[] result : consultationRequestPDFList) {
            ConsultationRequestSearchResult consultationRequest = (ConsultationRequestSearchResult) result[0];
            File exportFile = (File) result[1];

            Reports reports = patientRec.addNewReports();
            reports.setFormat(cdsDt.ReportFormat.BINARY);
            reports.setClass1(cdsDt.ReportClass.CONSULTANT_REPORT);
            // the CDS report sub class holds at most 60 characters
            String serviceName = consultationRequest.getServiceName();
            if (StringUtils.filled(serviceName)) {
                reports.setSubClass(serviceName.length() > 60 ? serviceName.substring(0, 60) : serviceName);
            }
            reports.setFileExtensionAndVersion("PDF");
            reports.setMessageUniqueID(consultationRequest.getId() + "");

            if (consultationRequest.getReferralDate() != null) {
                reports.addNewSentDateTime().setFullDateTime(Util.calDateTZD(consultationRequest.getReferralDate()));
            }
            if (consultationRequest.getLastFollowUp() != null) {
                reports.addNewEventDateTime().setFullDateTime(Util.calDateTZD(consultationRequest.getLastFollowUp()));
            }

            reports.setFilePath(exportFile.getName());
            patientSeparateFiles.add(exportFile);
            addOneEntry(REPORTBINARY);
        }
    }

    /**
     * Prints every consultation request of the patient (all statuses except 7) to a PDF file in the given folder.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demoNo String the patient number
     * @param directory File the folder the PDFs are written to
     * @return List&lt;Object[]&gt; one {consultation request, PDF file} pair per printed consultation
     */
    List<Object[]> consultRequestToPDF(LoggedInInfo loggedInInfo, String demoNo, File directory) {
        List<ConsultationRequestSearchResult> consultRequestList = new ArrayList<>();
        // the search leaves out Completed (4) and Booking Confirmed (5) unless asked for them by status
        for (Integer status : new Integer[]{null, 4, 5}) {
            ConsultationRequestSearchFilter filter = new ConsultationRequestSearchFilter();
            filter.setDemographicNo(Integer.parseInt(demoNo));
            filter.setStatus(status);
            int consultationRequestCount = consultationManager.getConsultationCount(filter);
            if (consultationRequestCount == 0) continue;
            filter.setNumToReturn(consultationRequestCount);
            try {
                consultRequestList.addAll(consultationManager.search(loggedInInfo, filter));
            } catch (RuntimeException e) {
                // for example the user may not read consultations; the rest of the patient is still exported
                logger.error("Could not read the consultation requests of patient " + demoNo + ": " + e.getClass().getSimpleName());
                exportError.add("Error! Consultation requests of Patient " + demoNo + " could not be read, not exported");
                return new ArrayList<>();
            }
        }

        List<Object[]> consultationRequestPDFList = new ArrayList<>(); // [consultRequest, exportFile]
        for (ConsultationRequestSearchResult consultRequest : consultRequestList) {
            Path consultationRequestPDFPath = null;
            try {
                consultationRequestPDFPath = consultationManager.renderConsultationRequest(request, consultRequest);
                File exportFile = PathValidationUtils.validatePath(demoNo + "_consult_" + consultRequest.getId() + ".pdf", directory);
                Files.move(consultationRequestPDFPath, exportFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                consultationRequestPDFList.add(new Object[]{consultRequest, exportFile});
            } catch (Exception e) {
                logger.error("Failed to generate consultation request PDF", e);
                exportError.add("Error! A consultation request of Patient " + demoNo + " could not be printed to PDF, not exported");
            } finally {
                deleteRenderedFile(consultationRequestPDFPath);
            }
        }

        return consultationRequestPDFList;
    }

    /**
     * Prints every patient form (such as AR and WCB) of the patient to PDF and adds it as a Report. Each PDF is a
     * separate file next to the patient XML, named in the report FilePath (OntarioMD Implementation Guide 15.1).
     *
     * @param patientRec PatientRecord the patient record the Reports are added to
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demoNo String the patient number
     * @param tmpDir String the export folder
     */
    void exportPatientFormReports(PatientRecord patientRec, LoggedInInfo loggedInInfo, String demoNo, String tmpDir) {
        List<Object[]> patientFormPDFList = formsToPDF(loggedInInfo, demoNo, new File(tmpDir));

        // map each form into the CDS XML as a report
        for (Object[] result : patientFormPDFList) {
            EctFormData.PatientForm patientForm = (EctFormData.PatientForm) result[0];
            File exportFile = (File) result[1];

            Reports reports = patientRec.addNewReports();
            reports.setFormat(cdsDt.ReportFormat.BINARY);
            reports.setClass1(cdsDt.ReportClass.OTHER_LETTER);
            // the CDS report sub class holds at most 60 characters
            String formName = patientForm.getFormName();
            if (StringUtils.filled(formName)) {
                reports.setSubClass(formName.length() > 60 ? formName.substring(0, 60) : formName);
            }
            reports.setFileExtensionAndVersion("PDF");
            reports.setMessageUniqueID(patientForm.getFormId());

            if (patientForm.created != null) {
                reports.addNewSentDateTime().setFullDateTime(Util.calDateTZD(patientForm.created));
            }
            if (patientForm.edited != null) {
                reports.addNewEventDateTime().setFullDateTime(Util.calDateTZD(patientForm.edited));
            }

            reports.setFilePath(exportFile.getName());
            patientSeparateFiles.add(exportFile);
            addOneEntry(REPORTBINARY);
        }
    }

    /**
     * Prints every patient form that has a Jasper template to a PDF file in the given folder.
     *
     * @param loggedInInfo LoggedInInfo the user running the export
     * @param demoNo String the patient number
     * @param directory File the folder the PDFs are written to
     * @return List&lt;Object[]&gt; one {patient form, PDF file} pair per printed form
     */
    List<Object[]> formsToPDF(LoggedInInfo loggedInInfo, String demoNo, File directory) {
        List<EctFormData.PatientForm> patientForms;
        try {
            patientForms = formsManager.getEncounterFormsbyDemographicNumber(loggedInInfo, Integer.parseInt(demoNo), false, false);
        } catch (RuntimeException e) {
            // for example the user may not read forms; the rest of the patient is still exported
            logger.error("Could not read the forms of patient " + demoNo + ": " + e.getClass().getSimpleName());
            exportError.add("Error! Forms of Patient " + demoNo + " could not be read, not exported");
            return new ArrayList<>();
        }
        List<Object[]> patientFormPDFList = new ArrayList<>(); // [form, exportFile]
        if (patientForms == null || patientForms.isEmpty()) return patientFormPDFList;

        // HttpServletRequest is not thread-safe for concurrent forward() calls,
        // so patient forms must be rendered sequentially.
        for (EctFormData.PatientForm patientForm : patientForms) {
            Path formPDFPath = null;
            try {
                formPDFPath = formsManager.renderFormAsPDFFromTemplate(request, patientForm);
                // TODO: only BCAR2020, Rourke2017 and Rourke2020 have a PDF template; every other form
                // comes back null and is left out without a line in the export log.
                if (formPDFPath != null) {
                    // the form id alone is not unique, each form type has its own table
                    String formFileName = demoNo + "_form_" + patientForm.getFormName().replaceAll("[^A-Za-z0-9]", "") + "_" + patientForm.getFormId() + ".pdf";
                    File exportFile = PathValidationUtils.validatePath(formFileName, directory);
                    Files.move(formPDFPath, exportFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    patientFormPDFList.add(new Object[]{patientForm, exportFile});
                }
            } catch (Exception e) {
                logger.error("Failed to generate patient form PDF", e);
                exportError.add("Error! A form of Patient " + demoNo + " could not be printed to PDF, not exported");
            } finally {
                deleteRenderedFile(formPDFPath);
            }
        }

        return patientFormPDFList;
    }

    /**
     * Tells whether a report is too large to embed in the patient XML: over 10 MB, or more than the memory
     * still available (free heap plus what the heap can still grow by).
     *
     * @param size long the report size in bytes
     * @return boolean true when the report must go to a separate file
     */
    private boolean isTooLargeToEmbed(long size) {
        Runtime runtime = Runtime.getRuntime();
        long availableMemory = runtime.maxMemory() - runtime.totalMemory() + runtime.freeMemory();
        return size > MAX_EMBEDDED_REPORT_BYTES || size > availableMemory;
    }

    /**
     * Writes a report that is too large to embed as its own file in the export folder (OntarioMD
     * Implementation Guide 15.1). A file left half written by a failed copy is deleted.
     *
     * @param tmpDir String the export folder
     * @param fileName String the name of the separate file, unique within the export
     * @param source File the file to copy, or null to write data
     * @param data byte[] the report bytes, used when source is null
     * @return File the separate file
     * @throws IOException when the file cannot be written
     */
    private File writeSeparateReportFile(String tmpDir, String fileName, File source, byte[] data) throws IOException {
        File target = PathValidationUtils.validatePath(fileName, new File(tmpDir));
        try {
            if (source != null) {
                Files.copy(source.toPath(), target.toPath());
            } else {
                Files.write(target.toPath(), data);
            }
        } catch (IOException e) {
            Files.deleteIfExists(target.toPath());
            throw e;
        }
        return target;
    }

    /**
     * Adds a separate report file to the patient being exported. It is zipped into the same folder as the
     * patient XML, whose report FilePath names it. The export log notes it, so the importing vendor knows
     * this patient uses separate report files.
     *
     * @param separateFile File the separate report file
     */
    private void addSeparateReportFile(File separateFile) {
        patientSeparateFiles.add(separateFile);
        logger.warn("Report " + separateFile.getName() + " of " + separateFile.length() + " bytes exported as a separate file, not embedded");
        exportError.add("Report \"" + separateFile.getName() + "\" is larger than 10 MB, exported as a separate file next to the patient XML");
    }

    /**
     * Removes the characters XML does not allow: control characters other than tab, line feed and
     * carriage return, unpaired surrogates, U+FFFE and U+FFFF. Characters above U+FFFF are kept.
     *
     * @param text String the text to clean
     * @return String the text with only characters XML allows
     */
    static String removeInvalidXmlCharacters(String text) {
        StringBuilder cleaned = new StringBuilder(text.length());
        text.codePoints().filter(DemographicExportAction42Action::isXmlCharacter).forEach(cleaned::appendCodePoint);
        return cleaned.toString();
    }

    private static boolean isXmlCharacter(int c) {
        return c == 0x9 || c == 0xA || c == 0xD || (c >= 0x20 && c <= 0xD7FF) || (c >= 0xE000 && c <= 0xFFFD) || (c >= 0x10000 && c <= 0x10FFFF);
    }

    /**
     * The start of a text, at most the given number of characters, as the CDS schema counts them.
     * A character above U+FFFF counts once and is never cut in half.
     *
     * @param text String the text
     * @param maxCharacters int the most characters to keep
     * @return String the text, cut after maxCharacters characters
     */
    static String firstCharacters(String text, int maxCharacters) {
        if (text.codePointCount(0, text.length()) <= maxCharacters) return text;
        return text.substring(0, text.offsetByCodePoints(0, maxCharacters));
    }

    /**
     * Reads the value of one OBX. An old-format PATHL7 lab keeps its PDF in the first part of the
     * ED field instead of the last, so it is read from there, as the lab print does.
     *
     * @param h MessageHandler the parsed lab message
     * @param i int the OBR index
     * @param j int the OBX index
     * @return String the OBX value, or null or an empty string when it has none
     */
    String getLabResult(MessageHandler h, int i, int j) {
        String result = h.getOBXResult(i, j);
        if (StringUtils.empty(result) && h instanceof PATHL7Handler && ((PATHL7Handler) h).isLegacy(i, j)) {
            result = ((PATHL7Handler) h).getLegacyOBXResult(i, j);
        }
        return result;
    }

    /**
     * Writes one OBX of a lab that carries a file (an embedded PDF) as a CDS Report of class
     * "Lab Report", since a lab result value can only hold 120 characters of text.
     *
     * @param report Reports the new report element to fill
     * @param h MessageHandler the parsed lab message
     * @param name String the test name reported by the lab, used as the report sub class
     * @param result String the OBX value: the base64 PDF
     * @param comments String the OBX comments, or null
     * @param i int the OBR index
     * @param j int the OBX index
     * @param demoNo String the patient number, used with the lab number to name a PDF too large to embed
     * @param labNo int the lab number
     * @param tmpDir String the export folder that the separate PDF is written to
     */
    void exportEmbeddedLabReport(Reports report, MessageHandler h, String name, String result, String comments, int i, int j, String demoNo, int labNo, String tmpDir) {
        // a value that is not base64 is kept as a text report instead of a broken PDF
        if (BASE64_PATTERN.matcher(result.trim()).matches()) {
            byte[] pdf = Base64.decodeBase64(result.trim());
            String fileExt = Util.mimeToExt("application/pdf");
            File separateFile = null;
            if (isTooLargeToEmbed(pdf.length)) {
                try {
                    separateFile = writeSeparateReportFile(tmpDir, demoNo + "_lab_" + labNo + "_" + i + "-" + j + fileExt, null, pdf);
                } catch (IOException e) {
                    // the PDF is already in memory, so it is embedded instead
                    logger.error("Could not write lab " + labNo + " PDF as a separate file, embedding it", e);
                }
            }
            if (separateFile != null) {
                report.setFilePath(separateFile.getName());
                addSeparateReportFile(separateFile);
            } else {
                report.addNewContent().setMedia(pdf);
            }
            report.setFormat(cdsDt.ReportFormat.BINARY);
            report.setFileExtensionAndVersion(fileExt);
            addOneEntry(REPORTBINARY);
        } else {
            report.addNewContent().setTextContent(result);
            report.setFormat(cdsDt.ReportFormat.TEXT);
            report.setFileExtensionAndVersion(".txt");
            addOneEntry(REPORTTEXT);
        }
        report.setClass1(cdsDt.ReportClass.LAB_REPORT);

        // the CDS report sub class holds at most 60 characters
        if (StringUtils.filled(name)) {
            report.setSubClass(name.length() > 60 ? name.substring(0, 60) : name);
        }

        String observationDate = h.getTimeStamp(i, j);
        if (UtilDateUtilities.StringToDate(observationDate, "yyyy-MM-dd HH:mm:ss") != null) {
            report.addNewEventDateTime().setFullDateTime(Util.calDate(observationDate));
        }

        String requestDate = h.getRequestDate(i);
        if (UtilDateUtilities.StringToDate(requestDate, "yyyy-MM-dd HH:mm:ss") != null) {
            report.addNewSentDateTime().setFullDateTime(Util.calDate(requestDate));
        }

        if (StringUtils.filled(h.getPatientLocation())) {
            report.setSourceFacility(h.getPatientLocation());
        }

        if (StringUtils.filled(h.getAccessionNum())) {
            report.setMessageUniqueID(h.getAccessionNum());
        }

        if (StringUtils.filled(h.getDocName())) {
            Util.writeNameSimple(report.addNewRecipientName(), h.getDocName());
        }

        // OBX comments and the patient level lab comment share the one Notes field
        String notes = Util.addLine(comments, h.getNteForPID());
        if (StringUtils.filled(notes)) {
            report.setNotes(Util.replaceTags(notes));
        }
    }

    void exportLabResult(HashMap<String, String> labMea, LaboratoryResults labResults, String demoNo) {

        //lab test code, test name, test name reported by lab
        if (StringUtils.filled(labMea.get("identifier"))) labResults.setLabTestCode(labMea.get("identifier"));
        // TODO: populate TestName as maintained by EMR properly.  The key "name_internal" isn't used anywhere.
        if (StringUtils.filled(labMea.get("name_internal"))) labResults.setTestName(labMea.get("name_internal"));
        if (StringUtils.filled(labMea.get("name"))) labResults.setTestNameReportedByLab(labMea.get("name"));

        //laboratory name
        labResults.setLaboratoryName(StringUtils.noNull(labMea.get("labname")) + "^" + StringUtils.noNull(labMea.get("labType")));
        addOneEntry(LABS);
        if (StringUtils.empty(labResults.getLaboratoryName())) {
            exportError.add("Error! No Laboratory Name for Lab Test " + labResults.getLabTestCode() + " for Patient " + demoNo);
        }

        // lab collection datetime
        cdsDt.DateTimeFullOrPartial collDate = labResults.addNewCollectionDateTime();
        String sDateTime = labMea.get("datetime");
        if (StringUtils.filled(sDateTime)) {
            collDate.setFullDateTime(Util.calDate(sDateTime));
        } else {
            exportError.add("Error! No Collection Datetime for Lab Test " + labResults.getLabTestCode() + " for Patient " + demoNo);
            collDate.setFullDate(Util.calDate("0001-01-01"));
        }

        //lab normal/abnormal flag
		/*
		labResults.setResultNormalAbnormalFlag(cdsDt.ResultNormalAbnormalFlag.U);
		String abnormalFlag = StringUtils.noNull(labMea.get("abnormal"));
		if (abnormalFlag.equals("A") || abnormalFlag.equals("L")) labResults.setResultNormalAbnormalFlag(cdsDt.ResultNormalAbnormalFlag.Y);
		if (abnormalFlag.equals("N")) labResults.setResultNormalAbnormalFlag(cdsDt.ResultNormalAbnormalFlag.N);
*/
        //lab unit of measure
        String measureData = removeInvalidXmlCharacters(StringUtils.noNull(labMea.get("measureData")));
        // a result value holds at most 120 characters; longer text is kept whole in TestResultsInformationReportedByTheLab
        String fullResultText = null;
        if (StringUtils.filled(measureData)) {
            LaboratoryResults.Result result = labResults.addNewResult();
            if (measureData.codePointCount(0, measureData.length()) > LAB_RESULT_VALUE_MAX_LENGTH) {
                fullResultText = measureData;
                measureData = firstCharacters(measureData, LAB_RESULT_VALUE_MAX_LENGTH);
                exportError.add("Error! Result text length > 120 - truncated, full text in Test Results Information; Lab Test " + labResults.getLabTestCode() + " for Patient " + demoNo);
            }
            result.setValue(measureData);
            measureData = labMea.get("unit");
            if (StringUtils.filled(measureData)) result.setUnitOfMeasure(measureData);
        }
        if (fullResultText != null) {
            fullResultText = Util.replaceTags(fullResultText);
            if (fullResultText.codePointCount(0, fullResultText.length()) > LAB_RESULT_INFORMATION_MAX_LENGTH) {
                fullResultText = firstCharacters(fullResultText, LAB_RESULT_INFORMATION_MAX_LENGTH);
                exportError.add("Error! Result text length > " + LAB_RESULT_INFORMATION_MAX_LENGTH + " - truncated in Test Results Information; Lab Test " + labResults.getLabTestCode() + " for Patient " + demoNo);
            }
            labResults.setTestResultsInformationReportedByTheLab(fullResultText);
        }

        //lab accession number
        String accessionNo = StringUtils.noNull(labMea.get("accession"));
        if (StringUtils.filled(accessionNo)) {
            labResults.setAccessionNumber(accessionNo);
        }

        //notes from lab
        String labComments = StringUtils.noNull(labMea.get("comments"));
        if (StringUtils.filled(labComments)) {
            labResults.setNotesFromLab(Util.replaceTags(labComments));
        }

        ResultNormalAbnormalFlag rnaf = labResults.addNewResultNormalAbnormalFlag();
        rnaf.setResultNormalAbnormalFlagAsPlainText(labMea.get("abnormal"));
        //labResults.setResultNormalAbnormalFlag(rnaf);

        //lab reference range
        String range = StringUtils.noNull(labMea.get("range"));
        String min = StringUtils.noNull(labMea.get("minimum"));
        String max = StringUtils.noNull(labMea.get("maximum"));
        if (StringUtils.filled(range)) {
            LaboratoryResults.ReferenceRange refRange = labResults.addNewReferenceRange();
            if (StringUtils.filled(min) && StringUtils.filled(max)) {
                refRange.setLowLimit(min);
                refRange.setHighLimit(max);
            } else {
                refRange.setReferenceRangeText(range);
            }
        }

        //lab requisition datetime
        String reqDate = labMea.get("request_datetime");
        if (StringUtils.filled(reqDate))
            labResults.addNewLabRequisitionDateTime().setFullDateTime(Util.calDate(reqDate));

        //OLIS test result status
        String olis_status = labMea.get("olis_status");
        if (StringUtils.filled(olis_status)) labResults.setTestResultStatus(olis_status);

        //
        if ("BLOCKED".equals(labMea.get("blocked"))) {
            labResults.setBlockedTestResult(cdsDt.YIndicator.Y);
        }

        Integer labTable = CaseManagementNoteLink.LABTEST;
        String lab_no = labMea.get("lab_no");
        if (StringUtils.empty(lab_no)) {
            lab_no = labMea.get("lab_ppid");
            labTable = CaseManagementNoteLink.LABTEST2;
        }
        if (StringUtils.filled(lab_no)) {

            //lab annotation
            String other_id = StringUtils.noNull(labMea.get("other_id"));
            String annotation = getNonDumpNote(labTable, Long.valueOf(lab_no), other_id);
            if (StringUtils.filled(annotation)) labResults.setPhysiciansNotes(annotation);

//		  String info = labRoutingInfo.get("comment"); <--for whole report, may refer to >1 lab results


            //lab reviewer
            HashMap<String, Object> labRoutingInfo = new HashMap<String, Object>();
            if (labTable.equals(CaseManagementNoteLink.LABTEST))
                labRoutingInfo.putAll(ProviderLabRouting.getInfo(lab_no, "HL7"));
            else
                labRoutingInfo.putAll(ProviderLabRouting.getInfo(lab_no, "CML"));

            String timestamp = labRoutingInfo.get("timestamp").toString();
            String lab_provider_no = (String) labRoutingInfo.get("provider_no");

            // ProviderLabRoutingDao assigns UNCLAIMED_PROVIDER = "0"
            if (UtilDateUtilities.StringToDate(timestamp, "yyyy-MM-dd HH:mm:ss") != null &&
                    !"0".equals(lab_provider_no) && !"".equals(lab_provider_no)) {
                LaboratoryResults.ResultReviewer reviewer = labResults.addNewResultReviewer();
                reviewer.addNewDateTimeResultReviewed().setFullDateTime(Util.calDate(timestamp));
                //reviewer name
                cdsDt.PersonNameSimple reviewerName = reviewer.addNewName();
                ProviderData pvd = new ProviderData(lab_provider_no);
                Util.writeNameSimple(reviewerName, pvd.getFirst_name(), pvd.getLast_name());
                if (StringUtils.filled(pvd.getOhip_no()) && pvd.getOhip_no().length() <= 6)
                    reviewer.setOHIPPhysicianId(pvd.getOhip_no());
            }
        }
    }

    private Float getDosageValue(String dosage) {
        String[] dosageBreak = getDosageMultiple1st(dosage).split(" ");

        if (NumberUtils.isNumber(dosageBreak[0])) return Float.parseFloat(dosageBreak[0]);
        else return 0f;
    }

    private String getDosageUnit(String dosage) {
        String[] dosageBreak = getDosageMultiple1st(dosage).split(" ");

        if (dosageBreak.length == 2) return dosageBreak[1].trim();
        else return null;
    }

    private String getDosageMultiple1st(String dosage) {
        if (StringUtils.empty(dosage)) return "";

        String[] dosageMultiple = dosage.split("/");
        return dosageMultiple[0].trim();
    }

    private String getProviderName(LoggedInInfo loggedInInfo, String providerNo) {
        if (StringUtils.isNullOrEmpty(providerNo)) {
            return "";
        }
        providerCache.computeIfAbsent(providerNo, id -> providerManager.getProvider(loggedInInfo, id));
        Provider provider = providerCache.get(providerNo);
        if (provider == null) {
            return "";
        }

        return provider.getFirstName() + "_" + provider.getLastName() + "_" + provider.getOhipNo();
    }

    public Boolean validateExport(File f) {
        Boolean result = true;

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        
        try {
            // Disable external entities to prevent XXE attacks
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            
            // Disable XInclude
            factory.setXIncludeAware(false);
            
            // Disabled expansion of entity references
            factory.setExpandEntityReferences(false);
        } catch (ParserConfigurationException e) {
            logger.error("Failed to configure XML parser security features", e);
            return false;
        }
        
        DocumentBuilder builder = null;
        try {
            builder = factory.newDocumentBuilder();
        } catch (ParserConfigurationException e1) {
            logger.error("Parse exception", e1);
            return false;
        }

        URL url = getClass().getResource("/omdDataMigration/EMR_Data_Migration_Schema.xsd");
        String constant = XMLConstants.W3C_XML_SCHEMA_NS_URI;
        SchemaFactory xsdFactory = SchemaFactory.newInstance(constant);
        Schema schema = null;
        try {
            schema = xsdFactory.newSchema(url);
        } catch (SAXException e) {
            logger.error("Parse exception", e);
            return false;
        }
        factory.setSchema(schema);


        Document doc = null;
        try {
            doc = builder.parse(f);
        } catch (Exception e) {
            logger.error("Parse exception", e);
            exportError.add("XML file is not valid: " + e.getMessage());
            return false;
        }

        // Check whether document is valid; validation stops at first error detected.
        Validator validator = schema.newValidator();
        try {
            validator.validate(new DOMSource(doc));
        } catch (Exception e) {
            logger.error("In file '{}': {}", f.getName(), e.getMessage());
            exportError.add("XML file is not valid: " + e.getMessage());
            return false;
        }
        return result;

    }

    private String getSimpleDateFormatFromPatientDateFormat(String fmt) {
        if (fmt == null)
            return null;

        if ("YYYY".equals(fmt)) {
            return "yyyy";
        }
        if ("YYYY-MM".equals(fmt)) {
            return "yyyy-MM";
        }
        return null;
    }

    protected void addResidualInformation(ResidualInformation ri, String dataType, String name, String value) {
        DataElement de = ri.addNewDataElement();
        de.setContent(value);
        de.setDataType(dataType);
        de.setName(name);
    }

    String demographicNo;
    String patientSet;
    String pgpReady;
    String template;

    boolean exPersonalHistory;
    boolean exFamilyHistory;
    boolean exPastHealth;
    boolean exProblemList;
    boolean exRiskFactors;
    boolean exAllergiesAndAdverseReactions;
    boolean exMedicationsAndTreatments;
    boolean exImmunizations;
    boolean exLaboratoryResults;
    boolean exAppointments;
    boolean exClinicalNotes;
    boolean exReportsReceived;
    boolean exCareElements;
    boolean exAlertsAndSpecialNeeds;


    String providerNo;

    /**
     * Getter for properties.
     *
     * @return Value of properties.
     */
    public String getDemographicNo() {
        return demographicNo;
    }

    public String getPatientSet() {
        return patientSet;
    }

    public String getPgpReady() {
        return pgpReady;
    }

    public String getTemplate() {
        return template;
    }

    public boolean getExPersonalHistory() {
        return exPersonalHistory;
    }

    public boolean getExFamilyHistory() {
        return exFamilyHistory;
    }

    public boolean getExPastHealth() {
        return exPastHealth;
    }

    public boolean getExProblemList() {
        return exProblemList;
    }

    public boolean getExRiskFactors() {
        return exRiskFactors;
    }

    public boolean getExAllergiesAndAdverseReactions() {
        return exAllergiesAndAdverseReactions;
    }

    public boolean getExMedicationsAndTreatments() {
        return exMedicationsAndTreatments;
    }

    public boolean getExImmunizations() {
        return exImmunizations;
    }

    public boolean getExLaboratoryResults() {
        return exLaboratoryResults;
    }

    public boolean getExAppointments() {
        return exAppointments;
    }

    public boolean getExClinicalNotes() {
        return exClinicalNotes;
    }

    public boolean getExReportsReceived() {
        return exReportsReceived;
    }

    public boolean getExAlertsAndSpecialNeeds() {
        return exAlertsAndSpecialNeeds;
    }

    public boolean getExCareElements() {
        return exCareElements;
    }

    /**
     * Setter for properties
     *
     * @param demographicNo
     */
    public void setDemographicNo(String demographicNo) {
        this.demographicNo = demographicNo;
    }

    public void setPatientSet(String patientSet) {
        this.patientSet = patientSet;
    }

    public void setPgpReady(String pgpReady) {
        this.pgpReady = pgpReady;
    }

    public void setTemplate(String template) {
        this.template = template;
    }

    public void setExPersonalHistory(boolean rhs) {
        this.exPersonalHistory = rhs;
    }

    public void setExFamilyHistory(boolean rhs) {
        this.exFamilyHistory = rhs;
    }

    public void setExPastHealth(boolean rhs) {
        this.exPastHealth = rhs;
    }

    public void setExProblemList(boolean rhs) {
        this.exProblemList = rhs;
    }

    public void setExRiskFactors(boolean rhs) {
        this.exRiskFactors = rhs;
    }

    public void setExAllergiesAndAdverseReactions(boolean rhs) {
        this.exAllergiesAndAdverseReactions = rhs;
    }

    public void setExMedicationsAndTreatments(boolean rhs) {
        this.exMedicationsAndTreatments = rhs;
    }

    public void setExImmunizations(boolean rhs) {
        this.exImmunizations = rhs;
    }

    public void setExLaboratoryResults(boolean rhs) {
        this.exLaboratoryResults = rhs;
    }

    public void setExAppointments(boolean rhs) {
        this.exAppointments = rhs;
    }

    public void setExClinicalNotes(boolean rhs) {
        this.exClinicalNotes = rhs;
    }

    public void setExReportsReceived(boolean rhs) {
        this.exReportsReceived = rhs;
    }

    public void setExAlertsAndSpecialNeeds(boolean rhs) {
        this.exAlertsAndSpecialNeeds = rhs;
    }

    public void setExCareElements(boolean rhs) {
        this.exCareElements = rhs;
    }

    public String getProviderNo() {
        return providerNo;
    }

    public void setProviderNo(String providerNo) {
        this.providerNo = providerNo;
    }

    /**
     * Sets a cookie to signal export status to the client-side JavaScript.
     * This allows the UI to know when the export has completed or failed.
     *
     * <p>The Secure flag is set based on the request protocol - only set for HTTPS
     * to ensure the cookie works in both development (HTTP) and production (HTTPS).</p>
     *
     * @param response the HTTP response to add the cookie to
     * @param status the export status: "success", or one of the EXPORT_ERROR_ values naming why the export failed
     */
    private void setExportStatusCookie(HttpServletResponse response, String status) {
        Cookie cookie = new Cookie("exportStatus", status);
        cookie.setPath("/");
        cookie.setMaxAge(60);
        cookie.setSecure(request.isSecure());
        response.addCookie(cookie);
    }
}

class Enrolment {
    public String status;
    public Date date;
    public String enrolledTo;
    public Date terminationDate;
    public String terminationReason;

    public String toString() {
        return "Enrolment: status=" + status + ",date=" + date + ",enroledTo=" + enrolledTo + ",terminationDate=" + terminationDate + ",terminationReason=" + terminationReason;
    }
}
