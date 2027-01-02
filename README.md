# Grader-RS — Automated Code Grading Platform

A distributed automated code grading system built with **Spring Boot**, **React**, **RabbitMQ**, **PostgreSQL**, and **Kubernetes (`kind` + Calico)**. Untrusted student code (Java 21 & Python 3) is executed inside isolated, network-blocked ephemeral Kubernetes Pods with strict CPU, memory, disk, and time limits.

---

## 1. Big Picture & How Components Talk to Each Other

```text
  [React Frontend]  <── REST (JWT) + WebSocket (STOMP /ws) ──>  [grader-backend (Spring Boot)]
                                                                       │          │
                                                                 PostgreSQL    RabbitMQ
                                                                 (Flyway)    ┌─┴───────────────────┐
                                                                             │ submission.queue    │ (job dispatch)
                                                                             │ submission.status.* │ (RUNNING updates)
                                                                             │ submission.result.* │ (final verdicts)
                                                                             │ submission.dlq      │ (failed after 3 retries)
                                                                             └─┬───────────────────┘
                                                                               ▼
                                                                 [grader-worker (Stateless)]
                                                                               │ Fabric8 K8s Client
                                                                               ▼
                                                               [Kubernetes Cluster (kind + Calico)]
                                                                 └─ Namespace: grader
                                                                    ├─ NetworkPolicy: deny-all-grader-traffic
                                                                    ├─ ConfigMap: grading-{subId}-{runId}-input
                                                                    └─ K8s Job / Pod (grader-runner:dev)
```

### End-to-End Flow of a Submission
1. **Student submits code** on the React frontend (`POST /api/submissions`).
2. **`grader-backend`** validates deadline/attempt limits, saves the `Submission` & `GradingRun` (`QUEUED`) in **PostgreSQL**, and publishes a `GradingJobRequest` JSON message to RabbitMQ (`submission.queue`).
3. **`grader-worker`** (stateless, 8 concurrent consumers, **no DB access**) pulls the job from `submission.queue`, sends a `RUNNING` event to `submission.status.queue`, creates a Kubernetes **ConfigMap** (containing `/input/request.json`) and a **Kubernetes Job** in the `grader` namespace.
4. **`grader-runner`** runs inside the ephemeral Pod with:
   - **No network access** (enforced by Calico `NetworkPolicy`),
   - **Non-root UID 1000**, **read-only root filesystem**, **all Linux capabilities dropped**,
   - **Hard limits**: 1 vCPU, 512Mi RAM, 50Mi `/tmp`, 30s Job timeout.
   It reads `/input/request.json`, compiles/runs the student's code against each test case, and prints the JSON result to `stdout`.
5. **`grader-worker`** reads the Pod logs (or detects `OOMKilled` / `DeadlineExceeded`), cleans up the Job & ConfigMap, and publishes the result to `submission.result.queue` (retrying up to 3 times before routing to `submission.dlq` on infrastructure errors).
6. **`grader-backend`** consumes `submission.status.queue` and `submission.result.queue`, updates PostgreSQL, and pushes real-time status/verdict updates over **STOMP WebSocket** (`/topic/submissions/{id}`) to the frontend.

> See visual architecture diagrams in [`docs/architecture/`](docs/architecture/) and the database ERD in [`docs/database.puml`](docs/database.puml).

---

## 2. Project File Structure

