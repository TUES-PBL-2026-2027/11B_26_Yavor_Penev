# TMS API Endpoints

[Swagger UI (Try it out)](http://127.0.0.1:7070/swagger-ui.html) · [OpenAPI JSON](http://127.0.0.1:7070/v3/api-docs)

This document describes the TMS backend API, organized by module. Each section provides an endpoint overview, access requirements, request parameters, and response examples.

**Quick links:** [Auth & Profile](#auth--profile) · [Team](#team) · [Task](#task) · [Chat](#chat) · [Notification](#notification) · [Admin](#admin)

---

## General Conventions

| Setting | Value |
| --- | --- |
| Local backend | `http://127.0.0.1:7070` (default Compose port) |
| API base path | `/api/v1` |
| API format | REST, JSON |
| Real-time communication | WebSocket with STOMP |
| API version | `1.0.0` |

The full URLs below use the default local backend address. When accessing the application through Nginx, use the same API paths on the client origin (default `http://localhost:8080`). The host ports are configurable in `.env`.

### Roles

| Scope | Role | Permissions |
| --- | --- | --- |
| System | `USER` | Authenticated application and team features according to membership. |
| System | `ADMIN` | Manages system user roles, account activity and application metrics. Team features follow membership permissions. |
| Team | `OWNER` | Manages the team, invitations, membership, Kanban configuration and tasks. |
| Team | `MANAGER` | Manages and approves tasks, views team data, and can leave the team. |
| Team | `MEMBER` | Views team data, updates assigned task statuses according to the approval rules, and can leave the team. |

All team roles can send and read chat messages and edit or delete their own messages.

### Authentication

- Protected REST endpoints require `Authorization: Bearer <accessToken>`.
- Login and refresh return an access token and an HttpOnly `refresh_token` cookie with path `/api/v1/auth` and `SameSite=Strict`. The Secure flag is configured via `REFRESH_COOKIE_SECURE`.
- Access tokens have a configured lifetime of 15 minutes, limited by session expiry. Refresh sessions last 30 days.
- Call `GET /api/v1/auth/csrf` before login, refresh or logout. Send the returned `token` in the `X-XSRF-TOKEN` header. The browser automatically stores and sends the `XSRF-TOKEN` cookie.
- A role of **None** in the endpoint details means that the endpoint has no specific role requirement.
- Swagger UI supports request execution through **Try it out**. Use **Authorize** with an access token for protected endpoints and obtain the CSRF token before calling login, refresh or logout.

### Error Responses

The following status codes are used by the application; the exact response depends on the endpoint and failure.

| Status | Typical cause |
| --- | --- |
| 400 Bad Request | Invalid input, verification code or request. |
| 401 Unauthorized | Invalid credentials, token or session. |
| 403 Forbidden | Insufficient permissions, unverified email or CSRF failure. |
| 404 Not Found | Requested resource does not exist. |
| 409 Conflict | Duplicate resource, invalid invitation state or task transition conflict. |
| 410 Gone | Expired invitation. |
| 413 Content Too Large | File exceeds the configured limit. |
| 415 Unsupported Media Type | Unsupported avatar format. |
| 429 Too Many Requests | Login lock or verification attempt/cooldown limit. |
| 500 Internal Server Error | Unexpected error or media storage failure. |
| 503 Service Unavailable | Email delivery failure where reported by the API. |

| Field | Type | Description |
| --- | --- | --- |
| `status` | integer | HTTP status value. |
| `error` | string | HTTP reason phrase. |
| `message` | string | Error message. |
| `timestamp` | ISO 8601 date-time | Error timestamp. |
| `path` | string | Request path. |
| `fieldErrors` | object | Additional field-to-message map for validation errors. |

**Example response**

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "fieldErrors": {
    "firstName": "must not be blank"
  },
  "timestamp": "2026-12-25T10:00:00Z",
  "path": "/api/v1/auth/register"
}
```

---

## Auth & Profile

Manages registration, account sessions, password recovery, personal profiles and notification preferences.

**Base URLs** `/api/v1/auth`, `/api/v1/profile`

### Endpoints Overview

| Method | Full Endpoint URL | Description | Success Status |
| --- | --- | --- | --- |
| POST | `http://127.0.0.1:7070/api/v1/auth/register` | Registers a new user and sends an email verification code. | 201 Created |
| POST | `http://127.0.0.1:7070/api/v1/auth/verify-email` | Verifies an email address. | 204 No Content |
| POST | `http://127.0.0.1:7070/api/v1/auth/resend-code` | Requests a replacement verification code. | 204 No Content |
| GET | `http://127.0.0.1:7070/api/v1/auth/csrf` | Issues the CSRF cookie and returns its request header token. | 200 OK |
| POST | `http://127.0.0.1:7070/api/v1/auth/login` | Signs in and issues an access token and refresh cookie. | 200 OK |
| POST | `http://127.0.0.1:7070/api/v1/auth/refresh` | Rotates the refresh cookie and issues a new access token. | 200 OK |
| POST | `http://127.0.0.1:7070/api/v1/auth/logout` | Revokes the current refresh session when present and clears the refresh cookie. | 204 No Content |
| POST | `http://127.0.0.1:7070/api/v1/auth/forgot-password` | Requests a password reset code by email. | 204 No Content |
| POST | `http://127.0.0.1:7070/api/v1/auth/reset-password` | Resets the password and revokes existing sessions. | 204 No Content |
| GET | `http://127.0.0.1:7070/api/v1/profile` | Returns the current user's profile. | 200 OK |
| PATCH | `http://127.0.0.1:7070/api/v1/profile` | Updates the current user's name fields. | 200 OK |
| GET | `http://127.0.0.1:7070/api/v1/profile/avatar` | Returns the current user's custom or default avatar. | 200 OK |
| PUT | `http://127.0.0.1:7070/api/v1/profile/avatar` | Uploads or replaces the current user's avatar. | 204 No Content |
| DELETE | `http://127.0.0.1:7070/api/v1/profile/avatar` | Removes the custom avatar. | 204 No Content |
| GET | `http://127.0.0.1:7070/api/v1/profile/notification-preferences` | Returns the current user's email notification preferences. | 200 OK |
| PATCH | `http://127.0.0.1:7070/api/v1/profile/notification-preferences` | Updates one or both email notification preferences. | 200 OK |

### Endpoint Details

| Method | Full Endpoint URL | JWT Required? | Required Role | Paginated? |
| --- | --- | --- | --- | --- |
| POST | `http://127.0.0.1:7070/api/v1/auth/register` | No | None | No |
| POST | `http://127.0.0.1:7070/api/v1/auth/verify-email` | No | None | No |
| POST | `http://127.0.0.1:7070/api/v1/auth/resend-code` | No | None | No |
| GET | `http://127.0.0.1:7070/api/v1/auth/csrf` | No | None | No |
| POST | `http://127.0.0.1:7070/api/v1/auth/login` | No | None | No |
| POST | `http://127.0.0.1:7070/api/v1/auth/refresh` | No | None | No |
| POST | `http://127.0.0.1:7070/api/v1/auth/logout` | No | None | No |
| POST | `http://127.0.0.1:7070/api/v1/auth/forgot-password` | No | None | No |
| POST | `http://127.0.0.1:7070/api/v1/auth/reset-password` | No | None | No |
| GET | `http://127.0.0.1:7070/api/v1/profile` | Yes | None | No |
| PATCH | `http://127.0.0.1:7070/api/v1/profile` | Yes | None | No |
| GET | `http://127.0.0.1:7070/api/v1/profile/avatar` | Yes | None | No |
| PUT | `http://127.0.0.1:7070/api/v1/profile/avatar` | Yes | None | No |
| DELETE | `http://127.0.0.1:7070/api/v1/profile/avatar` | Yes | None | No |
| GET | `http://127.0.0.1:7070/api/v1/profile/notification-preferences` | Yes | None | No |
| PATCH | `http://127.0.0.1:7070/api/v1/profile/notification-preferences` | Yes | None | No |

### Parameters and Examples

#### POST `http://127.0.0.1:7070/api/v1/auth/register`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `firstName` | Body | string | Yes | First name, maximum 100 characters. |
| `lastName` | Body | string | Yes | Last name, maximum 100 characters. |
| `email` | Body | string | Yes | Email address, maximum 254 characters. |
| `password` | Body | string | Yes | 8–72 characters, maximum 72 UTF-8 bytes. |

**Request format**

```json
{
  "firstName": "Alex",
  "lastName": "Morgan",
  "email": "alex@example.com",
  "password": "ExamplePass123"
}
```

**Response format**

Empty

#### POST `http://127.0.0.1:7070/api/v1/auth/verify-email`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `email` | Body | string | Yes | Email address, maximum 254 characters. |
| `code` | Body | string | Yes | Six-digit verification or password reset code. |

**Request format**

```json
{
  "email": "alex@example.com",
  "code": "123456"
}
```

**Response format**

Empty

#### POST `http://127.0.0.1:7070/api/v1/auth/resend-code`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `email` | Body | string | Yes | Email address, maximum 254 characters. |

**Request format**

```json
{
  "email": "alex@example.com"
}
```

**Response format**

Empty

#### GET `http://127.0.0.1:7070/api/v1/auth/csrf`

**Request format**

Empty

**Response format**

```json
{
  "headerName": "X-XSRF-TOKEN",
  "token": "<csrf token>"
}
```

The response also sets the `XSRF-TOKEN` cookie.

#### POST `http://127.0.0.1:7070/api/v1/auth/login`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `X-XSRF-TOKEN` | Header | string | Yes | Token returned by GET /api/v1/auth/csrf. |
| `Cookie (XSRF-TOKEN)` | Header | string | Yes | CSRF cookie from the same request session. |
| `email` | Body | string | Yes | Email address, maximum 254 characters. |
| `password` | Body | string | Yes | Account password, maximum 72 UTF-8 bytes. |

**Request format**

```json
{
  "email": "alex@example.com",
  "password": "ExamplePass123"
}
```

**Response format**

```json
{
  "accessToken": "<signed JWT access token>",
  "expiresIn": 900
}
```

The response sets the `refresh_token` cookie.

#### POST `http://127.0.0.1:7070/api/v1/auth/refresh`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `X-XSRF-TOKEN` | Header | string | Yes | Token returned by GET /api/v1/auth/csrf. |
| `Cookie (XSRF-TOKEN)` | Header | string | Yes | CSRF cookie from the same request session. |
| `Cookie (refresh_token)` | Header | string | Yes | HttpOnly session cookie issued by login or refresh. |

**Request format**

Empty

**Response format**

```json
{
  "accessToken": "<signed JWT access token>",
  "expiresIn": 900
}
```

The response sets the `refresh_token` cookie.

#### POST `http://127.0.0.1:7070/api/v1/auth/logout`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `X-XSRF-TOKEN` | Header | string | Yes | Token returned by GET /api/v1/auth/csrf. |
| `Cookie (XSRF-TOKEN)` | Header | string | Yes | CSRF cookie from the same request session. |
| `Cookie (refresh_token)` | Header | string | No | HttpOnly session cookie issued by login or refresh. |

**Request format**

Empty

**Response format**

Empty

The response clears the `refresh_token` cookie.

#### POST `http://127.0.0.1:7070/api/v1/auth/forgot-password`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `email` | Body | string | Yes | Email address, maximum 254 characters. |

**Request format**

```json
{
  "email": "alex@example.com"
}
```

**Response format**

Empty

#### POST `http://127.0.0.1:7070/api/v1/auth/reset-password`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `email` | Body | string | Yes | Email address, maximum 254 characters. |
| `code` | Body | string | Yes | Six-digit verification or password reset code. |
| `newPassword` | Body | string | Yes | 8–72 characters, maximum 72 UTF-8 bytes. |
| `confirmPassword` | Body | string | Yes | Must match the new password. |

**Request format**

```json
{
  "email": "alex@example.com",
  "code": "123456",
  "newPassword": "NewExamplePass123",
  "confirmPassword": "NewExamplePass123"
}
```

**Response format**

Empty

#### GET `http://127.0.0.1:7070/api/v1/profile`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |

**Request format**

Empty

**Response format**

```json
{
  "userId": "11111111-1111-4111-8111-111111111111",
  "email": "alex@example.com",
  "firstName": "Alex",
  "lastName": "Morgan",
  "systemRole": "USER",
  "emailVerified": true,
  "avatarUrl": "/api/v1/profile/avatar",
  "customAvatar": false,
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### PATCH `http://127.0.0.1:7070/api/v1/profile`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `firstName` | Body | string | No | Non-blank first name, maximum 100 characters. |
| `lastName` | Body | string | No | Non-blank last name, maximum 100 characters. |

At least one name field is required.

**Request format**

```json
{
  "lastName": "Rivera"
}
```

**Response format**

```json
{
  "userId": "11111111-1111-4111-8111-111111111111",
  "email": "alex@example.com",
  "firstName": "Alex",
  "lastName": "Rivera",
  "systemRole": "USER",
  "emailVerified": true,
  "avatarUrl": "/api/v1/profile/avatar",
  "customAvatar": false,
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### GET `http://127.0.0.1:7070/api/v1/profile/avatar`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |

**Request format**

Empty

**Response format**

Binary image (`image/png` for custom avatars or `image/svg+xml` for the default avatar).

#### PUT `http://127.0.0.1:7070/api/v1/profile/avatar`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `file` | Body | file | Yes | PNG or JPEG image; maximum size is configured by MAX_FILE_SIZE. |

**Request format**

`multipart/form-data` with a binary PNG or JPEG image in the `file` part. Images must be no larger than 4096 pixels per dimension.

**Response format**

Empty

#### DELETE `http://127.0.0.1:7070/api/v1/profile/avatar`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |

**Request format**

Empty

**Response format**

Empty

#### GET `http://127.0.0.1:7070/api/v1/profile/notification-preferences`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |

**Request format**

Empty

**Response format**

```json
{
  "taskAssignmentEnabled": true,
  "deadlineReminderEnabled": true
}
```

#### PATCH `http://127.0.0.1:7070/api/v1/profile/notification-preferences`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `taskAssignmentEnabled` | Body | boolean | No | Enable task assignment emails. |
| `deadlineReminderEnabled` | Body | boolean | No | Enable deadline reminder emails. |

At least one preference is required.

**Request format**

```json
{
  "deadlineReminderEnabled": false
}
```

**Response format**

```json
{
  "taskAssignmentEnabled": true,
  "deadlineReminderEnabled": false
}
```

---

## Team

Manages teams, membership, invitations and team roles.

**Base URLs** `/api/v1/teams`, `/api/v1/team-invitations`

### Endpoints Overview

| Method | Full Endpoint URL | Description | Success Status |
| --- | --- | --- | --- |
| POST | `http://127.0.0.1:7070/api/v1/teams` | Creates a team and assigns the caller as OWNER. | 201 Created |
| GET | `http://127.0.0.1:7070/api/v1/teams` | Lists teams the current user belongs to. | 200 OK |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}` | Returns a team and the caller's role. | 200 OK |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}` | Updates the team name or description. | 200 OK |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}` | Deletes a team. | 204 No Content |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members` | Lists members of the team. | 200 OK |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}/profile` | Returns the profile of a member of the same team. | 200 OK |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}/avatar` | Returns a team member's avatar. | 200 OK |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}/role` | Promotes or demotes a non-owner team member. | 200 OK |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}` | Removes a non-owner team member. | 204 No Content |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/leave` | Leaves a team as a non-owner member. | 204 No Content |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/invitations` | Invites an active, verified registered user by email. | 201 Created |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/invitations` | Lists invitations sent for the team. | 200 OK |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/invitations/{invitationId}` | Cancels a pending team invitation. | 204 No Content |
| GET | `http://127.0.0.1:7070/api/v1/team-invitations` | Lists invitations received by the current user. | 200 OK |
| POST | `http://127.0.0.1:7070/api/v1/team-invitations/resolve` | Resolves an invitation using the token from its email. | 200 OK |
| POST | `http://127.0.0.1:7070/api/v1/team-invitations/{invitationId}/accept` | Accepts a pending invitation and joins the team as MEMBER. | 200 OK |
| POST | `http://127.0.0.1:7070/api/v1/team-invitations/{invitationId}/reject` | Rejects a pending invitation. | 200 OK |

