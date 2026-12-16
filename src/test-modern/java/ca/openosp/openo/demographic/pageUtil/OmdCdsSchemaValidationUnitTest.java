package ca.openosp.openo.demographic.pageUtil;

import cds.DemographicsDocument.Demographics;
import cds.OmdCdsDocument;
import cds.PatientRecordDocument.PatientRecord;
import cdsDt.Gender;
import cdsDt.HealthCard;
import cdsDt.HealthCardProvinceCode;
import cdsDt.PersonNamePartTypeCode;
import cdsDt.PersonNamePurposeCode;
import cdsDt.PersonNameStandard;
import cdsDt.PersonStatus;
import org.apache.xmlbeans.XmlCalendar;
import org.apache.xmlbeans.XmlOptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.URL;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests that a CDS patient record built with the XMLBeans classes used by
 * {@link DemographicExportAction42Action} passes the OntarioMD EMR Data Migration 5.0 schema
 * that the export validates against.
 *
 * @since 2026-03-24
 */
@DisplayName("OMD CDS schema validation")
@Tag("unit")
@Tag("fast")
class OmdCdsSchemaValidationUnitTest {

    private static final String SCHEMA_PATH = "/omdDataMigration/EMR_Data_Migration_Schema.xsd";
    private static final String DATA_TYPES_SCHEMA_PATH = "/omdDataMigration/EMR_Data_Migration_Schema_DT.xsd";

    private static Schema schema;

    @BeforeAll
    static void loadSchema() throws Exception {
        URL url = OmdCdsSchemaValidationUnitTest.class.getResource(SCHEMA_PATH);
        SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        schema = factory.newSchema(url);
    }

    private OmdCdsDocument buildMinimalRecord(boolean withPersonStatus) {
        OmdCdsDocument omdCdsDoc = OmdCdsDocument.Factory.newInstance();
        PatientRecord patientRec = omdCdsDoc.addNewOmdCds().addNewPatientRecord();
        Demographics demo = patientRec.addNewDemographics();

        PersonNameStandard.LegalName legalName = demo.addNewNames().addNewLegalName();
        legalName.setNamePurpose(PersonNamePurposeCode.L);
        PersonNameStandard.LegalName.FirstName firstName = legalName.addNewFirstName();
        firstName.setPart("John");
        firstName.setPartType(PersonNamePartTypeCode.GIV);
        PersonNameStandard.LegalName.LastName lastName = legalName.addNewLastName();
        lastName.setPart("Doe");
        lastName.setPartType(PersonNamePartTypeCode.FAMC);

        demo.setDateOfBirth(new XmlCalendar("1980-01-15"));

        HealthCard healthCard = demo.addNewHealthCard();
        healthCard.setNumber("1234567890");
        healthCard.setVersion("AB");
        healthCard.setProvinceCode(HealthCardProvinceCode.CA_ON);

        demo.setChartNumber("CHART123");
        demo.setGender(Gender.M);
        demo.setUniqueVendorIdSequence("1");

        if (withPersonStatus) {
            demo.addNewPersonStatusCode().setPersonStatusAsEnum(PersonStatus.A);
        }
        return omdCdsDoc;
    }

    private void validate(OmdCdsDocument omdCdsDoc) throws Exception {
        XmlOptions options = new XmlOptions();
        options.put(XmlOptions.SAVE_AGGRESSIVE_NAMESPACES);
        StringWriter xml = new StringWriter();
        omdCdsDoc.save(xml, options);
        schema.newValidator().validate(new StreamSource(new StringReader(xml.toString())));
    }

    @Test
    @DisplayName("should find both schema files on the classpath")
    void shouldFindSchemaFiles_whenLoadedFromClasspath() {
        assertThat(getClass().getResource(SCHEMA_PATH)).isNotNull();
        assertThat(getClass().getResource(DATA_TYPES_SCHEMA_PATH)).isNotNull();
    }

    @Test
    @DisplayName("should accept a patient record with all required demographics")
    void shouldPassValidation_whenRequiredDemographicsArePresent() throws Exception {
        validate(buildMinimalRecord(true));
    }

    @Test
    @DisplayName("should reject a patient record without a person status")
    void shouldFailValidation_whenPersonStatusIsMissing() {
        assertThatThrownBy(() -> validate(buildMinimalRecord(false)))
                .isInstanceOf(SAXException.class)
                .hasMessageContaining("PersonStatusCode");
    }
}