```text
grader-rs/
├── src/                        # grader-backend: Spring Boot REST API, JWT Auth, WebSocket, PostgreSQL, RabbitMQ
│   └── main/
│       ├── java/com/example/demo/
│       │   ├── auth/           # Login, JWT generation, refresh tokens
│       │   ├── security/       # Spring Security RBAC (ADMIN, LECTURER, STUDENT)
│       │   ├── websocket/      # STOMP WebSocket config (/ws)
│       │   ├── course/         # Courses, leaderboard, CSV export
│       │   ├── assignment/     # Assignments, starter/driver code, comparison modes
│       │   ├── test/           # Public & hidden test cases
│       │   ├── submission/     # Submission endpoints & attempt/deadline checks
│       │   ├── gradingrun/     # Grading run history (supports regrading)
│       │   ├── submissiontest/ # Per-test-case execution results
│       │   ├── admin/          # Admin overview & user management
│       │   └── rabbitmq/       # SubmissionProducer, StatusConsumer, ResultConsumer
│       └── resources/
│           ├── application.properties
│           └── db/             # Flyway SQL migrations
│
├── grader-worker/              # Stateless Spring Boot worker: RabbitMQ consumer -> K8s Job orchestrator
│   └── src/main/java/com/example/grader_worker/
│       ├── config/             # KubernetesConfig & KubernetesJobService (Pod security, NetworkPolicy, OOM/TLE)
│       ├── rabbitmq/           # SubmissionConsumer (8 threads, retry + DLQ) & ResultProducer
│       └── grading/            # Orchestration logic
│
├── grader-runner/              # Sandbox image (Java 21 + Python 3 + GNU time) — no DB/MQ/network
│   ├── Dockerfile.grader-runner.yaml
│   └── src/main/java/com/example/runner/
│       ├── Main.java           # Reads /input/request.json, prints JSON result to stdout
│       └── GradingService.java # Compiles & runs student code per test case, compares output
│
├── frontend/                   # React 19 + TypeScript + Vite + CodeMirror + STOMP WebSocket client
│   ├── src/
│   ├── Dockerfile              # Nginx serving ./frontend/dist
│   └── nginx.conf
│
├── docs/
│   ├── architecture/           # System architecture & data-flow diagrams (.puml / .png)
│   ├── database.puml           # Database schema ERD
│   ├── adr/                    # Architecture Decision Records
│   ├── seed/                   # Demo seed script (seed_demo.py), burst test, security demo
│   └── specs/                  # Feature specs & plans
│
├── docker-compose.dev.yaml     # Runs backend, PostgreSQL, pgAdmin (optional), RabbitMQ, frontend
├── kind-config.yaml            # Local Kubernetes cluster config (disables default CNI for Calico)
└── .env.example                # Template for backend environment variables
```

---

## 3. Prerequisites

Install these tools before starting:

