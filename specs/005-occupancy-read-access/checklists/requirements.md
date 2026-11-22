# Specification quality checklist — S1-F05

**2026-11-21 · Draft reviewed for completeness.** The dependent production design gate is BLOCKED. [Feature specification](../spec.md)

## Content Quality

- [x] The staff and student stories describe what each reader can see and why. A full Available room and a partly empty UnderMaintenance room illustrate the operational distinction.
- [x] User scenarios, edge cases, functional requirements, entities, success criteria and assumptions are present.
- [x] The specification uses business measures. Technical details are confined to the explicitly requested read integration, access evidence and future write-lock obligations. No physical bed, date/range representation or assignment API is selected.

## Requirement Completeness

- [x] Each functional requirement maps to testable ACs. The four success criteria have observable outcomes.
- [x] The numerical examples cover zero, full, overlapping and future reservations, physical check-in, cancellation, checkout and capacity-version changes.
- [x] Scope and dependencies are explicit. Sprint 1 reads, proposed **SYNTHETIC + DEV-ONLY** comparisons, student ownership, Sprint 2 commands and their contention tests have distinct acceptance cases.
- [x] Open issues have named findings, owners and release evidence. The registry distinguishes draft, blocked and deferred ACs.
- [ ] **Production time semantics** await F05-TIME. AC-S1-F05-001-05 specifies “B alone reserves” at a coincident boundary. A human decision must establish how real records identify that boundary and earlier physical presence.
- [ ] **Positive staff access** awaits F05-SCOPE. AC-S1-F05-002-05 requires “only permitted rooms in A” to enter detail and totals. The role proposal still needs an authorized operation and record filter.

## Feature Readiness

- [x] Three stories own 18 criteria. Five are draft, six blocked and seven deferred. The seven previously issued candidate AC identifiers retain their subjects.
- [x] Strict registry validation and the generated matrix consistency check passed. Reverse queries from BR-RM-01/40/52/56, each story, the own-room AC and the independent review reached the expected F05 evidence.
- [x] Each criterion has exact repository-relative source paths and locators. Existing trace records are preserved. The source lock restores only the byte-equivalent, normalized charter digest previously reviewed under reference `211126`. [Approval record Q4a](../../../backend/docs/reviews/sprint1/06-approval-record.md)
- [ ] **Runtime outcomes — NOT TESTED.** F05 has no registered implementation, migration, test method or CI outcome. Read reconciliation and production contention require different evidence.
- [ ] **Production design and implementation — BLOCKED.** Neither open P1 has an APPROVED/RESOLVED human disposition. No F05 AC is ready to build.

## Notes

The specification is ready for BA and security clarification. Release of affected work requires the decisions recorded in the [design decision register](../../../backend/docs/reviews/sprint1/03-design-decisions.md) and the applicable [project gates](../../../backend/docs/reviews/sprint1/04-design-gate.md). The [traceability registry](../../../docs/traceability/registry.json) owns the links.
