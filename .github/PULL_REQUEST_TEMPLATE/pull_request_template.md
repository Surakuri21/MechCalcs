---
name: EngiCalc PR Template
about: Standard PR template for EngiCalc
title: "<type>: <short description>"
labels: ""
---

## Summary
Brief description of what this PR does and why.

## Type
- [ ] `feat` — New feature
- [ ] `fix` — Bug fix
- [ ] `refactor` — Code change that neither fixes a bug nor adds a feature
- [ ] `test` — Adding or updating tests
- [ ] `docs` — Documentation only
- [ ] `chore` — Tooling, dependencies, config

## Related Issues
Closes #<issue-number>

## Changes Made
- [ ] List each logical change separately
- [ ] Keep each bullet focused on one concern

## Testing
- [ ] All existing tests pass (`./gradlew :app:testDebugUnitTest` for Android, `deno test` for backend)
- [ ] New tests added for new functionality
- [ ] Manual verification steps (if applicable):
  1. Step 1
  2. Step 2

## Checklist
- [ ] Commit messages follow convention (`feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `chore:`)
- [ ] Each commit does one logical thing (atomic commits)
- [ ] No formatting changes mixed with behavior changes
- [ ] No secrets in diff (run `git diff --staged -i -G'password|secret|api_key|token' --name-only`)
- [ ] CI passes locally (lint, typecheck, tests, build)
- [ ] Documentation updated (API-CONTRACTS.md, ARCHITECTURE.md, handoff.md if applicable)
- [ ] Android: `./gradlew :app:lintDebug` passes
- [ ] Backend: `deno test` passes for all test files

## Screenshots / Demo (if UI change)
<details>
<summary>Click to expand</summary>

![Screenshot](url)

</details>

## Breaking Changes
- [ ] This PR introduces breaking changes
- If yes, describe the migration path: