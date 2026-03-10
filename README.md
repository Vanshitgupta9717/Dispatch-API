# Deloitte Smart City Dispatch Matrix 🟢

![Java](https://img.shields.io/badge/Java-11%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Javalin](https://img.shields.io/badge/Javalin-Framework-D22128?style=for-the-badge)
![Architecture](https://img.shields.io/badge/Architecture-Event--Driven-86BC25?style=for-the-badge)

**Candidate:** [Vanshit Gupta] | **Track:** Java & API Development | **Contact:** [Vanshitgupta9717@gmail.com]

## ⚡ The Product
A production-ready Backend API and SaaS Command Center Dashboard designed for large-scale municipal dispatch. Instead of a basic CRUD application, this project simulates a live, event-driven environment featuring an **autonomous geo-routing algorithm**, multi-agent deployment, granular SLA lifecycle tracking, and live telemetry data.

## 🏗️ Enterprise Architecture Highlights
- **Concurrency & Thread Safety:** Utilizes `ConcurrentHashMap` to maintain state integrity across simultaneous REST API calls.
- **Asynchronous Workflow Engine:** A detached background Java thread dynamically handles field agent shifts, granular job progression (e.g., "Pouring Asphalt" -> "Quality Inspection"), and precise timestamping without blocking the main HTTP thread.
- **Dynamic Multi-Agent Routing:** The Dispatch endpoint (`POST /api/dispatch/assign/{id}?workers=N`) utilizes Java Streams to filter >900 field agents by geographic bounds, active shift status, and skill-match, dynamically allocating the exact workforce required for the crisis.
- **Rich Telemetry & Reporting:** Captures highly specific location data (Coordinates, Landmarks, Areas) and features fully native export endpoints for business reporting (`.csv`, `.xls`, and `.json`).

## 🚀 Interactive Deployment (Zero Setup)
1. Hit **Run** on this Replit workspace. The server will boot on port 8080.
2. The Webview will immediately serve the **Live Command Center UI**.
3. **Test the Logic:** Adjust the required agent count on any `PENDING` incident and click **Dispatch**. Watch the backend assign the agents, lock in an SLA deadline, and autonomously simulate the resolution workflow in real-time.

## 📡 Core API Endpoints
* `GET /api/system/analytics` - Live aggregates of system health and workforce distribution.
* `GET /api/incidents` - Live incident database sorted by priority and resolution state.
* `POST /api/dispatch/assign/{id}` - Triggers the algorithmic routing engine.
* `GET /api/reports/excel` - Native MS Excel XML generator for downstream data analysis.