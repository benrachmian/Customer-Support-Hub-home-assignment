package com.surense.supporthub.service;

import com.surense.supporthub.dto.CreateTicketRequest;
import com.surense.supporthub.dto.PageResponse;
import com.surense.supporthub.dto.TicketResponse;
import com.surense.supporthub.dto.UpdateTicketStatusRequest;
import com.surense.supporthub.entity.Role;
import com.surense.supporthub.entity.Ticket;
import com.surense.supporthub.entity.TicketStatus;
import com.surense.supporthub.entity.User;
import com.surense.supporthub.exception.NotFoundException;
import com.surense.supporthub.repository.TicketRepository;
import com.surense.supporthub.repository.UserRepository;
import com.surense.supporthub.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TicketServiceImpl implements TicketService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public TicketResponse createTicket(AuthenticatedUser caller, CreateTicketRequest request) {
        User owner = resolveOwner(caller, request.ownerId());

        Ticket ticket = new Ticket(request.subject().trim(), request.description().trim(), owner);

        // saveAndFlush so the generated id and CreationTimestamp are populated
        // before the entity is mapped to the response.
        return TicketResponse.from(ticketRepository.saveAndFlush(ticket));
    }

    @Override
    public PageResponse<TicketResponse> listTickets(AuthenticatedUser caller, TicketStatus status, Pageable pageable) {
        Page<Ticket> tickets = switch (caller.getRole()) {
            case ADMIN -> status == null
                    ? ticketRepository.findAll(pageable)
                    : ticketRepository.findByStatus(status, pageable);
            case AGENT -> status == null
                    ? ticketRepository.findByOwner_Agent_Id(caller.getId(), pageable)
                    : ticketRepository.findByOwner_Agent_IdAndStatus(caller.getId(), status, pageable);
            case CUSTOMER -> status == null
                    ? ticketRepository.findByOwner_Id(caller.getId(), pageable)
                    : ticketRepository.findByOwner_IdAndStatus(caller.getId(), status, pageable);
        };
        return PageResponse.from(tickets.map(TicketResponse::from));
    }

    @Override
    public TicketResponse getTicket(AuthenticatedUser caller, UUID ticketId) {
        return TicketResponse.from(loadVisibleTicket(caller, ticketId));
    }

    @Override
    @Transactional
    public TicketResponse updateStatus(AuthenticatedUser caller, UUID ticketId, UpdateTicketStatusRequest request) {
        Ticket ticket = loadVisibleTicket(caller, ticketId);
        ticket.setStatus(request.status());
        return TicketResponse.from(ticket);
    }

    /**
     * A ticket the caller may not see is reported as missing, exactly like one
     * that does not exist. Distinguishing them would confirm which ids are real.
     */
    private Ticket loadVisibleTicket(AuthenticatedUser caller, UUID ticketId) {
        return ticketRepository.findById(ticketId)
                .filter(ticket -> isVisibleTo(caller, ticket))
                .orElseThrow(() -> new NotFoundException("Ticket " + ticketId + " was not found"));
    }

    private boolean isVisibleTo(AuthenticatedUser caller, Ticket ticket) {
        User owner = ticket.getOwner();
        return switch (caller.getRole()) {
            case ADMIN -> true;
            case CUSTOMER -> owner.getId().equals(caller.getId());
            // getAgent() returns a proxy; reading only its id avoids a query.
            case AGENT -> owner.getAgent() != null && owner.getAgent().getId().equals(caller.getId());
        };
    }

    private User resolveOwner(AuthenticatedUser caller, UUID requestedOwnerId) {
        UUID ownerId;
        if (caller.getRole() == Role.ADMIN) {
            ownerId = requestedOwnerId != null ? requestedOwnerId : caller.getId();
        } else {
            if (requestedOwnerId != null && !requestedOwnerId.equals(caller.getId())) {
                throw new AccessDeniedException("A customer may only open tickets for themselves");
            }
            ownerId = caller.getId();
        }

        return userRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("User " + ownerId + " was not found"));
    }
}