- **Docker** & **Docker Compose** (running)
- **Java 21 (JDK)** (needed to run `grader-worker` locally; Maven wrapper `./mvnw` is included)
- **Node.js 20+** & **npm** (for the React frontend)
- **`kubectl`** — [Install kubectl](https://kubernetes.io/docs/tasks/tools/)
- **`kind`** (Kubernetes in Docker) — [Install kind](https://kind.sigs.k8s.io/docs/user/quick-start/#installation)
- **Python 3** *(optional)* — for running the demo seed script (`docs/seed/seed_demo.py`)

### Quick install of `kind` & `kubectl` (Linux x86_64)
```bash
# Install kind
curl -Lo ./kind https://kind.sigs.k8s.io/dl/v0.27.0/kind-linux-amd64
chmod +x ./kind
sudo mv ./kind /usr/local/bin/kind

# Install kubectl
curl -LO "https://dl.k8s.io/release/$(curl -L -s https://dl.k8s.io/release/stable.txt)/bin/linux/amd64/kubectl"
chmod +x kubectl
sudo mv kubectl /usr/local/bin/kubectl
```

---

## 4. First-Time Setup (After Cloning)

### Step 1: Clone & create `.env`
```bash
git clone <your-repo-url>
cd grader-rs
cp .env.example .env
```
The default values in `.env.example` already match `docker-compose.dev.yaml` (`postgres` / `password`, RabbitMQ `guest` / `guest`).

### Step 2: Create the `kind` Kubernetes cluster + Calico CNI
`kind-config.yaml` disables kind's default CNI (`kindnet`) because kindnet does **not** enforce Kubernetes `NetworkPolicy`. We install **Calico** so student Pods are actually blocked from accessing the internet and local services.

```bash
# 1. Create the cluster named "grader"
kind create cluster --config kind-config.yaml

# 2. Install Calico CNI
kubectl apply -f https://raw.githubusercontent.com/projectcalico/calico/v3.29.1/manifests/calico.yaml

# 3. Wait until Calico & CoreDNS pods are Running (takes ~1-2 min)
kubectl get pods -n kube-system -w
# Press Ctrl+C once all pods show 1/1 Running

# 4. Create the "grader" namespace (required by grader-worker)
kubectl create namespace grader
```

### Step 3: Build & load the `grader-runner:dev` image into `kind`
`grader-worker` launches Pods using the local image `grader-runner:dev`, so it must be built and loaded into the `kind` cluster:

```bash
docker build -t grader-runner:dev -f grader-runner/Dockerfile.grader-runner.yaml ./grader-runner
kind load docker-image grader-runner:dev --name grader
```

### Step 4: Build the frontend
`docker-compose.dev.yaml` mounts `./frontend/dist` into Nginx, so build it once first:

```bash
cd frontend
npm install
npm run build
cd ..
```

### Step 5: Start Backend, PostgreSQL, RabbitMQ, and Frontend
```bash
docker compose -f docker-compose.dev.yaml up -d
```
*(Optional)* To also start **pgAdmin** on port `5050`:
```bash
docker compose -f docker-compose.dev.yaml --profile tools up -d
```

### Step 6: Start `grader-worker` locally
`grader-worker` runs on your host machine so it automatically uses your `~/.kube/config` to talk to the `kind` cluster and connects to RabbitMQ on `localhost:5672`:

```bash
cd grader-worker
./mvnw spring-boot:run
```
On startup, `grader-worker` automatically creates the `deny-all-grader-traffic` NetworkPolicy in namespace `grader` and starts 8 RabbitMQ consumer threads.

### Step 7: Seed demo data *(optional)*
Once `grader-backend` is up on port `8080`, populate sample courses, assignments, test cases, and users:

```bash
python3 docs/seed/seed_demo.py
```

---

## 5. Service URLs & Demo Accounts

| Service | URL | Credentials |
| :--- | :--- | :--- |
| **Frontend (Nginx)** | `http://localhost` | — |
| **Backend API** | `http://localhost:8080` | — |
| **RabbitMQ Management** | `http://localhost:15672` | `guest` / `guest` |
| **PostgreSQL** | `localhost:5432` (db: `grader`) | `postgres` / `password` |
| **pgAdmin** *(with `--profile tools`)* | `http://localhost:5050` | `demo@example.com` / `secret` |

### Seeded Accounts (after `seed_demo.py`)
| Role | Username | Password |
| :--- | :--- | :--- |
| **Admin** | `admin` | `admin123` |
| **Lecturer** | `lan.pham` | `demo1234` |
| **Student** | `minh.tran` | `demo1234` |

---

## 6. Daily Development Tips

- **Frontend hot reload:** Instead of rebuilding `frontend/dist` after every UI edit, run `cd frontend && npm run dev` (Vite dev server) while backend runs on `localhost:8080`.
- **After editing `grader-runner`:** Rebuild and reload the image into `kind` so new Pods pick up your changes:
  ```bash
  docker build -t grader-runner:dev -f grader-runner/Dockerfile.grader-runner.yaml ./grader-runner
  kind load docker-image grader-runner:dev --name grader
  ```
- **Inspecting K8s grading pods & policies:**
  ```bash
  kubectl get pods -n grader -w
  kubectl get networkpolicy -n grader
  ```
- **Viewing backend logs:**
  ```bash
  docker compose -f docker-compose.dev.yaml logs -f grader-backend
  ```
- **Stopping everything:**
  ```bash
  docker compose -f docker-compose.dev.yaml down
  # To delete the kind cluster completely:
  kind delete cluster --name grader
  ```
