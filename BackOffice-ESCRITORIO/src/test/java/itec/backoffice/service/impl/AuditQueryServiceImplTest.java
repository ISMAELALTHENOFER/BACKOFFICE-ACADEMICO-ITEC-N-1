package itec.backoffice.service.impl;

import itec.backoffice.dao.AuditLogJpaController;
import itec.backoffice.model.AuditLog;
import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.security.Session;
import itec.backoffice.service.AccessDeniedException;
import itec.backoffice.service.AuditQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditQueryServiceImplTest {

    @BeforeEach
    void setUp() {
        Session.start(user("staff", Role.STAFF));
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private static User user(String username, Role role) {
        User u = new User();
        u.setId(1L);
        u.setUsername(username);
        u.setRoles(Set.of(role));
        return u;
    }

    @Test
    void searchUsesInclusiveDayRangeAndMapsEntriesWithoutExposingTheUser() {
        AuditLogJpaController repository = mock(AuditLogJpaController.class);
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
        AuditLogJpaController repository = mock(AuditLogJpaController.class);
        when(repository.search(null, null, null, null)).thenReturn(List.of());

        assertThat(new AuditQueryServiceImpl(repository).search(null, null, null, null)).isEmpty();
    }

    @Test
    void teacherCannotQueryTheAuditLog() {
        AuditLogJpaController repository = mock(AuditLogJpaController.class);
        Session.start(user("teacher", Role.TEACHER));

        assertThatThrownBy(() -> new AuditQueryServiceImpl(repository).search(null, null, null, null))
                .isInstanceOf(AccessDeniedException.class);
        verify(repository, never()).search(any(), any(), any(), any());
    }
}