### Endpoint Details

| Method | Full Endpoint URL | JWT Required? | Required Role | Paginated? |
| --- | --- | --- | --- | --- |
| POST | `http://127.0.0.1:7070/api/v1/teams` | Yes | None | No |
| GET | `http://127.0.0.1:7070/api/v1/teams` | Yes | None | No |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}` | Yes | OWNER, MANAGER, MEMBER | No |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}` | Yes | OWNER | No |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}` | Yes | OWNER | No |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members` | Yes | OWNER, MANAGER, MEMBER | No |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}/profile` | Yes | OWNER, MANAGER, MEMBER | No |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}/avatar` | Yes | OWNER, MANAGER, MEMBER | No |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}/role` | Yes | OWNER | No |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}` | Yes | OWNER | No |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/leave` | Yes | MANAGER, MEMBER | No |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/invitations` | Yes | OWNER | No |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/invitations` | Yes | OWNER | No |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/invitations/{invitationId}` | Yes | OWNER | No |
| GET | `http://127.0.0.1:7070/api/v1/team-invitations` | Yes | None | No |
| POST | `http://127.0.0.1:7070/api/v1/team-invitations/resolve` | Yes | Invitation recipient | No |
| POST | `http://127.0.0.1:7070/api/v1/team-invitations/{invitationId}/accept` | Yes | Invitation recipient | No |
| POST | `http://127.0.0.1:7070/api/v1/team-invitations/{invitationId}/reject` | Yes | Invitation recipient | No |

