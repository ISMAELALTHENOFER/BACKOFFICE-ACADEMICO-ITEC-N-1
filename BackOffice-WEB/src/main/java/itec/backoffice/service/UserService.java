package itec.backoffice.service;

import itec.backoffice.model.Role;
import itec.backoffice.model.User;

import java.util.List;
import java.util.Set;

public interface UserService {

    /** Editable personal data and roles; username and password are set only on creation. */
    record UserData(String name, String lastName, String dni, String email, String phone, Set<Role> roles) {
    }

    /** role may be null to list every user. */
    List<User> list(Role role);

    User get(Long id);

    User create(String username, String password, UserData data);

    User modify(Long id, UserData data);

    User changeStatus(Long id, boolean active);

    User resetPassword(Long id, String password);
}
