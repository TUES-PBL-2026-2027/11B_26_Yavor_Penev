# TMS - Team Management System

[![Server - Spring Boot](https://img.shields.io/badge/server-Spring_Boot-brightgreen.svg?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Language - Java 25](https://img.shields.io/badge/language-Java_25-orange.svg?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/25/)
[![Client - React](https://img.shields.io/badge/client-React-007EC6.svg?logo=react&logoColor=white)](https://react.dev/)
[![Database - PostgreSQL](https://img.shields.io/badge/database-PostgreSQL-336791.svg?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![DevOps - Docker](https://img.shields.io/badge/devops-Docker-2496ED.svg?logo=docker&logoColor=white)](https://www.docker.com/)
[![License - MIT](https://img.shields.io/badge/license-MIT-yellow.svg)](LICENSE)

> **Team Management System** is a web-based collaboration platform that brings team management, task tracking and real-time communication together in a single workspace.

Teams often coordinate their work across separate task lists, messaging channels and documents. TMS provides a shared environment for organizing responsibilities, tracking progress and communicating within each team.

---

## Key Features

TMS gives each team a dedicated workspace with role-based access and shared task management. A personal dashboard provides an overview of the teams and tasks relevant to the signed-in user.

- **Authentication and profiles** — Account registration, email verification, password recovery, persistent sessions, personal information and profile pictures.
- **Team management** — Team creation, email invitations, real-time invitation updates, member management and OWNER, MANAGER and MEMBER roles.
- **Dashboard and personal tasks** — Overview of team memberships, assigned tasks, completed work and overdue deadlines.
- **Team statistics** — Task status distribution, completion progress and workload per team member.
- **Task management** — Create and assign tasks, manage descriptions, priorities and deadlines, and search, filter, sort and paginate task lists.
- **Kanban boards** — Configurable status columns, drag-and-drop task movement and an approval workflow when enabled.
- **Real-time team chat** — Send and receive messages, browse chat history, and edit or delete your own messages.
- **Email notifications and preferences** — Account verification, password recovery, team invitations, task assignment and deadline change emails, upcoming and overdue task reminders, and configurable notification preferences.
- **System administration** — A protected admin panel for managing user accounts, system roles and account activity, with application-wide metrics.

---

## System architecture

![System architecture](docs/assets/architecture.png)

---

## Application Preview

The following illustrative UI previews show the application design with example team data.

![TMS dashboard](docs/assets/dashboard.png)

*Dashboard with assigned tasks, overdue work and team memberships.*

![TMS Kanban board](docs/assets/kanban.png)

*Team Kanban board with task cards, priorities, assignees and deadlines.*

![TMS real-time team chat](docs/assets/chat.png)

*Real-time team chat with message history and connection status.*

---

## Documentation

| Document | Description |
| --- | --- |
| [Project Architecture](docs/ProjectArchitecture.pdf) | Project scope, module structure, permissions and system architecture. |
| [API Endpoints](docs/API_Endpoints.md) | REST endpoints, authentication requirements and request and response examples. |
| [Class Design](docs/Class_Design.md) | Class relationships, module communication, SOLID principles and design patterns. |
| [Database Design](docs/Database_Design.md) | Relational schema, table relationships, integrity constraints and indexes. |

After completing the [Docker setup](#docker-setup), the backend API can be explored via [Swagger UI](http://localhost:7070/swagger-ui.html).

---

## Tech Stack

| Component | Technology | Version |
| --- | --- | --- |
| Backend language | Java | 25 LTS |
| Backend framework | Spring Boot | 4.2.1 |
| Modular architecture | Spring Modulith | 2.2.0 |
| Backend build tool | Gradle | 9.9.4 |
| Frontend language | JavaScript | ES2022+ |
| Frontend framework | React | 19.3.1 |
| Frontend build tool | Vite | 8.4.6 |
| JavaScript runtime | Node.js | 24 LTS |
| Database | PostgreSQL | 18 |
| Web server | Nginx | 1.28 |
| Containerization | Docker Engine / Docker Compose | 29.8.1 / 5.5.1 (tested) |

---

## Build Instructions

### Docker Setup

Docker Engine and Docker Compose are required. Clone the current development branch and prepare the local environment file.

```bash
git clone --branch develop https://github.com/TUES-PBL-2026-2027/11B_26_Yavor_Penev.git
cd 11B_26_Yavor_Penev
cp .env.example .env
```

On Windows Command Prompt, use `copy .env.example .env`.

> [!IMPORTANT]
> Configure the database credentials, email server settings and a Base64-encoded JWT signing key generated from at least 32 random bytes in `.env`. Keep this file local.

Build and start all three services, then check their status.

```bash
docker compose up --build -d
docker compose ps
```

The application is available at [http://localhost:8080](http://localhost:8080). The backend runs on port `7070` and PostgreSQL is available locally on port `5433`.

Stop the containers with `docker compose down`.

> [!NOTE]
> PostgreSQL data and profile pictures are stored in persistent Docker volumes and are retained when the containers are removed.

---

## License

This project is licensed under the MIT License. See the [LICENSE](LICENSE) file for details.