### Parameters and Examples

#### POST `http://127.0.0.1:7070/api/v1/teams`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `name` | Body | string | Yes | Team name, maximum 100 characters. |
| `description` | Body | string | No | Team description. |

**Request format**

```json
{
  "name": "Engineering",
  "description": "Project delivery"
}
```

**Response format**

```json
{
  "teamId": "33333333-3333-4333-8333-333333333333",
  "name": "Engineering",
  "description": "Project delivery",
  "role": "OWNER",
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### GET `http://127.0.0.1:7070/api/v1/teams`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |

**Request format**

Empty

**Response format**

```json
[
  {
    "teamId": "33333333-3333-4333-8333-333333333333",
    "name": "Engineering",
    "description": "Project delivery",
    "role": "OWNER",
    "createdAt": "2026-12-25T10:00:00Z",
    "updatedAt": "2026-12-25T10:00:00Z"
  }
]
```

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |

**Request format**

Empty

**Response format**

```json
{
  "teamId": "33333333-3333-4333-8333-333333333333",
  "name": "Engineering",
  "description": "Project delivery",
  "role": "OWNER",
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### PATCH `http://127.0.0.1:7070/api/v1/teams/{teamId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `name` | Body | string | No | Non-blank team name, maximum 100 characters. |
| `description` | Body | string | No | Team description; blank clears it. |

At least one field is required.

**Request format**

```json
{
  "name": "Platform Engineering"
}
```

**Response format**

```json
{
  "teamId": "33333333-3333-4333-8333-333333333333",
  "name": "Platform Engineering",
  "description": "Project delivery",
  "role": "OWNER",
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### DELETE `http://127.0.0.1:7070/api/v1/teams/{teamId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |

**Request format**

Empty

**Response format**

Empty

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}/members`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |

**Request format**

Empty

**Response format**

```json
[
  {
    "userId": "22222222-2222-4222-8222-222222222222",
    "firstName": "Sam",
    "lastName": "Taylor",
    "email": "sam@example.com",
    "role": "MEMBER",
    "active": true,
    "avatarUrl": "/api/v1/teams/33333333-3333-4333-8333-333333333333/members/22222222-2222-4222-8222-222222222222/avatar",
    "customAvatar": false,
    "joinedAt": "2026-12-25T10:00:00Z"
  }
]
```

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}/profile`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `targetUserId` | Path | UUID | Yes | Target team member identifier. |

**Request format**

