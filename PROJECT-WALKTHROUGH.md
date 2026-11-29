# GradeFlow: from desktop app to website

How a Java desktop app was turned into a website with sign-in and an online database, and put online for free. This covers what was built, how the parts fit together, and the steps followed.

*Last updated: 29 November 2026*

| | |
|---|---|
| **Website** | https://gradeflow-gamma-six.vercel.app |
| **Source code** | https://github.com/nithindev12/gradeflow |
| **Hosting guide** | [DEPLOYMENT.md](DEPLOYMENT.md) |
| **Desktop app documentation** | [README.md](README.md) |

> The first visit after a quiet period can take up to a minute. The free server sleeps when nobody is using it, and the site shows "The server is waking up…" while it starts.

---

## 1. Summary

- **GradeFlow** is a semester grade management system for a class (set up for SEM 3 A at M S Ramaiah Institute of Technology). It records marks for 7 subjects and grades each subject with credits and grade points. It also calculates the **SGPA**, produces **marksheets** (preview, print, PDF) and shows class **analytics**.
- It started as a **Java Swing desktop app**. It works offline and saves data in files on the computer.
- We added a **web version**: the same features in any browser, data stored in an **online database**, and a **sign-in** so each teacher gets their own class.
- Everything runs on **free plans**: Vercel, Render, Neon and Clerk.
- The **desktop app still works exactly as before**. The web version was added next to it; nothing in the desktop app was replaced.

---

## 2. The two versions side by side

| | Desktop app | Website |
|---|---|---|
| How you open it | Run it on a Windows/Mac/Linux computer | Any browser, on a laptop or phone |
| Internet needed | No | Yes |
| Where data is saved | Files on that computer (`%APPDATA%\GradeFlow` on Windows) | PostgreSQL database on Neon |
| Sign-in | None | Clerk (email or Google) |
| Who can use it | Whoever is at that computer | Any teacher; each one gets a separate class |
| Grading, SGPA, statistics, PDF | Same code | Same code |

Because both versions run **the same Java code** for grades and SGPA, they always give the same results (see section 4).

---

## 3. The big picture

```
      Teacher's browser
            │ 1. opens https://gradeflow-gamma-six.vercel.app
            ▼
 ┌─────────────────────┐   2. sign in    ┌─────────────────┐
 │ Website (React)     │ ──────────────▶ │ Clerk           │
 │ hosted on Vercel    │ ◀── token ───── │ sign-in service │
 └──────────┬──────────┘                 └────────┬────────┘
            │ 3. request + token                  │ Clerk's public keys
            ▼                                     │
 ┌─────────────────────┐ ◀────────────────────────┘
 │ API server (Java,   │ 4. checks the token, then runs
 │ Spring Boot)        │    the same grading/SGPA code
 │ hosted on Render    │    as the desktop app
 └──────────┬──────────┘
            │ 5. reads/writes only this teacher's rows
            ▼
 ┌─────────────────────┐
 │ Database            │
 │ PostgreSQL on Neon  │
 └─────────────────────┘
```

| Part | Service | Its job | Free plan notes |
|---|---|---|---|
| Website | **Vercel** | Sends the pages (HTML, CSS, JavaScript) to the browser | Redeploys automatically when code is pushed to GitHub |
| API server | **Render** | Receives requests, checks sign-in, runs the grading code, talks to the database | Sleeps after 15 minutes without visitors; wakes in up to a minute |
| Database | **Neon** | Stores every teacher's settings, students, marks, activity and backups | 0.5 GB storage, pauses when idle and resumes in about a second |
| Sign-in | **Clerk** | Sign-up and sign-in pages, passwords, Google login | Development mode shows a small "Development mode" label |

---

## 4. The key idea: reuse the code, don't rewrite it

The desktop app was already built in **layers**:

```
 ui (Swing screens) ──▶ service (grading, SGPA, statistics) ──▶ repository (interface) ──▶ JSON files
```

The screens never touch files directly. They call **services**, and the services save and load data only through **repository interfaces** such as `StudentRepository`. An interface only says *what* storage can do (load, save, update, delete); it doesn't say *how*.

That made the web version possible without rewriting the grading logic:

```
                    StudentRepository  (interface)
                    "load, save, update, delete students"
                       ▲                          ▲
                       │ implements               │ implements
                       │                          │
       JsonStudentRepository            JdbcStudentRepository
       desktop: students.json file      web server: PostgreSQL tables

   StudentService, SgpaCalculator, StatisticsService, the PDF layout, ...
   only talk to the interface, so they work unchanged with either one.
```

