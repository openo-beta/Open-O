//CHECKSTYLE:OFF
package ca.openosp.openo.demographic.pageUtil;

import cds.LaboratoryResultsDocument;
import cdsDt.DateTimeFullOrPartial;
import org.apache.logging.log4j.Logger;
import ca.openosp.openo.commn.model.Demographic;
import ca.openosp.openo.commn.model.Provider;
import ca.openosp.openo.commn.model.ProviderLabRoutingModel;
import ca.openosp.openo.managers.ProviderManager2;
import ca.openosp.openo.utility.MiscUtils;
import ca.openosp.openo.utility.SpringUtils;
import ca.openosp.openo.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * HL7 message generator for laboratory results integration in OpenO EMR.
 *
 * <p>This class constructs HL7 v2.3 ORU^R01 (Unsolicited Observation Result) messages
 * from laboratory result data. It supports multiple Canadian laboratory information
 * systems including MDS (LifeLabs), GDML (Gamma-Dynacare), CML (Calgary Medical Labs),
 * PATHL7, and ExcellerisON.</p>
 *
 * <p>The generated HL7 messages conform to different message structure variants based
 * on the laboratory type:</p>
 * <ul>
 *   <li><b>MDS</b> - Uses custom Z-segments (ZLB, ZRG, ZMN, ZMC, ZCL, ZPD, ZFR, ZCT) for
 *       LifeLabs-specific data elements</li>
 *   <li><b>GDML</b> - Gamma-Dynacare format with standard HL7 segments</li>
 *   <li><b>CML</b> - Calgary Medical Labs standard format with ORC/OBR/OBX segments</li>
 *   <li><b>PATHL7</b> - Wrapped in XML container for laboratory systems requiring XML transport</li>
 *   <li><b>ExcellerisON</b> - Ontario-specific Excelleris format with XML wrapper</li>
 * </ul>
 *
 * <p>Key HL7 message components generated:</p>
 * <ul>
 *   <li><b>MSH</b> - Message Header with sender/receiver identification and message type</li>
 *   <li><b>PID</b> - Patient Identification with demographics and health card number</li>
 *   <li><b>ORC</b> - Common Order segment for order control information</li>
 *   <li><b>OBR</b> - Observation Request with test code and collection times</li>
 *   <li><b>OBX</b> - Observation Result with test results, units, and reference ranges</li>
 *   <li><b>NTE</b> - Notes and Comments for lab-provided narrative text</li>
 *   <li><b>Z-segments</b> - Custom segments for laboratory-specific data (MDS only)</li>
 * </ul>
 *
 * <p>The class handles various data formats including embedded PDF results encoded in Base64,
 * multi-line notes, and province-specific health card number formatting.</p>
 *
 * <p><b>Healthcare Context:</b></p>
 * <ul>
 *   <li>Supports Canadian provincial health insurance number (HIN) formats</li>
 *   <li>Handles laboratory result status (Final, Preliminary, Corrected)</li>
 *   <li>Processes abnormal flags (Normal, Abnormal, Critical, Low, High)</li>
 *   <li>Manages reference ranges and units of measure</li>
 *   <li>Supports blocked test results (privacy-protected)</li>
 * </ul>
 *
 * @see ca.openosp.openo.commn.model.Demographic
 * @see cds.LaboratoryResultsDocument
 * @since 2026-01-24
 */
/**
 * The HL7CreateFile class is responsible for generating HL7 formatted messages
 * based on demographic information and laboratory results data from OMD CDS XML import files. It provides
 * methods for constructing various HL7 segments such as MSH, PID, OBR, OBX,
 * and custom segments like ZFR, ZMC, ZMN, and ZRG, which are specific to the
 * application's requirements.
 */
public class HL7CreateFile {
    private final Demographic demographic;
    private final ProviderManager2 providerManager = SpringUtils.getBean(ProviderManager2.class);

