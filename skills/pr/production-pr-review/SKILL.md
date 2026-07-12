---
name: production-pr-review
description: Review a branch before opening or approving a pull request for production readiness. Use when Codex is asked to review PR requirements, pre-PR readiness, branch quality gates, production blockers, release risk, or whether a branch is ready to go out for a pull request in this repository.
---

# Production PR Review

## Purpose

Review the current branch as a production-bound pull request candidate. Prioritize defects, regressions, security risks, API contract drift, missing tests, and operational risks. Do not rewrite the branch unless the user explicitly asks for fixes.

## Required Local Sources

Load only the documents relevant to the changed files:

- Backend Java: `skills/java/java.md` and `skills/java/java-spring-boot.md`
- TypeScript/frontend: `skills/typescript/typescript-code-standards.md`
- Testing: `skills/testing/testing.md`
- API documentation and OpenAPI: `docs/api/README.md`, `skills/openapi/API.md`, and `skills/openapi/API-PLAN.md`
- Security: `skills/security/security.md`
- Detailed PR gates: `references/production-gates.md`
- Report format: `references/report-template.md`

Use official documentation only when external confirmation is needed. Prefer local project standards first.

## Review Workflow

1. Identify the branch, base branch, working tree state, and changed files. Use `git status --short`, `git branch --show-current`, and an appropriate merge-base against `main`, `master`, or the user's supplied base.
2. Separate committed branch changes from uncommitted local changes. Do not attribute unrelated dirty working-tree changes to the PR unless they are part of the reviewed branch.
3. Inspect the diff and the affected end-to-end pipeline, not isolated files. For backend-to-frontend behavior, trace API contract, DTOs, services, persistence, generated clients, UI state, and tests as applicable.
4. Load the relevant local standards listed above based on changed file types and areas.
5. Apply `references/production-gates.md` as the production readiness checklist.
6. Run feasible verification commands for the touched projects. If commands are too expensive or unavailable, state that clearly and explain the remaining risk.
7. Produce the review using `references/report-template.md`. Findings must come first and be ordered by severity.

## Review Rules

- Treat this as a pre-PR quality gate, not a general refactor opportunity.
- Report only issues that can block, weaken, or materially risk a production pull request.
- Include exact file and line references for every finding whenever possible.
- Explain impact in production terms: broken behavior, security exposure, data corruption, API incompatibility, test gap, deploy risk, or maintainability risk.
- Prefer concrete required actions over vague suggestions.
- If no blocking findings are found, say so explicitly and list residual risks or verification that was not run.
- Do not mark a branch production-ready when tests fail, security behavior is unverified, API docs are stale, or database/security changes lack a clear migration and test story.
