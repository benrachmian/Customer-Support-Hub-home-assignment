package com.surense.supporthub.service;

import com.surense.supporthub.dto.UpdateProfileRequest;
import com.surense.supporthub.dto.UserResponse;
import com.surense.supporthub.security.AuthenticatedUser;

public interface UserService {

    UserResponse getProfile(AuthenticatedUser caller);

    UserResponse updateProfile(AuthenticatedUser caller, UpdateProfileRequest request);
}