    // CML is considered the most generic ORU HL7 lab type
    private String LAB_TYPE = "CML";
    Integer resultCount = 1;
    private static final Logger logger = MiscUtils.getLogger();
    private static final SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    private static final SimpleDateFormat inputDateOnlyFormat = new SimpleDateFormat("yyyy-MM-dd");
    private static final SimpleDateFormat xmlTimezoneOffSetDateTime = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX");
    private static final SimpleDateFormat fullDateTime = new SimpleDateFormat("yyyyMMddHHmmss");
    private static final SimpleDateFormat fullDate = new SimpleDateFormat("yyyyMMdd");
    private static final List<String> aliasForPathL7 = new ArrayList<>(
            Arrays.asList("TRANSFHA", "FHAM", "LIFELABS", "EXCELLERIS", "BCB", "VPP-BCC",
                    "SG", "CDC", "VPP-PHC", "VCH", "PATHL7", "VPP-CDC", "VPP-BCCA", "VPP-VCH", "PHC")
    );
    private Map<String, ProviderLabRoutingModel> providerLabRoutingQueue;
    private final StringBuilder reviewerComment;


    /**
     * Constructs an HL7 message generator for a specific patient.
     *
     * @param demographic Demographic the patient demographic information including name, date of birth,
     *                    sex, health insurance number, and contact information
     */
    public HL7CreateFile(Demographic demographic) {
        this.demographic = demographic;
        this.reviewerComment = new StringBuilder();
    }

    /**
     * Generates a complete HL7 v2.3 ORU^R01 message from laboratory results.
     *
     * <p>This method constructs an HL7 message by assembling multiple segments in the proper
     * sequence based on the laboratory type. The message structure varies depending on whether
     * the results are from MDS (LifeLabs), GDML (Gamma-Dynacare), CML, PATHL7, or ExcellerisON.</p>
     *
     * <p>The laboratory type is automatically detected from the laboratory name in the first
     * result and determines which segments and segment order to use:</p>
     * <ul>
     *   <li><b>MDS</b>: MSH, ZLB, ZRG, ZMN, ZMC, ZCL, PID, ZPD (if blocked), PV1, ZFR, ZCT, OBR, OBX, NTE</li>
     *   <li><b>GDML</b>: MSH, PID, OBR, OBX, NTE</li>
     *   <li><b>CML/PATHL7/ExcellerisON</b>: MSH, PID, ORC, OBR, OBX, NTE (wrapped in XML for PATHL7/ExcellerisON)</li>
     * </ul>
     *
     * <p>The method handles special cases including:</p>
     * <ul>
     *   <li>Blocked test results (privacy-protected results indicated by ZPD segment)</li>
     *   <li>Base64-encoded PDF results embedded in OBX segments</li>
     *   <li>Multi-line laboratory notes split across multiple NTE or ZMC segments</li>
     *   <li>XML wrapper for PATHL7 and ExcellerisON laboratory systems</li>
     * </ul>
     *
     * @param labs List&lt;LaboratoryResultsDocument.LaboratoryResults&gt; the laboratory results to include
     *             in the HL7 message; must contain at least one result
     * @return String the complete HL7 message with newline-separated segments, or empty string if
     *         the labs list is null or empty
     */
    public String generateHL7(List<LaboratoryResultsDocument.LaboratoryResults> labs) {
        StringBuilder hl7 = new StringBuilder();

        if (labs != null && !labs.isEmpty()) {
            resultCount = labs.size();

            // the first lab in the list will contain the correct header information for the remaining
            // messages in the batch
            LaboratoryResultsDocument.LaboratoryResults firstLab = labs.get(0);
            String labType = firstLab.getLaboratoryName();

            // if no lab identifier in the first result, then try the next lab in the list - if there is one.
            if (!StringUtils.filled(labType) && labs.size() > 1 && labs.get(1) != null) {
                firstLab = labs.get(1);
                labType = firstLab.getLaboratoryName();
            }

            if (labType == null) {
                labType = "";
            }

            // the lab name can be "name^type" (our export writes it so): the part after "^" is
            // tried first, then the part before it; the first part that is a known lab type is used
            String[] labTypeParts = labType.split("\\^");
            for (int i = labTypeParts.length - 1; i >= 0; i--) {
                String knownType = getKnownLabType(labTypeParts[i]);
                if (knownType != null) {
                    LAB_TYPE = knownType;
                    break;
                }
            }

            hl7.append(generateMSH(firstLab)).append("\n");

            if (LAB_TYPE.equals("MDS")) {
                hl7.append("ZLB||||||||||||||||").append("\n");
                hl7.append(generateZRG(labs));
                hl7.append(generateZMN(labs));
                hl7.append(generateZMC(labs));
                hl7.append("ZCL||^^^^^^^^^^^^|^^^|||||||||").append("\n");
            }

            hl7.append(generatePID(demographic, firstLab)).append("\n");
            if (firstLab.getBlockedTestResult() != null && "Y".equals(firstLab.getBlockedTestResult().toString())) {
                hl7.append("ZPD|||Y|").append("\n");
            }

            if (LAB_TYPE.equals("MDS")) {
                hl7.append("PV1||R|^^^^^^^^|||||^^^^^|||||||||^^^^^^^^^^^^||||||||||||||||||||||||1|||").append("\n");
                hl7.append(generateZFR(firstLab)).append("\n");
                hl7.append("ZCT|||||||").append("\n");
            }

            if (LAB_TYPE.equals("CML") || LAB_TYPE.equals("PATHL7") || LAB_TYPE.equals("ExcellerisON")) {
                hl7.append(generateORC(firstLab)).append("\n");
            }

            hl7.append(generateOBR(firstLab)).append("\n");

            /* extract OBX segments from the entire batch of labs.
             * also generates the NTE segments (laboratory comments) and the
             * ProviderLabRoutingModel for routing labs to the provider
             */
            hl7.append(generateOBX(labs));

            if (LAB_TYPE.equalsIgnoreCase("PATHL7") || LAB_TYPE.equalsIgnoreCase("ExcellerisON")
                    || LAB_TYPE.equalsIgnoreCase("default")) {
                addXMLWrapper(hl7);
            }
        }

        return hl7.toString();
    }


