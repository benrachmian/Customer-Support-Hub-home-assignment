package com.surense.supporthub.web;

import com.surense.supporthub.dto.CreateTicketRequest;
import com.surense.supporthub.dto.PageResponse;
import com.surense.supporthub.dto.TicketResponse;
import com.surense.supporthub.dto.UpdateTicketStatusRequest;
import com.surense.supporthub.entity.TicketStatus;
import com.surense.supporthub.security.AuthenticatedUser;
import com.surense.supporthub.service.TicketService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    /** Agents are absent by design: the spec grants them search, not creation. */
    @PostMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<TicketResponse> createTicket(@AuthenticationPrincipal AuthenticatedUser caller,
                                                       @Valid @RequestBody CreateTicketRequest request) {
        TicketResponse created = ticketService.createTicket(caller, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    /** Open to every role; which tickets come back is decided by the caller's role. */
    @GetMapping
    public PageResponse<TicketResponse> listTickets(@AuthenticationPrincipal AuthenticatedUser caller,
                                                    @RequestParam(required = false) TicketStatus status,
                                                    @PageableDefault(size = 20, sort = "createdAt",
                                                            direction = Sort.Direction.DESC) Pageable pageable) {
        return ticketService.listTickets(caller, status, pageable);
    }

    @GetMapping("/{id}")
    public TicketResponse getTicket(@AuthenticationPrincipal AuthenticatedUser caller,
                                    @PathVariable UUID id) {
        return ticketService.getTicket(caller, id);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('AGENT', 'ADMIN')")
    public TicketResponse updateStatus(@AuthenticationPrincipal AuthenticatedUser caller,
                                       @PathVariable UUID id,
                                       @Valid @RequestBody UpdateTicketStatusRequest request) {
        return ticketService.updateStatus(caller, id, request);
    }
}
