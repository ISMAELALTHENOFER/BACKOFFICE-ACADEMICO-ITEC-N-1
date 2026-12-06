package itec.backoffice.security;

import itec.backoffice.model.Commission;
import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.service.AccessDeniedException;

import java.util.Arrays;

/**
 * Logged-in user of the desktop app. Services call {@link #requireRole} on every operation:
 * hiding a menu entry is not authorization.
 */
public final class Session {

    private static volatile User current;

    private Session() {
    }

    public static void start(User user) {
        current = user;
    }

    public static void clear() {
        current = null;
    }

    public static User get() {
        User user = current;
        if (user == null) {
            throw new AccessDeniedException("Not authenticated");
        }
        return user;
    }

    public static boolean hasRole(Role role) {
        User user = current;
        return user != null && user.getRoles().contains(role);
    }

    public static void requireRole(Role... roles) {
        User user = get();
        if (Arrays.stream(roles).noneMatch(user.getRoles()::contains)) {
            throw new AccessDeniedException("You do not have permission for this operation");
        }
    }

    public static void requireCommissionTeacher(Commission commission) {
        if (!commission.getTeacher().getUser().getId().equals(get().getId())) {
            throw new AccessDeniedException("Only the commission's teacher can perform this operation");
        }
    }

    /** ADMIN and STAFF may act on any commission (e.g. reopenings); teachers only on their own. */
    public static void requireCommissionTeacherOrStaff(Commission commission) {
        if (hasRole(Role.ADMIN) || hasRole(Role.STAFF)) {
            return;
        }
        requireCommissionTeacher(commission);
    }
}
