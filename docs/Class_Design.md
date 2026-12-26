# TMS Class Design

This document describes the class relationships and interactions that implement the Team Management System. It presents the main classes of each module, their responsibilities, communication between modules, and the SOLID principles and design patterns applied in the current backend.

**Quick links:** [Class Diagrams](#class-diagrams) · [Module Communication](#module-communication) · [SOLID Principles](#solid-principles) · [Design Patterns](#design-patterns)

---

## Class Diagrams

The diagrams show the main classes, representative operations, interface implementations and direct dependencies. Method parameters and routine accessors are omitted for readability. Repository interfaces represent the Spring Data JPA persistence contracts.

### Auth & Profile

#### Authentication and Sessions

```mermaid
classDiagram
    direction TB
    class AuthController
    class AuthService {
        +registerUser()
        +verifyEmail()
        +loginUser()
        +requestPasswordReset()
        +resetPassword()
    }
    class AuthTokenService {
        +createCode()
        +resendCode()
        +verifyCode()
    }
    class RefreshSessionService {
        +createSession()
        +refresh()
        +logout()
        +revokeAllSessions()
    }
    class UserRepository {
        <<interface>>
    }
    class UserProfileRepository {
        <<interface>>
    }
    class AuthTokenRepository {
        <<interface>>
    }
    class RefreshSessionRepository {
        <<interface>>
    }
    class PasswordEncoder {
        <<interface>>
    }
    class ApplicationEventPublisher {
        <<interface>>
    }
    class JwtUtil

    AuthController --> AuthService
    AuthController --> RefreshSessionService
    AuthService --> UserRepository
    AuthService --> UserProfileRepository
    AuthService --> AuthTokenService
    AuthService --> RefreshSessionService
    AuthService --> PasswordEncoder
    AuthService --> ApplicationEventPublisher
    AuthTokenService --> AuthTokenRepository
    AuthTokenService --> PasswordEncoder
    RefreshSessionService --> RefreshSessionRepository
    RefreshSessionService --> UserRepository
    RefreshSessionService --> JwtUtil
```

| Class | Responsibility |
| --- | --- |
| `AuthController` | Exposes authentication operations and manages the refresh cookie in HTTP responses. |
| `AuthService` | Coordinates account registration, email verification, login and password recovery. |
| `AuthTokenService` | Generates verification and reset codes, validates them, and checks expiry and attempt limits. |
| `RefreshSessionService` | Creates, rotates, validates and revokes persistent refresh sessions. |
| `JwtUtil` | Generates signed JWT access tokens and reads their claims. |
| `UserRepository`, `UserProfileRepository` | Retrieve and update account and profile data. |
| `AuthTokenRepository`, `RefreshSessionRepository` | Persist code records and refresh sessions. |

Registration creates the account, profile and notification preferences in one transaction. Login validates the credentials, account activity and email verification before creating a refresh session and access token. A password reset revokes the user's existing sessions.

#### HTTP Authentication

```mermaid
classDiagram
    direction TB
    class SecurityConfig {
        +securityFilterChain()
        +passwordEncoder()
    }
    class OncePerRequestFilter {
        <<abstract>>
    }
    class JwtAuthenticationFilter
    class AccessTokenApi {
        <<interface>>
        +authenticate()
        +isActive()
    }
    class AccessTokenService
    class AccessTokenIdentity {
        UUID userId
        UUID sessionId
        String role
        Instant expiresAt
    }
    class JwtUtil
    class RefreshSessionService
    class RefreshSessionRepository {
        <<interface>>
    }

    JwtAuthenticationFilter --|> OncePerRequestFilter
    SecurityConfig ..> JwtAuthenticationFilter : creates
    JwtAuthenticationFilter --> AccessTokenApi
    AccessTokenService ..|> AccessTokenApi
    AccessTokenApi ..> AccessTokenIdentity : returns
    AccessTokenService --> JwtUtil
    AccessTokenService --> RefreshSessionService
    RefreshSessionService --> RefreshSessionRepository
```

`SecurityConfig` defines the HTTP security rules, CORS, CSRF protection and the authentication filter chain. `JwtAuthenticationFilter` delegates token verification and active-session checks to `AccessTokenApi`. `AccessTokenService` obtains the current user role from the session lookup and provides the identity used by both HTTP and WebSocket authentication.

#### Profile and Avatar Management

```mermaid
classDiagram
    direction TB
    class ProfileController
    class ProfileService {
        +getProfile()
        +updateProfile()
    }
    class AuthApi {
        <<interface>>
        +findUserById()
        +findUserByEmail()
        +findUsersByIds()
        +getProfilePicture()
    }
    class AvatarService {
        +getAvatar()
        +uploadAvatar()
        +removeAvatar()
    }
    class AvatarStorageService {
        +storeAvatar()
        +readAvatar()
        +deleteAvatar()
    }
    class UserProfileRepository {
        <<interface>>
    }
    class UserProfile
    class User

    ProfileController --> ProfileService
    ProfileController --> AvatarService
    ProfileService ..|> AuthApi
    ProfileService --> UserProfileRepository
    ProfileService --> AvatarService
    AvatarService --> UserProfileRepository
    AvatarService --> AvatarStorageService
    UserProfileRepository ..> UserProfile : persists
    UserProfile "0..1" --> "1" User : user
```

`ProfileService` exposes the public user lookup contract through `AuthApi`. Other modules receive `UserSummary` records and `ProfilePicture` values instead of operating on the account entities.

`AvatarService` coordinates the database reference and the uploaded file. `AvatarStorageService` handles file validation, resizing, storage and retrieval. The transaction completion callback removes the previous avatar after a successful update or removes the newly uploaded file after a rollback.

#### Authentication Entity Relationships

```mermaid
classDiagram
    class User {
        UUID id
        String email
        String passwordHash
        SystemRole systemRole
    }
    class UserProfile {
        UUID userId
        String firstName
        String lastName
        String avatarPath
    }
    class AuthToken {
        UUID id
        AuthTokenPurpose purpose
        String tokenDigest
        Instant expiresAt
    }
    class RefreshSession {
        UUID id
        String tokenHash
        Instant expiresAt
        Instant revokedAt
    }

    UserProfile "0..1" --> "1" User : user
    AuthToken "0..*" --> "1" User : user
    RefreshSession "0..*" --> "1" User : user
```

`UserProfile` shares the identifier of `User` through `@MapsId`. `AuthToken` and `RefreshSession` refer to their owning user through lazy many-to-one relationships.

---

### Team

#### Teams and Membership

```mermaid
classDiagram
    direction TB
    class TeamController
    class TeamMemberController
    class TeamService {
        +createTeam()
        +updateTeam()
        +deleteTeam()
    }
    class TeamApi {
        <<interface>>
        +findTeamById()
        +isMember()
        +findMemberRole()
        +lockTeamForUpdate()
    }
    class TeamMemberService {
        +getMembers()
        +updateMemberRole()
        +removeMember()
        +leaveTeam()
    }
    class TeamAccessService {
        +getTeamForUpdate()
        +requireMember()
        +requireOwner()
    }
    class TeamRepository {
        <<interface>>
    }
    class TeamMemberRepository {
        <<interface>>
    }
    class AuthApi {
        <<interface>>
    }
    class ApplicationEventPublisher {
        <<interface>>
    }

    TeamController --> TeamService
    TeamMemberController --> TeamMemberService
    TeamService ..|> TeamApi
    TeamService --> TeamMemberService
    TeamService --> TeamAccessService
    TeamService --> TeamRepository
    TeamService --> TeamMemberRepository
    TeamService --> ApplicationEventPublisher
    TeamMemberService --> TeamMemberRepository
    TeamMemberService --> TeamAccessService
    TeamMemberService --> AuthApi
    TeamMemberService --> ApplicationEventPublisher
    TeamAccessService --> TeamRepository
    TeamAccessService --> TeamMemberRepository
```

| Class | Responsibility |
| --- | --- |
| `TeamService` | Creates teams with an owner membership, coordinates team CRUD and implements `TeamApi`. |
| `TeamMemberService` | Manages membership, roles, member profiles and departure. |
| `TeamAccessService` | Enforces membership and ownership requirements and obtains team row locks. |
| `TeamRepository` | Stores teams and provides the team locking query. |
| `TeamMemberRepository` | Stores memberships and retrieves teams or members by identifier. |

The Team module uses `AuthApi` to resolve account information and profile pictures. Owner-only operations and membership checks are centralized in `TeamAccessService`.

#### Invitation Management

```mermaid
classDiagram
    direction TB
    class TeamInvitationController
    class TeamInvitationService {
        +createInvitation()
        +resolveInvitation()
        +acceptInvitation()
        +rejectInvitation()
        +cancelInvitation()
    }
    class TeamAccessService
    class TeamMemberService
    class TeamInvitationRepository {
        <<interface>>
    }
    class TeamMemberRepository {
        <<interface>>
    }
    class AuthApi {
        <<interface>>
    }
    class ApplicationEventPublisher {
        <<interface>>
    }
    class TeamInvitation

    TeamInvitationController --> TeamInvitationService
    TeamInvitationService --> TeamAccessService
    TeamInvitationService --> TeamMemberService
    TeamInvitationService --> TeamInvitationRepository
    TeamInvitationService --> TeamMemberRepository
    TeamInvitationService --> AuthApi
    TeamInvitationService --> ApplicationEventPublisher
    TeamInvitationRepository ..> TeamInvitation : persists
```

`TeamInvitationService` checks the inviter's permission, validates the registered recipient through `AuthApi`, generates an invitation token and stores its hash. Email delivery is scheduled after the invitation transaction commits. Accepting an invitation verifies recipient ownership and pending status, creates a membership through `TeamMemberService`, and updates the invitation state in the same transaction.

#### Team Entity Relationships

```mermaid
classDiagram
    class Team {
        UUID id
        String name
        String description
    }
    class TeamMember {
        TeamMemberId id
        TeamRole role
        Instant joinedAt
    }
    class TeamMemberId {
        UUID teamId
        UUID userId
    }
    class TeamInvitation {
        UUID id
        UUID invitedByUserId
        String invitedEmail
        InvitationStatus status
    }

    TeamMember "0..*" --> "1" Team : team
    TeamInvitation "0..*" --> "1" Team : team
    TeamMember *-- TeamMemberId : embedded identifier
```

`TeamMemberId` represents the composite team and user identifier. `TeamMember` and `TeamInvitation` hold a JPA reference to their team. User references are UUID values validated through the public Auth contract and the database foreign keys.

---

### Task

#### Task Management, Queries and Kanban

```mermaid
classDiagram
    direction TB
    class TaskController
    class PersonalTaskController
    class KanbanController
    class TaskService {
        +createTask()
        +updateTask()
        +assignTask()
        +updateTaskStatus()
        +approveTask()
        +deleteTask()
    }
    class TaskQueryService {
        +getTask()
        +getTeamTasks()
        +getTeamStatistics()
        +getPersonalTasks()
    }
    class TaskApi {
        <<interface>>
        +findTaskById()
        +findAssignedTasksDueBetween()
        +findOverdueAssignedTasks()
    }
    class KanbanService {
        +getStatuses()
        +configureStatuses()
    }
    class TaskAccessService {
        +requireMember()
        +requireTaskManager()
        +requireOwner()
        +requireTeamAssignee()
    }
    class TaskRepository {
        <<interface>>
        +summarizeTeam()
        +countByTeamIdAndDueAtBeforeAndStatusNot()
    }
    class TeamTaskStatistics {
        long total
        long completed
        long overdue
        List~StatusCount~ counts
    }
    class StatusCount {
        UUID assigneeUserId
        TaskStatus status
        long count
    }
    class TeamTaskStatusRepository {
        <<interface>>
    }
    class TaskSpecifications {
        +filter()
    }
    class AuthApi {
        <<interface>>
    }
    class TeamApi {
        <<interface>>
    }
    class ApplicationEventPublisher {
        <<interface>>
    }

    TaskController --> TaskService
    TaskController --> TaskQueryService
    PersonalTaskController --> TaskQueryService
    KanbanController --> KanbanService
    TaskService --> TaskRepository
    TaskService --> TaskAccessService
    TaskService --> KanbanService
    TaskService --> TaskQueryService : response mapping
    TaskService --> ApplicationEventPublisher
    TaskQueryService ..|> TaskApi
    TaskQueryService --> TaskRepository
    TaskQueryService ..> TeamTaskStatistics : returns
    TeamTaskStatistics "1" *-- "0..*" StatusCount
    TaskQueryService --> TaskAccessService
    TaskQueryService --> TeamApi
    TaskQueryService --> AuthApi
    TaskQueryService ..> TaskSpecifications : query predicates
    KanbanService --> TeamTaskStatusRepository
    KanbanService --> TaskRepository
    KanbanService --> TaskAccessService
    TaskAccessService --> TeamApi
```

| Class | Responsibility |
| --- | --- |
| `TaskService` | Implements task mutations, assignment, deadline changes, status transitions and approval. |
| `TaskQueryService` | Retrieves, filters, sorts, paginates and maps tasks; aggregates team statistics. Implements the public task queries. |
| `TaskSpecifications` | Builds JPA criteria predicates and ordering from `TaskFilterRequest`. |
| `KanbanService` | Manages enabled statuses and validates Kanban configuration. |
| `TaskAccessService` | Checks team membership and role requirements through `TeamApi`. |
| `TaskRepository` | Stores tasks, supports specifications, deadline queries and grouped counts. |
| `TeamTaskStatusRepository` | Stores the enabled status set of each team. |

Task status changes use the same authorization and transition logic for both status updates and explicit approvals. When the approval column is enabled, a task must move from `IN_REVIEW` to `APPROVED` with OWNER or MANAGER approval before it can move to `DONE`.

The team statistics endpoint delegates to `TaskQueryService.getTeamStatistics()`, which checks membership through `TaskAccessService`. `TaskRepository.summarizeTeam()` groups tasks by assignee and status; a separate count query identifies overdue non-DONE tasks. The `TeamTaskStatistics` response contains totals and grouped counts, which the React `TeamStatistics` component combines with team members and enabled Kanban statuses. No additional persistence entity is required.

#### Task Lifecycle and Entity Classes

```mermaid
classDiagram
    direction TB
    class TaskLifecycleListener {
        +onTeamCreated()
        +onTeamMemberRemoved()
    }
    class TeamCreatedEvent
    class TeamMemberRemovedEvent
    class KanbanService
    class TaskService
    class Task {
        UUID id
        UUID teamId
        UUID createdByUserId
        UUID assigneeUserId
        TaskStatus status
        TaskPriority priority
        Instant dueAt
    }
    class TeamTaskStatus
    class TeamTaskStatusId {
        UUID teamId
        TaskStatus status
    }
    class TaskRepository {
        <<interface>>
    }
    class TeamTaskStatusRepository {
        <<interface>>
    }

    TaskLifecycleListener ..> TeamCreatedEvent : handles
    TaskLifecycleListener ..> TeamMemberRemovedEvent : handles
    TaskLifecycleListener --> KanbanService
    TaskLifecycleListener --> TaskService
    KanbanService --> TeamTaskStatusRepository
    TaskService --> TaskRepository
    TeamTaskStatusRepository ..> TeamTaskStatus : persists
    TaskRepository ..> Task : persists
    TeamTaskStatus *-- TeamTaskStatusId : embedded identifier
```

`TaskLifecycleListener` subscribes to team creation and member departure events. The first event initializes the default Kanban statuses. The second clears assignments belonging to the departing member before the surrounding transaction commits. Both listeners require the existing transaction through `Propagation.MANDATORY`.

`Task` stores team, creator and assignee identifiers as UUID fields. The composite database foreign keys enforce the relationship between task assignments, team membership and enabled statuses.

---

### Chat

#### Message Management and Real-Time Publication

```mermaid
classDiagram
    direction TB
    class ChatController
    class ChatWebSocketController
    class ChatMessageService {
        +getHistory()
        +sendMessage()
        +editMessage()
        +deleteMessage()
    }
    class ChatMessageRepository {
        <<interface>>
    }
    class ChatMessage {
        UUID id
        UUID teamId
        UUID senderUserId
        String content
        Instant createdAt
        Instant editedAt
        Instant deletedAt
    }
    class ChatMessagePublisher {
        +publishAfterCommit()
    }
    class ChatMessageEvent {
        ChatMessageEventType type
        ChatMessageResponse message
    }
    class SimpMessagingTemplate
    class AuthApi {
        <<interface>>
    }
    class TeamApi {
        <<interface>>
    }
    class AccessTokenApi {
        <<interface>>
    }

    ChatController --> ChatMessageService
    ChatWebSocketController --> ChatMessageService
    ChatWebSocketController --> AccessTokenApi
    ChatMessageService --> ChatMessageRepository
    ChatMessageService --> TeamApi
    ChatMessageService --> AuthApi
    ChatMessageService --> ChatMessagePublisher
    ChatMessageRepository ..> ChatMessage : persists
    ChatMessagePublisher --> SimpMessagingTemplate
    ChatMessagePublisher ..> ChatMessageEvent : broadcasts
```

| Class | Responsibility |
| --- | --- |
| `ChatController` | Exposes message history and REST message management. |
| `ChatWebSocketController` | Receives validated STOMP send requests and returns private request errors. |
| `ChatMessageService` | Enforces team membership and message ownership, saves history and maps sender details. |
| `ChatMessageRepository` | Retrieves messages and supports cursor pagination. |
| `ChatMessagePublisher` | Broadcasts committed message creation, edit and deletion events. |

Both message entry points use `ChatMessageService`. Writes lock the team, validate membership and update the database. The publisher schedules real-time delivery after the transaction commits. Deleted messages retain their identifier and sender information with a cleared content field and a deletion timestamp.

#### WebSocket Authentication and Authorization

```mermaid
classDiagram
    direction TB
    class WebSocketMessageBrokerConfigurer {
        <<interface>>
    }
    class ChatWebSocketConfig
    class ChannelInterceptor {
        <<interface>>
    }
    class ChatInboundInterceptor {
        +preSend()
    }
    class ChatOutboundInterceptor {
        +preSend()
    }
    class ChatSocketSessions {
        +register()
        +find()
        +onDisconnect()
    }
    class ChatSocketPrincipal
    class ChatDestinations
    class InvitationSocketListener {
        +onInvitationChanged()
    }
    class TeamInvitationChangedEvent {
        UUID recipientId
        UUID inviterId
    }
    class SimpMessagingTemplate
    class AccessTokenIdentity
    class AccessTokenApi {
        <<interface>>
    }
    class TeamApi {
        <<interface>>
    }

    ChatWebSocketConfig ..|> WebSocketMessageBrokerConfigurer
    ChatWebSocketConfig --> ChatInboundInterceptor
    ChatWebSocketConfig --> ChatOutboundInterceptor
    ChatInboundInterceptor ..|> ChannelInterceptor
    ChatOutboundInterceptor ..|> ChannelInterceptor
    ChatInboundInterceptor --> AccessTokenApi
    ChatOutboundInterceptor --> AccessTokenApi
    ChatInboundInterceptor --> TeamApi
    ChatOutboundInterceptor --> TeamApi
    ChatInboundInterceptor --> ChatSocketSessions
    ChatOutboundInterceptor --> ChatSocketSessions
    ChatInboundInterceptor ..> ChatSocketPrincipal : sets principal
    ChatInboundInterceptor ..> ChatDestinations : validates route
    ChatOutboundInterceptor ..> ChatDestinations : validates route
    ChatSocketPrincipal --> AccessTokenIdentity : identity
    ChatSocketSessions --> AccessTokenIdentity : stores
    InvitationSocketListener ..> TeamInvitationChangedEvent : handles
    InvitationSocketListener --> SimpMessagingTemplate
    InvitationSocketListener ..> ChatDestinations
```

`ChatInboundInterceptor` validates the access token during STOMP CONNECT and checks the requested destination and team membership for subsequent sends and subscriptions. `ChatOutboundInterceptor` revalidates the session and membership before delivering each message. `ChatSocketSessions` associates WebSocket session IDs with authenticated identities and removes them on disconnect.

This allows an existing connection to lose chat access when its authenticated session expires or the user leaves the team. Private invitation subscriptions require an active session rather than team membership, because a recipient may not yet be a member. The outbound interceptor validates the resolved invitation queue against the receiving session ID.

`TeamInvitationService` publishes `TeamInvitationChangedEvent` on creation, acceptance, rejection and cancellation. `InvitationSocketListener` handles it after commit using `@TransactionalEventListener` and sends a minimal `INVITATIONS_CHANGED` signal to the recipient and inviter through `/user/queue/invitations`. The frontend refetches REST data through `useInvitationUpdates`; tokens and invitation details are not broadcast. REST remains authoritative if WebSocket delivery fails.

---

### Notification

```mermaid
classDiagram
    direction TB
    class NotificationEventListener
    class NotificationScheduler
    class TaskReminderService
    class TaskNotificationDeliveryService
    class EmailNotificationService
    class EmailNotificationRepository {
        <<interface>>
    }
    class EmailNotification
    class TaskApi {
        <<interface>>
    }
    class AuthApi {
        <<interface>>
    }
    class TeamApi {
        <<interface>>
    }
    class NotificationPreferencesController
    class NotificationApi {
        <<interface>>
        +sendVerificationEmail()
        +sendPasswordResetEmail()
        +sendTeamInvitationEmail()
        +sendTaskAssignmentEmail()
        +sendTaskDeadlineChangedEmail()
        +sendUpcomingDeadlineEmail()
        +sendOverdueTaskEmail()
    }
    class NotificationPreferencesApi {
        <<interface>>
        +initializePreferences()
        +getPreferences()
        +updatePreferences()
    }
    class EmailService
    class NotificationPreferencesService
    class JavaMailSender {
        <<interface>>
    }
    class NotificationPreferencesRepository {
        <<interface>>
    }
    class NotificationPreferences

    NotificationEventListener --> NotificationApi
    NotificationEventListener --> NotificationPreferencesApi
    NotificationEventListener --> EmailNotificationService
    NotificationScheduler --> EmailNotificationService
    NotificationScheduler --> TaskNotificationDeliveryService
    NotificationScheduler --> TaskReminderService
    TaskReminderService --> TaskApi
    TaskReminderService --> EmailNotificationService
    TaskNotificationDeliveryService --> TaskApi
    TaskNotificationDeliveryService --> AuthApi
    TaskNotificationDeliveryService --> TeamApi
    TaskNotificationDeliveryService --> NotificationApi
    TaskNotificationDeliveryService --> EmailNotificationService
    TaskNotificationDeliveryService --> EmailNotificationRepository
    EmailNotificationService --> EmailNotificationRepository
    EmailNotificationService --> NotificationPreferencesApi
    EmailNotificationRepository ..> EmailNotification : persists
    NotificationPreferencesController --> NotificationPreferencesApi
    EmailService ..|> NotificationApi
    EmailService --> JavaMailSender
    NotificationPreferencesService ..|> NotificationPreferencesApi
    NotificationPreferencesService --> NotificationPreferencesRepository
    NotificationPreferencesRepository ..> NotificationPreferences : persists
```

`EmailService` implements the notification contract and uses `JavaMailSender` to deliver HTML messages for verification, password recovery, invitations, task assignments, deadline changes and reminders. `NotificationEventListener` receives Auth, Team and Task events and delegates email delivery or queue creation.

`NotificationPreferencesService` implements the preferences contract, initializes preferences for new users and updates the stored settings independently of email delivery.

`EmailNotificationService` persists notification records and enqueues task emails in the originating transaction. `TaskReminderService` finds deadlines through `TaskApi` and enqueues one reminder per recipient, task, deadline and reminder type. `NotificationScheduler` periodically processes the queue. `TaskNotificationDeliveryService` checks the current recipient, membership, task state and preferences before sending, records the outcome and retries temporary email delivery failures up to the configured attempt limit.

---

### Admin

```mermaid
classDiagram
    direction TB
    class AdminUserController
    class AdminMetricsController
    class AdminMetricsService
    class AuthAdminApi {
        <<interface>>
        +findUsers()
        +getUser()
        +updateRole()
        +updateActivity()
        +getMetrics()
    }
    class AuthAdminService
    class UserRepository {
        <<interface>>
    }
    class UserProfileRepository {
        <<interface>>
    }
    class RefreshSessionRepository {
        <<interface>>
    }
    class RefreshSessionService
    class UserSpecifications
    class TeamMetricsApi {
        <<interface>>
    }
    class TaskMetricsApi {
        <<interface>>
    }
    class ChatMetricsApi {
        <<interface>>
    }
    class NotificationMetricsApi {
        <<interface>>
    }

    AdminUserController --> AuthAdminApi
    AdminMetricsController --> AdminMetricsService
    AdminMetricsService --> AuthAdminApi
    AdminMetricsService --> TeamMetricsApi
    AdminMetricsService --> TaskMetricsApi
    AdminMetricsService --> ChatMetricsApi
    AdminMetricsService --> NotificationMetricsApi
    AuthAdminService ..|> AuthAdminApi
    AuthAdminService --> UserRepository
    AuthAdminService --> UserProfileRepository
    AuthAdminService --> RefreshSessionRepository
    AuthAdminService --> RefreshSessionService
    AuthAdminService --> UserSpecifications
```

`AdminUserController` exposes paginated account searches, user details, role changes and activity changes through `AuthAdminApi`. `AuthAdminService` owns the account changes, rechecks administrator authority after locking both accounts, and revokes existing sessions when a role or activity changes. `UserSpecifications` composes filtering predicates for the user repository. `AdminMetricsService` combines aggregate data through the other modules' public metrics interfaces and obtains JVM uptime and heap information from the Java management API.

---

### Exception Handling

```mermaid
classDiagram
    direction TB
    class RuntimeException
    class ApiException {
        <<abstract>>
        HttpStatus status
        +getStatus()
    }
    class ResourceNotFoundException
    class AccessDeniedException
    class InvalidRequestException
    class TaskApprovalRequiredException
    class ResponseEntityExceptionHandler
    class GlobalExceptionHandler {
        +handleApiException()
        +handleGeneric()
    }
    class GeneralErrorResponse
    class ValidationErrorResponse

    ApiException --|> RuntimeException
    ResourceNotFoundException --|> ApiException
    AccessDeniedException --|> ApiException
    InvalidRequestException --|> ApiException
    TaskApprovalRequiredException --|> ApiException
    GlobalExceptionHandler --|> ResponseEntityExceptionHandler
    GlobalExceptionHandler ..> ApiException : handles
    GlobalExceptionHandler ..> GeneralErrorResponse : returns
    GlobalExceptionHandler ..> ValidationErrorResponse : returns
```

The abstract `ApiException` carries the HTTP status used by its concrete subclasses. `GlobalExceptionHandler` maps business exceptions, validation failures and unexpected errors to consistent response models across REST controllers. The WebSocket controller provides its own `ChatErrorResponse` for chat request errors.

---

## Module Communication

The implemented modules communicate through public Java interfaces and Spring application events. The following diagram shows the direction of their Java dependencies.

```mermaid
flowchart TD
    Notification[Notification] -->|auth API and events| Auth[Auth & Profile]
    Team[Team] -->|auth API| Auth
    Notification -->|team API and events| Team
    Notification -->|task API and events| Task[Task]
    Task -->|auth API| Auth
    Task -->|team API and team events| Team
    Chat[Chat] -->|auth and access token APIs| Auth
    Chat -->|team API and events| Team
    Admin[Admin] -->|account management and metrics API| Auth
    Admin -->|metrics API| Team
    Admin -->|metrics API| Task
    Admin -->|metrics API| Chat
    Admin -->|metrics API| Notification
```

### Public Interfaces

| Interface | Implementation | Current use |
| --- | --- | --- |
| `AuthApi` | `ProfileService` | Account lookup, user summaries and avatar access for other modules. |
| `AccessTokenApi` | `AccessTokenService` | Authentication and active-session verification in HTTP and STOMP. |
| `TeamApi` | `TeamService` | Membership, team roles, team summaries and team locking for Task and Chat. |
| `TaskApi` | `TaskQueryService` | Public task lookup and deadline queries. |
| `NotificationApi` | `EmailService` | Email verification, password recovery, team invitations, task assignments, deadline changes and reminders. |
| `NotificationPreferencesApi` | `NotificationPreferencesService` | Initialization, retrieval and update of email preferences. |
| `AuthAdminApi` | `AuthAdminService` | Administrative account queries, role and activity updates, and authentication metrics. |
| `TeamMetricsApi` | `TeamService` | Team and membership counts. |
| `TaskMetricsApi` | `TaskQueryService` | Total, open, completed and overdue task counts. |
| `ChatMetricsApi` | `ChatMessageService` | Visible chat message counts and recent activity. |
| `NotificationMetricsApi` | `EmailNotificationService` | Notification counts by delivery state. |

Public interfaces expose DTOs or identifiers across module boundaries. `ModularityTests` verify the Spring Modulith module dependencies and the named API and event interfaces.

### Application Events

| Event | Publisher | Implemented behavior |
| --- | --- | --- |
| `UserRegisteredEvent` | `AuthService` | `NotificationEventListener` initializes notification preferences. |
| `VerificationEmailRequestedEvent` | `AuthService` | Sends the verification email and records the outcome after account commit. |
| `PasswordResetEmailRequestedEvent` | `AuthService` | Sends the password recovery email after commit and records the outcome. |
| `TeamInvitationChangedEvent` | `TeamInvitationService` | `InvitationSocketListener` sends a private refresh signal after commit to the recipient and inviter. |
| `TeamInvitationEmailRequestedEvent` | `TeamInvitationService` | Sends the invitation email after commit and records the outcome. |
| `TeamCreatedEvent` | `TeamService` | `TaskLifecycleListener` initializes default Kanban statuses. |
| `TeamMemberRemovedEvent` | `TeamMemberService` | `TaskLifecycleListener` clears tasks assigned to the departed member. |
| `TaskAssignmentChangedEvent` | `TaskService` | Enqueues an assignment email for the new assignee when enabled. |
| `TaskDeadlineChangedEvent` | `TaskService` | Enqueues a deadline change email for the assignee when enabled. |
| `TaskStatusChangedEvent` | `TaskService` | Publishes the previous and current task status. |
| `TaskDeletedEvent` | `TaskService` | Publishes the deleted task and team identifiers. |

Team lifecycle events have synchronous handlers in the Task module. Notification listeners enqueue task emails within the same transaction as the task change. Events containing verification codes or invitation tokens are dispatched synchronously after commit, and their sensitive payloads are not included in the persistent delivery queue.

### Registration Flow

```mermaid
sequenceDiagram
    participant C as AuthController
    participant A as AuthService
    participant U as UserRepository
    participant P as UserProfileRepository
    participant N as NotificationEventListener
    participant T as AuthTokenService
    participant E as NotificationApi

    C->>A: registerUser(request)
    A->>U: Save account with password hash
    A->>P: Save profile
    A->>N: UserRegisteredEvent
    Note over N: Initialize preferences
    A->>T: createCode(user, EMAIL_VERIFICATION)
    T-->>A: IssuedCode
    Note over A: Commit account transaction
    A->>N: VerificationEmailRequestedEvent
    N->>E: sendVerificationEmail(...)
    A-->>C: Registration completed
```

The account-related records and verification code are committed together. Email delivery runs through a transaction synchronization callback after commit.

### Team Creation and Task Initialization

```mermaid
sequenceDiagram
    participant C as TeamController
    participant T as TeamService
    participant R as TeamRepository
    participant M as TeamMemberService
    participant E as ApplicationEventPublisher
    participant L as TaskLifecycleListener
    participant K as KanbanService
    participant S as TeamTaskStatusRepository

    C->>T: createTeam(...)
    T->>R: Save team
    T->>M: addMember(team, userId, OWNER)
    T->>E: publishEvent(TeamCreatedEvent)
    E->>L: onTeamCreated(event)
    L->>K: initializeStatuses(teamId)
    K->>S: Save TODO, IN_PROGRESS and DONE
    Note over T,K: Shared transaction commits
    T-->>C: TeamResponse
```

Team creation includes the owner and default task statuses in one transaction. A similar event flow handles membership removal and the clearing of assignee references before the deferred task constraints are checked.

### Real-Time Message Flow

```mermaid
sequenceDiagram
    participant Client as Team member
    participant I as ChatInboundInterceptor
    participant W as ChatWebSocketController
    participant S as ChatMessageService
    participant T as TeamApi
    participant R as ChatMessageRepository
    participant P as ChatMessagePublisher
    participant B as SimpMessagingTemplate
    participant O as ChatOutboundInterceptor
    participant Recipients as Subscribers

    Client->>I: STOMP SEND
    I->>I: Validate active session and destination
    I->>W: Spring dispatches authorized request
    W->>S: sendMessage(...)
    S->>T: Lock team and validate membership
    S->>R: Save and flush ChatMessage
    S->>P: publishAfterCommit(CREATED, message)
    Note over S,P: Transaction commits
    P->>B: convertAndSend(team topic, event)
    B->>O: Broker routes committed event
    O->>O: Validate recipient session and membership
    O-->>Recipients: CREATED message event
```

Edits and deletions follow the same publication mechanism. The REST controller also calls the shared message service, allowing REST changes to reach WebSocket subscribers.

---

## SOLID Principles

The following examples identify SOLID principles supported by concrete design decisions in the implemented classes.

| Principle | Applied design | Result in TMS |
| --- | --- | --- |
| Single Responsibility (SRP) | `AuthTokenService`, `RefreshSessionService` and `AuthService` separate code verification, session management and authentication use cases. `AvatarStorageService` separates file operations from `AvatarService`. | Code verification, session persistence and avatar file handling are delegated to dedicated classes. |
| Open/Closed (OCP) | `TeamService` publishes `TeamCreatedEvent`; `TaskLifecycleListener` handles the event to initialize Kanban statuses. | Task initialization is implemented in an event listener. The team creation service depends on the event publisher and the team event record. |
| Interface Segregation (ISP) | `AuthApi` and `AccessTokenApi` separate profile lookups from authentication. `NotificationApi` and `NotificationPreferencesApi` separate email delivery from preference management. | Consumers depend on the operations relevant to their use cases. |
| Dependency Inversion (DIP) | `TaskAccessService` receives `TeamApi`; `ChatMessageService` receives `TeamApi` and `AuthApi`; `TaskNotificationDeliveryService` receives `TaskApi`, `TeamApi`, `AuthApi` and `NotificationApi`. | Business logic depends on public contracts, with Spring supplying the concrete implementations through constructor injection. |

The integration tests also exercise these boundaries with mock notification implementations, while `ModularityTests` verify the configured inter-module dependencies.

---

## Design Patterns

| Pattern | Classes involved | Application in TMS |
| --- | --- | --- |
| Repository | `UserRepository`, `TeamRepository`, `TaskRepository`, `ChatMessageRepository` | Uses Spring Data `JpaRepository` interfaces to encapsulate retrieval and persistence operations. |
| Data Transfer Object (DTO) | `RegisterRequest`, `UserSummary`, `TeamResponse`, `TaskSummary`, `ChatMessageResponse` | Transfers structured data across HTTP and module boundaries while keeping persistence entities internal. |
| Observer (event publisher/listener) | `ApplicationEventPublisher`, `TeamCreatedEvent`, `TeamMemberRemovedEvent`, `TaskLifecycleListener`, `NotificationEventListener`, `InvitationSocketListener` | Publishes Spring application events for team lifecycle changes, email notifications and private invitation refresh signals; the latter uses `@TransactionalEventListener` after commit. |
| Specification | `TaskSpecifications`, `TaskRepository` | Builds a `Specification<Task>` from the request filters and passes it to the repository through `JpaSpecificationExecutor`. |
| Chain of Responsibility | `SecurityFilterChain`, `JwtAuthenticationFilter`, `OncePerRequestFilter` | Uses the Spring Security filter chain. `JwtAuthenticationFilter` performs token authentication and delegates to `FilterChain.doFilter`. |
| Interceptor | `ChatInboundInterceptor`, `ChatOutboundInterceptor`, `ChatWebSocketConfig` | Implements Spring's `ChannelInterceptor` contract to check authentication and authorization before processing or delivering chat messages. |

Constructor dependency injection connects the participating classes. Transaction synchronization coordinates external side effects such as email delivery, chat broadcasts and avatar file cleanup with the success or failure of database transactions.
