package itec.backoffice.security;

import itec.backoffice.model.Commission;
import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/** Data-level checks that @PreAuthorize roles cannot express (e.g. "only the commission's teacher"). */
@Component
public class Authorizer {

    private final CurrentUser currentUser;

    public Authorizer(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    public void requireCommissionTeacher(Commission commission) {
        User user = currentUser.get();
        if (!commission.getTeacher().getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Solo el profesor de la comisión puede realizar esta operación");
        }
    }

    /** ADMIN and STAFF may act on any commission (e.g. reopenings); teachers only on their own. */
    public void requireCommissionTeacherOrStaff(Commission commission) {
        User user = currentUser.get();
        if (user.getRoles().contains(Role.ADMIN) || user.getRoles().contains(Role.STAFF)) {
            return;
        }
        requireCommissionTeacher(commission);
    }
}
