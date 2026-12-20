package com.example.ollma.config;

import com.example.ollma.auth.AuthController;
import com.example.ollma.auth.AuthService;
import com.example.ollma.auth.AuthTokenResponse;
import com.example.ollma.controller.ChatController;
import com.example.ollma.dto.ChatRequest;
import com.example.ollma.dto.ChatResponse;
import com.example.ollma.service.ComfyUiImageGenerationService;
import com.example.ollma.service.OllamaChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = {AuthController.class, ChatController.class},
        properties = "app.auth.jwt.secret=a-local-test-secret-with-at-least-32-bytes")
@Import({SecurityConfiguration.class, JwtConfiguration.class})
class SecurityConfigurationTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private OllamaChatService ollamaChatService;

    @MockitoBean
    private ComfyUiImageGenerationService imageGenerationService;

    @MockitoBean(name = "checkOllamaTags")
    private CommandLineRunner ollamaStartupProbe;

    @Test
    void healthAndRegistrationArePublic() throws Exception {
        when(authService.register(any()))
                .thenReturn(new AuthTokenResponse("test-token", "Bearer", 3600, "alice"));

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"local-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("test-token"));
    }

    @Test
    void invalidLoginReturnsReadableAuthError() throws Exception {
        when(authService.login(any()))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password."));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"unknown\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password."));
    }

    @Test
    void chatRequiresJwtAndUsesAuthenticatedUsername() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isUnauthorized());

        String token = new com.example.ollma.auth.JwtTokenService(jwtEncoder, 3600)
                .issueToken("alice").token();
        when(ollamaChatService.chat(eq("alice"), any(ChatRequest.class)))
                .thenReturn(new ChatResponse("hello back"));

        mockMvc.perform(post("/api/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("hello back"));
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));

        verify(ollamaChatService).chat(eq("alice"), any(ChatRequest.class));
    }
}
