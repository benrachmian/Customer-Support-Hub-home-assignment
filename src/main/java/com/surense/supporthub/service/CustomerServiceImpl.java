package com.surense.supporthub.service;

import com.surense.supporthub.dto.CreateCustomerRequest;
import com.surense.supporthub.dto.PageResponse;
import com.surense.supporthub.dto.UserResponse;
import com.surense.supporthub.entity.Role;
import com.surense.supporthub.entity.User;
import com.surense.supporthub.exception.BadRequestException;
import com.surense.supporthub.exception.ConflictException;
import com.surense.supporthub.exception.NotFoundException;
import com.surense.supporthub.repository.UserRepository;
import com.surense.supporthub.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerServiceImpl implements CustomerService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserResponse createCustomer(AuthenticatedUser caller, CreateCustomerRequest request) {
        User agent = resolveAgent(caller, request.agentId());

        if (userRepository.existsByUsername(request.username())) {
            throw new ConflictException("Username '" + request.username() + "' is already taken");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("Email '" + request.email() + "' is already registered");
        }

        User customer = new User(
                request.username(),
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                request.email().trim(),
                Role.CUSTOMER,
                agent);

        // saveAndFlush, not save: @CreationTimestamp is populated during the
        // insert, so a queued persist would map to a response with a null
        // createdAt.
        return UserResponse.from(userRepository.saveAndFlush(customer));
    }

    @Override
    public PageResponse<UserResponse> listCustomers(AuthenticatedUser caller, UUID agentIdFilter, Pageable pageable) {
        Page<User> customers;
        if (caller.getRole() == Role.ADMIN) {
            customers = agentIdFilter != null
                    ? userRepository.findByAgent_Id(agentIdFilter, pageable)
                    : userRepository.findByRole(Role.CUSTOMER, pageable);
        } else {
            // An agent's filter is ignored on purpose: their scope is always themselves.
            customers = userRepository.findByAgent_Id(caller.getId(), pageable);
        }
        return PageResponse.from(customers.map(UserResponse::from));
    }

    @Override
    public UserResponse getCustomer(AuthenticatedUser caller, UUID customerId) {
        User customer = userRepository.findById(customerId)
                .filter(User::isCustomer)
                .filter(found -> isVisibleTo(caller, found))
                .orElseThrow(() -> new NotFoundException("Customer " + customerId + " was not found"));

        return UserResponse.from(customer);
    }

    /**
     * Deliberately collapses "does not exist", "is not a customer" and "belongs
     * to another agent" into one 404. A 403 would confirm the id is real, which
     * is all an attacker needs to enumerate the customer base.
     */
    private boolean isVisibleTo(AuthenticatedUser caller, User customer) {
        if (caller.getRole() == Role.ADMIN) {
            return true;
        }
        return customer.getAgent() != null && customer.getAgent().getId().equals(caller.getId());
    }

    private User resolveAgent(AuthenticatedUser caller, UUID requestedAgentId) {
        UUID agentId;
        if (caller.getRole() == Role.ADMIN) {
            if (requestedAgentId == null) {
                throw new BadRequestException("agentId is required when an admin creates a customer");
            }
            agentId = requestedAgentId;
        } else {
            if (requestedAgentId != null && !requestedAgentId.equals(caller.getId())) {
                throw new AccessDeniedException("An agent may only create customers under themselves");
            }
            agentId = caller.getId();
        }

        User agent = userRepository.findById(agentId)
                .orElseThrow(() -> new NotFoundException("Agent " + agentId + " was not found"));

        // The CHECK constraint guarantees a customer has an agent_id, but it
        // cannot check that the row it points at is actually an AGENT.
        if (!agent.isAgent()) {
            throw new BadRequestException("User " + agentId + " is not an agent");
        }
        return agent;
    }
}
