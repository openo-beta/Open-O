package ca.openosp.openo.fax.admin;

import ca.openosp.openo.commn.dao.FaxClientLogDao;
import ca.openosp.openo.commn.dao.FaxJobDao;
import ca.openosp.openo.commn.model.FaxClientLog;
import ca.openosp.openo.commn.model.FaxJob;
import ca.openosp.openo.documentManager.DocumentAttachmentManager;
import ca.openosp.openo.managers.DocumentManager;
import ca.openosp.openo.managers.FaxManager;
import ca.openosp.openo.managers.FaxNoteManager;
import ca.openosp.openo.managers.SecurityInfoManager;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import org.apache.struts2.ServletActionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link ManageFaxes2Action#fetchFaxStatus()}: the Manage Faxes search.
 *
 * <p>The contract: a Fax ID finds that one fax, the one with that id in the faxes table, and ignores the dates and
 * the other filters. An ID that isn't a number, or that no fax has, finds none. Without a Fax ID the search goes by
 * the filters as before. Either way the results come with their fax logs, for the results table's Type column.</p>
 *
 * @since 2026-12-02
 */
@DisplayName("ManageFaxes2Action fetchFaxStatus")
@Tag("unit")
@Tag("fast")
@Tag("fax")
@Tag("search")
class ManageFaxes2ActionFetchFaxStatusUnitTest extends OpenOUnitTestBase {

    private static final int FAX_ID = 341;

    private FaxJobDao faxJobDao;
    private FaxClientLogDao faxClientLogDao;
    private MockedStatic<ServletActionContext> servletActionContext;
    private MockHttpServletRequest request;
    private FaxJob faxJob;
    private List<FaxClientLog> faxClientLogs;

    @BeforeEach
    void setUp() {
        // The beans ManageFaxes2Action and Fax2Action fetch when they are created
        createAndRegisterMock(SecurityInfoManager.class);
        createAndRegisterMock(FaxManager.class);
        createAndRegisterMock(DocumentManager.class);
        createAndRegisterMock(DocumentAttachmentManager.class);
        createAndRegisterMock(FaxNoteManager.class);
        faxJobDao = createAndRegisterMock(FaxJobDao.class);
        faxClientLogDao = createAndRegisterMock(FaxClientLogDao.class);

        request = new MockHttpServletRequest();
        request.setParameter("method", "fetchFaxStatus");
        servletActionContext = mockStatic(ServletActionContext.class);
        servletActionContext.when(ServletActionContext::getRequest).thenReturn(request);
        servletActionContext.when(ServletActionContext::getResponse).thenReturn(new MockHttpServletResponse());

        faxJob = new FaxJob();
        faxJob.setId(FAX_ID);
        when(faxJobDao.find(FAX_ID)).thenReturn(faxJob);
        FaxClientLog faxClientLog = new FaxClientLog();
        faxClientLog.setFaxId(FAX_ID);
        faxClientLog.setTransactionType("DOCUMENT");
        faxClientLogs = List.of(faxClientLog);
        when(faxClientLogDao.findClientLogbyFaxIds(List.of(FAX_ID))).thenReturn(faxClientLogs);
    }

    @AfterEach
    void tearDown() {
        servletActionContext.close();
    }

    // The search form sends every filter, unset ones as "-1" or empty
    private void filters(String dateBegin, String dateEnd, String demographicNo, String provider, String team, String status) {
        request.setParameter("dateBegin", dateBegin);
        request.setParameter("dateEnd", dateEnd);
        request.setParameter("demographic_no", demographicNo);
        request.setParameter("oscarUser", provider);
        request.setParameter("team", team);
        request.setParameter("status", status);
    }

    private String search(String faxId) {
        request.setParameter("faxId", faxId);
        return new ManageFaxes2Action().execute();
    }

    @SuppressWarnings("unchecked")
    private List<FaxJob> foundFaxes() {
        return (List<FaxJob>) request.getAttribute("faxes");
    }

    @Test
    @DisplayName("should find only that fax, with its fax logs, when a Fax ID is given")
    void shouldFindOnlyThatFax_whenFaxIdGiven() {
        filters("", "", "", "-1", "-1", "-1");

        String result = search(String.valueOf(FAX_ID));

        assertThat(result).isEqualTo("faxstatus");
        assertThat(foundFaxes()).containsExactly(faxJob);
        assertThat(request.getAttribute("faxClientLogs")).isEqualTo(faxClientLogs);
    }

    @Test
    @DisplayName("should ignore the dates and the other filters when a Fax ID is given")
    void shouldIgnoreOtherFilters_whenFaxIdGiven() {
        // Filters the fax doesn't match, and a date that doesn't parse
        filters("not a date", "2020-01-01", "3001", "999998", "FAKE team", "COMPLETE");

        search(String.valueOf(FAX_ID));

        assertThat(foundFaxes()).containsExactly(faxJob);
        verify(faxJobDao, never()).getFaxStatusByDateDemographicProviderStatusTeam(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("should find the fax when its Fax ID has spaces around it")
    void shouldFindFax_whenFaxIdHasSpaces() {
        search(" " + FAX_ID + " ");

        assertThat(foundFaxes()).containsExactly(faxJob);
    }

    @Test
    @DisplayName("should find no fax when no fax has that Fax ID")
    void shouldFindNoFax_whenFaxIdUnknown() {
        search("999");

        assertThat(foundFaxes()).isEmpty();
        verify(faxJobDao, never()).getFaxStatusByDateDemographicProviderStatusTeam(any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"34a", "-341", "3.41", "1234567890"})
    @DisplayName("should find no fax and look none up when the Fax ID isn't a number")
    void shouldFindNoFax_whenFaxIdNotANumber(String faxId) {
        search(faxId);

        assertThat(foundFaxes()).isEmpty();
        verify(faxJobDao, never()).find(anyInt());
        verify(faxJobDao, never()).getFaxStatusByDateDemographicProviderStatusTeam(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("should search by the filters when the Fax ID is empty")
    void shouldSearchByFilters_whenFaxIdEmpty() {
        filters("2026-12-01", "2026-12-01", "", "-1", "-1", "-1");
        when(faxJobDao.getFaxStatusByDateDemographicProviderStatusTeam(isNull(), isNull(), isNull(), isNull(), any(Date.class), any(Date.class)))
                .thenReturn(List.of(faxJob));

        String result = search("");

        assertThat(result).isEqualTo("faxstatus");
        assertThat(foundFaxes()).containsExactly(faxJob);
        assertThat(request.getAttribute("faxClientLogs")).isEqualTo(faxClientLogs);
        verify(faxJobDao, never()).find(anyInt());
    }

    @Test
    @DisplayName("should pass each set filter to the search when no Fax ID is sent")
    void shouldPassSetFilters_whenNoFaxIdSent() {
        filters("2026-12-01", "2026-12-02", "3001", "999998", "FAKE team", "ERROR");

        // No faxId parameter at all, as from a search form opened before this change
        new ManageFaxes2Action().execute();

        verify(faxJobDao).getFaxStatusByDateDemographicProviderStatusTeam(eq("3001"), eq("999998"), eq("ERROR"),
                eq("FAKE team"), any(Date.class), any(Date.class));
        verify(faxJobDao, never()).find(anyInt());
    }
}
