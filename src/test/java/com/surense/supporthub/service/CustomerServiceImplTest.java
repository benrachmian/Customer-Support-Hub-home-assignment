package com.surense.supporthub.service;

import com.surense.supporthub.TestFixtures;
import com.surense.supporthub.dto.CreateCustomerRequest;
import com.surense.supporthub.dto.PageResponse;
import com.surense.supporthub.dto.UserResponse;
import com.surense.supporthub.entity.Role;
import com.surense.supporthub.entity.User;
import com.surense.supporthub.exception.BadRequestException;
import com.surense.supporthub.exception.ConflictException;
import com.surense.supporthub.exception.NotFoundException;
import com.surense.supporthub.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {

    private static final Pageable PAGE = PageRequest.of(0, 20);

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private CustomerServiceImpl customerService;

    private CreateCustomerRequest request(UUID agentId) {
        return new CreateCustomerRequest("alice", "Passw0rd!", "Alice Adams", "alice@example.com", agentId);
    }

    @Nested
    @DisplayName("creating a customer")
    class Creating {

        @Test
        @DisplayName("an agent registers the customer under themselves")
        void agentCreatesUnderThemselves() {
            User agent = TestFixtures.agent("agent1");
            when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
            when(userRepository.existsByUsername("alice")).thenReturn(false);
            when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
            when(passwordEncoder.encode("Passw0rd!")).thenReturn("HASHED");
            when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));

            UserResponse response = customerService.createCustomer(TestFixtures.principal(agent), request(null));

            ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
            verify(userRepository).saveAndFlush(saved.capture());
            assertThat(saved.getValue().getRole()).isEqualTo(Role.CUSTOMER);
            assertThat(saved.getValue().getAgent()).isSameAs(agent);
            assertThat(response.agentId()).isEqualTo(agent.getId());
        }

        @Test
        @DisplayName("the raw password is never stored")
        void passwordIsHashed() {
            User agent = TestFixtures.agent("agent1");
            when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
            when(userRepository.existsByUsername("alice")).thenReturn(false);
            when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
            when(passwordEncoder.encode("Passw0rd!")).thenReturn("HASHED");
            when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));

            customerService.createCustomer(TestFixtures.principal(agent), request(null));

            ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
            verify(userRepository).saveAndFlush(saved.capture());
            assertThat(saved.getValue().getPasswordHash())
                    .isEqualTo("HASHED")
                    .isNotEqualTo("Passw0rd!");
        }

        @Test
        @DisplayName("SECURITY: an agent naming another agent is refused, not silently redirected")
        void agentCannotCreateUnderAnotherAgent() {
            User agent = TestFixtures.agent("agent1");
            User otherAgent = TestFixtures.agent("agent2");

            assertThatThrownBy(() -> customerService.createCustomer(
                    TestFixtures.principal(agent), request(otherAgent.getId())))
                    .isInstanceOf(AccessDeniedException.class);

            verify(userRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("an agent may name itself explicitly")
        void agentMayNameItself() {
            User agent = TestFixtures.agent("agent1");
            when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
            when(userRepository.existsByUsername("alice")).thenReturn(false);
            when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
            when(passwordEncoder.encode("Passw0rd!")).thenReturn("HASHED");
            when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));

            UserResponse response = customerService.createCustomer(
                    TestFixtures.principal(agent), request(agent.getId()));

            assertThat(response.agentId()).isEqualTo(agent.getId());
        }

        @Test
        @DisplayName("an admin must say which agent the customer belongs to")
        void adminMustSupplyAgentId() {
            User admin = TestFixtures.admin("admin");

            assertThatThrownBy(() -> customerService.createCustomer(
                    TestFixtures.principal(admin), request(null)))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("agentId");
        }

        @Test
        @DisplayName("the named agent must actually be an AGENT - the CHECK constraint cannot see this")
        void agentIdMustReferenceAnAgent() {
            User admin = TestFixtures.admin("admin");
            User notAnAgent = TestFixtures.admin("admin2");
            when(userRepository.findById(notAnAgent.getId())).thenReturn(Optional.of(notAnAgent));

            assertThatThrownBy(() -> customerService.createCustomer(
                    TestFixtures.principal(admin), request(notAnAgent.getId())))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("is not an agent");
        }

        @Test
        @DisplayName("404 when the named agent does not exist")
        void unknownAgentIsNotFound() {
            User admin = TestFixtures.admin("admin");
            UUID missing = UUID.randomUUID();
            when(userRepository.findById(missing)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> customerService.createCustomer(
                    TestFixtures.principal(admin), request(missing)))
                    .isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("409 on a duplicate username")
        void duplicateUsernameConflicts() {
            User agent = TestFixtures.agent("agent1");
            when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
            when(userRepository.existsByUsername("alice")).thenReturn(true);

            assertThatThrownBy(() -> customerService.createCustomer(
                    TestFixtures.principal(agent), request(null)))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("alice");
        }

        @Test
        @DisplayName("409 on a duplicate email")
        void duplicateEmailConflicts() {
            User agent = TestFixtures.agent("agent1");
            when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
            when(userRepository.existsByUsername("alice")).thenReturn(false);
            when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

            assertThatThrownBy(() -> customerService.createCustomer(
                    TestFixtures.principal(agent), request(null)))
                    .isInstanceOf(ConflictException.class);
        }
    }

    @Nested
    @DisplayName("reading customers")
    class Reading {

        @Test
        @DisplayName("an agent sees their own customer")
        void agentSeesOwnCustomer() {
            User agent = TestFixtures.agent("agent1");
            User alice = TestFixtures.customerOf("alice", agent);
            when(userRepository.findById(alice.getId())).thenReturn(Optional.of(alice));

            UserResponse response = customerService.getCustomer(TestFixtures.principal(agent), alice.getId());

            assertThat(response.username()).isEqualTo("alice");
        }

        @Test
        @DisplayName("SECURITY: another agent's customer reports as missing, not forbidden")
        void agentCannotSeeAnotherAgentsCustomer() {
            User agent1 = TestFixtures.agent("agent1");
            User agent2 = TestFixtures.agent("agent2");
            User alice = TestFixtures.customerOf("alice", agent1);
            when(userRepository.findById(alice.getId())).thenReturn(Optional.of(alice));

            // 404 rather than 403 on purpose: a 403 would confirm the id is real.
            assertThatThrownBy(() -> customerService.getCustomer(TestFixtures.principal(agent2), alice.getId()))
                    .isInstanceOf(NotFoundException.class)
                    .isNotInstanceOf(AccessDeniedException.class);
        }

        @Test
        @DisplayName("SECURITY: an existing id that is not a customer is also just missing")
        void nonCustomerIdIsNotFound() {
            User admin = TestFixtures.admin("admin");
            User someAgent = TestFixtures.agent("agent1");
            when(userRepository.findById(someAgent.getId())).thenReturn(Optional.of(someAgent));

            assertThatThrownBy(() -> customerService.getCustomer(TestFixtures.principal(admin), someAgent.getId()))
                    .isInstanceOf(NotFoundException.class);
        }

        @Test
        @DisplayName("an admin sees any customer")
        void adminSeesAnyCustomer() {
            User admin = TestFixtures.admin("admin");
            User alice = TestFixtures.customerOf("alice", TestFixtures.agent("agent1"));
            when(userRepository.findById(alice.getId())).thenReturn(Optional.of(alice));

            assertThat(customerService.getCustomer(TestFixtures.principal(admin), alice.getId()).username())
                    .isEqualTo("alice");
        }

        @Test
        @DisplayName("SECURITY: an agent passing someone else's agentId still gets only their own list")
        void agentCannotPivotListToAnotherAgent() {
            User agent1 = TestFixtures.agent("agent1");
            User agent2 = TestFixtures.agent("agent2");
            Page<User> empty = new PageImpl<>(List.of());
            when(userRepository.findByAgent_Id(agent1.getId(), PAGE)).thenReturn(empty);

            customerService.listCustomers(TestFixtures.principal(agent1), agent2.getId(), PAGE);

            // The filter from the request is ignored; the caller's own id is used.
            verify(userRepository).findByAgent_Id(eq(agent1.getId()), any());
            verify(userRepository, never()).findByAgent_Id(eq(agent2.getId()), any());
        }

        @Test
        @DisplayName("an admin with no filter lists every customer")
        void adminListsAllCustomers() {
            User admin = TestFixtures.admin("admin");
            User alice = TestFixtures.customerOf("alice", TestFixtures.agent("agent1"));
            when(userRepository.findByRole(Role.CUSTOMER, PAGE)).thenReturn(new PageImpl<>(List.of(alice)));

            PageResponse<UserResponse> page = customerService.listCustomers(
                    TestFixtures.principal(admin), null, PAGE);

            assertThat(page.content()).extracting(UserResponse::username).containsExactly("alice");
            assertThat(page.totalElements()).isEqualTo(1);
        }

        @Test
        @DisplayName("an admin may filter by a specific agent")
        void adminMayFilterByAgent() {
            User admin = TestFixtures.admin("admin");
            User agent1 = TestFixtures.agent("agent1");
            when(userRepository.findByAgent_Id(agent1.getId(), PAGE)).thenReturn(new PageImpl<>(List.of()));

            customerService.listCustomers(TestFixtures.principal(admin), agent1.getId(), PAGE);

            verify(userRepository).findByAgent_Id(eq(agent1.getId()), any());
            verify(userRepository, never()).findByRole(any(), any());
        }
    }
}