    /**
     * Maps one part of a lab name to the lab type used to build the HL7 message.
     *
     * @param name String one part of the lab name, may be null
     * @return String PATHL7, MDS, GDML or ExcellerisON, or null when the name is not a known lab type
     */
    private String getKnownLabType(String name) {
        String labType = StringUtils.noNull(name).trim().toUpperCase();
        if (aliasForPathL7.contains(labType)) {
            return "PATHL7";
        } else if (labType.equals("MDS")) {
            return "MDS";
        } else if (labType.equalsIgnoreCase("Gamma") || labType.equals("GDML")) {
            return "GDML";
        } else if (labType.equalsIgnoreCase("ExcellerisON")) {
            return "ExcellerisON";
        } else if (labType.equals("CML")) {
            return "CML";
        }
        return null;
    }

    /**
     * Gets the reviewers found in the lab results, ready to be routed once the lab number is known.
     *
     * @return Map&lt;String, ProviderLabRoutingModel&gt; the routing rows by provider number, without a lab number
     */
    public Map<String, ProviderLabRoutingModel> getProviderLabRoutingQueue() {
        if (providerLabRoutingQueue == null) {
            providerLabRoutingQueue = new HashMap<>();
        }
        return providerLabRoutingQueue;
    }

    private void acknowldegeLab(LaboratoryResultsDocument.LaboratoryResults lab) {

        /*
         * PhysiciansNotes are notes that are added to the lab
         * when the physician reviews the lab results.
         * Some notes are added to every single OBX line in an unstructured lab
         * result.
         */
        String annotation = lab.getPhysiciansNotes();
        if (StringUtils.filled(annotation) && !reviewerComment.toString().contains(annotation)) {
            reviewerComment.append(" ").append(lab.getPhysiciansNotes());
        }

        /*
         * Extract the reviewers from the lab result.
         * These are the providers that have reviewed and acknowledged the lab result
         */
        Set<String> currentReviewer = null;
        for (LaboratoryResultsDocument.LaboratoryResults.ResultReviewer resultReviewer : lab.getResultReviewerArray()) {
            if (currentReviewer == null) {
                currentReviewer = new HashSet<>();
            }

            Date reviewDate = Util.dateTimeFPtoDate(resultReviewer.getDateTimeResultReviewed(), 0);
            String reviewerId = resultReviewer.getOHIPPhysicianId();
            Provider provider = null;

            // an empty OHIP number cannot be looked up (the lookup refuses it)
            if (StringUtils.filled(reviewerId) && !currentReviewer.contains(reviewerId)) {

                String reviewer = "";

                List<Provider> providerList = providerManager.getProvidersByOHIP(reviewerId);

                // use MRP if no results.
                if (providerList != null && !providerList.isEmpty()) {
                    provider = providerList.get(0);
                }

                if (provider != null) {
                    reviewer = provider.getProviderNo();
                }

                currentReviewer.add(reviewerId);


                String status = StringUtils.filled(reviewer) ? "A" : "N";
                reviewer = status.equals("A") ? reviewer : "0";

                // reviewers are created without a lab number as this is not known until the lab is created
                getProviderLabRoutingQueue().put(reviewer, new ProviderLabRoutingModel(reviewer, null, status, reviewerComment.toString(), reviewDate, "HL7"));
            }
        }
    }

