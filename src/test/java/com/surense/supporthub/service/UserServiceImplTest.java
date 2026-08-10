package com.surense.supporthub.service;

import com.surense.supporthub.TestFixtures;
import com.surense.supporthub.dto.UpdateProfileRequest;
import com.surense.supporthub.dto.UserResponse;
import com.surense.supporthub.entity.User;
import com.surense.supporthub.exception.ConflictException;
import com.surense.supporthub.exception.NotFoundException;
import com.surense.supporthub.repository.UserRepository;
import com.surense.supporthub.security.AuthenticatedUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    @DisplayName("returns the caller's own profile")
    void getProfileReturnsCallersRecord() {
        User agent = TestFixtures.agent("agent1");
        when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));

        UserResponse response = userService.getProfile(TestFixtures.principal(agent));

        assertThat(response.id()).isEqualTo(agent.getId());
        assertThat(response.username()).isEqualTo("agent1");
    }

    @Test
    @DisplayName("404 when the authenticated user has been deleted since the token was issued")
    void getProfileThrowsWhenUserNoLongerExists() {
        User agent = TestFixtures.agent("agent1");
        when(userRepository.findById(agent.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getProfile(TestFixtures.principal(agent)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("a PATCH carrying only fullName leaves email untouched")
    void updateProfileAppliesOnlySuppliedFields() {
        User agent = TestFixtures.agent("agent1");
        String originalEmail = agent.getEmail();
        when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));

        UserResponse response = userService.updateProfile(
                TestFixtures.principal(agent), new UpdateProfileRequest("New Name", null));

        assertThat(response.fullName()).isEqualTo("New Name");
        assertThat(response.email()).isEqualTo(originalEmail);
        // A null field must not even be looked up for uniqueness.
        verify(userRepository, never()).existsByEmailAndIdNot(any(), any());
    }

    @Test
    @DisplayName("409 when the new email belongs to somebody else")
    void updateProfileRejectsEmailTakenByAnotherUser() {
        User agent = TestFixtures.agent("agent1");
        when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
        when(userRepository.existsByEmailAndIdNot("taken@example.com", agent.getId())).thenReturn(true);

        assertThatThrownBy(() -> userService.updateProfile(
                TestFixtures.principal(agent), new UpdateProfileRequest(null, "taken@example.com")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("taken@example.com");
    }

    @Test
    @DisplayName("re-sending your own email is not a conflict")
    void updateProfileAllowsKeepingOwnEmail() {
        User agent = TestFixtures.agent("agent1");
        when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));
        when(userRepository.existsByEmailAndIdNot(agent.getEmail(), agent.getId())).thenReturn(false);

        UserResponse response = userService.updateProfile(
                TestFixtures.principal(agent), new UpdateProfileRequest(null, agent.getEmail()));

        assertThat(response.email()).isEqualTo(agent.getEmail());
    }

    @Test
    @DisplayName("the profile loaded is always the caller's, never an id from the request")
    void profileIsLoadedByCallerId() {
        User agent = TestFixtures.agent("agent1");
        UUID callerId = agent.getId();
        when(userRepository.findById(callerId)).thenReturn(Optional.of(agent));

        userService.getProfile(TestFixtures.principal(agent));

        verify(userRepository).findById(eq(callerId));
    }

    @Test
    @DisplayName("whitespace around a submitted name is trimmed")
    void updateProfileTrimsInput() {
        User agent = TestFixtures.agent("agent1");
        when(userRepository.findById(agent.getId())).thenReturn(Optional.of(agent));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));

        UserResponse response = userService.updateProfile(
                TestFixtures.principal(agent), new UpdateProfileRequest("  Padded Name  ", null));

        assertThat(response.fullName()).isEqualTo("Padded Name");
    }
}
