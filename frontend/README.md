<img src="public/logo.svg" alt="JobRadar" width="200">

# JobRadar Web

The Next.js client for the JobRadar backend. It serves the public pages anyone can read (job search, posting detail, hiring analytics) and a `ROLE_ADMIN` operations console at `/admin`.

- Next.js 16 App Router · React 19 · TypeScript · Tailwind CSS v4
- Three runtime dependencies — `next`, `react`, `react-dom`. Charts are hand-drawn SVG, no charting library.

## Architecture

The browser never calls the Spring API. Every request is made by the Next server.

```
Browser ──▶ Next server (Server Component) ──▶ Spring API :8080
```

This keeps the API address, timeouts, and tokens off the client, and sidesteps CORS along with the `Secure` / `SameSite=Strict` refresh-cookie constraints that would otherwise require HTTPS in local development.

```
src/
  app/
    (public)/
      page.tsx                 Job search (`/api/v1/job-postings`, degrades to `/api/postings`)
      postings/[id]/page.tsx   Posting detail (`/api/v1/job-postings/{id}`)
      analytics/page.tsx       Hiring analytics (`/api/v1/analytics/**`)
    admin/
      login/                   Admin sign-in
      (console)/               Dashboard · companies · sources · crawl runs · DLQ · search index
      session/refresh/         Route handler that rotates the access token
      actions.ts               Every admin mutation (Server Actions)
  components/                  UI, charts, admin forms
  lib/api/                     Spring API contracts and the server-only HTTP client
  lib/admin/                   Session sealing and rotation, page guards
```

## Admin console (`/admin`)

| Screen | What it does |
|---|---|
| Dashboard | Company and source counts, failed crawls, pending DLQ, sources failing repeatedly, recent crawl history |
| Companies | List and register |
| Sources | List, register (including the source presets from the root README), run a crawl now |
| Crawl runs | Filter by status; generation, `errorCode`, `adapterVersion` |
| DLQ | Inspect preserved events and replay them |
| Search index | Zero-downtime reindex, gated behind typing `REINDEX` |

### Session handling

The Next server performs the login and seals the backend's refresh token, CSRF token, and access token into a single AES-256-GCM `httpOnly` cookie. The cookie is scoped to `/admin`, so public page requests never carry it at all.

- The backend's refresh endpoint requires CSRF double-submit and an Origin check. The Next server calls it server-to-server, so no Origin is sent, and the stored CSRF token goes out in both the header and the cookie.
- Server Components cannot write cookies. When the access token is close to expiry, the page redirects once through `/admin/session/refresh`, which rotates the token and returns to the original path. A session that was just rotated is not rotated again, so there is no rotate → render → rotate loop even if the backend's token lifetime is shorter than the refresh margin.
- Accounts without `ROLE_ADMIN` are rejected at login, and the refresh family issued during that attempt is revoked immediately.
- The session cookie is encrypted with `JOBRADAR_SESSION_SECRET`. It is required in production; leaving it unset in development uses an ephemeral key, so sessions end when the server restarts.

## Running

The backend must be up first — see `docker compose --profile apps ...` in the root README.

```bash
cd frontend
cp .env.example .env.local
openssl rand -base64 32   # put this in JOBRADAR_SESSION_SECRET
npm install
npm run dev               # http://localhost:3000
```

> Grafana also publishes on port 3000. With the `observability` profile running, use `npm run dev -- --port 3001`. The admin console works on any port because it makes no cross-origin browser requests.

`.env.local`:

| Variable | Default | Purpose |
|---|---|---|
| `JOBRADAR_API_BASE_URL` | `http://localhost:8080` | Spring API address. Read on the server only. |
| `JOBRADAR_API_TIMEOUT_MS` | `8000` | Per-request timeout in ms. Raise it before running a reindex. |
| `JOBRADAR_SESSION_SECRET` | unset | Admin session cookie key, 32+ characters. Required in production. |
| `JOBRADAR_ADMIN_EMAIL` | unset | Optional. Company names on the **public** pages only. |
| `JOBRADAR_ADMIN_PASSWORD` | unset | Optional, same as above. The admin console does not need it. |

The backend's `jobradar.identity.allowed-origins` defaults to `http://localhost:3000`, so no extra CORS configuration is needed. It only matters if you add a page that calls the API directly from the browser.

### Company names (optional)

The backend exposes no public company endpoint: `/api/v1/companies` requires a signed-in user and `/api/admin/companies` requires `ROLE_ADMIN`. By default the public pages therefore show `기업 #3` — the id rather than the name.

Filling in `JOBRADAR_ADMIN_EMAIL` and `JOBRADAR_ADMIN_PASSWORD` lets the Next server log in and cache the id → name map for five minutes. The credentials and token never leave that process, and any failure falls back quietly to the id (`src/lib/api/companies.ts`). For a public deployment, adding a public company endpoint to the backend is the better fix. The admin console uses the operator's own session, so it shows names regardless.

## Verification

```bash
npm run typecheck
npm run lint
npm run build
```

## Behavioural rules

- **Degrade when search is down.** If Elasticsearch answers `SEARCH_UNAVAILABLE` (503), the page shows a warning and falls back to the MySQL list (`/api/postings`), stating plainly that filters do not apply to the fallback.
- **Region is a picker, not a text field.** The index matches `location.keyword` exactly, so a hand-typed region returns nothing. The options come from the analytics region aggregate, which holds the same trimmed values.
- **One career input.** The API filters by overlap with a posting's career range, so a single "years of experience" value is sent as both `careerMin` and `careerMax`.
- **Page ceiling.** Pages are clamped so `from + size` never exceeds the index window (10,000) — a deep link cannot 500.
- **One failing card never blanks the dashboard.** Each analytics request settles independently.

## Charts

Colours use slots 1–3 of the validated categorical palette, which clear the colour-vision-deficiency separation and normal-vision floors on both the light and dark surfaces. Every chart ships direct value labels and a table view, so no value depends on colour or hover alone.
