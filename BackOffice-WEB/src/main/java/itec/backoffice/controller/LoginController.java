package itec.backoffice.controller;

import itec.backoffice.service.AuthService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/auth")
public class LoginController {

    public record LoginRequest(String username, String password) {
    }

    public record LoginResponse(String token) {
    }

    private final AuthService authService;

    public LoginController(AuthService authService) {
        this.authService = authService;
    }

    // data is a list because the frontend reads response.data[0].token
    @PostMapping("/login")
    public ApiResponse<List<LoginResponse>> login(@RequestBody LoginRequest request) {
        String token = authService.login(request.username(), request.password());
        return ApiResponse.ok("POST", "Inicio de sesión exitoso", List.of(new LoginResponse(token)));
    }
}
