package ca.openosp.openo.managers;

import ca.openosp.openo.commn.dao.EFormDataDao;
import ca.openosp.openo.test.unit.OpenOUnitTestBase;
import ca.openosp.openo.utility.LoggedInInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests which privilege printing an eForm to PDF needs: the export prints with read, other uses need update.
 *
 * @since 2026-12-08
 */
@DisplayName("Printing an eForm to PDF")
@Tag("unit")
@Tag("fast")
class EformDataManagerPrintUnitTest extends OpenOUnitTestBase {

    private final LoggedInInfo loggedInInfo = mock(LoggedInInfo.class);
    private SecurityInfoManager securityInfoManager;
    private EFormDataDao eFormDataDao;
    private EformDataManagerImpl manager;

    @BeforeEach
    void setUpManager() {
        // ConvertToEdoc reads this bean when the class loads; without it the class fails to load for every later test in the run
        createAndRegisterMock(NioFileManager.class);
        securityInfoManager = mock(SecurityInfoManager.class);
        eFormDataDao = mock(EFormDataDao.class);
        manager = new EformDataManagerImpl();
        manager.securityInfoManager = securityInfoManager;
        manager.eFormDataDao = eFormDataDao;
        // the user may read eForms but not change them
        when(securityInfoManager.hasPrivilege(any(), eq("_eform"), eq(SecurityInfoManager.READ), (String) isNull())).thenReturn(true);
        when(securityInfoManager.hasPrivilege(any(), eq("_eform"), eq(SecurityInfoManager.UPDATE), (String) isNull())).thenReturn(false);
    }

    @Test
    @DisplayName("should print the eForm for a user who may only read eForms")
    void shouldPassPrivilegeCheck_whenUserMayReadEforms() {
        // the eForm itself is not found here, so printing stops after the privilege check
        // an Error here would mean a class failed to load, not that printing went past the privilege check
        assertThatThrownBy(() -> manager.printEformPDF(loggedInInfo, 7)).isInstanceOf(Exception.class).hasMessageNotContaining("missing required sec object");
        verify(eFormDataDao).find(7);
    }

    @Test
    @DisplayName("should refuse to print the eForm for a user who may not read eForms")
    void shouldRefuse_whenUserMayNotReadEforms() {
        when(securityInfoManager.hasPrivilege(any(), eq("_eform"), eq(SecurityInfoManager.READ), (String) isNull())).thenReturn(false);

        assertThatThrownBy(() -> manager.printEformPDF(loggedInInfo, 7)).hasMessage("missing required sec object (_eform)");
    }

    @Test
    @DisplayName("should still need the update privilege to create the eForm PDF for other uses")
    void shouldRefuseCreate_whenUserMayOnlyReadEforms() {
        assertThatThrownBy(() -> manager.createEformPDF(loggedInInfo, 7)).hasMessage("missing required sec object (_eform)");
    }
}