- The server **compiles the desktop app's own source folder** (`src/main/java`), leaving out only the Swing screens (`ui/`) and `Main.java`.
- We wrote **new classes** that implement the same interfaces using SQL: `JdbcStudentRepository`, `JdbcSettingsRepository`, `JdbcActivityRepository`.
- The only change to existing desktop code: `JsonSettingsRepository` got two small helper methods (`toJson` / `fromJson`) so the server can store settings in the same format. All 186 desktop tests still pass.

This is **abstraction** and **polymorphism** in practice: the same service code works with two different kinds of storage. A fix to the SGPA rules fixes both versions at once.

---

## 5. The parts in more detail

### 5.1 Website (`web/` folder)

- Built with **React 19 + TypeScript**, packaged with **Vite**.
- It has the same pages as the desktop app:
  - **Dashboard**
  - **Students** (search, sort)
  - **Add/Edit Student**, with a live SGPA preview while typing
  - **Marksheets** (view, print, download PDF)
  - **Analytics**
  - **Settings** (subjects, grading scale, data import/download, sample data)
- Charts are drawn with plain HTML and CSS, and each chart has a "Show table" view.
- Works on phones and narrow screens.
- If the free server is asleep, the site shows *"The server is waking up…"* and keeps retrying for up to 2 minutes.

### 5.2 API server (`server/` folder)

- **Spring Boot 3.5** on **Java 17**. An *API* is a set of web addresses the website calls to get or change data. They answer in JSON, not with web pages.
- Every address except `/api/health` needs a valid sign-in token.

| Address | What it does |
|---|---|
| `GET /api/health` | "Is the server up?" Returns `{"status":"ok"}` |
| `GET / POST / PUT / DELETE /api/students` | List, add, edit, delete students |
| `POST /api/students/preview` | Live SGPA preview while typing marks |
| `GET / PUT /api/settings` | Read or change institution, subjects, grading scale |
| `GET /api/dashboard`, `GET /api/analytics` | Numbers and charts for those pages |
| `GET /api/marksheets/{roll}/pdf`, `GET /api/marksheets/pdf` | One or all marksheets as PDF |
| `GET /api/export/results.csv` | All results as a spreadsheet file |
| `POST /api/data/import` | Import the desktop app's `students.json` / `settings.json` |
| `GET /api/data/export/students.json` (and `settings.json`) | Download data in the desktop app's format |

- **Safe saving:**
  - Each change runs inside a **database transaction**, so it is either fully saved or not saved at all.
  - Changes for the same teacher are handled **one at a time** (a row lock), so two open tabs can't overwrite each other.
- **Clear errors:** if something is wrong (for example a mark above the maximum), the server replies with a message for that field, and the website shows it next to the field.
- **Hosting files:**
  - `Dockerfile` describes how to build and run the server in a container.
  - `render.yaml` tells Render to use the free plan in the Singapore region.

### 5.3 Database (Neon, PostgreSQL)

The tables are created automatically when the server starts, from `server/src/main/resources/schema.sql`:

| Table | Holds |
|---|---|
| `workspaces` | One row per teacher: their settings and the next roll number |
| `students` | Roll number, name, date of birth, remarks |
| `student_marks` | One row per student per subject. A blank mark has **no row**; it is never stored as 0 |
| `activity` | Recent activity ("Added student…", "Exported PDF…") |
| `backups` | Automatic copies made before replacing data (the last 20 per teacher) |

Every row has an `owner_id`, the signed-in teacher's ID. Every query filters by it, which is why teachers can't see each other's classes.

### 5.4 Sign-in (Clerk)

1. Clerk shows the sign-in box (email or Google) and handles passwords. **GradeFlow never sees anyone's password.**
2. After signing in, the browser gets a short-lived **token**, a signed message that says "this is user X".
3. The website attaches the token to every request it sends to the server.
4. The server checks four things about the token:
   - **Signature:** it was signed by Clerk. The server checks this with Clerk's public keys.
   - **Issuer:** it comes from *our* Clerk app.
   - **Expiry:** it hasn't expired.
   - **Origin:** it was created on *our* website, meaning an address listed in `ALLOWED_ORIGINS`.
5. The user ID inside the token becomes the `owner_id` for the database.

The server only **checks** tokens and never **creates** them. That's why it needs only Clerk's *publishable* key, not the *secret* key.

### 5.5 Example: what happens when a teacher saves a new student