    private String generateMSH(LaboratoryResultsDocument.LaboratoryResults lab) {
        String labName = "";
        if (StringUtils.filled(lab.getLaboratoryName())) {
            if (lab.getLaboratoryName().split("\\^").length > 1) {
                labName = StringUtils.noNull(lab.getLaboratoryName().split("\\^")[0]);
            } else {
                labName = StringUtils.noNull(lab.getLaboratoryName());
            }
        }
        String labNameType = LAB_TYPE + "|" + labName;
        DateTimeFullOrPartial labDateString = lab.getLabRequisitionDateTime() != null ? lab.getLabRequisitionDateTime() : lab.getCollectionDateTime();
        String requisitionDate = toHl7DateTime(labDateString);
        String version = "2.3";
        if (LAB_TYPE.equals("MDS")) {
            labNameType = labName + "|" + LAB_TYPE;
            version = version + ".0";
        }
        if (LAB_TYPE.equals("ExcellerisON")) {
            labNameType = "PATHL7" + "|" + labName;
            version = version + ".1";
        }

        return "MSH|^~\\&|" + labNameType + "|||" + requisitionDate + "||ORU^R01|" + StringUtils.noNull(lab.getAccessionNumber()) + "-" + resultCount + "|P|" + version + "||||";
    }

    private String generateNTE(LaboratoryResultsDocument.LaboratoryResults lab) {
        StringBuilder nte = new StringBuilder();

        if (StringUtils.filled(lab.getNotesFromLab())) {
            if (LAB_TYPE.equals("MDS")) {
                nte.append("NTE||MC|^").append(lab.getLabTestCode()).append("\n");
            } else {
                String[] noteParts = lab.getNotesFromLab().split("\n");

                StringBuilder nteSegment = new StringBuilder();
                for (int n = 0; n < noteParts.length; n++) {
                    int noteNum = (n + 1);
                    nteSegment.append("NTE|").append(noteNum).append("|L|").append(noteParts[n]).append("\n");
                }

                nte.append(nteSegment.toString());
            }
        }

        return nte.toString();
    }

