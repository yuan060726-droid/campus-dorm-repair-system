package edu.campus.repair.auth;

import edu.campus.repair.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;
    public AuthController(AuthService service) { this.service = service; }
    @PostMapping("/register") public ApiResponse<Void> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        service.register(request); return ApiResponse.ok("注册成功", null);
    }
    @PostMapping("/login") public ApiResponse<AuthDtos.LoginResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return ApiResponse.ok(service.login(request));
    }
    @PostMapping("/logout") public ApiResponse<Void> logout(Authentication auth) {
        service.logout(auth == null ? null : (String) auth.getDetails()); return ApiResponse.ok("已退出", null);
    }
    @GetMapping("/me") public ApiResponse<Map<String,Object>> me(Authentication auth) {
        AppUser user = (AppUser) auth.getPrincipal();
        return ApiResponse.ok(Map.of("id", user.id(), "username", user.username(), "displayName", user.displayName(),
            "authorities", auth.getAuthorities().stream().map(a -> a.getAuthority()).toList()));
    }
}
