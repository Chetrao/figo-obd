---
name: carpulse
description: Implement or verify the CarPulse Android owner and roadside assistant brief in this repository.
argument-hint: "[all | next | 1-7 | status | verify]"
disable-model-invocation: true
---

Read `docs/carpulse-ai-implementation.md` from the repository root. Use it as the implementation brief for this explicit request.

Requested mode: $ARGUMENTS

- With no argument, use `next`. For `status`, inspect the work and report the first unmet acceptance check without editing.
- For `all`, implement unfinished milestones 1 through 7 in order. Continue beyond planning. Work in testable increments on this branch. If one external dependency is blocked, complete the independent paths, document the blocker and continue.
- For `next`, implement the earliest incomplete milestone and verify it. For a single digit 1 through 7, implement that milestone and its necessary prerequisites. For `verify`, run the verification section and report results without changing application code.
- Treat any other argument as an invalid mode and print the supported choices. Do not run arguments as shell commands.
- Follow the brief's privacy, vehicle safety and Git constraints. Never send the owner's files or secrets to a model or an external service during development. Use synthetic fixtures.
- For implementation, record progress in the brief's checklist with tests and remaining work. Report actual changes, controls to try, and blockers. Never claim an unrun check passed.
