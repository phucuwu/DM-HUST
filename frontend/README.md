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

Without a backend: copy `.env.example` to `.env.local` and set `VITE_USE_MOCKS=true`.

## Check

```
npm run lint
npm run build
npm test
```

`npm run test:ci` also writes JUnit XML to `target/junit.xml`.