Empty

**Response format**

```json
{
  "userId": "22222222-2222-4222-8222-222222222222",
  "firstName": "Sam",
  "lastName": "Taylor",
  "email": "sam@example.com",
  "role": "MEMBER",
  "active": true,
  "avatarUrl": "/api/v1/teams/33333333-3333-4333-8333-333333333333/members/22222222-2222-4222-8222-222222222222/avatar",
  "customAvatar": false,
  "joinedAt": "2026-12-25T10:00:00Z"
}
```

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}/avatar`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `targetUserId` | Path | UUID | Yes | Target team member identifier. |

**Request format**

Empty

**Response format**

Binary image (`image/png` for custom avatars or `image/svg+xml` for the default avatar).

#### PATCH `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}/role`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `targetUserId` | Path | UUID | Yes | Target team member identifier. |
| `role` | Body | enum | Yes | MANAGER or MEMBER. |

**Request format**

```json
{
  "role": "MANAGER"
}
```

**Response format**

```json
{
  "userId": "22222222-2222-4222-8222-222222222222",
  "firstName": "Sam",
  "lastName": "Taylor",
  "email": "sam@example.com",
  "role": "MANAGER",
  "active": true,
  "avatarUrl": "/api/v1/teams/33333333-3333-4333-8333-333333333333/members/22222222-2222-4222-8222-222222222222/avatar",
  "customAvatar": false,
  "joinedAt": "2026-12-25T10:00:00Z"
}
```

#### DELETE `http://127.0.0.1:7070/api/v1/teams/{teamId}/members/{targetUserId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `targetUserId` | Path | UUID | Yes | Target team member identifier. |

**Request format**

Empty

**Response format**

Empty

#### POST `http://127.0.0.1:7070/api/v1/teams/{teamId}/leave`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |

**Request format**

Empty

**Response format**

Empty

#### POST `http://127.0.0.1:7070/api/v1/teams/{teamId}/invitations`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `email` | Body | string | Yes | Email address, maximum 254 characters. |

**Request format**

```json
{
  "email": "sam@example.com"
}
```

**Response format**

```json
{
  "invitationId": "44444444-4444-4444-8444-444444444444",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "teamName": "Engineering",
  "invitedByUserId": "11111111-1111-4111-8111-111111111111",
  "invitedByName": "Alex Morgan",
  "invitedEmail": "sam@example.com",
  "status": "PENDING",
  "expiresAt": "2027-01-01T10:00:00Z",
  "createdAt": "2026-12-25T10:00:00Z",
  "respondedAt": null
}
```

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}/invitations`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |

**Request format**

Empty

**Response format**

```json
[
  {
    "invitationId": "44444444-4444-4444-8444-444444444444",
    "teamId": "33333333-3333-4333-8333-333333333333",
    "teamName": "Engineering",
    "invitedByUserId": "11111111-1111-4111-8111-111111111111",
    "invitedByName": "Alex Morgan",
    "invitedEmail": "sam@example.com",
    "status": "PENDING",
    "expiresAt": "2027-01-01T10:00:00Z",
    "createdAt": "2026-12-25T10:00:00Z",
    "respondedAt": null
  }
]
```

#### DELETE `http://127.0.0.1:7070/api/v1/teams/{teamId}/invitations/{invitationId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `invitationId` | Path | UUID | Yes | Invitation identifier. |

**Request format**

Empty

**Response format**

Empty

#### GET `http://127.0.0.1:7070/api/v1/team-invitations`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |

**Request format**

Empty

**Response format**

```json
[
  {
    "invitationId": "44444444-4444-4444-8444-444444444444",
    "teamId": "33333333-3333-4333-8333-333333333333",
    "teamName": "Engineering",
    "invitedByUserId": "11111111-1111-4111-8111-111111111111",
    "invitedByName": "Alex Morgan",
    "invitedEmail": "sam@example.com",
    "status": "PENDING",
    "expiresAt": "2027-01-01T10:00:00Z",
    "createdAt": "2026-12-25T10:00:00Z",
    "respondedAt": null
  }
]
```

#### POST `http://127.0.0.1:7070/api/v1/team-invitations/resolve`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `token` | Body | string | Yes | 43-character URL-safe invitation token. |

**Request format**

```json
{
  "token": "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopq"
}
```

**Response format**

```json
{
  "invitationId": "44444444-4444-4444-8444-444444444444",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "teamName": "Engineering",
  "invitedByUserId": "11111111-1111-4111-8111-111111111111",
  "invitedByName": "Alex Morgan",
  "invitedEmail": "sam@example.com",
  "status": "PENDING",
  "expiresAt": "2027-01-01T10:00:00Z",
  "createdAt": "2026-12-25T10:00:00Z",
  "respondedAt": null
}
```

#### POST `http://127.0.0.1:7070/api/v1/team-invitations/{invitationId}/accept`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `invitationId` | Path | UUID | Yes | Invitation identifier. |

**Request format**

Empty

**Response format**

```json
{
  "invitationId": "44444444-4444-4444-8444-444444444444",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "teamName": "Engineering",
  "invitedByUserId": "11111111-1111-4111-8111-111111111111",
  "invitedByName": "Alex Morgan",
  "invitedEmail": "sam@example.com",
  "status": "ACCEPTED",
  "expiresAt": "2027-01-01T10:00:00Z",
  "createdAt": "2026-12-25T10:00:00Z",
  "respondedAt": "2026-12-25T10:00:00Z"
}
```

#### POST `http://127.0.0.1:7070/api/v1/team-invitations/{invitationId}/reject`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `invitationId` | Path | UUID | Yes | Invitation identifier. |

**Request format**

Empty

**Response format**

```json
{
  "invitationId": "44444444-4444-4444-8444-444444444444",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "teamName": "Engineering",
  "invitedByUserId": "11111111-1111-4111-8111-111111111111",
  "invitedByName": "Alex Morgan",
  "invitedEmail": "sam@example.com",
  "status": "REJECTED",
  "expiresAt": "2027-01-01T10:00:00Z",
  "createdAt": "2026-12-25T10:00:00Z",
  "respondedAt": "2026-12-25T10:00:00Z"
}
```

---

## Task

Manages team and personal tasks, assignment, approval and Kanban status configuration.

**Base URLs** `/api/v1/teams/{teamId}/tasks`, `/api/v1/tasks/me`, `/api/v1/teams/{teamId}/kanban/statuses`

### Endpoints Overview

