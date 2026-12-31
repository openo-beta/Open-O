package ca.openosp.openo.eform.data;

import ca.openosp.openo.commn.dao.EFormDataDao;
import ca.openosp.openo.managers.NioFileManager;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Tests for {@link EFormBase#hasFieldsOutsideForms(Document)} and
 * {@link EFormBase#moveFormsAroundFields(String)}.
 *
 * <p>When eForm HTML opens a form inside an element and closes it after that element has ended,
 * the parser leaves the later fields outside the form. These tests check that the form is put
 * back around exactly its own fields, and that fields placed after the closing form tag stay
 * outside.</p>
 *
 * @since 2026-12-30
 */
@DisplayName("EFormBase fields outside forms")
@Tag("unit")
@Tag("fast")
@Tag("eform")
class EFormFieldsOutsideFormUnitTest extends OpenOUnitTestBase {

    /** The form opens inside the first div and its closing tag comes after the second div. */
    private static final String SPLIT_FORM = "<!DOCTYPE html><html><body>"
            + "<div id=\"first\"><form id=\"FormName\" name=\"FormName\" method=\"post\"><input name=\"reason\"></div>"
            + "<div id=\"second\"><textarea name=\"history\"></textarea><input type=\"submit\" name=\"SubmitButton\"></div>"
            + "</form><input name=\"afterForm\"></body></html>";

    /** Fixes the HTML and reads it again the way the browser gets it. */
    private static Document fix(String html) {
        String fixed = EFormBase.moveFormsAroundFields(html);
        assertThat(fixed).isNotNull();
        return Jsoup.parse(fixed);
    }

    /** The names of the fields inside the form with this id. */
    private static List<String> fieldsInside(Document document, String formId) {
        return document.getElementById(formId).select("input, textarea, select, button").eachAttr("name");
    }

    @Test
    @DisplayName("should put the form around both divs")
    void shouldWrapBothDivs_whenFormClosesAfterItsParent() {
        Document document = fix(SPLIT_FORM);

        assertThat(fieldsInside(document, "FormName")).containsExactly("reason", "history", "SubmitButton");
        Element form = document.getElementById("FormName");
        assertThat(form.attr("method")).isEqualTo("post");
        assertThat(form.children().eachAttr("id")).containsExactly("first", "second");
        assertThat(document.getElementById("first").select("[name=reason]")).hasSize(1);
        assertThat(EFormBase.hasFieldsOutsideForms(document)).isFalse();
    }

    @Test
    @DisplayName("should find the fields outside the form without the fix")
    void shouldFindFieldsOutside_whenNotFixed() {
        assertThat(EFormBase.hasFieldsOutsideForms(Jsoup.parse(SPLIT_FORM))).isTrue();
    }

    @Test
    @DisplayName("should find nothing to fix in a well-formed eForm")
    void shouldFindNothing_whenFormIsWellFormed() {
        String html = "<!DOCTYPE html><html><body><div><form id=\"f\"><input name=\"a\"></form></div><input name=\"b\"></body></html>";

        assertThat(EFormBase.hasFieldsOutsideForms(Jsoup.parse(html))).isFalse();
    }

    @Test
    @DisplayName("should leave a field after the closing form tag outside when everything is inside one outer div")
    void shouldLeaveFieldOutside_whenAfterClosingFormTagInOuterDiv() {
        Document document = fix("<!DOCTYPE html><html><body><div id=\"wrap\">"
                + "<div><form id=\"f\"><input name=\"a\"></div><div><input name=\"b\"></div></form>"
                + "<input name=\"afterForm\"></div></body></html>");

        assertThat(fieldsInside(document, "f")).containsExactly("a", "b");
        assertThat(document.selectFirst("[name=afterForm]").closest("form")).isNull();
    }

    @Test
    @DisplayName("should fix the form when another form is in the same outer div")
    void shouldFixForm_whenAnotherFormIsInOuterDiv() {
        Document document = fix("<!DOCTYPE html><html><body><div><form id=\"other\"><input name=\"c\"></form>"
                + "<div><form id=\"f\"><input name=\"a\"></div><div><input name=\"b\"></div></form></div></body></html>");

        assertThat(fieldsInside(document, "other")).containsExactly("c");
        assertThat(fieldsInside(document, "f")).containsExactly("a", "b");
    }

    @Test
    @DisplayName("should not fix the form when it started in a table cell")
    void shouldReturnNull_whenFormStartedInTableCell() {
        // A form cannot be put between table rows, so the check fails and the eForm stays as it was.
        String html = "<!DOCTYPE html><html><body><table><tr><td><form id=\"f\"><input name=\"a\"></td></tr>"
                + "<tr><td><input name=\"b\"></td></tr></table></form></body></html>";

        assertThat(EFormBase.moveFormsAroundFields(html)).isNull();
    }

    @Test
    @DisplayName("should not fix the form when a field after the closing form tag is in the same div as its last field")
    void shouldReturnNull_whenFieldAfterClosingFormTagSharesDiv() {
        String html = "<!DOCTYPE html><html><body><div><form id=\"f\"><input name=\"a\"></div>"
                + "<div><input name=\"b\"></form><input name=\"afterForm\"></div></body></html>";

        assertThat(EFormBase.moveFormsAroundFields(html)).isNull();
    }

    @Test
    @DisplayName("should not fix the form when the fix would change which fields belong to it")
    void shouldReturnNull_whenFixChangesFormFields() {
        // The fix would put field "outside" in the form and leave field "a" out: same count, other fields.
        String html = "<!DOCTYPE html><html><body><table><tr><td><input name=\"outside\"></td></tr>"
                + "<form id=\"f\"><input name=\"a\"></table><input name=\"b\"></form></body></html>";

        assertThat(EFormBase.moveFormsAroundFields(html)).isNull();
    }

    @Test
    @DisplayName("should not fix the form when the fix would swap in another field with the same name")
    void shouldReturnNull_whenFixSwapsFieldWithSameName() {
        // Like the test above, but the field pulled in has the same name as the field left out.
        String html = "<!DOCTYPE html><html><body><table><tr><td><input name=\"a\"></td></tr>"
                + "<form id=\"f\"><input name=\"a\"></table><input name=\"b\"></form></body></html>";

        assertThat(EFormBase.moveFormsAroundFields(html)).isNull();
    }

    @Test
    @DisplayName("should not fix the form when it comes after its last field")
    void shouldReturnNull_whenFormComesAfterItsLastField() {
        // jsoup moves the field and the div in front of the table, so the form comes after them.
        String html = "<!DOCTYPE html><html><body><table><form id=\"f\"><input name=\"a\"><div>x</div></form>"
                + "</table></body></html>";

        assertThat(EFormBase.moveFormsAroundFields(html)).isNull();
    }

    @Test
    @DisplayName("should fix the form in the eForm page HTML")
    void shouldFixPageHtml_whenEFormPageIsBuilt() {
        registerMock(EFormDataDao.class, mock(EFormDataDao.class));
        registerMock(NioFileManager.class, mock(NioFileManager.class));
        EForm eForm = new EForm();
        eForm.setFormHtml(SPLIT_FORM);

        eForm.getDocument();

        assertThat(fieldsInside(Jsoup.parse(eForm.getFormHtml()), "FormName")).containsExactly("reason", "history", "SubmitButton");
    }
}
