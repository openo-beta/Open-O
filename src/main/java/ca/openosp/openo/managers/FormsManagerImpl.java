//CHECKSTYLE:OFF

package ca.openosp.openo.managers;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.stream.Collectors;

import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.export.JRPdfExporter;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleOutputStreamExporterOutput;

import org.apache.logging.log4j.Logger;
import ca.openosp.openo.commn.dao.EFormDao;
import ca.openosp.openo.commn.dao.EFormDao.EFormSortOrder;
import ca.openosp.openo.commn.dao.EFormDataDao;
import ca.openosp.openo.commn.dao.EFormGroupDao;
import ca.openosp.openo.commn.dao.EncounterFormDao;
import ca.openosp.openo.commn.model.EForm;
import ca.openosp.openo.commn.model.EFormData;
import ca.openosp.openo.commn.model.EncounterForm;
import ca.openosp.openo.utility.LoggedInInfo;
import ca.openosp.openo.utility.MiscUtils;
import ca.openosp.openo.utility.PDFGenerationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import ca.openosp.openo.documentManager.ConvertToEdoc;
import ca.openosp.openo.documentManager.EDoc;
import ca.openosp.openo.form.FrmRecord;
import ca.openosp.openo.form.FrmRecordFactory;
import ca.openosp.openo.form.util.FormTransportContainer;
import ca.openosp.openo.form.util.LanguageUtil;
import ca.openosp.openo.log.LogAction;
import ca.openosp.openo.encounter.data.EctFormData;
import ca.openosp.openo.encounter.data.EctFormData.PatientForm;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * This class will change soon to incorporate dealing with forms
 */
@Service
public class FormsManagerImpl implements FormsManager {
    private final Logger logger = MiscUtils.getLogger();

    @Autowired
    private EFormDao eformDao;

    @Autowired
    private EFormGroupDao eFormGroupDao;

    @Autowired
    private EFormDataDao eFormDataDao;

    @Autowired
    private EncounterFormDao encounterFormDao;

    @Autowired
    DocumentManager documentManager;

    @Autowired
    private SecurityInfoManager securityInfoManager;

    @Autowired
    private NioFileManager nioFileManager;


    /**
     * Finds all eforms based on the status.
     *
     * @param status    Status to be used when looking up forms.
     * @param sortOrder Order how records should be sorted. Providing no sort order
     *                  delegates to the default sorting order of the persistence
     *                  providers
     * @return Returns the list of all forms with the specified status.
     */
    @Override
    public List<EForm> findByStatus(LoggedInInfo loggedInInfo, boolean status, EFormSortOrder sortOrder) {
        List<EForm> results = eformDao.findByStatus(status, sortOrder);

        if (results.size() > 0) {
            String resultIds = EForm.getIdsAsStringList(results);
            LogAction.addLogSynchronous(loggedInInfo, "FormsManager.findByStatus", "ids returned=" + resultIds);
        }

        return (results);
    }

    /**
     * get eform in group by group name
     *
     * @param groupName
     * @return list of EForms
     */
    @Override
    public List<EForm> getEfromInGroupByGroupName(LoggedInInfo loggedInInfo, String groupName) {
        List<EForm> results = eformDao.getEfromInGroupByGroupName(groupName);
        if (results.size() > 0) {
            String resultIds = EForm.getIdsAsStringList(results);
            LogAction.addLogSynchronous(loggedInInfo, "FormsManager.getEfromInGroupByGroupName",
                    "ids returned=" + resultIds);
        }

        return (results);
    }

    @Override
    public List<String> getGroupNames() {
        return eFormGroupDao.getGroupNames();
    }

    @Override
    public List<EFormData> findByDemographicId(LoggedInInfo loggedInInfo, Integer demographicId) {
        List<EFormData> results = eFormDataDao.findByDemographicId(demographicId);
        if (results.size() > 0) {
            String resultIds = EForm.getIdsAsStringList(results);
            LogAction.addLogSynchronous(loggedInInfo, "FormsManager.findByDemographicId", "ids returned=" + resultIds);
        }

        return (results);

    }

    @Override
    public List<EncounterForm> getAllEncounterForms() {
        List<EncounterForm> results = encounterFormDao.findAll();
        Collections.sort(results, EncounterForm.FORM_NAME_COMPARATOR);
        return (results);
    }

    @Override
    public List<EncounterForm> getSelectedEncounterForms() {
        List<EncounterForm> results = encounterFormDao.findAllNotHidden();
        Collections.sort(results, EncounterForm.FORM_NAME_COMPARATOR);
        return (results);
    }