1. The teacher fills in the form and clicks **Save**. The website sends `POST /api/students` with the details and the token.
2. The server checks the token and gets the teacher's user ID.
3. It opens a database transaction and locks that teacher's workspace row.
4. It sets up the same `StudentService` the desktop app uses, connected to the SQL repositories for that teacher.
5. `StudentValidator` checks the data with the same rules as the desktop app, and the next roll number is assigned.
6. Rows are added to `students` and `student_marks`, plus an `activity` entry.
7. The transaction is committed. The server replies with the student's grades, SGPA and result, and the website shows them.

If anything is invalid, the server replies with the field errors and **nothing is saved**.

---

## 6. What we did, step by step

| # | Step | Result |
|---|---|---|
| 1 | Ran the desktop app locally | Confirmed it works |
| 2 | Pushed the existing code to GitHub | Commit `1f5ca0d` |
| 3 | Built the web version: server, website, Docker/Render files, guide | Tested locally in "dev mode" (sign-in off, local database file) with sample data, on every page and at phone width |
| 4 | Pushed the web version to GitHub | Commit `fdf74d9` |
| 5 | **Clerk:** created an application "GradeFlow" with Email + Google sign-in | Got the **publishable key** (`pk_test_…`) |
| 6 | **Neon:** created project `gradeflow` in **AWS Singapore**, turned **Connection pooling off** | Got the **connection string** (`postgresql://…`) |
| 7 | **Render:** New → Blueprint → picked the repo → filled in 3 values | Built from the `Dockerfile` in about 3 minutes, then **Live**; `/api/health` returned `ok` |
| 8 | **Vercel:** imported the repo, Root Directory `web`, project name `gradeflow`, 2 values | Deployed in about 12 seconds |
| 9 | **Render again:** changed `ALLOWED_ORIGINS` to the Vercel address and redeployed | The server accepts requests from the website |

---

## 7. The settings (environment variables) and where they live

Secret values are **not** written in the code. Each one is typed into the Render or Vercel dashboard, and the program reads it when it starts. These dashboard values are called *environment variables*.

| Name | Set in | What it does | Secret? |
|---|---|---|---|
| `DATABASE_URL` | Render | How the server connects to Neon | **Yes**: it contains the database password |
| `CLERK_PUBLISHABLE_KEY` | Render | Which Clerk app's tokens the server trusts | No |
| `ALLOWED_ORIGINS` | Render | Website addresses allowed to call the server | No |
| `TIME_ZONE` | Render (set by `render.yaml`) | `Asia/Kolkata`, for dates and times | No |
| `VITE_CLERK_PUBLISHABLE_KEY` | Vercel | Which Clerk app shows the sign-in box | No |
| `VITE_API_URL` | Vercel | Where the website finds the server | No |

- The Clerk **secret key** is not used anywhere.
- `VITE_…` values are built into the website when Vercel builds it. After changing one, **redeploy** on Vercel.
- To try the website on your own computer, put these values in `web/.env.local` (copied from `web/.env.example`). `.env.local` is never uploaded to GitHub. See [DEPLOYMENT.md](DEPLOYMENT.md).

---

## 8. Moving data between the desktop app and the website

Right now this is done by hand, with files.

- **Desktop → website:**
  1. In File Explorer, open `%APPDATA%\GradeFlow`.
  2. On the website, go to **Settings → Data → Import from the desktop app** and choose `students.json` and `settings.json`.
  3. Roll numbers are kept, and the existing online data is backed up first.
- **Website → desktop:**
  1. On the website, click **Settings → Data → Download my data**.
  2. Close the desktop app.
  3. Put the two files into `%APPDATA%\GradeFlow`.

The two copies don't sync automatically. Section 11 describes the planned one-click sync.

---

## 9. How it was tested

- **Desktop app:** 186 automated JUnit 5 tests, all passing. Run them with `mvn test` in the project folder.
- **Server:** 21 automated tests, all passing. Run them with `cd server` then `mvn test`.
  - The same API test suite runs twice: once on an in-memory database (H2) and once on a **real PostgreSQL** server started inside the test.
  - They cover:
    - sign-in is required
    - teachers can't see each other's data
    - add/edit/delete, with roll numbers never reused
    - validation errors
    - dashboard, analytics, marksheets, PDF and CSV
    - settings changes
    - desktop import/export
    - live preview
  - 3 more tests check how the database address and Clerk key are read.
- **Website:** every page was checked in a browser, including phone width.
- **Live checks after hosting:**
  - the server's health check returns `ok`
  - the website loads
  - the server accepts requests coming from the website's address

