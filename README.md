<div align="center">
  <img src="docs/assets/STOLOGO.png" alt="Stochastik Live Emblem" width="210" />
  <h1>Stochastik Live 🎲📊</h1>
  <p><strong>Real-Time Classroom Probability & Statistics</strong></p>

[![CI](https://github.com/0xAdlerauge/stochastik-live/actions/workflows/ci.yml/badge.svg)](https://github.com/0xAdlerauge/stochastik-live/actions/workflows/ci.yml)
[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Javalin 6](https://img.shields.io/badge/Javalin-6.4-0082B4)](https://javalin.io/)
[![License: MIT](https://img.shields.io/badge/License-MIT-34d399.svg)](LICENSE)

<h3> <a href="https://stochastik-live.onrender.com">Launch Live App (stochastik-live.onrender.com)</a></h3>
</div>

<table>
  <tr>
    <td width="260" align="center">
      <img src="docs/assets/STOTAROT.png" alt="Stochastik Live Tarot Card" width="230" />
    </td>
    <td>
      <strong>Stochastik Live</strong> is a real-time, zero-registration interactive web application and PWA designed for teaching probability and statistics in European classrooms and universities.<br><br>
      Instructors launch an ephemeral experiment room and project an instant QR code; students scan it from their mobile browsers and submit live trials over WebSockets while the entire class watches empirical frequencies converge toward theoretical distributions.
    </td>
  </tr>
</table>

---

## Key Features

* **Dual Role Experience (`Host` vs. `Student`):**
    * **Instructor (Projector View):** Auto-generated SVG QR code, room lock/pause toggle (`X-Host-Token` authenticated), toggleable theoretical reference values (allowing students to hypothesize before revealing theory), and Excel-ready UTF-8 BOM CSV export.
    * **Student (Mobile Controller):** Touch-first interactive controls (3D CSS coin flip, interactive 3-door Monty Hall game, `MM-DD` birthday picker, animated urn) with haptic feedback.
* **Privacy-First Ephemeral Architecture:** No user accounts, cookies, or persistent databases. Sessions live strictly in memory with granular per-room locking and automatic TTL eviction ([ADR-001](docs/architecture/ADR-001-ephemeral-sessions-and-privacy.md)).
* **European Multi-Language UI (i18n):** Instant client-side switching with SVG flags in **English (`EN`)**, **Spanish (`ES`)**, **German (`DE`)**, **French (`FR`)**, and **Polish (`PL`)**.
* **Zero-Build PWA Frontend:** Self-contained HTML5/CSS3/Vanilla JS (`manifest.json` + animated mathematical SVG background) served directly by Javalin.

---

## 🏛 System Architecture

The application enforces strict separation between the pure statistical domain (`stochastik.domain`) and the HTTP/WebSocket transport layer (`stochastik.web`).

```mermaid
flowchart LR
    subgraph Clients["Classroom Clients"]
        T["🖥️ Instructor Browser<br/>(Projector + Host Token)"]
        S["📱 Student Browsers<br/>(Mobile / QR Join)"]
    end

    subgraph Web["stochastik.web (Javalin 6)"]
        REST["REST API<br/>POST /api/sessions<br/>POST /toggle-lock<br/>GET /export.csv"]
        WS["WebSocket Hub<br/>/ws/sessions/{code}"]
    end

    subgraph Domain["stochastik.domain (Pure Java 21)"]
        REG["SessionRegistry<br/>(ConcurrentHashMap + TTL Evictor)"]
        SES["ClassroomSession<br/>(Per-Room Lock)"]
        ENG["ExperimentEngine<br/>• CoinFlipEngine<br/>• MontyHallEngine<br/>• BirthdayParadoxEngine<br/>• ConfigurableUrnEngine"]
    end

    T -- "HTTP POST / CSV" --> REST
    T <-- "WS Broadcast" --> WS
    S <-- "WS TrialInput / Snapshot" --> WS
    REST --> REG
    WS --> REG
    REG --> SES
    SES --> ENG
```

### Architecture Decision Records & Diagrams

* [Class Diagram](docs/architecture/class-diagram.md)
* [Live Trial Sequence Diagram](docs/architecture/sequence-diagram.md)
* [ADR-001: Ephemeral in-memory sessions & privacy](docs/architecture/ADR-001-ephemeral-sessions-and-privacy.md)
* [ADR-002: Per-session locking & injectable Clock](docs/architecture/ADR-002-session-concurrency.md)
* [ADR-003: Domain decoupling](docs/architecture/ADR-003-domain-decoupling.md)
* [Changelog](CHANGELOG.md)

---

## Mathematical Models & Formulas

### 1. Biased / Fair Coin Flip (`coin-flip`)

Demonstrates the Law of Large Numbers and asymptotic confidence estimation for a Bernoulli parameter $p \in [0, 1]$ across $n$ independent trials with $k$ observed heads:

$$
\hat{p} = \frac{k}{n}, \qquad
\text{CI}_{95\%} = \left[ \max\left(0,\, \hat{p} - z_{0.975}\sqrt{\frac{\hat{p}(1-\hat{p})}{n}}\right),\; \min\left(1,\, \hat{p} + z_{0.975}\sqrt{\frac{\hat{p}(1-\hat{p})}{n}}\right) \right]
$$

where $z_{0.975} \approx 1.959964$.

### 2. Monty Hall Problem (`monty-hall`)

Simulates the classic conditional probability paradox over 3 doors (1 car, 2 goats), comparing the two pure strategies:

$$
P(\text{Win} \mid \text{Stay}) = \frac{1}{3} \approx 33.33\%, \qquad
P(\text{Win} \mid \text{Switch}) = \frac{2}{3} \approx 66.67\%
$$

### 3. Birthday Paradox (`birthday-paradox`)

Collects anonymous (month, day) pairs (discarding birth year and personal identifiers) over a 365-day calendar ($N = 365$, normalizing Feb 29 to Feb 28). For $n$ submitted students, the theoretical probability of at least one shared birthday is:

$$
P(\text{Collision} \mid n) = 1 - \prod_{i=0}^{n-1} \frac{365 - i}{365} \quad (\text{for } n \le 365,\; 1 \text{ otherwise})
$$

### 4. Configurable Urn / Die (`configurable-urn`)

Models discrete categorical sampling from an initial multiset of size $M$ containing $m_c$ items of category $c$:

* **With replacement:** Independent multinomial trials with constant probability $P(X = c) = \dfrac{m_c}{M}$.
* **Without replacement:** Sequential hypergeometric depletion, where the remaining inventory updates after every draw until $M_{\text{remaining}} = 0$.

---

## Running Locally & Deployment

### Prerequisites

* Java 21 (JDK 21+)
* Maven 3.9+ (or the included `./mvnw` wrapper)

### Run Tests & Start Server

```bash
# Execute all unit & WebSocket integration tests
mvn test

# Start the server on http://localhost:8080
mvn compile exec:java -Dexec.mainClass="stochastik.web.StochastikServer"
```

### Build Fat-JAR & Docker Image

```bash
mvn package
docker build -t stochastik-live .
docker run -p 8080:8080 stochastik-live
```

---

## 📁 Project Structure 

```text
stochastik-live/
├── .github/workflows/ci.yml          # Automated JDK 21 Maven test pipeline
├── docs/
│   ├── architecture/                 # ADRs, UML class & sequence diagrams
│   └── assets/                       # Project emblem & tarot card artwork
├── src/main/java/stochastik/
│   ├── domain/experiment/            # Pure statistical engines & metrics records
│   ├── domain/session/               # Thread-safe room registry & TTL lifecycle
│   └── web/                          # Javalin HTTP/WebSocket server & DTOs
├── src/main/resources/public/
│   ├── index.html                    # Self-contained i18n PWA (Host & Student UIs)
│   └── manifest.json                 # Web App Manifest
└── src/test/java/stochastik/         # Deterministic domain & WebSocket E2E tests
```

---

## 📄 License 

MIT — see [LICENSE](LICENSE).