    private String generateOBR(LaboratoryResultsDocument.LaboratoryResults lab) {
        DateTimeFullOrPartial reqDate = lab.getLabRequisitionDateTime();
        DateTimeFullOrPartial collectDate = lab.getCollectionDateTime();
        String requisitionDate = toHl7DateTime(reqDate != null ? reqDate : collectDate);
        String collectionDate = toHl7DateTime(collectDate != null ? collectDate : reqDate);
        String orderObservation = "1";

        if (!LAB_TYPE.equals("GDML")) {
            orderObservation = "1";
        }

        String labTestCode = lab.getLabTestCode();
        String testNameReportedByLab = lab.getTestNameReportedByLab();
        if (!StringUtils.filled(labTestCode)) {
            labTestCode = "000000";
        }
        // The test name from the file wins; the lab's own name is used when there is none
        if (StringUtils.filled(lab.getTestName())) {
            testNameReportedByLab = lab.getTestName();
        }
        return "OBR|" + orderObservation + "|101||" + labTestCode + "^" + testNameReportedByLab + "|R|" + requisitionDate + "|" + collectionDate + "|||||||" + requisitionDate + "||||||||" + collectionDate + "||LAB|F|||";
    }

    private String generateOBX(List<LaboratoryResultsDocument.LaboratoryResults> labs) {
        int obxNo = 0;
        StringBuilder obx = new StringBuilder();

        for (LaboratoryResultsDocument.LaboratoryResults lab : labs) {
            String result = "";
            String unit = "";
            String valueType = "ST";
            if (lab.getResult() != null) {
                result = StringUtils.noNull(lab.getResult().getValue());
                result = result.replaceAll("\\n", "<br \\\\>");
                if (isBase64Pdf(result)) {
                    if (!LAB_TYPE.equals("ExcellerisON")) { result = "^TEXT^PDF^Base64^" + result; }
                    valueType = "ED";
                }

                unit = StringUtils.noNull(lab.getResult().getUnitOfMeasure());
            }
            String collectionDate = toHl7DateTime(lab.getCollectionDateTime());
            String referenceRange = "";
            String resultNormalAbnormalFlag = "";
            String testResultStatus = StringUtils.noNull(lab.getTestResultStatus());

            if (lab.getResultNormalAbnormalFlag() != null) {
                if (lab.getResultNormalAbnormalFlag().isSetResultNormalAbnormalFlagAsPlainText()) {
                    resultNormalAbnormalFlag = lab.getResultNormalAbnormalFlag().getResultNormalAbnormalFlagAsPlainText();
                } else if (lab.getResultNormalAbnormalFlag().isSetResultNormalAbnormalFlagAsEnum()) {
                    resultNormalAbnormalFlag = lab.getResultNormalAbnormalFlag().getResultNormalAbnormalFlagAsEnum().toString();
                }
            }
            if (lab.getReferenceRange() != null) {
                if (lab.getReferenceRange().getReferenceRangeText() != null) {
                    referenceRange = lab.getReferenceRange().getReferenceRangeText();
                } else if (lab.getReferenceRange().getLowLimit() != null && lab.getReferenceRange().getHighLimit() != null) {
                    referenceRange = lab.getReferenceRange().getLowLimit() + "-" + lab.getReferenceRange().getHighLimit();
                }
            }

            obxNo++;
            String labTest = lab.getLabTestCode() + "^" + lab.getTestNameReportedByLab() + "^" + lab.getTestName();

            if (isFinal(testResultStatus)) {
                testResultStatus = "F";
            }

            String obxSegment = "OBX|" + obxNo + "|" + valueType + "|" + labTest+ "|Imported Test Results|" + result+ "|" +unit+ "|" + referenceRange + "|" + resultNormalAbnormalFlag+ "|||" + testResultStatus + "|||" + collectionDate;
            obx.append(obxSegment).append("\n");

            // also generates the NTE segments (laboratory comments)
            obx.append(generateNTE(lab));

            // creates a list of acknowledging providers on the lab report
            acknowldegeLab(lab);
        }

        return obx.toString();
    }

    private String generateORC(LaboratoryResultsDocument.LaboratoryResults lab) {
        String collectionDate = toHl7DateTime(lab.getCollectionDateTime());
        String testResultStatus = StringUtils.noNull(lab.getTestResultStatus());
        if (isFinal(testResultStatus)) {
            testResultStatus = "F";
        }

        // CML shows placer and filler numbers joined, so for CML the number stays in the placer field only
        // PATHL7 reads its accession number from the filler field
        String fillerOrderNumber = "CML".equals(LAB_TYPE) ? "" : lab.getAccessionNumber();
        return "ORC|RE|" + lab.getAccessionNumber() + "|" + fillerOrderNumber + "||" + testResultStatus + "||||||||||" + collectionDate;
    }