---

## 10. Tips and gotchas from the setup

- **Never share the Neon connection string** (in chats, screenshots or GitHub), because it contains the database password. If it leaks, go to Neon → **Connect** → **Reset password**, then paste the new string into Render's `DATABASE_URL`.
- **Neon:** we turned *Connection pooling* off, so the address has no `-pooler` in it.
- **Vercel:**
  - Root Directory must be **`web`**, because the website code is in that folder.
  - Use the **short address under "Domains"**, not the long one for a single deployment. Only the address in `ALLOWED_ORIGINS` can sign in to the server.
- **`ALLOWED_ORIGINS` must match exactly:** `https://` at the start and no `/` at the end.
- **Free server sleep:** the first request after 15 quiet minutes is slow. That's normal on the free plan.
- **Pushing to GitHub `main` redeploys both** Render and Vercel automatically.
- **Clerk development mode** is fine for a project. A real school launch would switch to a Clerk production instance, which needs a custom domain name.

---

## 11. What's next: one-click sync for the desktop app (planned, not built yet)

This is the approach we chose:

1. On the website, **Settings → Create desktop sync key** shows a one-time key that belongs to your account.
2. You paste that key into the desktop app once.
3. The desktop app then gets two buttons:
   - **Upload to online** replaces your online class with what's on the desktop.
   - **Download from online** replaces the desktop data with your online class.
4. Before anything is replaced, the old data is **backed up automatically** on both sides.

Why we didn't choose the other options:

- **Connecting the desktop app straight to the database:** the database password would have to be inside the app, so anyone with the app could read every teacher's data.
- **Making the desktop app save everything online automatically:** it would stop working without internet, and every click would wait for the free server to wake up.

---

## 12. Folder map

```
gradeflow/
├── src/main/java/com/gradeflow/    desktop app + shared code (grading, SGPA, statistics, PDF)
│   └── ui/                         Swing screens (desktop only, not used by the server)
├── src/test/java/                  desktop tests
├── pom.xml                         desktop build (Maven)
├── server/                         web API (Spring Boot)
│   ├── pom.xml                     builds the server; includes ../src/main/java except ui/
│   └── src/main/
│       ├── java/com/gradeflow/server/
│       │   ├── api/                web addresses (controllers), error messages, desktop import
│       │   ├── config/             sign-in checks (Clerk), database connection, settings
│       │   ├── persistence/        Jdbc*Repository: the SQL versions of the repositories
│       │   └── workspace/          one teacher's class, transactions and locking
│       └── resources/              application.properties, schema.sql (the tables)
├── web/                            website (React + TypeScript + Vite)
│   └── src/                        pages/, api.ts (talks to the server), auth.tsx (Clerk), charts.tsx
├── Dockerfile                      how Render builds and runs the server
├── render.yaml                     Render settings (free plan, Singapore, environment variables)
├── DEPLOYMENT.md                   step-by-step hosting guide with the keys
├── PROJECT-WALKTHROUGH.md          this document
└── README.md                       full desktop app documentation (grading rules, OOP concepts)
```

---

## 13. Glossary

| Term | Meaning |
|---|---|
| **API** | A set of web addresses that a program (here, the website) calls to get or change data. It answers in JSON, not pages. |
| **Frontend / backend** | Frontend: what runs in the browser (the React website). Backend: what runs on the server (Spring Boot). |
| **PostgreSQL** | A popular open-source SQL database. Neon hosts it for us. |
| **JDBC** | Java's standard way to run SQL against a database. |
| **Repository (pattern)** | A class whose only job is saving and loading data, behind an interface. |
| **Transaction** | A group of database changes that are saved all together, or not at all. |
| **Token (JWT)** | A short, signed piece of text that proves who is signed in. Anyone can read it; only Clerk can sign it. |
| **Publishable key vs secret key** | The publishable key identifies the Clerk app and is safe to show. The secret key can act as the app and must stay private (we don't use it). |
| **Environment variable** | A setting given to a program when it starts (typed into Render/Vercel), so secrets aren't in the code. |
| **Origin / CORS** | The browser only lets a website call another address if that address allows it. `ALLOWED_ORIGINS` is that allow-list. |
| **Docker** | Packs a program and everything it needs into a "container" that runs the same anywhere. Render runs the server this way. |
| **Deploy** | Building the latest code and putting it online. |
| **Blueprint** | Render's name for setting up services from a `render.yaml` file in the repository. |
