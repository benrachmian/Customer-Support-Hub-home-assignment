package com.surense.supporthub.web;

import com.surense.supporthub.TestFixtures;
import com.surense.supporthub.config.SecurityConfig;
import com.surense.supporthub.dto.PageResponse;
import com.surense.supporthub.entity.User;
import com.surense.supporthub.security.AuthenticatedUser;
import com.surense.supporthub.security.AuthenticatedUserJwtConverter;
import com.surense.supporthub.security.SecurityErrorResponder;
import com.surense.supporthub.service.CustomerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The service tests cover the ownership rules; these cover the PreAuthorize
 * annotations, which no service test can reach. The real SecurityConfig is
 * imported rather than a test stand-in, so a mistake in the actual filter chain
 * fails here.
 */
@WebMvcTest(controllers = CustomerController.class)
@Import({SecurityConfig.class, SecurityErrorResponder.class, AuthenticatedUserJwtConverter.class,
        GlobalExceptionHandler.class})
class CustomerControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerService customerService;

    // Required by the resource-server and authentication-manager wiring; never exercised
    // here, because these tests inject the SecurityContext directly.
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private Authentication as(User user) {
        AuthenticatedUser principal = TestFixtures.principal(user);
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    @Test
    @DisplayName("SECURITY: no credentials gets 401, not 403")
    void anonymousIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/customers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verify(customerService, never()).listCustomers(any(), any(), any());
    }

    @Test
    @DisplayName("SECURITY: a CUSTOMER is forbidden from listing customers")
    void customerCannotListCustomers() throws Exception {
        User alice = TestFixtures.customerOf("alice", TestFixtures.agent("agent1"));

        mockMvc.perform(get("/api/customers").with(authentication(as(alice))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // The request must be stopped before the service is ever consulted.
        verify(customerService, never()).listCustomers(any(), any(), any());
    }

    @Test
    @DisplayName("SECURITY: a CUSTOMER is forbidden from creating customers")
    void customerCannotCreateCustomers() throws Exception {
        User alice = TestFixtures.customerOf("alice", TestFixtures.agent("agent1"));

        mockMvc.perform(post("/api/customers")
                        .with(authentication(as(alice)))
                        .contentType("application/json")
                        .content("""
                                {"username":"mallory","password":"Passw0rd!",
                                 "fullName":"Mallory","email":"mallory@example.com"}"""))
                .andExpect(status().isForbidden());

        verify(customerService, never()).createCustomer(any(), any());
    }

    @Test
    @DisplayName("an AGENT is allowed through")
    void agentMayListCustomers() throws Exception {
        User agent = TestFixtures.agent("agent1");
        when(customerService.listCustomers(any(), any(), any()))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/customers").with(authentication(as(agent))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("an ADMIN is allowed through")
    void adminMayListCustomers() throws Exception {
        User admin = TestFixtures.admin("admin");
        when(customerService.listCustomers(any(), any(), any()))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/customers").with(authentication(as(admin))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("the authenticated caller is passed to the service, never a value from the request")
    void callerComesFromTheSecurityContext() throws Exception {
        User agent = TestFixtures.agent("agent1");
        when(customerService.listCustomers(any(), any(), any()))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/customers").with(authentication(as(agent))))
                .andExpect(status().isOk());

        verify(customerService).listCustomers(
                org.mockito.ArgumentMatchers.argThat(caller -> caller.getId().equals(agent.getId())),
                any(), any());
    }
}
