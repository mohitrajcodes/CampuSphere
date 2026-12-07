-- CampuSphere Initial Relational Schema (MySQL 8.x)
-- Institution: Bengal College of Engineering and Technology (BCET)

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    account_locked BOOLEAN NOT NULL DEFAULT FALSE,
    failed_login_attempts INT NOT NULL DEFAULT 0,
    lock_until TIMESTAMP NULL,
    last_login_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE INDEX idx_users_role ON users (role);
CREATE INDEX idx_users_enabled ON users (enabled);

CREATE TABLE student_profiles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    student_id VARCHAR(64) NOT NULL,
    department VARCHAR(80) NOT NULL,
    academic_year INT NOT NULL,
    semester INT NOT NULL,
    phone VARCHAR(24) NULL,
    bio VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_student_profiles_user UNIQUE (user_id),
    CONSTRAINT uk_student_profiles_student_id UNIQUE (student_id),
    CONSTRAINT fk_student_profiles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_student_profiles_dept_year ON student_profiles (department, academic_year);

CREATE TABLE clubs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    slug VARCHAR(140) NOT NULL,
    short_description VARCHAR(280) NOT NULL,
    description TEXT NOT NULL,
    logo_path VARCHAR(500) NULL,
    website_url VARCHAR(300) NULL,
    instagram_url VARCHAR(300) NULL,
    linkedin_url VARCHAR(300) NULL,
    github_url VARCHAR(300) NULL,
    other_social_url VARCHAR(300) NULL,
    coordinator_user_id BIGINT NULL,
    chief_coordinator_name VARCHAR(120) NOT NULL,
    chief_coordinator_email VARCHAR(160) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    approved_by_id BIGINT NULL,
    approved_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_clubs_name UNIQUE (name),
    CONSTRAINT uk_clubs_slug UNIQUE (slug),
    CONSTRAINT uk_clubs_coordinator UNIQUE (coordinator_user_id),
    CONSTRAINT fk_clubs_coordinator FOREIGN KEY (coordinator_user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_clubs_approved_by FOREIGN KEY (approved_by_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_clubs_status ON clubs (status);

CREATE TABLE club_onboarding_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    club_name VARCHAR(120) NOT NULL,
    short_description VARCHAR(280) NOT NULL,
    description TEXT NOT NULL,
    logo_path VARCHAR(500) NULL,
    website_url VARCHAR(300) NULL,
    instagram_url VARCHAR(300) NULL,
    linkedin_url VARCHAR(300) NULL,
    github_url VARCHAR(300) NULL,
    other_social_url VARCHAR(300) NULL,
    coordinator_name VARCHAR(120) NOT NULL,
    coordinator_email VARCHAR(160) NOT NULL,
    coordinator_student_id VARCHAR(64) NOT NULL,
    coordinator_phone VARCHAR(24) NULL,
    coordinator_department VARCHAR(80) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    review_notes VARCHAR(1000) NULL,
    reviewed_by_id BIGINT NULL,
    reviewed_at TIMESTAMP NULL,
    created_club_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_club_req_reviewer FOREIGN KEY (reviewed_by_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_club_req_club FOREIGN KEY (created_club_id) REFERENCES clubs (id) ON DELETE SET NULL
);

CREATE INDEX idx_club_req_status ON club_onboarding_requests (status);
CREATE INDEX idx_club_req_email ON club_onboarding_requests (coordinator_email);

CREATE TABLE events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    club_id BIGINT NOT NULL,
    created_by_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    slug VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    poster_path VARCHAR(500) NULL,
    category VARCHAR(32) NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    event_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    venue VARCHAR(200) NOT NULL,
    registration_open_at TIMESTAMP NOT NULL,
    registration_deadline TIMESTAMP NOT NULL,
    max_capacity INT NOT NULL,
    confirmed_count INT NOT NULL DEFAULT 0,
    participation_instructions TEXT NULL,
    contact_info VARCHAR(255) NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    featured BOOLEAN NOT NULL DEFAULT FALSE,
    reminder_sent BOOLEAN NOT NULL DEFAULT FALSE,
    cancellation_reason VARCHAR(500) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_events_slug UNIQUE (slug),
    CONSTRAINT fk_events_club FOREIGN KEY (club_id) REFERENCES clubs (id) ON DELETE RESTRICT,
    CONSTRAINT fk_events_creator FOREIGN KEY (created_by_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT chk_events_capacity CHECK (max_capacity > 0),
    CONSTRAINT chk_events_confirmed_nonneg CHECK (confirmed_count >= 0),
    CONSTRAINT chk_events_confirmed_cap CHECK (confirmed_count <= max_capacity)
);

CREATE INDEX idx_events_club ON events (club_id);
CREATE INDEX idx_events_status ON events (status);
CREATE INDEX idx_events_category ON events (category);
CREATE INDEX idx_events_date ON events (event_date);

CREATE TABLE event_registrations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    registration_reference VARCHAR(48) NOT NULL,
    event_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'CONFIRMED',
    notes VARCHAR(500) NULL,
    registered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cancelled_at TIMESTAMP NULL,
    cancellation_reason VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_reg_reference UNIQUE (registration_reference),
    CONSTRAINT uk_reg_event_student UNIQUE (event_id, student_id),
    CONSTRAINT fk_reg_event FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE,
    CONSTRAINT fk_reg_student FOREIGN KEY (student_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_reg_event_status ON event_registrations (event_id, status);
CREATE INDEX idx_reg_student ON event_registrations (student_id);

CREATE TABLE attendances (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    registration_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'NOT_MARKED',
    marked_by_id BIGINT NULL,
    marked_at TIMESTAMP NULL,
    remarks VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_attendance_registration UNIQUE (registration_id),
    CONSTRAINT fk_attendance_reg FOREIGN KEY (registration_id) REFERENCES event_registrations (id) ON DELETE CASCADE,
    CONSTRAINT fk_attendance_marker FOREIGN KEY (marked_by_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_attendance_status ON attendances (status);

CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    type VARCHAR(32) NOT NULL,
    reference_url VARCHAR(300) NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    email_sent BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_notifications_user_read ON notifications (user_id, is_read);

CREATE TABLE audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT NULL,
    actor_email VARCHAR(160) NULL,
    actor_role VARCHAR(32) NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id VARCHAR(64) NULL,
    details VARCHAR(1500) NULL,
    ip_address VARCHAR(64) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_audit_created ON audit_logs (created_at);
CREATE INDEX idx_audit_action ON audit_logs (action);

CREATE TABLE email_verification_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token VARCHAR(128) NOT NULL,
    token_type VARCHAR(32) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_tokens_token UNIQUE (token),
    CONSTRAINT fk_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_tokens_user ON email_verification_tokens (user_id);

CREATE TABLE platform_settings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    setting_key VARCHAR(80) NOT NULL,
    setting_value VARCHAR(1000) NOT NULL,
    description VARCHAR(300) NULL,
    updated_by_id BIGINT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_platform_settings_key UNIQUE (setting_key),
    CONSTRAINT fk_settings_updater FOREIGN KEY (updated_by_id) REFERENCES users (id) ON DELETE SET NULL
);

-- Default institutional settings (configurable by Super Admin; no club records invented)
INSERT INTO platform_settings (setting_key, setting_value, description) VALUES
('allowed_email_domains', '', 'Comma-separated allowed college email domains for student signup (blank allows any valid email until configured by Super Admin)'),
('approved_email_addresses', '', 'Comma-separated specific email addresses explicitly approved regardless of domain restriction'),
('student_email_verification_required', 'true', 'Require students to verify email before logging in (true/false)'),
('max_active_clubs', '5', 'Maximum number of active institutional clubs at BCET'),
('registration_reference_prefix', 'CS', 'Prefix for generated event registration references'),
('allow_registration_cancellation', 'true', 'Allow students to cancel confirmed registrations before deadline'),
('support_email', 'support@bcet-campussphere.local', 'Institutional contact email shown on public Contact page');