    @Override
    public List<PatientForm> getEncounterFormsbyDemographicNumber(LoggedInInfo loggedInInfo, Integer demographicId,
                                                                  boolean getAllVersions, boolean getOnlyPDFReadyForms) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)) {
            throw new RuntimeException("missing required sec object (_form)");
        }

        return processEncounterForms(loggedInInfo, demographicId, getAllVersions, getOnlyPDFReadyForms);
    }

    @Override
    public Map<Integer, List<PatientForm>> getEncounterFormsByDemographicNumbers(LoggedInInfo loggedInInfo,
                                                                                 Collection<Integer> demographicIds,
                                                                                 boolean getAllVersions,
                                                                                 boolean getOnlyPDFReadyForms) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)) {
            throw new RuntimeException("missing required sec object (_form)");
        }
        if (demographicIds == null || demographicIds.isEmpty()) {
            return Collections.emptyMap();
        }

        // Read the encounter form configuration once for the whole batch. Doing it per patient
        // dominates the cost of rendering a list: it is a static ~40 row table, and re-reading it
        // per patient measured ~100x slower than the per-patient form queries themselves.
        List<EncounterForm> encounterFormList = filterToRequestedForms(getOnlyPDFReadyForms);

        Map<Integer, List<PatientForm>> formsByDemographic = new HashMap<>();
        for (Integer demographicId : demographicIds) {
            formsByDemographic.put(demographicId,
                    collectPatientForms(encounterFormList, demographicId, getAllVersions));
        }
        return formsByDemographic;
    }

    private List<PatientForm> processEncounterForms(LoggedInInfo loggedInInfo, Integer demographicId,
                                                    boolean getAllVersions, boolean getOnlyPDFReadyForms) {
        return collectPatientForms(filterToRequestedForms(getOnlyPDFReadyForms), demographicId, getAllVersions);
    }

    /**
     * Returns the encounter form configuration, narrowed to the PDF-ready forms when requested.
     */
    private List<EncounterForm> filterToRequestedForms(boolean getOnlyPDFReadyForms) {
        List<EncounterForm> encounterFormList = getAllEncounterForms();
        if (!getOnlyPDFReadyForms) {
            return encounterFormList;
        }

        List<String> pdfReadyFormNames = getPDFReadyFormNames();
        List<EncounterForm> pdfReadyForms = new ArrayList<>();
        for (EncounterForm encounterForm : encounterFormList) {
            if (pdfReadyFormNames.contains(encounterForm.getFormName())) {
                pdfReadyForms.add(encounterForm);
            }
        }
        return pdfReadyForms;
    }

    /**
     * Reads one patient's instances of each supplied form, one query per form table.
     */
    private List<PatientForm> collectPatientForms(List<EncounterForm> encounterFormList, Integer demographicId,
                                                  boolean getAllVersions) {
        List<PatientForm> patientFormList = new ArrayList<PatientForm>();
        for (EncounterForm encounterForm : encounterFormList) {
            String table = encounterForm.getFormTable();
            PatientForm[] patientFormArray = EctFormData.getPatientForms(demographicId + "", table);
            int maxFormsToProcess = getAllVersions ? patientFormArray.length : Math.min(1, patientFormArray.length);
            for (int i = 0; i < maxFormsToProcess; i++) {
                PatientForm patientForm = patientFormArray[i];
                patientForm.setTable(table);
                patientForm.setFormName(encounterForm.getFormName());
                patientFormList.add(patientForm);
            }
        }
        return patientFormList;
    }


    private List<String> getPDFReadyFormNames() {
        List<String> pdfReadyFormList = new ArrayList<>();
        pdfReadyFormList.add("Annual");
        return pdfReadyFormList;
    }

    /**
     * Saves a form as PDF EDoc.
     * Returns the id of the converted document.
     */
    @Override
    public Integer saveFormDataAsEDoc(LoggedInInfo loggedInInfo, FormTransportContainer formTransportContainer) {

        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_edoc", SecurityInfoManager.WRITE, null)) {
            throw new RuntimeException("missing required sec object (_eform)");
        }

        EDoc edoc = ConvertToEdoc.from(formTransportContainer);
        documentManager.moveDocument(loggedInInfo, edoc.getDocument(), edoc.getFilePath(), null);
        edoc.setFilePath(null);
        Integer documentId = documentManager.saveDocument(loggedInInfo, edoc);

        if (documentId != null) {
            LogAction.addLogSynchronous(loggedInInfo, "FormsManager.saveFormDataAsEDoc",
                    "Document ID saved: " + documentId);
        } else {
            LogAction.addLogSynchronous(loggedInInfo, "FormsManager.saveFormDataAsEDoc",
                    "Document conversion for Form " + edoc.getFileName() + " failed.");
        }

        return documentId;
    }


    /**
     * Please refrain from using this method unless your form ID is sourced from PDF-ready forms, as the form ID alone is not guaranteed to be unique.
     * To generate a PDF of a specific form, provide both the form ID and name, as they collectively ensure accurate identification.
     */
    @Override
    public Path renderForm(HttpServletRequest request, HttpServletResponse response, Integer formId, Integer demographicNo) throws PDFGenerationException {
        EctFormData.PatientForm patientForm = null;
        List<EncounterForm> encounterFormList = getAllEncounterForms();
        List<String> pdfReadyFormList = getPDFReadyFormNames();

        for (EncounterForm encounterForm : encounterFormList) {
            String formName = encounterForm.getFormName();
            String table = encounterForm.getFormTable();
            if (!pdfReadyFormList.contains(formName)) {
                continue;
            }
            patientForm = new PatientForm(table, formName, formId, demographicNo);
        }

        if (patientForm == null) {
            throw new PDFGenerationException("Error Details: Form with id: " + formId + " is not a PDF-ready form");
        }

        return renderForm(request, response, patientForm);
    }

    @Override
    public Path renderForm(LoggedInInfo loggedInInfo, FormTransportContainer formTransportContainer) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)) {
            throw new RuntimeException("missing required sec object (_form)");
        }

        LogAction.addLogSynchronous(loggedInInfo, "FormsManager.saveFormAsTempPdf", "");

        return ConvertToEdoc.saveAsTempPDF(formTransportContainer);
    }

    /**
     * This method processes a PatientForm, which can be null, and retrieves data using the 'formId', 'formName',
     * and 'demographicNo' parameters from the HttpServletRequest request.
     *
     * @param form    The PatientForm to process (can be null).
     * @param request The HttpServletRequest containing the parameters.
     */
    @Override
    public Path renderForm(HttpServletRequest request, HttpServletResponse response, EctFormData.PatientForm form) throws PDFGenerationException {
        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        if (loggedInInfo != null && loggedInInfo.getLoggedInProvider() == null) {
            loggedInInfo = LoggedInInfo.getLoggedInInfoFromRequest(request);
        }
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)) {
            throw new RuntimeException("missing required sec object (_form)");
        }

        FormTransportContainer formTransportContainer = getFormTransportContainer(request, response, form);
        Path path = null;
        try {
            path = ConvertToEdoc.saveAsTempPDF(formTransportContainer);
        } catch (Exception e) {
            throw new PDFGenerationException("Error Details: Form [" + formTransportContainer.getFormName() + "] could not be converted into a PDF", e);
        }
        return path;
    }

    @Override
    public Path renderFormAsPDFFromTemplate(HttpServletRequest request, PatientForm form) throws PDFGenerationException {
        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)) {
            throw new RuntimeException("missing required sec object (_form)");
        }
        String formName = form.getFormName();

        String formTableName = form.getTable();
        String formId = form.getFormId();
        String demographicNo = form.getDemoNo();
        String formRecordName = formTableName.replace("form", "");
        String fileName = formName + "_" + demographicNo + "_" + new Date().getTime() + ".pdf";

        FrmRecord formRecord = new FrmRecordFactory().factory(formRecordName);
        Path pdfPath = null;
        switch (formRecordName) {
            case "BCAR2020":
                pdfPath = generateJasperForm(loggedInInfo, formRecord, "/oscar/form/bcar2020/", fileName, formId, demographicNo);
                break;
            case "Rourke2017":
                pdfPath = generateJasperForm(loggedInInfo, formRecord, "/oscar/form/rourke2017/", fileName, formId, demographicNo);
                break;
            case "Rourke2020":
                pdfPath = generateJasperForm(loggedInInfo, formRecord, "/oscar/form/rourke2020/", fileName, formId, demographicNo);
                break;
//			default : pdfPath = renderForm(request, response, form);
            // = "/oscar/form/prop/";
        }

        return pdfPath;
    }

    /**
     * Generates a Jasper report PDF file by compiling, filling, and exporting .jrxml report templates.
     *
     * @param loggedInInfo LoggedInInfo the information about the currently logged-in user
     * @param formRecord FrmRecord details about the form record, used for fetching report data
     * @param resourcePath String the path to the directory containing the .jrxml templates and associated resources
     * @param fileName String the desired name of the generated PDF file
     * @param formId String the unique identifier of the form
     * @param demographicNo String the demographic number for which the form is being generated
     * @return Path the generated PDF file, or null if an error occurs while listing the resources
     * @throws RuntimeException if an exception occurs during report compilation, filling, or exporting
     */
    private Path generateJasperForm(LoggedInInfo loggedInInfo, FrmRecord formRecord, String resourcePath,
                                    String fileName, String formId, String demographicNo) {

        ClassLoader cl = getClass().getClassLoader();

        // get a list of pages to print from the given resource path.
        List<String> jrxmlFiles;
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath*:" + resourcePath + "*.jrxml");
            jrxmlFiles = Arrays.stream(resources)
                    .map(Resource::getFilename)
                    .filter(Objects::nonNull)
                    .sorted()
                    .collect(Collectors.toList());
        } catch (IOException e) {
            logger.error("Could not list jrxml resources at " + resourcePath, e);
            return null;
        }

        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            List<JasperPrint> pages = new ArrayList<>();

            for (String jrxmlFile : jrxmlFiles) {
                String pageImage = resourcePath + jrxmlFile.replace(".jrxml", ".png");
                String reportUri = resourcePath + jrxmlFile;

                // TODO: BCAR2020 keeps the data of each page apart, but this loads page 1 only, so
                // pages 2-5 print blank. Pass the page number of the jrxml file (BCAR2020_pg3.jrxml = 3).
                Properties recordData = formRecord.getFormRecord(loggedInInfo, Integer.parseInt(demographicNo), Integer.parseInt(formId));
                recordData.setProperty("background_image", cl.getResource(pageImage).toString());
                recordData.setProperty("s_languagePreferred", LanguageUtil.getLanguage(recordData.getProperty("s_languagePreferred", "")));

                JasperReport report = JasperCompileManager.compileReport(cl.getResource(reportUri).toURI().getPath());
                JasperPrint jasperPrint = JasperFillManager.fillReport(report, (Map) recordData, new JREmptyDataSource());

                pages.add(jasperPrint);
            }

            JRPdfExporter exporter = new JRPdfExporter();
            exporter.setExporterInput(SimpleExporterInput.getInstance(pages));
            exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(os));
            exporter.exportReport();

            return nioFileManager.saveTempFile(fileName, os);
        } catch (URISyntaxException | IOException | JRException | SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private FormTransportContainer getFormTransportContainer(HttpServletRequest request, HttpServletResponse response,
                                                             EctFormData.PatientForm form) throws PDFGenerationException {
        LoggedInInfo loggedInInfo = LoggedInInfo.getLoggedInInfoFromSession(request);
        String formId = request.getParameter("formId") != null ? request.getParameter("formId") : form.getFormId();
        String formName = request.getParameter("formName") != null ? request.getParameter("formName")
                : form.getFormName();
        String demographicNo = request.getParameter("demographicNo") != null ? request.getParameter("demographicNo")
                : form.getDemoNo();
        String formPath = "/form/forwardshortcutname.jsp?method=fetch&formname=" + formName + "&demographic_no="
                + demographicNo + "&formId=" + formId;
        FormTransportContainer formTransportContainer = null;
        try {
            formTransportContainer = new FormTransportContainer(response, request, formPath);
            formTransportContainer.setDemographicNo(demographicNo);
            formTransportContainer.setProviderNo(loggedInInfo.getLoggedInProviderNo());
            formTransportContainer.setSubject(formName + " Form ID " + formId);
            formTransportContainer.setFormName(formName);
            formTransportContainer.setRealPath(request.getServletContext().getRealPath(File.separator));
        } catch (ServletException | IOException e) {
            throw new PDFGenerationException("An error occurred while processing the form. " + "Form name: " + formName,
                    e);
        }
        return formTransportContainer;
    }

    /**
     * Please refrain from using this method unless your form ID is sourced from PDF-ready forms, as the form ID alone is not guaranteed to be unique.
     * Fetch a specific form by providing both the form ID and name, as they collectively ensure accurate identification.
     */
    public PatientForm getFormById(LoggedInInfo loggedInInfo, Integer formId, Integer demographicNo) {
        if (!securityInfoManager.hasPrivilege(loggedInInfo, "_form", SecurityInfoManager.READ, null)) {
            throw new RuntimeException("missing required sec object (_form)");
        }

        PatientForm patientForm = null;
        List<EncounterForm> encounterFormList = getAllEncounterForms();
        List<String> pdfReadyFormList = getPDFReadyFormNames();

        for (EncounterForm encounterForm : encounterFormList) {
            String formName = encounterForm.getFormName();
            String table = encounterForm.getFormTable();
            if (!pdfReadyFormList.contains(formName)) {
                continue;
            }
            patientForm = new PatientForm(table, formName, formId, demographicNo);
            if (patientForm != null) {
                break;
            }
        }

        return patientForm;
    }

}