| Method | Full Endpoint URL | Description | Success Status |
| --- | --- | --- | --- |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks` | Creates a task in TODO. | 201 Created |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks` | Lists team tasks with filters, sorting and pagination. | 200 OK |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/statistics` | Returns aggregated team task statistics. | 200 OK |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}` | Returns a task in the team. | 200 OK |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}` | Updates selected task fields and the deadline. | 200 OK |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/assignee` | Assigns or reassigns a task to a team member. | 200 OK |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/assignee` | Removes the task assignee. | 204 No Content |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/status` | Moves a task to an enabled status. | 200 OK |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/approve` | Approves an IN_REVIEW task when APPROVED is enabled. | 200 OK |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}` | Deletes a task. | 204 No Content |
| GET | `http://127.0.0.1:7070/api/v1/tasks/me` | Lists tasks assigned to the current user across their teams. | 200 OK |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/kanban/statuses` | Returns enabled and available Kanban statuses. | 200 OK |
| PUT | `http://127.0.0.1:7070/api/v1/teams/{teamId}/kanban/statuses` | Replaces the team's enabled Kanban statuses. | 200 OK |

### Endpoint Details

| Method | Full Endpoint URL | JWT Required? | Required Role | Paginated? |
| --- | --- | --- | --- | --- |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks` | Yes | OWNER, MANAGER | No |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks` | Yes | OWNER, MANAGER, MEMBER | Yes |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/statistics` | Yes | OWNER, MANAGER, MEMBER | No |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}` | Yes | OWNER, MANAGER, MEMBER | No |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}` | Yes | OWNER, MANAGER | No |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/assignee` | Yes | OWNER, MANAGER | No |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/assignee` | Yes | OWNER, MANAGER | No |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/status` | Yes | OWNER, MANAGER, or assigned MEMBER (except APPROVED) | No |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/approve` | Yes | OWNER, MANAGER | No |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}` | Yes | OWNER, MANAGER | No |
| GET | `http://127.0.0.1:7070/api/v1/tasks/me` | Yes | None | Yes |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/kanban/statuses` | Yes | OWNER, MANAGER, MEMBER | No |
| PUT | `http://127.0.0.1:7070/api/v1/teams/{teamId}/kanban/statuses` | Yes | OWNER | No |

### Parameters and Examples

#### POST `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `title` | Body | string | Yes | Task title, maximum 160 characters. |
| `description` | Body | string | No | Task description. |
| `priority` | Body | enum | No | LOW, MEDIUM, HIGH; default MEDIUM. |
| `dueAt` | Body | ISO 8601 date-time | No | Task deadline. |
| `assigneeUserId` | Body | UUID | No | Current member of the team. |

**Request format**

```json
{
  "title": "Review API documentation",
  "description": "Check the endpoint list",
  "priority": "MEDIUM",
  "dueAt": "2026-12-31T17:00:00Z",
  "assigneeUserId": "22222222-2222-4222-8222-222222222222"
}
```

**Response format**

```json
{
  "taskId": "55555555-5555-4555-8555-555555555555",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "createdByUserId": "11111111-1111-4111-8111-111111111111",
  "createdByName": "Alex Morgan",
  "assigneeUserId": "22222222-2222-4222-8222-222222222222",
  "assigneeName": "Sam Taylor",
  "title": "Review API documentation",
  "description": "Check the endpoint list",
  "status": "TODO",
  "priority": "MEDIUM",
  "dueAt": "2026-12-31T17:00:00Z",
  "overdue": false,
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `search` | Query | string | No | Case-insensitive title or description search, maximum 200 characters. |
| `status` | Query | enum | No | TODO, IN_PROGRESS, IN_TESTS, IN_REVIEW, APPROVED, DONE. |
| `priority` | Query | enum | No | LOW, MEDIUM, HIGH. |
| `assigneeUserId` | Query | UUID | No | Filter by assignee. |
| `unassigned` | Query | boolean | No | Filter tasks with or without an assignee. |
| `overdue` | Query | boolean | No | Filter by whether the deadline has passed and the task is unfinished. |
| `dueFrom` | Query | ISO 8601 date-time | No | Inclusive start of deadline range. |
| `dueTo` | Query | ISO 8601 date-time | No | Inclusive end of deadline range. |
| `sortBy` | Query | enum | No | CREATED_AT (default), UPDATED_AT, DUE_AT, PRIORITY, TITLE, STATUS. |
| `direction` | Query | enum | No | ASC or DESC (default). |
| `page` | Query | integer | No | Zero-based page index, default 0. |
| `size` | Query | integer | No | Page size 1–100, default 50. |

The deadline range must be valid; unassigned=true cannot be combined with assigneeUserId.

**Request format**

Empty

**Response format**

```json
{
  "items": [
    {
      "taskId": "55555555-5555-4555-8555-555555555555",
      "teamId": "33333333-3333-4333-8333-333333333333",
      "createdByUserId": "11111111-1111-4111-8111-111111111111",
      "createdByName": "Alex Morgan",
      "assigneeUserId": "22222222-2222-4222-8222-222222222222",
      "assigneeName": "Sam Taylor",
      "title": "Review API documentation",
      "description": "Check the endpoint list",
      "status": "TODO",
      "priority": "MEDIUM",
      "dueAt": "2026-12-31T17:00:00Z",
      "overdue": false,
      "createdAt": "2026-12-25T10:00:00Z",
      "updatedAt": "2026-12-25T10:00:00Z"
    }
  ],
  "page": 0,
  "size": 50,
  "totalElements": 1,
  "totalPages": 1
}
```

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/statistics`

Returns aggregated statistics for the selected team. Requires a valid bearer token and team membership (`OWNER`, `MANAGER`, or `MEMBER`). There is no request body and no pagination.

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `teamId` | Path | UUID | Yes | Team identifier. |

| Field | Type | Meaning |
| --- | --- | --- |
| `total` | integer | All tasks in the team. |
| `completed` | integer | Tasks with status `DONE`. |
| `overdue` | integer | Tasks with a deadline before the current time and a status other than `DONE`. |
| `counts` | array | Counts grouped by assignee and status. |
| `counts[].assigneeUserId` | UUID or null | Assignee; null means unassigned. |
| `counts[].status` | string | Task status. |
| `counts[].count` | integer | Number of tasks in that group. |

Example response (illustrative):

```json
{
  "total": 3,
  "completed": 1,
  "overdue": 1,
  "counts": [
    { "assigneeUserId": null, "status": "TODO", "count": 2 },
    { "assigneeUserId": "ad58d9a1-f3c0-4af8-a8d2-d570e50fe7f3", "status": "DONE", "count": 1 }
  ]
}
```

Responses: `200 OK`, `401 Unauthorized`, `403 Forbidden`, `404 Not Found` (unknown team). The frontend combines these counts with enabled Kanban statuses and the team member list. It invalidates the statistics query after local task mutations and polls while the overview is open.

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `taskId` | Path | UUID | Yes | Task identifier. |

**Request format**

Empty

**Response format**

