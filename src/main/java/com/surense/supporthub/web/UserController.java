package com.surense.supporthub.web;

import com.surense.supporthub.dto.UpdateProfileRequest;
import com.surense.supporthub.dto.UserResponse;
import com.surense.supporthub.security.AuthenticatedUser;
import com.surense.supporthub.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public UserResponse getMyProfile(@AuthenticationPrincipal AuthenticatedUser caller) {
        return userService.getProfile(caller);
    }

    @PatchMapping("/me")
    public UserResponse updateMyProfile(@AuthenticationPrincipal AuthenticatedUser caller,
                                        @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(caller, request);
    }
}
