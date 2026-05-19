package com.pulsewatch.service;

import com.pulsewatch.dto.AuthRequest;
import com.pulsewatch.dto.RegisterRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthServiceTest {
    @Test
    void userCanSignupAndLoginWithToken() {
        AuthService service = new AuthService();

        var signup = service.register(new RegisterRequest("Ops Lead", "ops@example.com", "securePass123"));
        var login = service.login(new AuthRequest("ops@example.com", "securePass123"));

        assertThat(signup.token()).startsWith("pw_");
        assertThat(login.token()).startsWith("pw_");
        assertThat(login.email()).isEqualTo("ops@example.com");
        assertThat(service.isValidToken(login.token())).isTrue();
    }
}