```json
{
  "taskId": "55555555-5555-4555-8555-555555555555",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "createdByUserId": "11111111-1111-4111-8111-111111111111",
  "createdByName": "Alex Morgan",
  "assigneeUserId": "22222222-2222-4222-8222-222222222222",
  "assigneeName": "Sam Taylor",
  "title": "Review API documentation",
  "description": "Check the endpoint list",
  "status": "TODO",
  "priority": "MEDIUM",
  "dueAt": "2026-12-31T17:00:00Z",
  "overdue": false,
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### PATCH `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `taskId` | Path | UUID | Yes | Task identifier. |
| `title` | Body | string | No | Non-blank title, maximum 160 characters. |
| `description` | Body | string | No | Task description; blank clears it. |
| `priority` | Body | enum | No | LOW, MEDIUM, HIGH. |
| `dueAt` | Body | ISO 8601 date-time | No | New deadline. |
| `clearDeadline` | Body | boolean | No | Set true to remove the deadline. |

At least one change is required. Do not combine dueAt with clearDeadline=true.

**Request format**

```json
{
  "priority": "HIGH"
}
```

**Response format**

```json
{
  "taskId": "55555555-5555-4555-8555-555555555555",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "createdByUserId": "11111111-1111-4111-8111-111111111111",
  "createdByName": "Alex Morgan",
  "assigneeUserId": "22222222-2222-4222-8222-222222222222",
  "assigneeName": "Sam Taylor",
  "title": "Review API documentation",
  "description": "Check the endpoint list",
  "status": "TODO",
  "priority": "HIGH",
  "dueAt": "2026-12-31T17:00:00Z",
  "overdue": false,
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### PATCH `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/assignee`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `taskId` | Path | UUID | Yes | Task identifier. |
| `assigneeUserId` | Body | UUID | Yes | Current team member identifier. |

**Request format**

```json
{
  "assigneeUserId": "22222222-2222-4222-8222-222222222222"
}
```

**Response format**

```json
{
  "taskId": "55555555-5555-4555-8555-555555555555",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "createdByUserId": "11111111-1111-4111-8111-111111111111",
  "createdByName": "Alex Morgan",
  "assigneeUserId": "22222222-2222-4222-8222-222222222222",
  "assigneeName": "Sam Taylor",
  "title": "Review API documentation",
  "description": "Check the endpoint list",
  "status": "TODO",
  "priority": "MEDIUM",
  "dueAt": "2026-12-31T17:00:00Z",
  "overdue": false,
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### DELETE `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/assignee`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `taskId` | Path | UUID | Yes | Task identifier. |

**Request format**

Empty

**Response format**

Empty

#### PATCH `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/status`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `taskId` | Path | UUID | Yes | Task identifier. |
| `status` | Body | enum | Yes | TODO, IN_PROGRESS, IN_TESTS, IN_REVIEW, APPROVED, DONE. |

APPROVED requires OWNER or MANAGER and a current status of IN_REVIEW. If APPROVED is enabled, DONE requires prior APPROVED.

**Request format**

```json
{
  "status": "IN_PROGRESS"
}
```

**Response format**

```json
{
  "taskId": "55555555-5555-4555-8555-555555555555",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "createdByUserId": "11111111-1111-4111-8111-111111111111",
  "createdByName": "Alex Morgan",
  "assigneeUserId": "22222222-2222-4222-8222-222222222222",
  "assigneeName": "Sam Taylor",
  "title": "Review API documentation",
  "description": "Check the endpoint list",
  "status": "IN_PROGRESS",
  "priority": "MEDIUM",
  "dueAt": "2026-12-31T17:00:00Z",
  "overdue": false,
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### POST `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}/approve`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `taskId` | Path | UUID | Yes | Task identifier. |

**Request format**

Empty

**Response format**

```json
{
  "taskId": "55555555-5555-4555-8555-555555555555",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "createdByUserId": "11111111-1111-4111-8111-111111111111",
  "createdByName": "Alex Morgan",
  "assigneeUserId": "22222222-2222-4222-8222-222222222222",
  "assigneeName": "Sam Taylor",
  "title": "Review API documentation",
  "description": "Check the endpoint list",
  "status": "APPROVED",
  "priority": "MEDIUM",
  "dueAt": "2026-12-31T17:00:00Z",
  "overdue": false,
  "createdAt": "2026-12-25T10:00:00Z",
  "updatedAt": "2026-12-25T10:00:00Z"
}
```

#### DELETE `http://127.0.0.1:7070/api/v1/teams/{teamId}/tasks/{taskId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `taskId` | Path | UUID | Yes | Task identifier. |

**Request format**

Empty

**Response format**

Empty

#### GET `http://127.0.0.1:7070/api/v1/tasks/me`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Query | UUID | No | Restrict the results to a team the caller belongs to. |
| `search` | Query | string | No | Case-insensitive title or description search, maximum 200 characters. |
| `status` | Query | enum | No | TODO, IN_PROGRESS, IN_TESTS, IN_REVIEW, APPROVED, DONE. |
| `priority` | Query | enum | No | LOW, MEDIUM, HIGH. |
| `assigneeUserId` | Query | UUID | No | If supplied, must equal the current user. |
| `unassigned` | Query | boolean | No | May be false; true is rejected for personal tasks. |
| `overdue` | Query | boolean | No | Filter by whether the deadline has passed and the task is unfinished. |
| `dueFrom` | Query | ISO 8601 date-time | No | Inclusive start of deadline range. |
| `dueTo` | Query | ISO 8601 date-time | No | Inclusive end of deadline range. |
| `sortBy` | Query | enum | No | CREATED_AT (default), UPDATED_AT, DUE_AT, PRIORITY, TITLE, STATUS. |
| `direction` | Query | enum | No | ASC or DESC (default). |
| `page` | Query | integer | No | Zero-based page index, default 0. |
| `size` | Query | integer | No | Page size 1–100, default 50. |

The deadline range must be valid. A supplied teamId requires current membership.

**Request format**

Empty

**Response format**

```json
{
  "items": [
    {
      "taskId": "55555555-5555-4555-8555-555555555555",
      "teamId": "33333333-3333-4333-8333-333333333333",
      "createdByUserId": "11111111-1111-4111-8111-111111111111",
      "createdByName": "Alex Morgan",
      "assigneeUserId": "11111111-1111-4111-8111-111111111111",
      "assigneeName": "Alex Morgan",
      "title": "Review API documentation",
      "description": "Check the endpoint list",
      "status": "TODO",
      "priority": "MEDIUM",
      "dueAt": "2026-12-31T17:00:00Z",
      "overdue": false,
      "createdAt": "2026-12-25T10:00:00Z",
      "updatedAt": "2026-12-25T10:00:00Z"
    }
  ],
  "page": 0,
  "size": 50,
  "totalElements": 1,
  "totalPages": 1
}
```

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}/kanban/statuses`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |

**Request format**

Empty

**Response format**

```json
{
  "teamId": "33333333-3333-4333-8333-333333333333",
  "enabledStatuses": [
    "TODO",
    "IN_PROGRESS",
    "DONE"
  ],
  "availableStatuses": [
    "TODO",
    "IN_PROGRESS",
    "IN_TESTS",
    "IN_REVIEW",
    "APPROVED",
    "DONE"
  ]
}
```

#### PUT `http://127.0.0.1:7070/api/v1/teams/{teamId}/kanban/statuses`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `statuses` | Body | array of enums | Yes | Unique statuses, maximum 6; TODO and DONE are mandatory. |

