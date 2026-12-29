-- Synthetic demo data for local use. Every person here is invented.
-- All accounts use the password: campusflow-demo
-- Dates are relative to today, so the events are always upcoming when the script runs.

BEGIN;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM users WHERE email LIKE '%@campusflow.example') THEN
        RAISE EXCEPTION 'Demo data is already loaded';
    END IF;
END
$$;

INSERT INTO users (email, password_hash, full_name, role)
SELECT email, '$2y$10$lW0JKTfAZRaiJuSxzUYqb.TpsgbDipNZIprv9kE6iPMOIJoreSMnO', full_name, role
FROM (VALUES
    ('coding.club@campusflow.example', 'Demo Coding Club', 'ORGANIZER'),
    ('music.club@campusflow.example',  'Demo Music Club',  'ORGANIZER'),
    ('asha@campusflow.example',        'Asha Demo',        'STUDENT'),
    ('ravi@campusflow.example',        'Ravi Demo',        'STUDENT'),
    ('meera@campusflow.example',       'Meera Demo',       'STUDENT'),
    ('kabir@campusflow.example',       'Kabir Demo',       'STUDENT')
) AS demo (email, full_name, role);

INSERT INTO events (organizer_id, title, description, category, venue, starts_at, ends_at, capacity, status)
SELECT u.id, demo.title, demo.description, demo.category, demo.venue,
       date_trunc('hour', now()) + demo.starts_in,
       date_trunc('hour', now()) + demo.starts_in + demo.lasts,
       demo.capacity, demo.status
FROM (VALUES
    ('coding.club', 'Intro to Competitive Programming', 'Solve your first contest problems with help from seniors.',
     'TECHNICAL', 'SJT 401', interval '3 days', interval '2 hours', 60, 'PUBLISHED'),
    ('coding.club', 'Git and GitHub Workshop', 'Branches, pull requests and fixing merge conflicts. Bring a laptop.',
     'WORKSHOP', 'TT 205', interval '5 days', interval '3 hours', 2, 'PUBLISHED'),
    ('coding.club', 'Winter Hackathon', 'A 24-hour hackathon for teams of up to four.',
     'TECHNICAL', 'Anna Auditorium', interval '12 days', interval '24 hours', 200, 'CLOSED'),
    ('coding.club', 'Backend Study Group', 'Still being planned.',
     'TECHNICAL', 'To be decided', interval '20 days', interval '2 hours', 30, 'DRAFT'),
    ('coding.club', 'Orientation Meet', 'This one is already over.',
     'OTHER', 'Main Auditorium', interval '-7 days', interval '1 hour', 100, 'PUBLISHED'),
    ('music.club', 'Unplugged Night', 'Acoustic sets by student bands.',
     'CULTURAL', 'Open Air Theatre', interval '8 days', interval '3 hours', 150, 'PUBLISHED')
) AS demo (organizer, title, description, category, venue, starts_in, lasts, capacity, status)
JOIN users u ON u.email = demo.organizer || '@campusflow.example';

-- The Git workshop has two seats and both are taken, so registering for it returns EVENT_FULL.
INSERT INTO registrations (event_id, student_id, registered_at)
SELECT e.id, u.id, now() - demo.ago
FROM (VALUES
    ('Git and GitHub Workshop', 'ravi',  interval '2 hours'),
    ('Git and GitHub Workshop', 'meera', interval '1 hour'),
    ('Winter Hackathon',        'asha',  interval '3 days'),
    ('Unplugged Night',         'kabir', interval '1 day')
) AS demo (title, student, ago)
JOIN events e ON e.title = demo.title
JOIN users u ON u.email = demo.student || '@campusflow.example';

INSERT INTO saved_events (student_id, event_id, saved_at)
SELECT u.id, e.id, now()
FROM events e, users u
WHERE e.title = 'Unplugged Night' AND u.email = 'asha@campusflow.example';

COMMIT;
