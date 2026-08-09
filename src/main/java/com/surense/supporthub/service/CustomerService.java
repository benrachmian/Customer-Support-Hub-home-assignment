package com.surense.supporthub.service;

import com.surense.supporthub.dto.CreateCustomerRequest;
import com.surense.supporthub.dto.PageResponse;
import com.surense.supporthub.dto.UserResponse;
import com.surense.supporthub.security.AuthenticatedUser;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface CustomerService {

    UserResponse createCustomer(AuthenticatedUser caller, CreateCustomerRequest request);

    PageResponse<UserResponse> listCustomers(AuthenticatedUser caller, UUID agentIdFilter, Pageable pageable);

    UserResponse getCustomer(AuthenticatedUser caller, UUID customerId);
}