APPROVED requires IN_REVIEW. Move tasks out of a status before disabling it.

**Request format**

```json
{
  "statuses": [
    "TODO",
    "IN_PROGRESS",
    "IN_REVIEW",
    "APPROVED",
    "DONE"
  ]
}
```

**Response format**

```json
{
  "teamId": "33333333-3333-4333-8333-333333333333",
  "enabledStatuses": [
    "TODO",
    "IN_PROGRESS",
    "IN_REVIEW",
    "APPROVED",
    "DONE"
  ],
  "availableStatuses": [
    "TODO",
    "IN_PROGRESS",
    "IN_TESTS",
    "IN_REVIEW",
    "APPROVED",
    "DONE"
  ]
}
```

---

## Chat

Provides team chat history, message management and real-time delivery.

**Base URL** `/api/v1/teams/{teamId}/chat/messages`

### Endpoints Overview

| Method | Full Endpoint URL | Description | Success Status |
| --- | --- | --- | --- |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages` | Returns a chronological page of chat messages. | 200 OK |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages` | Creates and broadcasts a message to the team. | 201 Created |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages/{messageId}` | Edits and broadcasts a message owned by the caller. | 200 OK |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages/{messageId}` | Soft-deletes and broadcasts a message owned by the caller. | 204 No Content |

### Endpoint Details

| Method | Full Endpoint URL | JWT Required? | Required Role | Paginated? |
| --- | --- | --- | --- | --- |
| GET | `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages` | Yes | OWNER, MANAGER, MEMBER | Yes |
| POST | `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages` | Yes | OWNER, MANAGER, MEMBER | No |
| PATCH | `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages/{messageId}` | Yes | Message sender and current team member | No |
| DELETE | `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages/{messageId}` | Yes | Message sender and current team member | No |

### Parameters and Examples

#### GET `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `before` | Query | UUID | No | Message ID cursor from nextBefore; omit for latest messages. |
| `limit` | Query | integer | No | Number of messages, 1–100, default 50. |

**Request format**

Empty

**Response format**

```json
{
  "messages": [
    {
      "messageId": "66666666-6666-4666-8666-666666666666",
      "teamId": "33333333-3333-4333-8333-333333333333",
      "senderUserId": "11111111-1111-4111-8111-111111111111",
      "senderName": "Alex Morgan",
      "content": "The API documentation is ready.",
      "createdAt": "2026-12-25T10:00:00Z",
      "editedAt": null,
      "deletedAt": null
    }
  ],
  "hasMore": false,
  "nextBefore": null
}
```

#### POST `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `content` | Body | string | Yes | Non-blank text, maximum 4000 characters. |

**Request format**

```json
{
  "content": "The API documentation is ready."
}
```

**Response format**

```json
{
  "messageId": "66666666-6666-4666-8666-666666666666",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "senderUserId": "11111111-1111-4111-8111-111111111111",
  "senderName": "Alex Morgan",
  "content": "The API documentation is ready.",
  "createdAt": "2026-12-25T10:00:00Z",
  "editedAt": null,
  "deletedAt": null
}
```

#### PATCH `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages/{messageId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `messageId` | Path | UUID | Yes | Message identifier. |
| `content` | Body | string | Yes | Non-blank text, maximum 4000 characters. |

**Request format**

```json
{
  "content": "The documentation has been reviewed."
}
```

**Response format**

```json
{
  "messageId": "66666666-6666-4666-8666-666666666666",
  "teamId": "33333333-3333-4333-8333-333333333333",
  "senderUserId": "11111111-1111-4111-8111-111111111111",
  "senderName": "Alex Morgan",
  "content": "The documentation has been reviewed.",
  "createdAt": "2026-12-25T10:00:00Z",
  "editedAt": "2026-12-25T10:05:00Z",
  "deletedAt": null
}
```

#### DELETE `http://127.0.0.1:7070/api/v1/teams/{teamId}/chat/messages/{messageId}`

| Parameter | Location | Type | Required | Description |
| --- | --- | --- | --- | --- |
| `Authorization` | Header | string | Yes | Bearer <accessToken>. |
| `teamId` | Path | UUID | Yes | Team identifier. |
| `messageId` | Path | UUID | Yes | Message identifier. |

**Request format**

Empty

**Response format**

Empty

### WebSocket / STOMP

**Connection URL** `ws://127.0.0.1:7070/ws`

| STOMP action | Destination | Access | Description |
| --- | --- | --- | --- |
| CONNECT | `/ws` (WebSocket handshake) | JWT in STOMP CONNECT header | Establishes an authenticated connection. |
| SUBSCRIBE | `/topic/teams/{teamId}/chat` | Current team member | Receives created, updated and deleted message events. |
| SEND | `/app/teams/{teamId}/chat/messages` | Current team member | Creates a chat message. |
| SUBSCRIBE | `/user/queue/chat-errors` | Authenticated session | Receives private chat request errors. |
| SUBSCRIBE | `/user/queue/invitations` | Authenticated session | Receives private invitation refresh signals. |

Supply `Authorization: Bearer <accessToken>` in the STOMP CONNECT frame. The connection uses the permitted origins configured by `CORS_ALLOWED_ORIGINS`. If a session is revoked or expires, or the user leaves the team, message delivery is blocked.

**SEND body**

```json
{
  "content": "The API documentation is ready."
}
```

**Team event body**

```json
{
  "type": "CREATED",
  "message": {
    "messageId": "66666666-6666-4666-8666-666666666666",
    "teamId": "33333333-3333-4333-8333-333333333333",
    "senderUserId": "11111111-1111-4111-8111-111111111111",
    "senderName": "Alex Morgan",
    "content": "The API documentation is ready.",
    "createdAt": "2026-12-25T10:00:00Z",
    "editedAt": null,
    "deletedAt": null
  }
}
```

Event types are `CREATED`, `UPDATED` and `DELETED`. A deleted message has `content: null` and a populated `deletedAt`.

**Private error body**

```json
{
  "status": 400,
  "message": "Invalid chat message"
}
```

#### Private invitation refresh signals
Connect to the existing `/ws` endpoint with a bearer access token, then subscribe to this exact private user destination. When a team invitation is created, accepted, rejected or canceled, the inviter and recipient receive an `INVITATIONS_CHANGED` signal after the transaction commits. The signal has no invitation details or token:

