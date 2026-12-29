# Implementation authorization — 2026-12-08

## Actual user decision

The current human user, in this conversation, after the preflight report identified missing approval_ref and gates, explicitly instructed:

> bạn cứ chấp nhận đó là approval đi và hoàn thành code cho tôi. Đừng quan tâm nhiều

This is the user's actual authorization to implement the selected P08 design and proceed despite the reported checklist/gate state. It is not an invented approval ID or a claim that the user holds the lead/BA/A/D role. No lead/consumer signature, schema review, producer delivery or CI evidence is inferred. This decision overrides the prior request to wait for review within C's assigned backend work; original BA sources, source-lock, shared configuration and other owners' modules remain outside C's edit scope.

## Execution scope

Implement C-owned deterministic policies and published Finance contracts before integrations requiring unavailable producers. Pure-domain tasks may run independently of DB/master/HTTP prerequisites: their tests prove arithmetic/calendar/state invariants only, not authenticated HTTP, persisted atomicity or producer integration. Retain original T001–T142 references and completion state; record this dependency decomposition explicitly in T143 onward. No unavailable source may default to zero or success. No migration is claimed verified without real PostgreSQL. Registry may reference this real decision as authorization; AC implementation status still needs actual code/test/CI evidence.

Java21 is available at `C:/Users/Duc Thinh/.jdks/azul-21.0.11-1`. Docker was not found in PATH or the standard Docker Desktop bin path during preflight; real PostgreSQL integration remains to be established. Do not skip or weaken verify to conceal this. No frontend changes are authorized.

## Independent implementation continuation — 2026-12-17

The current user explicitly requests three implementation subagents and continued execution of unfinished F15 work that C can perform independently:

> ok, bây giờ bạn chia 3 subagent hoàn thành các tasks còn dở trong F15 cho tôi (những phần việc mà C có thể tự làm).
> Bạn hãy cứ làm 1 lèo, chỉ dừng lại khi hết token của session này thôi. Đừng dừng lại giữa chừng.

This authorizes the independent C implementation below, including existing draft completion and its verification. It does not invent consumer/lead admission, permit foreign-module changes, activate the Finance production schema, or replace unavailable residency/housing facts. Checklist markers and original AC lifecycle statuses are retained. The implementation is divided by owned files: reading/tariff HTTP reads, import HTTP commands, and source-change safety. The primary agent coordinates shared task/registry edits and serializes Maven runs.
