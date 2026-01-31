# Distributed Task Processing System

A robust, scalable, and distributed system for processing background jobs asynchronously. Built with **Spring Boot**, **Redis**, and **MySQL**, this system handles long-running tasks like CSV exports and email notifications with retry logic and extensive status tracking.

![Status](https://img.shields.io/badge/Status-Active-brightgreen)
![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.2-green)
![Docker](https://img.shields.io/badge/Docker-Compose-blue)

## 🏗️ Architecture

The system consists of a REST API for job submission, a Redis-backed queue for message brokering, and worker instances for processing tasks.

```mermaid
graph LR
    Client[Client / Postman] -->|HTTP POST /jobs| API[API Service]
    API -->|Save Metadata| DB[(MySQL Database)]
    API -->|Push Task| Redis[(Redis Queue)]
    
    subgraph Workers
    Worker[Job Worker]
    end
    
    Redis -->|Pop Task| Worker
    Worker -->|Update Status| DB
    Worker -->|Send Email| SMTP[MailHog / SMTP]
    Worker -->|Write File| FS[File System / Volume]
```

### Key Components
- **API Service**: Accepts job requests and provides status updates.
- **Job Worker**: Consumes tasks from Redis and executes them (supports retries).
- **MySQL**: Persistent storage for job metadata (status, payload, result).
- **Redis**: High-performance message broker.
- **MailHog**: Development SMTP server for testing email functionality.

---

## 🚀 Getting Started

### Prerequisites
- **Docker** and **Docker Compose** installed.
- (Optional) **Java 17** if running outside containers.

### Installation & Run

1. **Clone the repository** (if you haven't already).
2. **Configure Environment**:
   Check `.env` file.
   ```bash
   cp .env.example .env
   ```
3. **Start the System**:
   ```bash
   docker-compose up --build -d
   ```
   The `-d` flag runs containers in detached mode (background).

### Docker Management Requests

| Action | Command |
| :--- | :--- |
| **Check Logs** | `docker-compose logs -f` (Follows all logs) |
| **Check Specific Log** | `docker-compose logs -f app` or `docker-compose logs -f worker` |
| **Stop System** | `docker-compose down` |
| **Clean Up** | `docker-compose down -v` (Removes volumes/database data) |

---

## 📚 API Documentation & Postman Gallery

All examples below assume the server is running on `http://localhost:3000`.

### 1. Health Check
Verify the application is running correctly.

- **URL**: `http://localhost:3000/actuator/health`
- **Method**: `GET`

<img src="screenshots/health_check.png" width="450" alt="Health Check Response">

**Response**:
```json
{
  "status": "UP"
}
```

### 2. Create Job - CSV Export
Submit a request to generate a CSV file.

- **URL**: `http://localhost:3000/jobs`
- **Method**: `POST`
- **Headers**: `Content-Type: application/json`

**Body**:
```json
{
  "type": "CSV_EXPORT",
  "priority": "default",
  "payload": {
    "data": [
      {"id": 1, "name": "Siri", "email": "siri19@gmail.com"},
      {"id": 2, "name": "nethi", "email": "nethi@gmail.com"}
    ]
  }
}
```

<img src="screenshots/create_csv_job.png" width="450" alt="Create CSV Job">


### 3. Create Job - Email Send
Submit a request to send an email.

- **URL**: `http://localhost:3000/jobs`
- **Method**: `POST`

**Body**:
```json
{
  "type": "EMAIL_SEND",
  "priority": "high",
  "payload": {
    "to": "Sirinethikonda@gamil.com",
    "subject": "System Alert",
    "body": "This email is about Ur Job offer letter."
  }
}
```

<img src="screenshots/create_email_job.png" width="450" alt="Create Email Job">


### 4. Get Job Status
Check the progress or result of a specific job.

- **URL**: `http://localhost:3000/jobs/{job_id}`
- **Method**: `GET`

**CSV Export Completed**:
```json
{
  "id": "de386698...",
  "status": "COMPLETED",
  "type": "CSV_EXPORT",
  "result": "{\"filePath\": \"/app/output/...csv\"}"
}
```
<img src="screenshots/get_csv_job_status.png" width="450" alt="Get CSV Job Status">

#### 📂 Accessing Generated Files
For `CSV_EXPORT` jobs, the file path returned (e.g., `/app/output/...`) refers to the container path. 
This is mapped to your local `output` directory in the project root.

- **Container Path**: `/app/output/filename.csv`
- **Local Host Path**: `./output/filename.csv`

**Email Send Completed**:
```json
{
  "id": "cae50a3c...",
  "status": "COMPLETED",
  "type": "EMAIL_SEND",
  "result": "{\"messageId\": \"...\"}"
}
```
<img src="screenshots/get_email_job_status.png" width="450" alt="Get Email Job Status">


---

## 🔍 System Monitoring & Testing Views

### Email Verification (MailHog)
View sent emails at `http://localhost:8025`.

| Inbox View | Email Content |
|:---:|:---:|
| <img src="screenshots/mailhog_inbox.png" width="300"> | <img src="screenshots/mailhog_content.png" width="300"> |

### Redis Queue Monitoring
Directly inspecting the Redis headers and queue length.

**Queue Length & Monitor**:
<img src="screenshots/redis_queue_len.png" width="450" alt="Redis Queue Length">
<img src="screenshots/redis_monitor.png" width="450" alt="Redis Monitor">

### Database Inspection (Failed Jobs)
Example of how failed jobs are recorded in the database with retry attempts.

<img src="screenshots/db_failed_jobs.png" width="600" alt="Failed Jobs in DB">

---

## 📂 Project Structure

```
├── src/main/java/com/example/distributedtask
│   ├── controller/   # REST Controllers
│   ├── service/      # Business Logic (JobService, JobWorker)
│   ├── entity/       # JPA Entities (Job)
│   └── config/       # Redis & App Config
├── docker-compose.yml # Service orchestration
├── output/            # Generated files (Mapped volume)
└── screenshots/       # Documentation images
```

## 🛠 Troubleshooting

- **Redis Connection Error**: Ensure the redis service is healthy.
- **Database Error**: Check `docker-compose` logs for MySQL initialization.
- **Port Conflict**: Change `API_PORT` in `.env` if `3000` is taken.
