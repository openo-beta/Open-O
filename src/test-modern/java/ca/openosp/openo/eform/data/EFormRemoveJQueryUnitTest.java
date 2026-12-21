package ca.openosp.openo.eform.data;

import ca.openosp.openo.commn.dao.EFormDataDao;
import ca.openosp.openo.managers.NioFileManager;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Tests for {@link EForm#removeEFormJQuery()}.
 *
 * <p>The eForm page loads OpenO's jQuery with are-you-sure and jQuery UI. A jQuery the eForm
 * loads itself would replace it and drop those plugins, so the method removes the eForm's own
 * jQuery script tags. These tests pin down which script paths count as jQuery (any folder, CDN or
 * the eForm image folder) and which do not (plugins, jQuery UI, other scripts), and that the
 * removal keeps every other tag and inline code. The path checks call the matcher directly,
 * because the test parser drops image folder paths it cannot find on disk.</p>
 *
 * @since 2026-12-17
 */
@DisplayName("EForm.removeEFormJQuery and isJQueryFile")
@Tag("unit")
@Tag("fast")
@Tag("eform")
class EFormRemoveJQueryUnitTest extends OpenOUnitTestBase {

    @BeforeEach
    void registerStaticDependencies() {
        // EForm and ConvertToEdoc resolve these once at class load
        registerMock(EFormDataDao.class, mock(EFormDataDao.class));
        registerMock(NioFileManager.class, mock(NioFileManager.class));
    }

    /** Runs the removal on a page with these script tags in its head and returns the page HTML. */
    private String removeFrom(String... scriptSrcs) {
        StringBuilder head = new StringBuilder();
        for (String src : scriptSrcs) {
            head.append("<script src=\"").append(src).append("\"></script>");
        }
        EForm eForm = new EForm();
        eForm.setFormHtml("<!DOCTYPE html><html><head>" + head + "</head>"
                + "<body><form id=\"f\"><input name=\"a\"></form></body></html>");
        eForm.removeEFormJQuery();
        return eForm.getFormHtml();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "jquery.js",
            "jquery.min.js",
            "jquery-1.7.1.min.js",
            "jquery-3.6.4.js",
            "jquery.slim.min.js",
            "jquery-3.6.0.slim.min.js",
            "jquery-3.7.1.slim.js",
            "JQuery-1.12.0.MIN.JS",
            "../js/jquery-1.7.1.min.js",
            "https://code.jquery.com/jquery-2.2.1.min.js",
            "https://ajax.googleapis.com/ajax/libs/jquery/1.7.1/jquery.min.js",
            "/oscar/eform/displayImage.do?imagefile=jquery-3.1.0.min.js",
            "/oscar/eform/displayImage.do?imagefile=jquery-3.1.0.min.js#top",
            "jquery-1.12.0.min.js#top",
            "${oscar_image_path}jquery-1.12.0.min.js"
    })
    @DisplayName("should match the script when it loads jQuery")
    void shouldMatchScript_whenItLoadsJQuery(String src) {
        assertThat(EForm.isJQueryFile(src)).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "jquery-ui-1.12.1.min.js",
            "jquery.are-you-sure.js",
            "jquery.validate.min.js",
            "jquery-migrate-3.4.1.min.js",
            "jquery.slimscroll.min.js",
            "/oscar/eform/displayImage.do?imagefile=faxControl.js",
            "/oscar/eform/displayImage.do?imagefile=jquery-ui.min.js",
            "printControl.js",
            "printControl.js#imagefile=jquery.min.js"
    })
    @DisplayName("should not match the script when it is not jQuery itself")
    void shouldNotMatchScript_whenItIsNotJQuery(String src) {
        assertThat(EForm.isJQueryFile(src)).isFalse();
    }

    @Test
    @DisplayName("should remove the jQuery tag and keep the other tags when the eForm loads jQuery")
    void shouldRemoveOnlyJQueryTag_whenEFormLoadsJQuery() {
        String html = removeFrom("jquery-1.12.0.min.js", "jquery-ui-1.12.1.min.js", "printControl.js");

        assertThat(html).doesNotContain("jquery-1.12.0.min.js");
        assertThat(html).contains("jquery-ui-1.12.1.min.js").contains("printControl.js");
    }

    @Test
    @DisplayName("should keep inline scripts and the jQuery fallback when removing jQuery tags")
    void shouldKeepInlineScripts_whenRemovingJQueryTags() {
        EForm eForm = new EForm();
        eForm.setFormHtml("<!DOCTYPE html><html><head>"
                + "<script src=\"jquery-1.7.1.min.js\"></script>"
                + "<script>window.jQuery || document.write('<script src=\"jquery.min.js\"><\\/script>')</script>"
                + "<script>var needToConfirm = false;</script>"
                + "</head><body><form id=\"f\"><input name=\"a\"></form></body></html>");

        eForm.removeEFormJQuery();
        String html = eForm.getFormHtml();

        assertThat(html).doesNotContain("src=\"jquery-1.7.1.min.js\"");
        assertThat(html).contains("window.jQuery || document.write");
        assertThat(html).contains("var needToConfirm = false;");
    }

    @Test
    @DisplayName("should remove every jQuery tag when the eForm loads more than one")
    void shouldRemoveAllJQueryTags_whenEFormLoadsSeveral() {
        String html = removeFrom("jquery-2.2.1.min.js", "jquery-1.7.1.min.js", "jquery-ui-1.12.1.min.js");

        assertThat(html).doesNotContain("jquery-2.2.1.min.js").doesNotContain("jquery-1.7.1.min.js");
        assertThat(html).contains("jquery-ui-1.12.1.min.js");
    }
}
