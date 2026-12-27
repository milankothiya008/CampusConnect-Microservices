# Learning Playbook — how we build CampusConnect microservices

The goal is not only a working system, but that **you can design, build, debug and defend every part of it** —
in a review, a viva or a job interview.

Reading code builds *recognition*. Skill comes from **predicting, writing, breaking and explaining**.
So every feature follows the same 8 steps.

---

## The loop (repeated for every feature, until the end of the project)

### 1. Design doc — `docs/features/Fxx-*.md`
Scope → review of the existing code → HLD → decisions (options → choice → why → trade-off) → LLD → API contract → tests.

### 2. Think first (you, ~10 minutes, before reading the decisions)
Each design doc opens with **"Think first" questions**, for example:
*"Two requests verify the same code at the same time — what can go wrong?"*
Write your answer down, then read the decision and compare.
Guessing before reading is how the knowledge sticks (active recall); reading the answer first only feels like learning.

### 3. Review (you)
Tick the checklist at the end of the doc, or comment on decisions you disagree with.
Disagreeing is welcome — defending a choice is half the skill.

### 4. Build on a feature branch
- Branch `feature/F01-registration`, small commits with clear messages, a **pull request** with a description — the same workflow as in a company.
- Your git history becomes a readable log of how the system grew.

### 5. Your turn (optional)
Since F01 you chose: **Claude writes all the code; you read it and ask about anything unclear.**
Each design doc may still suggest small exercises; skip them or ask for them whenever you want hands-on practice.

### 6. Break it (learning by failure)
For the important design decisions we **first write a test that reproduces the problem** — the race condition, the hijacking attack, the duplicate email — watch it fail, then make it pass.
You then *know* why the design exists, instead of just trusting it.

### 7. Walkthrough + debugger trace
- I explain the code file by file, line by line.
- You run one request with **breakpoints in IntelliJ** and follow it: controller → service → Redis → MongoDB → response. Seeing the real call stack teaches the flow better than any diagram.

### 8. Close the feature
- **Quiz:** 5 interview-style questions about the feature. You answer in your own words, I grade and correct.
- **Concepts log:** new concepts are added to `docs/learning/CONCEPTS.md` with *where in our code* they are used — this becomes your interview-preparation notes.
- **Tick the SRS requirement** as done.

---

## Rules I follow
- One service, one feature at a time. No hidden extra changes.
- Every decision gives alternatives and a reason — "best practice" is never a reason on its own.
- No library or pattern is added without saying what problem it solves *here*.
- When I am unsure, or a choice is really yours (a business rule), I ask instead of guessing.
- Problems found in existing code are reported, even when they're outside the current feature.

## Rules for you
- Run everything yourself; don't trust that "it works" from my message.
- If you can't explain a line, ask — that line is the lesson.
- Ask about every doubt, however small: a question is how the code becomes yours.

---

## Roadmap (one feature at a time)
| Phase | Features |
|---|---|
| user-service | F01 Registration · F02 Login & sessions · F03 Password reset · F04 Departments & batches (admin) · F05 Profile & people search · F05b Admin lists, stats & picker |
| Infrastructure | F06 Eureka discovery · F07 API gateway (includes the sign-out check, see F02 D10) · F08 docker-compose for everything |
| Messaging | F09 Broker + outbox + first event (UserRegistered) |
| notification-service | F10 Email queue · F11 In-app notifications · F12 Push & preferences |
| club-service | Club requests → clubs & roles → recruitment → elections → stories & announcements |
| event-service | Events & venue booking → registration & waitlist → teams → check-in → results → hackathon → certificates → feed & gallery |
| placement-service | Policy & profiles → drives & eligibility → referrals → applications & CSV → rounds & offers → analytics |
| chat-service | WebSocket messaging → club groups → presence & reports |
| Production | Observability · contract tests · CI/CD · deployment · frontend switch-over |