    private String generatePID(Demographic demographic, LaboratoryResultsDocument.LaboratoryResults lab) {
        String demographicPhone = StringUtils.noNull(demographic.getPhone());
        String demographicPhone2 = StringUtils.noNull(demographic.getPhone2());
        String healthCard = StringUtils.noNull(demographic.getHin());
        String pid19 = healthCard + " " + StringUtils.noNull(demographic.getVer());
        if (LAB_TYPE.equals("MDS")) {
            pid19 = "X" + healthCard;
        }

        return "PID|1|" + StringUtils.noNull(demographic.getHin()) + "|" + lab.getAccessionNumber() + "|" + healthCard + "|" + demographic.getLastName() + "^" + demographic.getFirstName() + "||" + fullDate.format(demographic.getBirthDay().getTime()) + "|" + demographic.getSex() + "|||||" + demographicPhone + "|" + demographicPhone2 + "|||||" + pid19;
    }

    private String generateZFR(LaboratoryResultsDocument.LaboratoryResults lab) {
        String testResultStatus = StringUtils.noNull(lab.getTestResultStatus());
        if (isFinal(testResultStatus)) {
            testResultStatus = "1";
        } else {
            testResultStatus = "0";
        }

        return "ZFR||1|" + testResultStatus + "|||0|0";
    }

    private String generateZMC(List<LaboratoryResultsDocument.LaboratoryResults> labs) {
        StringBuilder zmc = new StringBuilder();
        Integer zmcNo = 0;

        for (LaboratoryResultsDocument.LaboratoryResults lab : labs) {
            zmcNo += 1;
            if (StringUtils.filled(lab.getNotesFromLab())) {
                String[] noteParts = lab.getNotesFromLab().split("\n");

                StringBuilder zmcSegment = new StringBuilder();
                for (int n = 0; n < noteParts.length; n++) {
                    int noteNum = (n + 1);
                    zmcSegment.append("ZMC|").append(zmcNo).append(".").append(n + 1).append("|").append(lab.getLabTestCode())
                            .append("||").append(noteParts.length).append("|Y|").append(noteParts[n]).append("\n");
                }

                zmc.append(zmcSegment.toString());
            }
        }

        return zmc.toString();
    }

    private String generateZMN(List<LaboratoryResultsDocument.LaboratoryResults> labs) {
        StringBuilder zmn = new StringBuilder();

        for (LaboratoryResultsDocument.LaboratoryResults lab : labs) {
            if (lab.getResult() != null) {
                String referenceRange = "";
                String unit = StringUtils.noNull(lab.getResult().getUnitOfMeasure());

                if (lab.getReferenceRange() != null) {
                    if (lab.getReferenceRange().getReferenceRangeText() != null) {
                        referenceRange = lab.getReferenceRange().getReferenceRangeText();
                    } else if (lab.getReferenceRange().getLowLimit() != null && lab.getReferenceRange().getHighLimit() != null) {
                        referenceRange = lab.getReferenceRange().getLowLimit() + "-" + lab.getReferenceRange().getHighLimit();
                    }
                }

                String zmnSegment = "ZMN||" + lab.getTestNameReportedByLab() + "||" + lab.getTestName() + "|" + unit + "||" + referenceRange + "|Imported Test Results||" + lab.getLabTestCode();

                zmn.append(zmnSegment).append("\n");
            }
        }

        return zmn.toString();
    }

    private String generateZRG(List<LaboratoryResultsDocument.LaboratoryResults> labs) {
        StringBuilder zrg = new StringBuilder();
        int zrgNo = 0;

        for (LaboratoryResultsDocument.LaboratoryResults lab : labs) {
            if (lab.getResult() != null) {
                zrgNo += 1;
                String zrgSegment = "ZRG|" + zrgNo + ".1|" + lab.getLabTestCode() + "|||Imported Test Results|1|";
                zrg.append(zrgSegment).append("\n");
            }
        }

        return zrg.toString();
    }

