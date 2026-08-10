package com.surense.supporthub.service;

import com.surense.supporthub.TestFixtures;
import com.surense.supporthub.dto.CreateTicketRequest;
import com.surense.supporthub.dto.TicketResponse;
import com.surense.supporthub.dto.UpdateTicketStatusRequest;
import com.surense.supporthub.entity.Ticket;
import com.surense.supporthub.entity.TicketStatus;
import com.surense.supporthub.entity.User;
import com.surense.supporthub.exception.NotFoundException;
import com.surense.supporthub.repository.TicketRepository;
import com.surense.supporthub.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketServiceImplTest {

    private static final Pageable PAGE = PageRequest.of(0, 20);

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TicketServiceImpl ticketService;

    @Test
    @DisplayName("a customer opens a ticket owned by themselves")
    void customerOpensOwnTicket() {
        User alice = TestFixtures.customerOf("alice", TestFixtures.agent("agent1"));
        when(userRepository.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(call -> call.getArgument(0));

        TicketResponse response = ticketService.createTicket(TestFixtures.principal(alice),
                new CreateTicketRequest("Cannot log in", "No reset email", null));

        ArgumentCaptor<Ticket> saved = ArgumentCaptor.forClass(Ticket.class);
        verify(ticketRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getOwner()).isSameAs(alice);
        assertThat(saved.getValue().getStatus()).isEqualTo(TicketStatus.OPEN);
        assertThat(response.ownerId()).isEqualTo(alice.getId());
    }

    @Test
    @DisplayName("SECURITY: a customer cannot open a ticket in another customer's name")
    void customerCannotOpenTicketForSomeoneElse() {
        User agent = TestFixtures.agent("agent1");
        User alice = TestFixtures.customerOf("alice", agent);
        User bob = TestFixtures.customerOf("bob", agent);

        assertThatThrownBy(() -> ticketService.createTicket(TestFixtures.principal(alice),
                new CreateTicketRequest("Sneaky", "Filed for bob", bob.getId())))
                .isInstanceOf(AccessDeniedException.class);

        verify(ticketRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("an admin may open a ticket on a customer's behalf")
    void adminOpensTicketForCustomer() {
        User admin = TestFixtures.admin("admin");
        User alice = TestFixtures.customerOf("alice", TestFixtures.agent("agent1"));
        when(userRepository.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(call -> call.getArgument(0));

        TicketResponse response = ticketService.createTicket(TestFixtures.principal(admin),
                new CreateTicketRequest("On behalf", "Filed by admin", alice.getId()));

        assertThat(response.ownerId()).isEqualTo(alice.getId());
    }

    @Test
    @DisplayName("an agent sees a ticket belonging to their own customer")
    void agentSeesOwnCustomersTicket() {
        User agent = TestFixtures.agent("agent1");
        User alice = TestFixtures.customerOf("alice", agent);
        Ticket ticket = TestFixtures.ticket("Cannot log in", alice);
        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

        assertThat(ticketService.getTicket(TestFixtures.principal(agent), ticket.getId()).subject())
                .isEqualTo("Cannot log in");
    }

    @Test
    @DisplayName("SECURITY: another agent's customer's ticket reports as missing")
    void agentCannotSeeAnotherAgentsCustomersTicket() {
        User agent1 = TestFixtures.agent("agent1");
        User agent2 = TestFixtures.agent("agent2");
        Ticket ticket = TestFixtures.ticket("Cannot log in", TestFixtures.customerOf("alice", agent1));
        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> ticketService.getTicket(TestFixtures.principal(agent2), ticket.getId()))
                .isInstanceOf(NotFoundException.class)
                .isNotInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("SECURITY: a customer cannot read another customer's ticket")
    void customerCannotSeeAnotherCustomersTicket() {
        User agent = TestFixtures.agent("agent1");
        User alice = TestFixtures.customerOf("alice", agent);
        User bob = TestFixtures.customerOf("bob", agent);
        Ticket aliceTicket = TestFixtures.ticket("Cannot log in", alice);
        when(ticketRepository.findById(aliceTicket.getId())).thenReturn(Optional.of(aliceTicket));

        // Same agent, but tickets do not leak sideways between their customers.
        assertThatThrownBy(() -> ticketService.getTicket(TestFixtures.principal(bob), aliceTicket.getId()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("SECURITY: a customer's listing is scoped to their own id")
    void customerListingIsScopedToSelf() {
        User alice = TestFixtures.customerOf("alice", TestFixtures.agent("agent1"));
        when(ticketRepository.findByOwner_Id(alice.getId(), PAGE)).thenReturn(new PageImpl<>(List.of()));

        ticketService.listTickets(TestFixtures.principal(alice), null, PAGE);

        verify(ticketRepository).findByOwner_Id(eq(alice.getId()), any());
        verify(ticketRepository, never()).findAll(any(Pageable.class));
    }

    @Test
    @DisplayName("SECURITY: an agent's listing goes through the owner-to-agent join")
    void agentListingUsesAgentJoin() {
        User agent = TestFixtures.agent("agent1");
        User alice = TestFixtures.customerOf("alice", agent);
        Ticket ticket = TestFixtures.ticket("Cannot log in", alice);
        when(ticketRepository.findByOwner_Agent_Id(agent.getId(), PAGE)).thenReturn(new PageImpl<>(List.of(ticket)));

        assertThat(ticketService.listTickets(TestFixtures.principal(agent), null, PAGE).content())
                .extracting(TicketResponse::ownerId).containsExactly(alice.getId());

        verify(ticketRepository).findByOwner_Agent_Id(eq(agent.getId()), any());
        verify(ticketRepository, never()).findAll(any(Pageable.class));
    }

    @Test
    @DisplayName("an admin's listing is unscoped")
    void adminListingIsUnscoped() {
        User admin = TestFixtures.admin("admin");
        when(ticketRepository.findAll(PAGE)).thenReturn(new PageImpl<>(List.of()));

        ticketService.listTickets(TestFixtures.principal(admin), null, PAGE);

        verify(ticketRepository).findAll(eq(PAGE));
    }

    @Test
    @DisplayName("a status filter keeps the caller's scope")
    void statusFilterKeepsScope() {
        User agent = TestFixtures.agent("agent1");
        when(ticketRepository.findByOwner_Agent_IdAndStatus(agent.getId(), TicketStatus.OPEN, PAGE))
                .thenReturn(new PageImpl<>(List.of()));

        ticketService.listTickets(TestFixtures.principal(agent), TicketStatus.OPEN, PAGE);

        verify(ticketRepository).findByOwner_Agent_IdAndStatus(eq(agent.getId()), eq(TicketStatus.OPEN), any());
        verify(ticketRepository, never()).findByStatus(any(), any());
    }

    @Test
    @DisplayName("an agent moves their own customer's ticket along")
    void agentUpdatesStatus() {
        User agent = TestFixtures.agent("agent1");
        Ticket ticket = TestFixtures.ticket("Cannot log in", TestFixtures.customerOf("alice", agent));
        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        when(ticketRepository.saveAndFlush(any(Ticket.class))).thenAnswer(call -> call.getArgument(0));

        TicketResponse response = ticketService.updateStatus(TestFixtures.principal(agent), ticket.getId(),
                new UpdateTicketStatusRequest(TicketStatus.IN_PROGRESS));

        assertThat(response.status()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("SECURITY: an agent cannot move a ticket outside their book of customers")
    void agentCannotUpdateForeignTicketStatus() {
        User agent2 = TestFixtures.agent("agent2");
        Ticket ticket = TestFixtures.ticket("Cannot log in",
                TestFixtures.customerOf("alice", TestFixtures.agent("agent1")));
        when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> ticketService.updateStatus(TestFixtures.principal(agent2), ticket.getId(),
                new UpdateTicketStatusRequest(TicketStatus.CLOSED)))
                .isInstanceOf(NotFoundException.class);

        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.OPEN);
    }
}
