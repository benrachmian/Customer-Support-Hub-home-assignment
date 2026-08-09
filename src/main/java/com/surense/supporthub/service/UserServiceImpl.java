package com.surense.supporthub.service;

import com.surense.supporthub.dto.UpdateProfileRequest;
import com.surense.supporthub.dto.UserResponse;
import com.surense.supporthub.entity.User;
import com.surense.supporthub.exception.ConflictException;
import com.surense.supporthub.exception.NotFoundException;
import com.surense.supporthub.repository.UserRepository;
import com.surense.supporthub.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    @Override
    public UserResponse getProfile(AuthenticatedUser caller) {
        return UserResponse.from(loadCaller(caller));
    }

    @Override
    @Transactional
    public UserResponse updateProfile(AuthenticatedUser caller, UpdateProfileRequest request) {
        User user = loadCaller(caller);

        if (request.fullName() != null) {
            user.setFullName(request.fullName().trim());
        }
        if (request.email() != null) {
            String email = request.email().trim();
            if (userRepository.existsByEmailAndIdNot(email, user.getId())) {
                throw new ConflictException("Email '" + email + "' is already used by another user");
            }
            user.setEmail(email);
        }

        // No save() call: inside a transaction Hibernate flushes the changes it
        // detects on a managed entity.
        return UserResponse.from(user);
    }

    private User loadCaller(AuthenticatedUser caller) {
        return userRepository.findById(caller.getId())
                .orElseThrow(() -> new NotFoundException("Authenticated user no longer exists"));
    }
}
