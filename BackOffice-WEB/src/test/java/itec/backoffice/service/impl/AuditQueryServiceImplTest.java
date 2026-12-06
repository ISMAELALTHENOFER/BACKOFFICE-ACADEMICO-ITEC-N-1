package itec.backoffice.service.impl;

import itec.backoffice.model.AuditLog;
import itec.backoffice.model.User;
import itec.backoffice.repository.AuditLogRepository;
import itec.backoffice.service.AuditQueryService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuditQueryServiceImplTest {

    @Test
    void searchUsesInclusiveDayRangeAndMapsEntriesWithoutExposingTheUser() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        User user = new User();
        user.setUsername("teacher");
        AuditLog log = new AuditLog();
        log.setId(1L);
        log.setAction("UPDATE_GRADE");
        log.setEntity("Grade");
        log.setEntityId(3L);
        log.setOldValue("6.0");
        log.setNewValue("7.5");
        log.setUser(user);
        log.setDate(LocalDateTime.of(2026, 5, 2, 10, 0));
        when(repository.search(LocalDateTime.of(2026, 5, 1, 0, 0), LocalDateTime.of(2026, 5, 3, 0, 0),
                "teacher", "Grade")).thenReturn(List.of(log));

        List<AuditQueryService.AuditEntry> entries = new AuditQueryServiceImpl(repository)
                .search(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 2), "teacher", "Grade");

        assertThat(entries).containsExactly(new AuditQueryService.AuditEntry(1L, "UPDATE_GRADE", "Grade", 3L,
                "6.0", "7.5", null, "teacher", LocalDateTime.of(2026, 5, 2, 10, 0)));
    }

    @Test
    void searchWithoutFiltersPassesNulls() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        when(repository.search(null, null, null, null)).thenReturn(List.of());

        assertThat(new AuditQueryServiceImpl(repository).search(null, null, null, null)).isEmpty();
    }
}
