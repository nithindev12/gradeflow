# Putting GradeFlow online (free)

The web version has three parts, each on a free plan:

| Part | Service | What it does |
|---|---|---|
| Website (React) | **Vercel** | The pages you open in the browser |
| API server (Java, Spring Boot) | **Render** | Runs the same grading/SGPA/PDF code as the desktop app |
| Database (PostgreSQL) | **Neon** | Stores every teacher's students, marks and settings |
| Sign-in | **Clerk** | Accounts, sign-in with email or Google |

Each person who signs in gets **their own class**: their own settings, students and marks. Nobody else can see them.

## The keys you need (only 3 values)

| Value | Where to get it | Paste it into |
|---|---|---|
| **Clerk publishable key** (`pk_test_...`) | Clerk Dashboard › your app › **API keys** › *Publishable key* | Render: `CLERK_PUBLISHABLE_KEY` **and** Vercel: `VITE_CLERK_PUBLISHABLE_KEY` |
| **Neon connection string** (`postgresql://...`) | Neon Console › your project › **Connect** › copy the connection string | Render: `DATABASE_URL` |
| **Your website address** (`https://....vercel.app`) | Vercel, after the first deploy | Render: `ALLOWED_ORIGINS` |

Plus one address that Render gives you (`https://gradeflow-api-....onrender.com`), which goes into Vercel as `VITE_API_URL`.

> You do **not** need the Clerk *secret* key (`sk_...`). The server checks sign-ins with Clerk's public keys.
> Never commit any of these values to GitHub; they are typed into the Render and Vercel dashboards only.

---

## Step 1: Clerk (sign-in)

1. Go to **https://dashboard.clerk.com** and sign up (free).
2. **Create application** → name it `GradeFlow` → choose sign-in options (e.g. *Email* and *Google*) → **Create**.
3. Open **API keys** (or *Configure › API keys*) and copy the **Publishable key**. It starts with `pk_test_`.

## Step 2: Neon (database)

1. Go to **https://console.neon.tech** and sign up (free).
2. **Create project** → name `gradeflow` → region **AWS Asia Pacific (Singapore)** (closest to the server) → **Create**.
3. Click **Connect**, make sure *Connection string* is selected, and copy it. It looks like
   `postgresql://neondb_owner:xxxx@ep-xxxx.ap-southeast-1.aws.neon.tech/neondb?sslmode=require`.

The tables are created automatically the first time the server starts.

## Step 3: Render (API server)

1. Go to **https://dashboard.render.com** and sign up with GitHub (free).
2. **New › Blueprint** → connect your GitHub account → choose the **gradeflow** repository → **Connect**.
   Render reads `render.yaml` and creates a free web service called `gradeflow-api`.
3. It asks for three values:
   - `DATABASE_URL` → the Neon connection string (step 2)
   - `CLERK_PUBLISHABLE_KEY` → the Clerk publishable key (step 1)
   - `ALLOWED_ORIGINS` → type `http://localhost:5173` for now; you change it in step 5
4. **Apply**. The first build takes about 5–10 minutes.
5. When it shows **Live**, copy the service address at the top, e.g. `https://gradeflow-api-abcd.onrender.com`.
   Opening `https://gradeflow-api-abcd.onrender.com/api/health` should show `{"status":"ok"}`.

## Step 4: Vercel (website)

1. Go to **https://vercel.com** and sign up with GitHub (free).
2. **Add New › Project** → import the **gradeflow** repository.
3. Set **Root Directory** to `web` (click *Edit* next to it). Framework: **Vite** (detected automatically).
4. Open **Environment Variables** and add:
   - `VITE_CLERK_PUBLISHABLE_KEY` = the Clerk publishable key
   - `VITE_API_URL` = the Render address from step 3 (no slash at the end)
5. **Deploy**. Copy your site's address, e.g. `https://gradeflow-abc.vercel.app`.

## Step 5: Connect the website to the server

1. In Render → `gradeflow-api` → **Environment** → set `ALLOWED_ORIGINS` to your Vercel address,
   e.g. `https://gradeflow-abc.vercel.app` (no slash at the end). To keep testing on your computer too, use
   `https://gradeflow-abc.vercel.app,http://localhost:5173`.
2. **Save changes**. Render restarts the server.

Open your Vercel address, sign up, and you will see your own empty class. 🎉

---

## Moving your desktop data online

Yes, the data you entered in the desktop app can go into the online database:

1. On your computer, open File Explorer and paste `%APPDATA%\GradeFlow` in the address bar.
   You will see `students.json` and `settings.json`.
2. In the website: **Settings › Data › Import from the desktop app** → choose both files → **Import**.

Your students keep their roll numbers, and any records already online are backed up first.
To go the other way, use **Settings › Data › Download my data** and put the two files into the
desktop app's data folder (close the desktop app first).

The desktop app itself keeps working offline exactly as before, with its own files. It does not sync automatically.

---

## Running the web version on your computer

Requirements: JDK 17+, Maven, Node.js 20+.

**Quick test, no accounts needed** (sign-in off, local database file):

```bash
# terminal 1: API on http://localhost:8080
cd server
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# terminal 2: website on http://localhost:5173
cd web
npm install
set VITE_AUTH_MODE=dev&& npm run dev        # Windows cmd
# VITE_AUTH_MODE=dev npm run dev            # macOS / Linux / Git Bash
```

**With real sign-in and the Neon database:** create `web/.env.local` (copy `web/.env.example`) with your
publishable key and `VITE_API_URL=http://localhost:8080`, then start the server with environment variables:

```bash
cd server
set CLERK_PUBLISHABLE_KEY=pk_test_...
set DATABASE_URL=postgresql://...
mvn spring-boot:run
```

Tests: `cd server && mvn test` runs the API tests against both an embedded database and a real PostgreSQL.

---

## Good to know about the free plans

- **The server sleeps** after 15 minutes without visitors. The next visit wakes it up, which takes up to a minute.
  The website shows "The server is waking up…" and retries automatically.
- **Neon** also pauses when idle and resumes in about a second. The free plan's 0.5 GB is plenty for many classes.
- **Clerk** development instances show a small "Development mode" badge on the sign-in box. That is normal, and fine for a project.
- Only the main Vercel address works for signing in to the API. Vercel *preview* addresses (for other branches)
  are not in `ALLOWED_ORIGINS`.

## Troubleshooting

| What you see | Fix |
|---|---|
| "Your session has ended. Please sign in again." on every page | `CLERK_PUBLISHABLE_KEY` on Render is missing or from a different Clerk app, or `ALLOWED_ORIGINS` does not exactly match the website address |
| "The GradeFlow server could not be reached" | `VITE_API_URL` in Vercel is wrong (it must be the Render address), or the Render deploy failed: check its *Logs* |
| Render log: `DATABASE_URL must start with postgresql://` | Paste the full Neon connection string, not just the host |
| Website says "GradeFlow is not configured yet" | Add `VITE_CLERK_PUBLISHABLE_KEY` in Vercel, then **Redeploy** (Vite reads it at build time) |