    /**
     * Writes a CDS date-time as an HL7 date-time (yyyyMMddHHmmss), keeping the time of day.
     * Dates that cannot be read are left empty instead of being replaced with the current date.
     *
     * @param dateObj DateTimeFullOrPartial the CDS date-time, may be null
     * @return String the HL7 date-time, or "" when there is no readable date
     */
    private String toHl7DateTime(DateTimeFullOrPartial dateObj) {
        Date date = Util.dateTimeFPtoDate(dateObj, 0);
        return date == null ? "" : fullDateTime.format(date);
    }

//    /**
//     * Attempts to parse a Date object from the provided DateTimeFullOrPartial
//     *
//     * @param dateObj The provided DateTimeFullOrPartial object
//     * @return A parsed date string of the DateTimeFullOrPartial or if not parsable it takes the current Date()
//     */
//    private String getDateTime(DateTimeFullOrPartial dateObj) {
//        Date date = null;
//        if (dateObj != null) {
//            SimpleDateFormat[] formats = {inputFormat, xmlTimezoneOffSetDateTime, inputDateOnlyFormat};
//            for (SimpleDateFormat format : formats) {
//                try {
//                    if (dateObj.isSetFullDate()) {
//                        date = format.parse(dateObj.getFullDate().toString() + " 00:00:00");
//                    } else if (dateObj.isSetFullDateTime()) {
//                        date = format.parse(dateObj.getFullDateTime().toString());
//                    }
//                } catch (ParseException e) { /* Do nothing */ }
//                if (date != null) {
//                    break;
//                }
//            }
//        }
//        if (date == null) {
//            date = new Date();
//        }
//
//        return fullDateTime.format(date);
//    }

    private boolean isFinal(String testResultStatus) {
        testResultStatus = StringUtils.noNull(testResultStatus);

        return testResultStatus.equalsIgnoreCase("Final") || testResultStatus.isEmpty();
    }

    private boolean isBase64Pdf(String str) {
        // Check if the string is null or empty
        if (str == null || str.isEmpty()) {
            return false; // Null or empty strings are not valid Base64
        }

        try {
            // Attempt to decode the string as Base64
            byte[] decodedBytes = Base64.getDecoder().decode(str);

            // Check if the decoded bytes represent a PDF file
            // PDF files start with the signature "%PDF-" (in ASCII)
            String pdfSignature = "%PDF-";
            if (decodedBytes.length < pdfSignature.length()) {
                return false; // Not enough bytes to match the PDF signature
            }

            // Convert the first few bytes to a string and compare with the PDF signature
            String header = new String(decodedBytes, 0, pdfSignature.length(), StandardCharsets.UTF_8);
            return pdfSignature.equals(header);

        } catch (IllegalArgumentException e) {
            // Decoding failed, so it's not valid Base64
            return false;
        } catch (Exception e) {
            // Handle unexpected exceptions (e.g., character encoding issues)
            return false;
        }
    }

    private void addXMLWrapper(StringBuilder hl7Message) {
        if (hl7Message == null || hl7Message.length() == 0) {
            throw new IllegalArgumentException("HL7 message cannot be null or empty");
        }

        StringBuilder xmlBuilder = new StringBuilder();
        xmlBuilder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                  .append("<HL7Messages MessageFormat=\"ORUR01\" MessageCount=\"1\" Version=\"2.3\">")
                  .append("<Message MsgID=\"1\"><![CDATA[")
                  .append(hl7Message)
                  .append("]]></Message>")
                  .append("</HL7Messages>");

        hl7Message.setLength(0); // Clear the original content
        hl7Message.append(xmlBuilder); // Replace it with the XML-wrapped content
    }

    /**
     * Gets the lab type worked out from the lab name, which picks the handler that parses the HL7 message.
     *
     * @return String the lab type, CML when the lab name is not a known type
     */
    public String getLabType() {
        return LAB_TYPE;
    }
}
