CREATE TABLE users
(
    id            BINARY(16)   NOT NULL,
    username      VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(120) NOT NULL,
    email         VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    agent_id      BINARY(16)   NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,

    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email),

    KEY idx_users_agent_id (agent_id),

    CONSTRAINT fk_users_agent FOREIGN KEY (agent_id) REFERENCES users (id),

    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'AGENT', 'CUSTOMER')),

    -- Only customers belong to an agent. Requires MySQL 8.0.16+ to be enforced.
    CONSTRAINT chk_users_agent_only_for_customers CHECK (
        (role = 'CUSTOMER' AND agent_id IS NOT NULL) OR
        (role <> 'CUSTOMER' AND agent_id IS NULL)
        )
);


CREATE TABLE tickets
(
    id          BINARY(16)    NOT NULL,
    subject     VARCHAR(200)  NOT NULL,
    description VARCHAR(5000) NOT NULL,
    status      VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
    owner_id    BINARY(16)    NOT NULL,
    created_at  DATETIME(6)   NOT NULL,
    updated_at  DATETIME(6)   NOT NULL,

    CONSTRAINT pk_tickets PRIMARY KEY (id),

    -- owner_id leads, so this also serves the foreign key below.
    KEY idx_tickets_owner_status (owner_id, status),

    CONSTRAINT fk_tickets_owner FOREIGN KEY (owner_id) REFERENCES users (id),

    CONSTRAINT chk_tickets_status CHECK (
        status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED', 'CLOSED')
        )
);