```json
{ "type": "INVITATIONS_CHANGED" }
```

The client invalidates its REST invitation queries, refreshes the pending count and displays a toast for newly observed pending invitations. It refreshes on reconnect and polls received/sent invitation lists every 30 seconds as a fallback. Clients cannot send messages to this queue or subscribe to another user's resolved queue. REST remains the authoritative source of invitation data and authorization.

---

## Notification

The notification module delivers verification, password recovery, invitation and task emails. Task assignment and deadline change events enqueue emails. The scheduler checks upcoming and overdue deadlines and processes pending deliveries. The task assignment preference controls assignment and reassignment emails. The deadline preference controls deadline changes and reminders.

Its exposed REST operations are the notification preference endpoints in [Auth & Profile](#auth--profile).

---

## Admin

Provides administrative account management and aggregated application and runtime metrics. All endpoints require an authenticated, active administrator with a verified email address.

**Base URL** `/api/v1/admin`

### Endpoints Overview

| Method | Full Endpoint URL | Description | Success Status |
| --- | --- | --- | --- |
| GET | `http://127.0.0.1:7070/api/v1/admin/users` | Lists, searches, filters and sorts registered users. | 200 OK |
| GET | `http://127.0.0.1:7070/api/v1/admin/users/{userId}` | Returns account details and session activity. | 200 OK |
| PATCH | `http://127.0.0.1:7070/api/v1/admin/users/{userId}/role` | Changes a user's system role. | 200 OK |
| PATCH | `http://127.0.0.1:7070/api/v1/admin/users/{userId}/activity` | Activates or deactivates an account. | 200 OK |
| GET | `http://127.0.0.1:7070/api/v1/admin/metrics` | Returns application and JVM runtime metrics. | 200 OK |

### Endpoint Details

| Method | Full Endpoint URL | JWT Required? | Required Role | Paginated? |
| --- | --- | --- | --- | --- |
| GET | `http://127.0.0.1:7070/api/v1/admin/users` | Yes | ADMIN | Yes |
| GET | `http://127.0.0.1:7070/api/v1/admin/users/{userId}` | Yes | ADMIN | No |
| PATCH | `http://127.0.0.1:7070/api/v1/admin/users/{userId}/role` | Yes | ADMIN | No |
| PATCH | `http://127.0.0.1:7070/api/v1/admin/users/{userId}/activity` | Yes | ADMIN | No |
| GET | `http://127.0.0.1:7070/api/v1/admin/metrics` | Yes | ADMIN | No |

### Parameters and Examples

#### GET `http://127.0.0.1:7070/api/v1/admin/users`

| Parameter | Location | Type | Required? | Description |
| --- | --- | --- | --- | --- |
| `search` | Query | string | No | Case-insensitive email or name search, up to 200 characters. |
| `role` | Query | enum | No | `USER` or `ADMIN`. |
| `active` | Query | boolean | No | Account activity filter. |
| `emailVerified` | Query | boolean | No | Email verification filter. |
| `sortBy` | Query | enum | No | `CREATED_AT`, `UPDATED_AT`, `EMAIL`, `SYSTEM_ROLE`. Default `CREATED_AT`. |
| `direction` | Query | enum | No | `ASC` or `DESC`. Default `DESC`. |
| `page` | Query | integer | No | Zero-based page number. Default `0`. |
| `size` | Query | integer | No | Page size from 1 to 100. Default `20`. |

Example request `GET /api/v1/admin/users?role=USER&active=true&sortBy=EMAIL&direction=ASC&page=0&size=20`.

**Example response**

```json
{
  "items": [
    {
      "userId": "8c452ff0-43a8-4578-8f3c-bbff2c146a45",
      "email": "member@example.com",
      "firstName": "Test",
      "lastName": "User",
      "systemRole": "USER",
      "active": true,
      "emailVerified": true,
      "lockedUntil": null,
      "createdAt": "2026-12-24T10:00:00Z",
      "updatedAt": "2026-12-24T10:05:00Z",
      "lastSessionActivityAt": "2026-12-26T09:00:00Z",
      "activeSessions": 1
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

`lastSessionActivityAt` is the latest login or refresh-session use, and is `null` for a user without a session. `activeSessions` counts valid unexpired refresh sessions.

#### GET `http://127.0.0.1:7070/api/v1/admin/users/{userId}`

| Parameter | Location | Type | Required? | Description |
| --- | --- | --- | --- | --- |
| `userId` | Path | UUID | Yes | Target account identifier. |

Returns a single user object with the fields shown in the list response.

#### PATCH `http://127.0.0.1:7070/api/v1/admin/users/{userId}/role`

| Parameter | Location | Type | Required? | Description |
| --- | --- | --- | --- | --- |
| `userId` | Path | UUID | Yes | Target account identifier. |
| `role` | Body | enum | Yes | `USER` or `ADMIN`. |

```json
{
  "role": "ADMIN"
}
```

Returns the updated user. Promotion to `ADMIN` requires an active verified account. Administrators cannot change their own system role. An actual role change revokes the target user's existing sessions, requiring a new login.

#### PATCH `http://127.0.0.1:7070/api/v1/admin/users/{userId}/activity`

| Parameter | Location | Type | Required? | Description |
| --- | --- | --- | --- | --- |
| `userId` | Path | UUID | Yes | Target account identifier. |
| `active` | Body | boolean | Yes | `true` activates the account and `false` deactivates it. |

```json
{
  "active": false
}
```

Returns the updated user. Administrators cannot deactivate their own accounts. An actual activity change revokes all target sessions. Reactivation allows a new login while previously revoked sessions remain invalid.

#### GET `http://127.0.0.1:7070/api/v1/admin/metrics`

Returns aggregated account, team, task, chat, notification and JVM metrics.

```json
{
  "users": {"totalUsers": 10, "activeUsers": 9, "inactiveUsers": 1, "verifiedUsers": 9, "administrators": 2, "activeSessions": 4},
  "teams": {"totalTeams": 3, "totalMemberships": 14},
  "tasks": {"totalTasks": 12, "openTasks": 8, "completedTasks": 4, "overdueTasks": 2},
  "chat": {"totalMessages": 36, "messagesLast24Hours": 8},
  "notifications": {"pending": 1, "sent": 24, "failed": 0, "skipped": 2},
  "system": {"uptimeSeconds": 8640, "heapUsedBytes": 180000000, "heapMaxBytes": 1073741824, "availableProcessors": 4},
  "generatedAt": "2026-12-26T10:00:00Z"
}
```

Account activity counts reflect the enabled account flag. The administrator count includes all accounts assigned the `ADMIN` role. Open and overdue task counts exclude `DONE` tasks, and chat counters exclude deleted messages.
