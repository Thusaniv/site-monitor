# 100 Site Health & Login Monitor

![Java](https://img.shields.io/badge/Java-21%20LTS-orange?style=for-the-badge&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen?style=for-the-badge&logo=springboot)
![SQLite](https://img.shields.io/badge/Database-SQLite-blue?style=for-the-badge&logo=sqlite)
![Tailwind CSS](https://img.shields.io/badge/UI-Tailwind%20CSS-38B2AC?style=for-the-badge&logo=tailwind-css)
![Platform](https://img.shields.io/badge/Platform-Windows%20.exe-0078D6?style=for-the-badge&logo=windows)

A lightweight, high-concurrency local monitoring system built with **Java 21 Virtual Threads** and **Spring Boot 3**. Designed to verify server reachability **and** perform real multi-step form logins across **100+ websites** every 5 minutes in parallel — packaged as a standalone Windows `.exe` with a modern web dashboard.

---

## Why This Exists

Generic uptime tools only check if a URL returns `HTTP 200`, which misses broken authentication, expired sessions, or backend database failures behind a login screen. Cloud synthetic monitoring tools that test real logins charge $5–$15 per site per month.

**Site Monitor** runs 100% locally on your machine:
- Keeps all website credentials **private** in a local SQLite database (`sitemonitor.db`).
- Uses **Java 21 Virtual Threads** to check 100+ sites concurrently in ~10–15 seconds.
- Automatically extracts hidden CSRF tokens (`_token`, `csrf_token`, `__VIEWSTATE`, `nonce`) and submits real browser-like form logins.

---

## Key Features

- **Concurrent Virtual Thread Engine**: Checks 100+ websites simultaneously every 5 minutes (`300,000 ms`) without blocking or high RAM usage.
- **Automated Form Login Verification**:
  - Fetches the login page, preserves session cookies via `CookieManager`, and parses HTML forms with Jsoup.
  - Auto-detects username/email fields, password fields, hidden CSRF tokens, and submit buttons.
  - Verifies login success via custom expected keywords, page titles, session cookies, or post-login redirects.
- **Clear Health Classification**:
  - 🟢 **Healthy**: Server is up and login succeeded.
  - 🟡 **Login Failed**: Server responded, but authentication or keyword verification failed.
  - 🔴 **Down (Needs Restart)**: Connection timed out, refused, or returned `HTTP 5xx`.
- **Interactive Web Dashboard (`http://localhost:8080`)**:
  - Filter by status (`All`, `Healthy`, `Login Failed`, `Down`).
  - **Add**, **Edit**, **Delete**, and **Test Now** per site, or **Check All Now**.
  - **Bulk CSV Import** to onboard 100 sites in one upload.
- **Zero-Dependency Windows `.exe`**: Bundle the app and a trimmed JRE into a native Windows installer/executable using JDK `jpackage`.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & Concurrency** | Java 21 LTS (Virtual Threads / Project Loom) |
| **Backend Framework** | Spring Boot 3.2.5 (Web, Data JPA, Scheduling) |
| **HTTP & Cookie Engine** | Java `java.net.http.HttpClient` + `CookieManager` |
| **HTML & Form Parser** | Jsoup 1.17.2 |
| **Database** | SQLite (`sqlite-jdbc` + Hibernate Community Dialects) |
| **Frontend** | Thymeleaf (Modular Fragments) + Tailwind CSS + Vanilla JS |
| **Packaging** | Maven + JDK `jpackage` |

---

## Project Structure

```text
site-monitor/
├── pom.xml                                    # Maven dependencies & Java 21 build config
├── run.ps1                                    # PowerShell runner (auto-downloads portable Maven if missing)
├── package-exe.bat                            # Builds executable JAR and packages Windows .exe via jpackage
├── sites-sample.csv                           # Sample CSV template for bulk importing sites
└── src/main/
    ├── java/com/monitor/
    │   ├── SiteMonitorApplication.java        # Spring Boot entry point (@EnableScheduling)
    │   ├── controller/
    │   │   └── DashboardController.java       # Dashboard routes, CRUD, CSV import, manual triggers
    │   ├── model/
    │   │   ├── Site.java                      # JPA entity for monitored websites & diagnostics
    │   │   └── SiteStatus.java                # HEALTHY, LOGIN_FAILED, DOWN, PENDING
    │   ├── repository/
    │   │   └── SiteRepository.java            # Spring Data JPA repository
    │   └── service/
    │       ├── WebsiteCheckerService.java     # HttpClient + Jsoup login & health check engine
    │       └── SiteScheduler.java             # 5-minute virtual-thread scheduler
    └── resources/
        ├── application.yml                    # Server port, SQLite config, virtual threads, intervals
        └── templates/
            ├── index.html                     # Main dashboard layout
            └── fragments/
                ├── header.html                # Top bar & global action buttons
                ├── metrics.html               # Status summary cards & filters
                ├── table.html                 # Monitored sites table
                └── modals.html                # Add, Edit, and CSV Import modals
```

---

## Getting Started

### Prerequisites
- **JDK 21** (Ensure `java` and `javac` are on your `PATH`)
- **Apache Maven** *(Optional — `run.ps1` automatically downloads a portable copy if `mvn` is not installed)*

### 1. Clone the Repository
```bash
git clone https://github.com/Thusaniv/site-monitor.git
cd site-monitor
```

### 2. Run in Development Mode
**Using PowerShell (Recommended on Windows):**
```powershell
.\run.ps1
```
**Or using Maven directly:**
```bash
mvn clean spring-boot:run
```

### 3. Open the Dashboard
Navigate to **[http://localhost:8080](http://localhost:8080)** in your browser.

---

## Bulk Importing 100 Sites (CSV)

Click **Import 100 Sites (CSV)** in the dashboard and upload a `.csv` file matching `sites-sample.csv`:

```csv
name,url,loginUrl,username,password,expectedKeyword
Production Portal,https://example.com,https://example.com/login,admin@domain.com,SecretPass123,Dashboard
Billing Server,https://billing.example.com,https://billing.example.com/auth,admin@domain.com,BillingSecretPass,Logout
```

- `loginUrl` is optional if the homepage itself has the login form.
- `expectedKeyword` can be any text or `<title>` present after a successful login (e.g., `Dashboard`, `Logout`, or your app title).

---

## Building the Standalone Windows `.exe`

Run the included packaging script from the project root:

```powershell
.\package-exe.bat
```

This compiles the Spring Boot fat JAR and uses `jpackage` to produce a standalone Windows `SiteMonitor.exe` with a Start Menu entry and Desktop shortcut.

---

## Configuration

Edit `src/main/resources/application.yml` to customize check intervals or timeouts:

```yaml
monitor:
  check-interval-ms: 300000   # 5 minutes (300,000 ms)
  timeout-seconds: 15         # Max wait time per site
```

---

## Security Note

Your local `sitemonitor.db` file stores your monitored site credentials and is excluded from version control via `.gitignore`. Never commit `.db` files to a public repository.
