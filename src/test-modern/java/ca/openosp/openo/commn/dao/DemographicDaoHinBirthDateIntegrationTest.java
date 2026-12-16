/**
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
 */
package ca.openosp.openo.commn.dao;

import ca.openosp.openo.commn.model.Demographic;
import ca.openosp.openo.test.base.OpenODaoTestBase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs {@link DemographicDao#getUniqueDemographicNoByHinAndBirthDate} against the test database.
 *
 * @since 2026-12-04
 */
@DisplayName("DemographicDao health number and birth date lookup")
@Tag("integration")
@Tag("dao")
@Tag("read")
@Tag("search")
@Transactional
@Rollback
class DemographicDaoHinBirthDateIntegrationTest extends OpenODaoTestBase {

    /** Each test uses its own health number, so rows saved by another test never match. */
    private static final String HIN_ONE_MATCH = "9876500001";
    private static final String HIN_TWO_MATCHES = "9876500002";
    private static final String HIN_MERGED = "9876500003";
    private static final String HIN_NO_STATUS = "9876500004";
    private static final String HIN_OTHER_DATE = "9876500005";
    private static final String HIN_NO_LEADING_ZERO = "9876500006";

    @Autowired
    private DemographicDao demographicDao;

    @Test
    @DisplayName("should return the demographic number when exactly one record matches")
    void shouldReturnDemographicNo_whenOneRecordMatches() {
        Demographic demographic = saveDemographic(HIN_ONE_MATCH, "1980", "07", "05", "AC");

        Integer result = demographicDao.getUniqueDemographicNoByHinAndBirthDate(HIN_ONE_MATCH, "1980", "07", "05");

        assertThat(result).isEqualTo(demographic.getDemographicNo());
    }

    @Test
    @DisplayName("should return the most recently updated record when two records match")
    void shouldReturnMostRecentlyUpdated_whenTwoRecordsMatch() {
        Demographic older = saveDemographic(HIN_TWO_MATCHES, "1980", "07", "05", "AC");
        older.setLastUpdateDate(new Date(System.currentTimeMillis() - 86400000L));
        demographicDao.save(older);
        Demographic newer = saveDemographic(HIN_TWO_MATCHES, "1980", "07", "05", "AC");

        Integer result = demographicDao.getUniqueDemographicNoByHinAndBirthDate(HIN_TWO_MATCHES, "1980", "07", "05");

        assertThat(result).isEqualTo(newer.getDemographicNo());
    }

    @Test
    @DisplayName("should leave out merged records")
    void shouldIgnoreMergedRecord_whenLiveRecordAlsoMatches() {
        Demographic live = saveDemographic(HIN_MERGED, "1980", "07", "05", "AC");
        saveDemographic(HIN_MERGED, "1980", "07", "05", "MERGED");

        Integer result = demographicDao.getUniqueDemographicNoByHinAndBirthDate(HIN_MERGED, "1980", "07", "05");

        assertThat(result).isEqualTo(live.getDemographicNo());
    }

    @Test
    @DisplayName("should match a record that has no patient status")
    void shouldReturnDemographicNo_whenPatientStatusIsNull() {
        Demographic demographic = saveDemographic(HIN_NO_STATUS, "1980", "07", "05", null);

        Integer result = demographicDao.getUniqueDemographicNoByHinAndBirthDate(HIN_NO_STATUS, "1980", "07", "05");

        assertThat(result).isEqualTo(demographic.getDemographicNo());
    }

    @Test
    @DisplayName("should return null when the birth date differs")
    void shouldReturnNull_whenBirthDateDiffers() {
        saveDemographic(HIN_OTHER_DATE, "1980", "07", "05", "AC");

        Integer result = demographicDao.getUniqueDemographicNoByHinAndBirthDate(HIN_OTHER_DATE, "1980", "07", "06");

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("should match a record stored without leading zeros in the month and day")
    void shouldReturnDemographicNo_whenStoredWithoutLeadingZeros() {
        Demographic demographic = saveDemographic(HIN_NO_LEADING_ZERO, "1980", "7", "5", "AC");

        Integer result = demographicDao.getUniqueDemographicNoByHinAndBirthDate(HIN_NO_LEADING_ZERO, "1980", "07", "05");

        assertThat(result).isEqualTo(demographic.getDemographicNo());
    }

    private Demographic saveDemographic(String hin, String year, String month, String day, String patientStatus) {
        Demographic demographic = new Demographic();
        demographic.setFirstName("Test");
        demographic.setLastName("Lookup");
        demographic.setHin(hin);
        demographic.setYearOfBirth(year);
        demographic.setMonthOfBirth(month);
        demographic.setDateOfBirth(day);
        demographic.setSex("F");
        demographic.setProviderNo("999998");
        demographic.setPatientStatus(patientStatus);
        demographic.setDateJoined(new Date());
        demographic.setLastUpdateUser("test");
        demographic.setLastUpdateDate(new Date());
        demographicDao.save(demographic);
        return demographic;
    }
}
