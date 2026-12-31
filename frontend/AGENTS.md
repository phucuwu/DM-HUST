# Frontend agent guide

React + TypeScript (strict) with Vite, TanStack Query, MSW mocks and Vitest. Run commands from `frontend/`. Setup and mock accounts: `README.md`. Design: `DESIGN.md`. Rules: constitution Principle X.

## Commands

| Task | Command |
| --- | --- |
| Install | `npm ci` |
| Run against the backend | `npm run dev` (backend on `localhost:8080`) |
| Run with mocks | set `VITE_USE_MOCKS=true` in `.env.local`, then `npm run dev` |
| CI-equivalent check | `npm run lint`, `npm run build`, `npm run test:ci` |
| Tests only | `npm test` (about 15 s) |
| One test file | `npm test -- src/features/housing/rooms.test.tsx` |
| Tests whose name matches | `npm test -- -t "AC-S1-F06-001-03"` |

## Things that are easy to get wrong

- Call only operations marked `AGREED` in `../specs/*/contracts/`, with the field names, enums and error codes written there. Do not invent an endpoint or field; record a gap as OPEN in the spec.
- Never read, store or send a token. Credentials live only in HttpOnly cookies. Unsafe requests send `X-XSRF-TOKEN`; background requests send `X-Background-Request: true`.
- A page behind sign-in is exported from `src/app/pages/{student,staff,finance}.ts` and routed with `LazyPage`. Importing it, or `messages.en`, in any file of the entry script puts it back into the first download. `python browser_tests/test_late_files.py` checks a build with missing or late files.
- MSW mocks must follow the agreed contract exactly. A passing mock test does not prove the real backend behaves the same; check against the backend when a change depends on server behavior.
- Each frontend AC needs at least one Vitest test whose name starts with the AC ID, for example `it('AC-S1-F06-003-01 changes the password …')`.
- `trace.py` does not read frontend code or tests yet. Do not add `frontend/` links to the registry and do not mark frontend ACs `implemented`. See the `traceability` skill.
