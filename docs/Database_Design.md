# TMS Database Design

This document describes the relational database design of the Team Management System, including table relationships, column definitions, integrity constraints and indexes. The implemented schema follows the Flyway migrations V1–V7.

**Quick links:** [Entity relationships](#entity-relationships) · [Auth & Profile](#auth--profile) · [Team](#team) · [Task](#task) · [Chat](#chat) · [Notification](#notification) · [Infrastructure](#infrastructure) · [Normalization](#normalization) · [Referential integrity](#referential-integrity) · [Indexes](#indexes)

---

## General Conventions

| Setting | Value |
| --- | --- |
| Database | PostgreSQL 18.x |
| Persistence | Spring Data JPA and Hibernate |
| Schema management | Flyway SQL migrations |
| Schema validation | Hibernate `ddl-auto=validate` |
| Primary identifiers | UUID |
| Timestamps | `TIMESTAMPTZ` |

**Notation:** `PK` = primary key, `FK` = foreign key, `NN` = NOT NULL, `UQ` = unique constraint; `NULL` = nullable, `—` = no explicit default.

Nullable columns without an explicit default use `NULL`. Composite keys and business constraints are documented below the relevant column tables.

### Schema Overview

| Module | Tables | Migration |
| --- | --- | --- |
| Infrastructure | `event_publication` | V1 |
| Auth & Profile | `users`, `user_profiles`, `auth_tokens`, `refresh_sessions` | V2 |
| Notification | `notification_preferences`, `email_notifications` | V3, V7 |
| Team | `teams`, `team_members`, `team_invitations` | V4 |
| Task | `team_task_statuses`, `tasks` | V5 |
| Chat | `chat_messages` | V6 |

The current application schema contains 13 project-defined tables. Flyway manages its own `flyway_schema_history` metadata table.

---

## Entity Relationships

The following ER diagram represents the foreign keys in the implemented database schema. The infrastructure table `event_publication` has no foreign keys.

```mermaid
erDiagram
    users ||--o| user_profiles : has
    users ||--o{ auth_tokens : receives
    users ||--o{ refresh_sessions : owns
    users ||--o| notification_preferences : has
    users ||--o{ email_notifications : receives
    users ||--o{ team_members : belongs_through
    teams ||--o{ team_members : contains
    teams ||--o{ team_invitations : has
    users ||--o{ team_invitations : sends
    teams ||--o{ team_task_statuses : configures
    teams ||--o{ tasks : contains
    users ||--o{ tasks : creates
    team_members o|--o{ tasks : is_assigned
    team_task_statuses ||--o{ tasks : classifies
    tasks o|--o{ email_notifications : triggers
    teams ||--o{ chat_messages : contains
    users ||--o{ chat_messages : sends
```

Users and teams have a many-to-many relationship through `team_members`. The profile and notification preferences use the user ID as both primary and foreign key. Registration creates both records as part of the account creation transaction.

---

## Auth & Profile

The Auth & Profile module stores user accounts, personal information, verification tokens and refresh sessions.

### `users`

Stores account credentials, system role, verification status and account lock information.

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | PK, NN | `gen_random_uuid()` | User identifier. |
| `email` | `VARCHAR(254)` | UQ, NN | — | Account email address. |
| `password_hash` | `VARCHAR(255)` | NN | — | BCrypt password hash. |
| `system_role` | `VARCHAR(10)` | NN | `'USER'` | System role. |
| `is_active` | `BOOLEAN` | NN | `TRUE` | Account activity flag. |
| `email_verified_at` | `TIMESTAMPTZ` | NULL | — | Email verification timestamp. |
| `failed_login_attempts` | `INTEGER` | NN | `0` | Consecutive failed login attempts. |
| `locked_until` | `TIMESTAMPTZ` | NULL | — | Account lock expiry. |
| `created_at` | `TIMESTAMPTZ` | NN | `now()` | Account creation time. |
| `updated_at` | `TIMESTAMPTZ` | NN | `now()` | Account update time. |

| Constraint | Rule |
| --- | --- |
| `uq_users_email` | Unique email address. |
| `chk_users_system_role` | `system_role` is `USER` or `ADMIN`. |
| `chk_users_failed_login_attempts` | `failed_login_attempts >= 0`. |

Administrative account operations update the existing `system_role` and `is_active` fields. A changed role or activity flag revokes the account's existing refresh sessions in the same transaction. The administrator and target account rows are locked in a consistent order before the update.

### `user_profiles`

Stores the user's name and custom avatar file reference.

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `user_id` | `UUID` | PK, FK, NN | — | References `users.id`. |
| `first_name` | `VARCHAR(100)` | NN | — | First name. |
| `last_name` | `VARCHAR(100)` | NN | — | Last name. |
| `avatar_path` | `VARCHAR(255)` | NULL | — | Custom avatar file reference. |
| `created_at` | `TIMESTAMPTZ` | NN | `now()` | Profile creation time. |
| `updated_at` | `TIMESTAMPTZ` | NN | `now()` | Profile update time. |

The actual avatar file is stored in the configured upload directory. A `NULL` avatar reference indicates the default profile picture.

### `auth_tokens`

Stores verification and password reset code digests, validity periods and usage state.

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | PK, NN | `gen_random_uuid()` | Token record identifier. |
| `user_id` | `UUID` | FK, NN | — | References `users.id`. |
| `purpose` | `VARCHAR(24)` | NN | — | Token purpose. |
| `token_digest` | `VARCHAR(128)` | NN | — | Verification or reset token digest. |
| `attempt_count` | `INTEGER` | NN | `0` | Failed code verification attempts. |
| `expires_at` | `TIMESTAMPTZ` | NN | — | Token expiry. |
| `consumed_at` | `TIMESTAMPTZ` | NULL | — | Token consumption time. |
| `created_at` | `TIMESTAMPTZ` | NN | `now()` | Token creation time. |

| Constraint | Rule |
| --- | --- |
| `chk_auth_tokens_purpose` | `EMAIL_VERIFICATION` or `PASSWORD_RESET`. |
| `chk_auth_tokens_attempt_count` | `attempt_count >= 0`. |

### `refresh_sessions`

Stores persistent authentication sessions and hashed refresh tokens.

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | PK, NN | `gen_random_uuid()` | Session identifier. |
| `user_id` | `UUID` | FK, NN | — | References `users.id`. |
| `token_hash` | `CHAR(64)` | UQ, NN | — | SHA-256 hash of the refresh token. |
| `created_at` | `TIMESTAMPTZ` | NN | `now()` | Session creation time. |
| `expires_at` | `TIMESTAMPTZ` | NN | — | Session expiry. |
| `last_used_at` | `TIMESTAMPTZ` | NULL | — | Most recent refresh time. |
| `revoked_at` | `TIMESTAMPTZ` | NULL | — | Session revocation time. |

The `uq_refresh_sessions_token_hash` constraint guarantees unique refresh token hashes. Password resets revoke existing sessions, and a successful token refresh replaces the stored hash.

---

## Team

The Team module manages teams, membership, assigned roles and invitations.

### `teams`

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | PK, NN | `gen_random_uuid()` | Team identifier. |
| `name` | `VARCHAR(100)` | NN | — | Team name. |
| `description` | `TEXT` | NULL | — | Team description. |
| `created_at` | `TIMESTAMPTZ` | NN | `now()` | Team creation time. |
| `updated_at` | `TIMESTAMPTZ` | NN | `now()` | Team update time. |

### `team_members`

Associates users with teams and stores their role within each team.

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `team_id` | `UUID` | PK, FK, NN | — | References `teams.id`. |
| `user_id` | `UUID` | PK, FK, NN | — | References `users.id`. |
| `role` | `VARCHAR(10)` | NN | `'MEMBER'` | Team-specific role. |
| `joined_at` | `TIMESTAMPTZ` | NN | `now()` | Membership creation time. |

| Constraint | Rule |
| --- | --- |
| Composite PK | (`team_id`, `user_id`), one membership per user and team. |
| `chk_team_members_role` | `OWNER`, `MANAGER` or `MEMBER`. |
| `uq_team_members_owner` | Partial unique index allowing at most one OWNER per team. |

Team creation also creates the OWNER membership. The application prevents the owner from leaving the team or being removed or demoted.

### `team_invitations`

Stores invitations issued to registered users and their response state.

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | PK, NN | `gen_random_uuid()` | Invitation identifier. |
| `team_id` | `UUID` | FK, NN | — | References `teams.id`. |
| `invited_by_user_id` | `UUID` | FK, NN | — | References `users.id`. |
| `invited_email` | `VARCHAR(254)` | NN | — | Recipient email address. |
| `token_hash` | `CHAR(64)` | UQ, NN | — | Hash of the invitation token. |
| `status` | `VARCHAR(12)` | NN | `'PENDING'` | Invitation state. |
| `expires_at` | `TIMESTAMPTZ` | NN | — | Invitation expiry. |
| `created_at` | `TIMESTAMPTZ` | NN | `now()` | Invitation creation time. |
| `responded_at` | `TIMESTAMPTZ` | NULL | — | Response time. |

| Constraint | Rule |
| --- | --- |
| `uq_team_invitations_token_hash` | Unique invitation token hash. |
| `chk_team_invitations_status` | `PENDING`, `ACCEPTED`, `REJECTED`, `CANCELED` or `EXPIRED`. |
| `uq_team_invitations_pending_email` | At most one pending invitation per team and case-insensitive recipient email. |

The service validates that the invitation recipient is an active, verified user. Acceptance creates a `MEMBER` record in `team_members`.

---

## Task

The Task module stores tasks, assignments, deadlines, priorities and the enabled Kanban statuses for each team.

### `team_task_statuses`

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `team_id` | `UUID` | PK, FK, NN | — | References `teams.id`. |
| `status` | `VARCHAR(16)` | PK, NN | — | Enabled Kanban status. |

| Constraint | Rule |
| --- | --- |
| Composite PK | (`team_id`, `status`), unique enabled status per team. |
| `chk_team_task_statuses_status` | `TODO`, `IN_PROGRESS`, `IN_TESTS`, `IN_REVIEW`, `APPROVED` or `DONE`. |

New teams initially have `TODO`, `IN_PROGRESS` and `DONE` enabled. The application requires `TODO` and `DONE`, requires `IN_REVIEW` when `APPROVED` is enabled, and rejects disabling an occupied status.

### `tasks`

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | PK, NN | `gen_random_uuid()` | Task identifier. |
| `team_id` | `UUID` | FK, NN | — | References `teams.id`; also part of both composite foreign keys. |
| `created_by_user_id` | `UUID` | FK, NN | — | References `users.id`. |
| `assignee_user_id` | `UUID` | FK (composite), NULL | — | Assigned user in the team. |
| `title` | `VARCHAR(160)` | NN | — | Task title. |
| `description` | `TEXT` | NULL | — | Task description. |
| `status` | `VARCHAR(16)` | FK (composite), NN | `'TODO'` | Current enabled team status. |
| `priority` | `VARCHAR(8)` | NN | `'MEDIUM'` | Task priority. |
| `due_at` | `TIMESTAMPTZ` | NULL | — | Task deadline. |
| `created_at` | `TIMESTAMPTZ` | NN | `now()` | Task creation time. |
| `updated_at` | `TIMESTAMPTZ` | NN | `now()` | Task update time. |

| Constraint | Rule |
| --- | --- |
| `fk_tasks_assignee` | (`team_id`, `assignee_user_id`) references `team_members(team_id, user_id)`. |
| `fk_tasks_status` | (`team_id`, `status`) references `team_task_statuses(team_id, status)`. |
| `chk_tasks_priority` | `LOW`, `MEDIUM` or `HIGH`. |

### Task Assignment and Kanban Integrity

```mermaid
erDiagram
    teams ||--o{ team_members : contains
    teams ||--o{ team_task_statuses : enables
    teams ||--o{ tasks : contains
    team_members o|--o{ tasks : assignee
    team_task_statuses ||--o{ tasks : status
    team_members {
        UUID team_id PK, FK
        UUID user_id PK, FK
    }
    team_task_statuses {
        UUID team_id PK, FK
        string status PK
    }
    tasks {
        UUID id PK
        UUID team_id FK
        UUID assignee_user_id FK
        string status FK
    }
```

Both composite foreign keys use `ON DELETE NO ACTION DEFERRABLE INITIALLY DEFERRED`. This permits membership and task updates within the same transaction, with integrity checked at commit.

- An assignee must belong to the same team as the task. A `NULL` assignee leaves the task unassigned.
- Removing a member or leaving a team clears the affected task assignments before transaction commit.
- Task statuses must belong to the team's enabled Kanban statuses.
- When `APPROVED` is enabled, the application requires approval from `IN_REVIEW` before moving a task to `DONE`.

---

## Chat

The Chat module persists team messages, sender references and message lifecycle timestamps.

### `chat_messages`

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | PK, NN | `gen_random_uuid()` | Message identifier. |
| `team_id` | `UUID` | FK, NN | — | References `teams.id`. |
| `sender_user_id` | `UUID` | FK, NN | — | References `users.id`. |
| `content` | `TEXT` | NULL | — | Message text. |
| `created_at` | `TIMESTAMPTZ` | NN | `now()` | Message creation time. |
| `edited_at` | `TIMESTAMPTZ` | NULL | — | Message edit time. |
| `deleted_at` | `TIMESTAMPTZ` | NULL | — | Message deletion time. |

The `chk_chat_messages_content` constraint enforces the relationship between message content and deletion state.

| Message state | `content` | `deleted_at` |
| --- | --- | --- |
| Active | NOT NULL | NULL |
| Deleted | NULL | NOT NULL |

Messages use soft deletion to preserve the sender and timestamp in chat history. Deleting a team removes its messages through the foreign key cascade.

---

## Notification

The Notification module stores user email preferences, queued emails and email delivery outcomes.

### `notification_preferences`

Stores email notification settings independently for every user.

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `user_id` | `UUID` | PK, FK, NN | — | References `users.id`. |
| `task_assignment_enabled` | `BOOLEAN` | NN | `TRUE` | Task assignment notification preference. |
| `deadline_reminder_enabled` | `BOOLEAN` | NN | `TRUE` | Deadline changes, upcoming deadline and overdue reminder preference. |
| `updated_at` | `TIMESTAMPTZ` | NN | `now()` | Preference update time. |

Migration V3 initializes preferences for existing users. New user registration creates the preference record.

### `email_notifications`

Stores delivery metadata and the queue for task emails. Verification codes, password reset codes and invitation links are handled in memory and are not stored in notification records.

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | PK, NN | `gen_random_uuid()` | Notification identifier. |
| `user_id` | `UUID` | FK, NN | — | Recipient account. |
| `task_id` | `UUID` | FK, NULL | — | Related task for task notifications. |
| `notification_type` | `VARCHAR(32)` | NN | — | Verification, reset, invitation, assignment, deadline change, upcoming deadline or overdue task. |
| `status` | `VARCHAR(16)` | NN | `PENDING` | `PENDING`, `SENT`, `FAILED` or `SKIPPED`. |
| `due_at` | `TIMESTAMPTZ` | NULL | — | Deadline snapshot for deadline changes and reminders. |
| `attempt_count` | `INTEGER` | NN | `0` | Number of attempted deliveries. |
| `next_attempt_at` | `TIMESTAMPTZ` | NN | `now()` | Earliest time for processing a pending notification. |
| `created_at` | `TIMESTAMPTZ` | NN | `now()` | Notification creation time. |
| `sent_at` | `TIMESTAMPTZ` | NULL | — | Time of successful delivery. |

| Constraint | Rule |
| --- | --- |
| `chk_email_notifications_type` | `EMAIL_VERIFICATION`, `PASSWORD_RESET`, `TEAM_INVITATION`, `TASK_ASSIGNMENT`, `TASK_DEADLINE_CHANGED`, `UPCOMING_DEADLINE`, `OVERDUE_TASK`. |
| `chk_email_notifications_status` | `PENDING`, `SENT`, `FAILED` or `SKIPPED`. |
| `chk_email_notifications_attempts` | `attempt_count >= 0`. |
| `chk_email_notifications_task` | Account/invitation emails have no task; assignment, deadline and reminder emails require a task. |
| `chk_email_notifications_reminder_deadline` | Upcoming and overdue reminders require a non-null `due_at`. |
| `chk_email_notifications_sent_at` | `sent_at` is non-null if and only if `status = 'SENT'`. |

The reminder index permits one upcoming and one overdue reminder per user, task and deadline. Task notifications are deleted with their related task; all notification records are deleted with the recipient account.

---

## Infrastructure

### `event_publication`

Created by migration V1 for the Spring Modulith event publication registry. It has no foreign keys and is not a business-domain table.

| Column | Type | Constraints | Default | Description |
| --- | --- | --- | --- | --- |
| `id` | `UUID` | PK, NN | — | Publication identifier. |
| `listener_id` | `TEXT` | NN | — | Target listener identifier. |
| `event_type` | `TEXT` | NN | — | Event type. |
| `serialized_event` | `TEXT` | NN | — | Serialized event payload. |
| `publication_date` | `TIMESTAMPTZ` | NN | — | Publication time. |
| `completion_date` | `TIMESTAMPTZ` | NULL | — | Completion time. |
| `status` | `TEXT` | NULL | — | Publication status. |
| `completion_attempts` | `INTEGER` | NN | — | Number of completion attempts. |
| `last_resubmission_date` | `TIMESTAMPTZ` | NULL | — | Most recent resubmission time. |

The presence of the registry table does not mean every application event is persisted. See [Class Design](Class_Design.md#application-events) for the actual listener behavior.

---

## Normalization

The business schema separates accounts, profiles, membership, invitations, tasks and chat messages rather than embedding repeating collections in a single row. Columns hold atomic values (1NF); in composite-key tables, membership role and join time describe the full user–team pair (2NF). User details and team details are kept in their own tables rather than copied into tasks or memberships, reducing transitive dependencies (3NF). Invitation email and notification deadline values represent invitation/delivery context, not copies intended to track a current account or task value. `event_publication` is framework infrastructure and is considered separately from this business schema.

---

## Referential Integrity

| Constraint | Foreign key | References | ON DELETE |
| --- | --- | --- | --- |
| `fk_user_profiles_user` | `user_profiles.user_id` | `users.id` | CASCADE |
| `fk_auth_tokens_user` | `auth_tokens.user_id` | `users.id` | CASCADE |
| `fk_refresh_sessions_user` | `refresh_sessions.user_id` | `users.id` | CASCADE |
| `fk_notification_preferences_user` | `notification_preferences.user_id` | `users.id` | CASCADE |
| `fk_email_notifications_user` | `email_notifications.user_id` | `users.id` | CASCADE |
| `fk_email_notifications_task` | `email_notifications.task_id` | `tasks.id` | CASCADE |
| `fk_team_members_team` | `team_members.team_id` | `teams.id` | CASCADE |
| `fk_team_members_user` | `team_members.user_id` | `users.id` | RESTRICT |
| `fk_team_invitations_team` | `team_invitations.team_id` | `teams.id` | CASCADE |
| `fk_team_invitations_user` | `team_invitations.invited_by_user_id` | `users.id` | RESTRICT |
| `fk_team_task_statuses_team` | `team_task_statuses.team_id` | `teams.id` | CASCADE |
| `fk_tasks_team` | `tasks.team_id` | `teams.id` | CASCADE |
| `fk_tasks_creator` | `tasks.created_by_user_id` | `users.id` | RESTRICT |
| `fk_tasks_assignee` | `tasks(team_id, assignee_user_id)` | `team_members(team_id, user_id)` | NO ACTION, deferred |
| `fk_tasks_status` | `tasks(team_id, status)` | `team_task_statuses(team_id, status)` | NO ACTION, deferred |
| `fk_chat_messages_team` | `chat_messages.team_id` | `teams.id` | CASCADE |
| `fk_chat_messages_sender` | `chat_messages.sender_user_id` | `users.id` | RESTRICT |

| Referential action | Behavior |
| --- | --- |
| CASCADE | Deletes dependent records when their referenced record is deleted. |
| RESTRICT | Blocks deletion while dependent records exist. |
| NO ACTION, deferred | Checks referential integrity at transaction commit by default. |

### Team Deletion

```mermaid
flowchart TD
    team[Delete team] --> members[Delete team_members]
    team --> invitations[Delete team_invitations]
    team --> statuses[Delete team_task_statuses]
    team --> tasks[Delete tasks]
    tasks --> notifications[Delete task email_notifications]
    team --> messages[Delete chat_messages]
    members --> commit[Check deferred task constraints at commit]
    statuses --> commit
    tasks --> commit
```

The team foreign keys cascade to all five dependent tables. The deferred task assignment and status constraints allow these related deletions to complete within the same transaction.

---

## Indexes

The following indexes are explicitly defined by migrations V1–V7. All use B-tree except the serialized event hash index. Primary key and unique constraints also create supporting indexes in PostgreSQL.

| Table | Index | Columns / expression | Type | Purpose |
| --- | --- | --- | --- | --- |
| `event_publication` | `idx_event_publication_serialized_event` | `serialized_event` | HASH | Event payload lookup. |
| `event_publication` | `idx_event_publication_completion_date` | `completion_date` | B-tree | Event completion lookup. |
| `auth_tokens` | `idx_auth_tokens_user_purpose` | `user_id, purpose` | B-tree | Verification and reset token lookup. |
| `refresh_sessions` | `idx_refresh_sessions_user` | `user_id` | B-tree | User session management. |
| `team_members` | `idx_team_members_user` | `user_id` | B-tree | List teams of a user. |
| `team_members` | `uq_team_members_owner` | `team_id WHERE role = 'OWNER'` | Unique partial B-tree | Enforce at most one owner per team. |
| `team_invitations` | `idx_team_invitations_team_status` | `team_id, status` | B-tree | Invitation management by team and state. |
| `team_invitations` | `idx_team_invitations_email_status` | `LOWER(invited_email), status` | B-tree | Received invitation lookup by email and state. |
| `team_invitations` | `uq_team_invitations_pending_email` | `team_id, LOWER(invited_email) WHERE status = 'PENDING'` | Unique partial B-tree | Prevent duplicate pending invitations. |
| `tasks` | `idx_tasks_team_status` | `team_id, status` | B-tree | Team Kanban board. |
| `tasks` | `idx_tasks_team_assignee` | `team_id, assignee_user_id` | B-tree | Team task assignment lookup. |
| `tasks` | `idx_tasks_assignee_due` | `assignee_user_id, due_at` | B-tree | Personal tasks and deadline queries. |
| `tasks` | `idx_tasks_due` | `due_at` | B-tree | Upcoming and overdue task queries. |
| `chat_messages` | `idx_chat_messages_team_created` | `team_id, created_at, id` | B-tree | Chat history and cursor pagination. |
| `email_notifications` | `idx_email_notifications_pending` | `next_attempt_at, created_at, id WHERE status = 'PENDING'` | Partial B-tree | Pending delivery batches. |
| `email_notifications` | `idx_email_notifications_user` | `user_id` | B-tree | Recipient notification history. |
| `email_notifications` | `idx_email_notifications_task` | `task_id` | B-tree | Task notification lookup. |
| `email_notifications` | `uq_email_notifications_reminder` | `user_id, task_id, notification_type, due_at WHERE notification_type IN ('UPCOMING_DEADLINE', 'OVERDUE_TASK')` | Unique partial B-tree | Prevent duplicate reminders. |

---

## Schema Migrations

| Version | Migration | Purpose |
| --- | --- | --- |
| V1 | [`V1__create_event_publication.sql`](../server/src/main/resources/db/migration/V1__create_event_publication.sql) | Creates Spring Modulith event storage. |
| V2 | [`V2__create_auth_tables.sql`](../server/src/main/resources/db/migration/V2__create_auth_tables.sql) | Creates account, profile, authentication token and session tables. |
| V3 | [`V3__create_notification_preferences.sql`](../server/src/main/resources/db/migration/V3__create_notification_preferences.sql) | Creates and initializes notification preferences. |
| V4 | [`V4__create_team_tables.sql`](../server/src/main/resources/db/migration/V4__create_team_tables.sql) | Creates team, membership and invitation tables. |
| V5 | [`V5__create_task_tables.sql`](../server/src/main/resources/db/migration/V5__create_task_tables.sql) | Creates Kanban status and task tables and initializes existing teams. |
| V6 | [`V6__create_chat_messages.sql`](../server/src/main/resources/db/migration/V6__create_chat_messages.sql) | Creates chat message storage. |
| V7 | [`V7__create_email_notifications.sql`](../server/src/main/resources/db/migration/V7__create_email_notifications.sql) | Creates the email delivery queue, delivery history and reminder uniqueness constraint. |

The `schema-gen` Spring profile can generate Hibernate DDL for the current entities. From the `server` directory in PowerShell, run:

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=schema-gen"
```

The output is written to `server/build/generated-schema.sql`. Flyway migrations remain the database schema source of truth, including composite foreign keys, custom constraints and partial indexes.
