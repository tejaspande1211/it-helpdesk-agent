# IT Helpdesk Agent

An AI-powered IT helpdesk backend built with **Java 25, Spring Boot, Spring AI, PostgreSQL, PGVector, and Ollama**.

The application provides JWT-based authentication, IT support ticket management, semantic FAQ search, Retrieval-Augmented Generation (RAG), AI tool calling, duplicate ticket detection, and AI-assisted resolution suggestions for administrators.

> **Current scope:** Backend REST API. An Angular frontend can be added separately.

---

## Table of Contents

1. [Project Overview](#project-overview)
2. [Features](#features)
3. [Technology Stack](#technology-stack)
4. [Architecture](#architecture)
5. [How the AI Components Work](#how-the-ai-components-work)
6. [Prerequisites](#prerequisites)
7. [Installation and Setup](#installation-and-setup)
8. [Environment Variables](#environment-variables)
9. [Running the Application](#running-the-application)
10. [API Documentation](#api-documentation)
11. [Authentication and Authorization](#authentication-and-authorization)
12. [Ticket Lifecycle](#ticket-lifecycle)
13. [Project Structure](#project-structure)
14. [Running Tests](#running-tests)
15. [Troubleshooting](#troubleshooting)
16. [Configuration Notes](#configuration-notes)
17. [Limitations and Future Improvements](#limitations-and-future-improvements)

---

## Project Overview

Traditional IT helpdesk systems often require users to search documentation manually, create tickets, and wait for support teams to investigate common issues.

This project introduces an AI-assisted helpdesk workflow.

Users can:

- Ask IT-related questions.
- Receive answers based on a predefined FAQ knowledge base.
- Raise support tickets.
- Check existing ticket status.
- Submit application access requests through natural language.
- View their ticket history.

Administrators can:

- View and filter support tickets.
- Assign tickets to administrators.
- Update ticket statuses.
- Add resolution notes.
- View ticket activity history.
- Generate AI-assisted resolution suggestions using similar resolved tickets.
- Review, edit, approve, or reject AI-generated suggestions.

The AI assistant uses retrieved information and application tools to perform specific operations. Important actions such as ticket resolution and access approval remain under human control.

---

## Features

### 1. JWT Authentication

- User registration and login.
- Stateless authentication using JWT.
- Password hashing with BCrypt.
- Role-based authorization.
- Separate USER and ADMIN permissions.

New registrations automatically receive the `USER` role.

### 2. AI-Powered FAQ Search

- FAQ data is maintained in `faqs.json`.
- FAQ questions and answers are converted into vector documents.
- Ollama generates embeddings locally.
- Embeddings are stored in PostgreSQL using PGVector.
- Semantic similarity search retrieves relevant FAQ entries.

### 3. Retrieval-Augmented Generation (RAG)

The FAQ assistant follows this workflow:

1. Receives a user's IT-related question.
2. Generates an embedding for the question.
3. Searches the FAQ vector database.
4. Retrieves the top three relevant documents.
5. Applies a similarity threshold of `0.80`.
6. Sends relevant FAQ context to the Groq-hosted chat model.
7. Generates an answer using the retrieved context.

If sufficiently relevant FAQ information is unavailable, the application checks for a similar open ticket and creates a new ticket when appropriate.

### 4. AI Tool Calling

The AI chat assistant can invoke application tools:

| Tool | Responsibility |
|---|---|
| `CreateTicketTool` | Creates an IT support ticket |
| `TicketStatusTool` | Retrieves the authenticated user's ticket status |
| `RequestAccessTool` | Submits an application access request |

The tools use the authenticated user's identity from the security context.

The AI does not independently grant application access.

### 5. Ticket Management

- Create and retrieve tickets.
- Automatically generated ticket reference numbers.
- Ticket categories.
- Assignment and reassignment.
- Resolution notes.
- Status transition validation.
- Ticket activity history.
- User-specific ticket access.

### 6. Duplicate Ticket Detection

The application uses semantic similarity to identify potentially duplicate open tickets.

- Ticket descriptions are embedded and stored in a separate PGVector table.
- Similar tickets are searched for the authenticated user.
- A similarity threshold of `0.80` is used.
- Existing tickets are checked for active statuses.
- A new ticket is not created when a qualifying duplicate is found.

Duplicate detection is implemented in the AI ticket-creation and FAQ fallback workflows. Direct REST ticket creation does not currently perform this duplicate check.

### 7. AI-Assisted Resolution Suggestions

Administrators can generate resolution suggestions using similar previously resolved IT tickets.

The workflow:

1. Retrieves the current ticket.
2. Finds semantically similar historical tickets.
3. Filters for resolved IT issues with resolution notes.
4. Sends historical evidence and current ticket details to the AI model.
5. Generates a suggested troubleshooting approach.
6. Stores the suggestion with a pending review status.

Administrators can:

- Approve a suggestion.
- Edit and approve a suggestion.
- Reject a suggestion.

AI-generated suggestions are not automatically applied to ticket resolution notes.

---

## Technology Stack

| Component | Technology |
|---|---|
| Language | Java 25 |
| Backend Framework | Spring Boot 4.1.2 |
| AI Framework | Spring AI 2.0.1 |
| AI Chat Model | Groq API - `openai/gpt-oss-120b` |
| Embedding Model | Ollama - `nomic-embed-text` |
| Database | PostgreSQL 17 |
| Vector Database | PGVector |
| Security | Spring Security |
| Authentication | JWT |
| Password Hashing | BCrypt |
| ORM | Spring Data JPA / Hibernate |
| API Documentation | SpringDoc OpenAPI / Swagger UI |
| Build Tool | Maven |
| Containerization | Docker |

### Why use two AI providers?

The application uses different providers for chat generation and embeddings.

- **Groq:** Hosts the chat model through an OpenAI-compatible API.
- **Ollama:** Runs the embedding model locally.

This allows the application to use local embeddings without requiring a paid embedding API.

The configured embedding model produces 768-dimensional vectors.

---

## Architecture

### High-Level Architecture

```mermaid
flowchart TD
    U[User / Admin] --> API[Spring Boot REST API]

    API --> SEC[Spring Security + JWT]
    SEC --> CTRL[Controllers]

    CTRL --> AUTH[Authentication Service]
    CTRL --> TICKET[Ticket Management Service]
    CTRL --> FAQ[FAQ / RAG Service]
    CTRL --> CHAT[AI Chat Service]
    CTRL --> ADMIN[Admin Suggestion Service]

    AUTH --> DB[(PostgreSQL)]
    TICKET --> DB
    ADMIN --> DB

    FAQ --> EMB[Ollama Embedding Model]
    EMB --> FAQV[(PGVector FAQ Store)]

    FAQ --> GROQ[Groq Chat Model]

    CHAT --> GROQ
    CHAT --> TOOLS[AI Tools]
    TOOLS --> TICKET

    TICKET --> TV[(PGVector Ticket Store)]

    ADMIN --> TV
    ADMIN --> GROQ
```

### Backend Layered Architecture

The application follows a layered Spring Boot structure.

| Layer | Responsibility |
|---|---|
| Controller | Handles HTTP requests and responses |
| Service | Implements business logic |
| Repository | Performs database operations |
| Entity | Represents persistent database objects |
| DTO | Defines request and response structures |
| Mapper | Converts entities into DTOs |
| Security | Handles JWT authentication and authorization |
| Tool | Exposes application operations to the AI model |
| Config | Defines application and infrastructure configuration |

### Database and Vector Storage

The application uses PostgreSQL for relational data and PGVector for semantic search.

Main relational entities:

- `User`
- `Ticket`
- `TicketEvent`
- `AdminResolutionSuggestion`

Vector tables:

| Table | Purpose |
|---|---|
| `vector_store` | Stores FAQ embeddings |
| `ticket_vector_store` | Stores ticket embeddings |

Both vector tables use 768-dimensional embeddings.

---

## How the AI Components Work

### FAQ RAG Pipeline

```mermaid
flowchart TD
    A[User Question] --> B[Generate Embedding]
    B --> C[Search FAQ Vector Store]
    C --> D[Retrieve Top 3 Documents]
    D --> E{Similarity Score >= 0.80?}
    E -->|Yes| F[Build FAQ Context]
    F --> G[Groq Chat Model]
    G --> H[Context-Based Answer]
    E -->|No| I[Check Similar Open Tickets]
    I --> J{Duplicate Found?}
    J -->|Yes| K[Return Existing Ticket Reference]
    J -->|No| L[Create Support Ticket]
```

### AI Chat Tool-Calling Pipeline

```mermaid
flowchart TD
    A[Authenticated User Message] --> B[AI Chat Service]
    B --> C[Groq Chat Model]
    C --> D{Choose Tool}
    D -->|Ticket Status| E[TicketStatusTool]
    D -->|Report IT Issue| F[CreateTicketTool]
    D -->|Request Access| G[RequestAccessTool]
    E --> H[Ticket Service]
    F --> H
    G --> H
    H --> I[(PostgreSQL)]
    I --> J[Tool Result]
    J --> C
    C --> K[Assistant Response]
```

### Resolution Suggestion Pipeline

```mermaid
flowchart TD
    A[Admin Requests Suggestion] --> B[Retrieve Current Ticket]
    B --> C[Search Similar Tickets]
    C --> D[Filter Resolved IT Tickets]
    D --> E[Retrieve Resolution Notes]
    E --> F[Groq Generates Suggestion]
    F --> G[Save as PENDING]
    G --> H{Admin Review}
    H -->|Approve| I[APPROVED]
    H -->|Edit and Approve| J[EDITED AND APPROVED]
    H -->|Reject| K[REJECTED]
```

---

## Prerequisites

Install the following before running the application.

### 1. Java Development Kit

Java 25 is required.

Verify installation:

```bash
java -version
```

The project uses Java 25 in `pom.xml`.

### 2. Git

Install Git and verify:

```bash
git --version
```

### 3. Docker Desktop

Install Docker Desktop and ensure the Docker engine is running.

Verify:

```bash
docker --version
docker ps
```

Docker is used to run PostgreSQL with the PGVector extension.

### 4. Ollama

Install Ollama from:

https://ollama.com/

Download the required embedding model:

```bash
ollama pull nomic-embed-text
```

Verify:

```bash
ollama list
```

The application expects Ollama to be available at:

```text
http://localhost:11434
```

Only the embedding model is required from Ollama for the current configuration. Chat generation is handled by Groq.

### 5. Groq API Key

Create an API key from:

https://console.groq.com/keys

The application uses the Groq-hosted model:

```text
openai/gpt-oss-120b
```

A valid API key and available model access are required for AI chat, RAG answer generation, and resolution suggestions.

---

## Installation and Setup

Follow these steps after cloning the repository.

### Step 1: Clone the Repository

```bash
git clone https://github.com/tejaspande1211/it-helpdesk-agent.git
```

Navigate into the project:

```bash
cd it-helpdesk-agent
```

### Step 2: Start PostgreSQL with PGVector

Pull the PostgreSQL PGVector image:

```bash
docker pull pgvector/pgvector:pg17
```

Create and start the database container:

```bash
docker run --name it-helpdesk-postgres -e POSTGRES_DB=it_helpdesk_db -e POSTGRES_USER=helpdesk_user -e POSTGRES_PASSWORD=change_this_password -p 5432:5432 -d pgvector/pgvector:pg17
```

This creates:

| Configuration | Value |
|---|---|
| Database | `it_helpdesk_db` |
| Username | `helpdesk_user` |
| Password | `change_this_password` |
| Host | `localhost` |
| Port | `5432` |
| Image | `pgvector/pgvector:pg17` |

**Important:** Replace `change_this_password` with your own database password. Use the same value in the environment configuration.

Verify that the container is running:

```bash
docker ps
```

Check database logs:

```bash
docker logs it-helpdesk-postgres
```

If the container already exists, start it instead of creating another one:

```bash
docker start it-helpdesk-postgres
```

### Step 3: Start Ollama

Start the Ollama application or service.

Download the embedding model if it is not already installed:

```bash
ollama pull nomic-embed-text
```

Check that Ollama is available:

```bash
ollama list
```

The application connects to Ollama at:

```text
http://localhost:11434
```

If Ollama is not running, embedding generation and vector search will not work correctly.

### Step 4: Configure Environment Variables

The application does not store database passwords, JWT secrets, or Groq API keys in the repository.

You must configure these environment variables:

| Variable | Description |
|---|---|
| `DB_USERNAME` | PostgreSQL username |
| `DB_PASSWORD` | PostgreSQL password |
| `JWT_SECRET` | Secret used to sign and validate JWTs |
| `GROQ_API_KEY` | API key for Groq chat generation |

#### Windows PowerShell

Run these commands in the same PowerShell terminal that you will use to start Spring Boot:

```powershell
$env:DB_USERNAME="helpdesk_user"
$env:DB_PASSWORD="your_actual_database_password"
$env:GROQ_API_KEY="your_groq_api_key"
```

Generate a secure JWT secret:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$rng.Dispose()
```

Verify that the variables are set without printing secret values:

```powershell
Test-Path Env:DB_USERNAME
Test-Path Env:DB_PASSWORD
Test-Path Env:JWT_SECRET
Test-Path Env:GROQ_API_KEY
```

Each command should return `True`.

These commands configure variables only for the current PowerShell session.

To persist them for your Windows user account:

```powershell
[Environment]::SetEnvironmentVariable("DB_USERNAME", $env:DB_USERNAME, "User")
[Environment]::SetEnvironmentVariable("DB_PASSWORD", $env:DB_PASSWORD, "User")
[Environment]::SetEnvironmentVariable("JWT_SECRET", $env:JWT_SECRET, "User")
[Environment]::SetEnvironmentVariable("GROQ_API_KEY", $env:GROQ_API_KEY, "User")
```

Open a new terminal after setting persistent variables.

#### macOS / Linux

Configure the variables in your terminal:

```bash
export DB_USERNAME="helpdesk_user"
export DB_PASSWORD="your_actual_database_password"
export JWT_SECRET="$(openssl rand -base64 32)"
export GROQ_API_KEY="your_groq_api_key"
```

These variables remain available in the current terminal session.

For persistence, add the exports to your shell profile, such as `~/.bashrc` or `~/.zshrc`. Keep secrets out of Git-tracked files.

### Step 5: Verify Application Configuration

The file:

```text
src/main/resources/application.properties
```

contains the application's configuration.

Important properties:

```properties
spring.application.name=it-helpdesk-agent

spring.datasource.url=jdbc:postgresql://localhost:5432/it_helpdesk_db
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}

server.port=8080

app.jwt.secret=${JWT_SECRET}
app.jwt.expiration=86400000

spring.ai.model.chat=openai
spring.ai.model.embedding=ollama

spring.ai.openai.base-url=https://api.groq.com/openai/v1
spring.ai.openai.api-key=${GROQ_API_KEY}
spring.ai.openai.chat.base-url=https://api.groq.com/openai/v1
spring.ai.openai.chat.api-key=${GROQ_API_KEY}
spring.ai.openai.chat.model=openai/gpt-oss-120b

spring.ai.ollama.base-url=http://localhost:11434
spring.ai.ollama.embedding.options.model=nomic-embed-text

spring.ai.vectorstore.pgvector.initialize-schema=true
spring.ai.vectorstore.pgvector.table-name=vector_store
spring.ai.vectorstore.pgvector.dimensions=768

spring.jpa.open-in-view=false
```

The application also configures a second PGVector store named `ticket_vector_store` in `VectorStoreConfig`.

You should not need to manually create the application's tables. Hibernate and Spring AI initialize the required database structures using the configured settings.

---

## Running the Application

### Step 1: Build the Project

The repository includes the Maven Wrapper, so a separate Maven installation is not required.

Windows:

```powershell
.\mvnw.cmd clean verify
```

macOS / Linux:

```bash
./mvnw clean verify
```

This compiles the application and executes the test suite.

### Step 2: Start Spring Boot

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

macOS / Linux:

```bash
./mvnw spring-boot:run
```

Wait until the logs show:

```text
Tomcat started on port 8080
Started ItHelpdeskAgentApplication
Successfully ingested 6 FAQs.
```

The FAQ count may change when the knowledge base is updated.

The application is now available at:

```text
http://localhost:8080
```

### Step 3: Open Swagger UI

Visit:

http://localhost:8080/swagger-ui/index.html

Swagger UI provides interactive API documentation and allows you to test endpoints.

OpenAPI JSON:

http://localhost:8080/v3/api-docs

### Step 4: Verify the Database

Check the running container:

```bash
docker ps
```

Connect to PostgreSQL:

```bash
docker exec -it it-helpdesk-postgres psql -U helpdesk_user -d it_helpdesk_db
```

List tables:

```sql
\dt
```

Exit:

```sql
\q
```

---

## API Documentation

Base URL:

```text
http://localhost:8080
```

All endpoints except registration and login require JWT authentication.

Send the access token using:

```http
Authorization: Bearer YOUR_ACCESS_TOKEN
```

### 1. Authentication APIs

| Method | Endpoint | Description | Access |
|---|---|---|---|
| POST | `/api/auth/register` | Register a new user | Public |
| POST | `/api/auth/login` | Authenticate a user | Public |

#### Register

```http
POST /api/auth/register
Content-Type: application/json
```

Request:

```json
{
  "name": "John Doe",
  "email": "john@example.com",
  "password": "password123"
}
```

#### Login

```http
POST /api/auth/login
Content-Type: application/json
```

Request:

```json
{
  "email": "john@example.com",
  "password": "password123"
}
```

Successful authentication returns an access token:

```json
{
  "accessToken": "YOUR_JWT_TOKEN",
  "tokenType": "Bearer",
  "expiresIn": 86400
}
```

Use `accessToken` in the Authorization header for protected endpoints.

### 2. FAQ and RAG APIs

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/faqs/search?question=...` | Semantic FAQ search |
| GET | `/api/faqs/ask?question=...` | Generate an answer using FAQ context |

Example:

```http
GET /api/faqs/ask?question=How%20do%20I%20connect%20to%20VPN
Authorization: Bearer YOUR_JWT_TOKEN
```

### 3. AI Chat API

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/ai/chat` | Chat with the AI helpdesk assistant |

Request:

```http
POST /api/ai/chat
Content-Type: application/json
Authorization: Bearer YOUR_JWT_TOKEN
```

```json
{
  "message": "My laptop keeps disconnecting from WiFi."
}
```

Other example messages:

```text
Can you check the status of ticket TKT-XXXXXXXX?
```

```text
I need access to Salesforce because I need to review customer records.
```

```text
My Outlook is not syncing. I need help.
```

### 4. Ticket APIs

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/tickets` | Create a ticket |
| GET | `/api/tickets/{referenceNumber}` | Retrieve an owned ticket |
| GET | `/api/tickets/{referenceNumber}/history` | Retrieve owned ticket history |

#### Create Ticket

```http
POST /api/tickets
Content-Type: application/json
Authorization: Bearer YOUR_JWT_TOKEN
```

```json
{
  "title": "Laptop Wi-Fi issue",
  "description": "My laptop disconnects from Wi-Fi frequently."
}
```

The authenticated user's identity is extracted from the JWT token.

### 5. User APIs

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/user/tickets` | Retrieve all tickets belonging to the authenticated user |

### 6. Admin APIs

All admin endpoints require the `ADMIN` role.

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/admin/tickets` | Retrieve all tickets |
| GET | `/api/admin/tickets?status=RAISED` | Filter tickets by status |
| GET | `/api/admin/tickets/{referenceNumber}` | Retrieve ticket details |
| PATCH | `/api/admin/tickets/{referenceNumber}/assignment` | Assign a ticket |
| PATCH | `/api/admin/tickets/{referenceNumber}/resolution-notes` | Add resolution notes |
| PATCH | `/api/admin/tickets/{referenceNumber}/status` | Update ticket status |
| GET | `/api/admin/tickets/{referenceNumber}/history` | Retrieve ticket history |
| POST | `/api/admin/tickets/{referenceNumber}/resolution-suggestion` | Generate AI resolution suggestion |
| GET | `/api/admin/tickets/{referenceNumber}/resolution-suggestions` | Retrieve suggestions |

Suggestion review endpoints:

| Method | Endpoint | Description |
|---|---|---|
| PATCH | `/api/admin/tickets/{referenceNumber}/resolution-suggestions/{suggestionId}/approve` | Approve suggestion |
| PATCH | `/api/admin/tickets/{referenceNumber}/resolution-suggestions/{suggestionId}/edit` | Edit and approve suggestion |
| PATCH | `/api/admin/tickets/{referenceNumber}/resolution-suggestions/{suggestionId}/reject` | Reject suggestion |

---

## Authentication and Authorization

The application uses Spring Security and JWT.

### Roles

| Role | Permissions |
|---|---|
| USER | Create tickets, view own tickets, use AI chat and FAQ endpoints |
| ADMIN | Manage all tickets, assign tickets, update status, add resolution notes, review AI suggestions |

### How Authentication Works

1. User registers or logs in.
2. Spring Security authenticates the user.
3. Passwords are verified using BCrypt.
4. The application generates a signed JWT.
5. The client sends the JWT with protected requests.
6. Spring Security validates the token.
7. Authorization rules check the user's role.

### Creating an Admin Account

Public registration always creates a `USER` account.

There is intentionally no public endpoint for registering as an administrator.

For local development, an administrator can be provisioned through a trusted database operation after registering an account.

Example SQL:

```sql
UPDATE app_users
SET role = 'ADMIN'
WHERE email = 'admin@example.com';
```

Replace the email with the account you registered.

Do not expose administrator privileges through public registration or client-side role selection.

---

## Ticket Lifecycle

Tickets follow a controlled lifecycle:

```text
RAISED
   |
   v
ASSIGNED
   |
   v
IN_PROGRESS
   |
   v
RESOLVED
   |
   v
CLOSED
```

Valid transitions:

| Current Status | Next Status |
|---|---|
| RAISED | ASSIGNED |
| ASSIGNED | IN_PROGRESS |
| IN_PROGRESS | RESOLVED |
| RESOLVED | CLOSED |
| CLOSED | No further transition |

Additional rules:

- Invalid transitions are rejected.
- Resolution notes must be added before a ticket can move to `RESOLVED`.
- Ticket status changes are recorded in ticket history.
- Assignment and reassignment events are recorded.
- Only administrators can manage ticket status and assignments.

---

## Project Structure

```text
it-helpdesk-agent/
│
├── .mvn/
│   └── wrapper/
│
├── src/
│   ├── main/
│   │   ├── java/com/tejas/ithelpdeskagent/
│   │   │   │
│   │   │   ├── config/
│   │   │   │   ├── AiConfig.java
│   │   │   │   ├── JwtConfig.java
│   │   │   │   ├── OpenApiConfig.java
│   │   │   │   ├── SecurityConfig.java
│   │   │   │   └── VectorStoreConfig.java
│   │   │   │
│   │   │   ├── controller/
│   │   │   │   ├── AdminTicketController.java
│   │   │   │   ├── AiChatController.java
│   │   │   │   ├── AuthController.java
│   │   │   │   ├── FaqSearchController.java
│   │   │   │   ├── TicketController.java
│   │   │   │   └── UserTicketController.java
│   │   │   │
│   │   │   ├── dto/
│   │   │   ├── entity/
│   │   │   ├── enums/
│   │   │   ├── exception/
│   │   │   ├── mapper/
│   │   │   ├── repository/
│   │   │   ├── security/
│   │   │   ├── service/
│   │   │   └── tool/
│   │   │
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── application.yml
│   │       └── knowledge-base/
│   │           └── faqs.json
│   │
│   └── test/
│       └── java/com/tejas/ithelpdeskagent/
│
├── .gitignore
├── mvnw
├── mvnw.cmd
└── pom.xml
```

### Important Packages

**config/**

Contains Spring configuration for AI clients, JWT, security, OpenAPI, and vector stores.

**controller/**

Contains REST API endpoints for authentication, tickets, FAQ search, AI chat, and administrator operations.

**service/**

Contains the application's business logic, including ticket management, FAQ ingestion, RAG, duplicate detection, and resolution suggestion generation.

**repository/**

Contains Spring Data JPA repositories for database access.

**entity/**

Contains the JPA entities mapped to PostgreSQL tables.

**security/**

Contains JWT-related services and authenticated user details.

**tool/**

Contains functions exposed to the AI model through Spring AI tool calling.

**knowledge-base/**

Contains the FAQ dataset used by the RAG pipeline.

---

## Running Tests

Run the complete test suite:

Windows:

```powershell
.\mvnw.cmd clean verify
```

macOS / Linux:

```bash
./mvnw clean verify
```

Run tests without cleaning:

```bash
./mvnw test
```

The test suite includes application, ticket service, integration, and AI resolution suggestion tests.

---

## Troubleshooting

### 1. Unable to Determine Hibernate Dialect

Typical error:

```text
Unable to determine Dialect without JDBC metadata
```

Possible causes:

- PostgreSQL container is not running.
- Incorrect database username.
- Incorrect database password.
- Database does not exist.
- Port `5432` is already occupied.
- Environment variables are missing.

Check:

```bash
docker ps
```

Check environment variables in PowerShell:

```powershell
Test-Path Env:DB_USERNAME
Test-Path Env:DB_PASSWORD
```

### 2. Missing JWT Secret

Typical issue:

```text
Could not resolve placeholder 'JWT_SECRET'
```

Configure the `JWT_SECRET` environment variable before starting Spring Boot.

### 3. Groq API Authentication Failure

Possible causes:

- Invalid API key.
- API key not configured.
- API access or model availability issue.
- Provider rate limit or service interruption.

Verify that `GROQ_API_KEY` is configured correctly.

Never paste API keys into source code or commit them to Git.

### 4. Ollama Connection Refused

Typical issue:

```text
Connection refused: localhost:11434
```

Check that Ollama is running:

```bash
ollama list
```

Verify the endpoint:

```text
http://localhost:11434
```

Download the embedding model:

```bash
ollama pull nomic-embed-text
```

### 5. Docker Port 5432 Already in Use

Another PostgreSQL service may already be running on port `5432`.

Check the port and stop the conflicting service, or configure the Docker container and application to use a different port consistently.

### 6. Application Starts but AI Requests Fail

Check all dependencies:

- PostgreSQL is running.
- Ollama is running.
- `nomic-embed-text` is installed.
- Groq API key is valid.
- Required environment variables are configured.

The backend can start successfully while an external AI provider is unavailable. Startup success alone does not prove that every AI workflow is operational.

### 7. Swagger UI Is Not Opening

Try:

```text
http://localhost:8080/swagger-ui/index.html
```

Check application logs for startup errors.

---

## Configuration Notes

### Database Schema

The application uses:

```properties
spring.jpa.hibernate.ddl-auto=update
```

This allows Hibernate to update the relational schema during development.

Spring AI initializes the PGVector tables.

### FAQ Knowledge Base

FAQ data is stored in:

```text
src/main/resources/knowledge-base/faqs.json
```

Each FAQ contains:

- `id`
- `category`
- `question`
- `answer`

Add or update FAQ entries using the same JSON structure.

### JWT Expiration

The configured token expiration is:

```properties
app.jwt.expiration=86400000
```

The value is in milliseconds.

This corresponds to 24 hours.

### Server Port

Default:

```properties
server.port=8080
```

Change this property if port `8080` is already in use.

### Local Development vs Production

The current configuration is intended for local development.

Before production deployment:

- Replace `ddl-auto=update` with managed database migrations.
- Disable SQL logging where appropriate.
- Restrict Swagger/OpenAPI access.
- Configure production-grade secrets.
- Configure HTTPS.
- Add appropriate CORS rules when a frontend is introduced.
- Add rate limiting and operational monitoring.
- Review database backups and access controls.

---

## Limitations and Future Improvements

The current project is a backend implementation intended for local development and further extension.

Potential improvements include:

- Angular frontend for users and administrators.
- Docker Compose for one-command infrastructure setup.
- Production deployment configuration.
- Database migration management with Flyway or Liquibase.
- More extensive FAQ knowledge base.
- Improved AI response grounding and source validation.
- Better observability and structured logging.
- Rate limiting and API monitoring.
- Automated deployment pipeline.
- More comprehensive security and integration tests.

### Important Functional Boundaries

- The included FAQ dataset is a small demonstration knowledge base.
- Chat generation requires an available Groq API key and network access.
- Embeddings are generated locally through Ollama.
- Submitting an application access request creates a ticket; it does not grant access.
- AI resolution suggestions require administrator review.
- The current repository does not include an Angular frontend.
- Direct REST ticket creation does not currently run semantic duplicate detection.

---

## Contributing

Contributions and improvements are welcome.

1. Fork the repository.
2. Create a feature branch.
3. Implement and test your changes.
4. Submit a pull request with a clear description.

---

## License

No open-source license has been added yet. Unless a license is added, the repository remains subject to the default copyright rules. Do not assume it is freely reusable.

---

## Author

**Tejas Pande**

GitHub: https://github.com/tejaspande1211

Project Repository: https://github.com/tejaspande1211/it-helpdesk-agent
