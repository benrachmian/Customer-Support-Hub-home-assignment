package com.surense.supporthub.service;

import com.surense.supporthub.dto.LoginRequest;
import com.surense.supporthub.dto.LoginResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request);
}
