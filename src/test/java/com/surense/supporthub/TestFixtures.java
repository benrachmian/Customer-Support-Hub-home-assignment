package com.surense.supporthub;

import com.surense.supporthub.entity.Role;
import com.surense.supporthub.entity.Ticket;
import com.surense.supporthub.entity.User;
import com.surense.supporthub.security.AuthenticatedUser;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

/**
 * Ids are database-generated, so entities built in a unit test have none. The
 * ownership rules under test compare ids, so the tests have to set them.
 */
public final class TestFixtures {

    private TestFixtures() {
    }

    public static User admin(String username) {
        return user(username, Role.ADMIN, null);
    }

    public static User agent(String username) {
        return user(username, Role.AGENT, null);
    }

    public static User customerOf(String username, User agent) {
        return user(username, Role.CUSTOMER, agent);
    }

    public static User user(String username, Role role, User agent) {
        User user = new User(username, "hashed-password", username + " name",
                username + "@example.com", role, agent);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }

    public static Ticket ticket(String subject, User owner) {
        Ticket ticket = new Ticket(subject, "some description", owner);
        ReflectionTestUtils.setField(ticket, "id", UUID.randomUUID());
        return ticket;
    }

    public static AuthenticatedUser principal(User user) {
        return AuthenticatedUser.from(user);
    }
}
