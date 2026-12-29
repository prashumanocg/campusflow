CREATE TABLE users (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         varchar(255) NOT NULL,
    password_hash varchar(100) NOT NULL,
    full_name     varchar(100) NOT NULL,
    role          varchar(20)  NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_email_lowercase CHECK (email = lower(email)),
    CONSTRAINT ck_users_role CHECK (role IN ('STUDENT', 'ORGANIZER'))
);

CREATE TABLE events (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organizer_id bigint        NOT NULL REFERENCES users (id),
    title        varchar(150)  NOT NULL,
    description  varchar(5000) NOT NULL,
    category     varchar(20)   NOT NULL,
    venue        varchar(150)  NOT NULL,
    starts_at    timestamptz   NOT NULL,
    ends_at      timestamptz   NOT NULL,
    capacity     int           NOT NULL,
    status       varchar(20)   NOT NULL,
    CONSTRAINT ck_events_category CHECK (category IN ('TECHNICAL', 'CULTURAL', 'SPORTS', 'WORKSHOP', 'OTHER')),
    CONSTRAINT ck_events_times CHECK (ends_at > starts_at),
    CONSTRAINT ck_events_capacity CHECK (capacity BETWEEN 1 AND 5000),
    CONSTRAINT ck_events_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED'))
);
CREATE INDEX ix_events_organizer ON events (organizer_id);
CREATE INDEX ix_events_starts_at ON events (starts_at);

CREATE TABLE registrations (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id      bigint      NOT NULL REFERENCES events (id),
    student_id    bigint      NOT NULL REFERENCES users (id),
    registered_at timestamptz NOT NULL,
    CONSTRAINT uq_registrations_event_student UNIQUE (event_id, student_id)
);
CREATE INDEX ix_registrations_student ON registrations (student_id);

CREATE TABLE saved_events (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id bigint      NOT NULL REFERENCES users (id),
    event_id   bigint      NOT NULL REFERENCES events (id),
    saved_at   timestamptz NOT NULL,
    CONSTRAINT uq_saved_events_student_event UNIQUE (student_id, event_id)
);
