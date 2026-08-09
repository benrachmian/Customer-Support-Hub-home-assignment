package com.surense.supporthub.service;

import com.surense.supporthub.dto.CreateTicketRequest;
import com.surense.supporthub.dto.PageResponse;
import com.surense.supporthub.dto.TicketResponse;
import com.surense.supporthub.dto.UpdateTicketStatusRequest;
import com.surense.supporthub.entity.TicketStatus;
import com.surense.supporthub.security.AuthenticatedUser;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface TicketService {

    TicketResponse createTicket(AuthenticatedUser caller, CreateTicketRequest request);

    PageResponse<TicketResponse> listTickets(AuthenticatedUser caller, TicketStatus status, Pageable pageable);

    TicketResponse getTicket(AuthenticatedUser caller, UUID ticketId);

    TicketResponse updateStatus(AuthenticatedUser caller, UUID ticketId, UpdateTicketStatusRequest request);
}
