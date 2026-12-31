package ca.openosp.openo.commn.dao;

import java.sql.Date;
import java.util.List;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import ca.openosp.openo.commn.model.RSchedule;
import ca.openosp.openo.test.base.OpenOTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link RScheduleDao#search_rschedule_future1}: the schedules offered in the
 * Schedule Template Setting dropdown.
 *
 * @since 2026-12-30
 */
@DisplayName("RScheduleDao integration tests")
@Tag("integration")
@Tag("database")
@Tag("dao")
@Tag("read")
public class RScheduleDaoIntegrationTest extends OpenOTestBase {

    private static final String PROVIDER = "999998";
    private static final String OTHER_PROVIDER = "999997";
    // Fixed on purpose: the DAO compares only the dates it is given, never the real clock.
    private static final String CUTOFF = "2024-12-30";

    @Autowired
    private RScheduleDao rScheduleDao;

    @PersistenceContext(unitName = "entityManagerFactory")
    private EntityManager entityManager;

    private Integer schedule(String providerNo, String start, String end, String status) {
        RSchedule schedule = new RSchedule();
        schedule.setProviderNo(providerNo);
        schedule.setsDate(Date.valueOf(start));
        schedule.seteDate(Date.valueOf(end));
        schedule.setAvailable("1");
        schedule.setStatus(status);
        rScheduleDao.persist(schedule);
        return schedule.getId();
    }

    private List<RSchedule> search() {
        entityManager.flush();
        entityManager.clear();
        return rScheduleDao.search_rschedule_future1(PROVIDER, Date.valueOf(CUTOFF));
    }

    @Test
    @DisplayName("should return a schedule that started before the cutoff when it is still running")
    void shouldReturnSchedule_whenStartedBeforeCutoffAndStillRunning() {
        Integer running = schedule(PROVIDER, "2023-09-01", "2030-12-31", "A");

        assertThat(search()).extracting(RSchedule::getId).containsExactly(running);
    }

    @Test
    @DisplayName("should return a schedule that started before the cutoff when it ended the day after the cutoff")
    void shouldReturnSchedule_whenStartedBeforeCutoffAndEndedDayAfterCutoff() {
        Integer endedAfterCutoff = schedule(PROVIDER, "2023-09-01", "2024-12-31", "A");

        assertThat(search()).extracting(RSchedule::getId).containsExactly(endedAfterCutoff);
    }

    @Test
    @DisplayName("should not return a schedule when it ended on the cutoff")
    void shouldNotReturnSchedule_whenEndedOnCutoff() {
        schedule(PROVIDER, "2023-09-01", CUTOFF, "A");

        assertThat(search()).isEmpty();
    }

    @Test
    @DisplayName("should still return a schedule that started and ended after the cutoff")
    void shouldReturnSchedule_whenStartedAndEndedAfterCutoff() {
        Integer endedRecently = schedule(PROVIDER, "2025-03-01", "2025-12-31", "A");

        assertThat(search()).extracting(RSchedule::getId).containsExactly(endedRecently);
    }

    @Test
    @DisplayName("should not return deleted schedules or another provider's schedules")
    void shouldNotReturnSchedules_whenDeletedOrForAnotherProvider() {
        schedule(PROVIDER, "2023-09-01", "2030-12-31", "D");
        schedule(PROVIDER, "2026-09-01", "2030-12-31", "D");
        schedule(OTHER_PROVIDER, "2023-09-01", "2030-12-31", "A");
        schedule(OTHER_PROVIDER, "2026-09-01", "2030-12-31", "A");

        assertThat(search()).isEmpty();
    }

    @Test
    @DisplayName("should order schedules by start date when there are several")
    void shouldOrderByStartDate_whenSeveralSchedulesMatch() {
        Integer future = schedule(PROVIDER, "2027-01-01", "2035-12-31", "A");
        Integer longRunning = schedule(PROVIDER, "2023-09-01", "2035-12-31", "A");
        Integer recent = schedule(PROVIDER, "2026-09-01", "2032-12-31", "A");

        assertThat(search()).extracting(RSchedule::getId).containsExactly(longRunning, recent, future);
    }
}
