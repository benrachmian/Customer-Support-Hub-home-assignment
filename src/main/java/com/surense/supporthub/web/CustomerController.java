package com.surense.supporthub.web;

import com.surense.supporthub.dto.CreateCustomerRequest;
import com.surense.supporthub.dto.PageResponse;
import com.surense.supporthub.dto.UserResponse;
import com.surense.supporthub.security.AuthenticatedUser;
import com.surense.supporthub.service.CustomerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    /**
     * The annotation covers the role question; whose customer it is stays in the
     * service, where the data needed to answer it lives.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('AGENT', 'ADMIN')")
    public ResponseEntity<UserResponse> createCustomer(@AuthenticationPrincipal AuthenticatedUser caller,
                                                       @Valid @RequestBody CreateCustomerRequest request) {
        UserResponse created = customerService.createCustomer(caller, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('AGENT', 'ADMIN')")
    public PageResponse<UserResponse> listCustomers(@AuthenticationPrincipal AuthenticatedUser caller,
                                                    @RequestParam(required = false) UUID agentId,
                                                    @PageableDefault(size = 20, sort = "username",
                                                            direction = Sort.Direction.ASC) Pageable pageable) {
        return customerService.listCustomers(caller, agentId, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('AGENT', 'ADMIN')")
    public UserResponse getCustomer(@AuthenticationPrincipal AuthenticatedUser caller,
                                    @PathVariable UUID id) {
        return customerService.getCustomer(caller, id);
    }
}
