# Frontend

React + TypeScript (Vite). Rules: Principle X in `.specify/memory/constitution.md`.
Design notes: `DESIGN.md`.

## Run

```
npm ci
npm run dev
```

Opens on http://localhost:5173. Requests to `/api` go to the backend on `localhost:8080`
(start it with the `local` profile, see `backend/README.md`).

Without a backend: copy `.env.example` to `.env.local` and set `VITE_USE_MOCKS=true`. Mock
accounts are in `src/mocks/fixtures.ts`; all use the password `matkhau123`:

| Email | Case |
| --- | --- |
| `an.nv213001@sis.hust.edu.vn` | Student, profile approved |
| `chau.lm214502@sis.hust.edu.vn` | Student, approved, changed by the office |
| `minhthu.dang@gmail.com` | Student, profile not submitted |
| `mai.tt225510@sis.hust.edu.vn` | Student, profile pending |
| `khoa.pd226133@sis.hust.edu.vn` | Student, profile rejected |
| `ha.pt@ktx.hust.edu.vn` | Housing Manager |
| `huy.dq@ktx.hust.edu.vn` | Accommodation Staff |
| `lan.vt@ktx.hust.edu.vn` | Finance Staff |
| `tung.hv@ktx.hust.edu.vn` | Maintenance Staff |
| `long.bd@ktx.hust.edu.vn` | System Administrator |
| `binh.nt@ktx.hust.edu.vn` | Housing Manager and Accommodation Staff, temporary password |

Mock data lives in memory and resets when the page reloads.

## Check

```
npm run lint
npm run build
npm test
```

`npm run test:ci` also writes JUnit XML to `target/junit.xml`.
