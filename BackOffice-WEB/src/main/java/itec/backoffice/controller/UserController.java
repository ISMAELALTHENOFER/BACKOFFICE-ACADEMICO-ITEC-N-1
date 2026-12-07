package itec.backoffice.controller;

import itec.backoffice.model.Role;
import itec.backoffice.model.User;
import itec.backoffice.service.UserService;
import itec.backoffice.service.UserService.UserData;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/users")
public class UserController {

    public record CreateUserRequest(String username, String password, String name, String lastName, String dni,
                                    String email, String phone, Set<Role> roles) {
    }

    public record ModifyUserRequest(String name, String lastName, String dni, String email, String phone,
                                    Set<Role> roles) {
    }

    public record StatusRequest(boolean active) {
    }

    public record PasswordRequest(String password) {
    }

    public record UserResponse(Long id, String username, String name, String lastName, String dni, String email,
                               String phone, Set<Role> roles, boolean active) {

        static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getUsername(), u.getName(), u.getLastName(), u.getDni(),
                    u.getEmail(), u.getPhone(), u.getRoles(), u.isActive());
        }
    }

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<List<UserResponse>> list(@RequestParam(required = false) Role role) {
        return ApiResponse.ok("GET", "Usuarios listados", userService.list(role).stream().map(UserResponse::from).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<UserResponse> get(@PathVariable Long id) {
        return ApiResponse.ok("GET", "Usuario obtenido", UserResponse.from(userService.get(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<UserResponse> create(@RequestBody CreateUserRequest r) {
        User user = userService.create(r.username(), r.password(),
                new UserData(r.name(), r.lastName(), r.dni(), r.email(), r.phone(), r.roles()));
        return ApiResponse.ok("POST", "Usuario creado", UserResponse.from(user));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<UserResponse> modify(@PathVariable Long id, @RequestBody ModifyUserRequest r) {
        User user = userService.modify(id, new UserData(r.name(), r.lastName(), r.dni(), r.email(), r.phone(), r.roles()));
        return ApiResponse.ok("PUT", "Usuario modificado", UserResponse.from(user));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<UserResponse> changeStatus(@PathVariable Long id, @RequestBody StatusRequest r) {
        return ApiResponse.ok("PATCH", r.active() ? "Usuario activado" : "Usuario desactivado",
                UserResponse.from(userService.changeStatus(id, r.active())));
    }

    @PatchMapping("/{id}/password")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ApiResponse<UserResponse> resetPassword(@PathVariable Long id, @RequestBody PasswordRequest r) {
        return ApiResponse.ok("PATCH", "Contraseña restablecida", UserResponse.from(userService.resetPassword(id, r.password())));
    }
}
