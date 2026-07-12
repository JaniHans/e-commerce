# Production PR Review Report Template

Use this structure for pre-PR reviews.

## Verdict

State one of:

- Blocked: Do not open or approve the PR until the listed issues are fixed.
- Not ready: The branch needs required fixes or verification before PR.
- Ready with risks: No blocking findings, but specific verification or follow-up remains.
- Ready: No blocking findings and relevant verification passed.

## Findings

List findings first, ordered by severity.

For each finding, use:

```text
[Severity] Title
File: path/to/file.ext:line
Issue: What is wrong.
Impact: Why this matters in production.
Required change: What must change before PR or merge.
Evidence: Diff/code/test evidence used to reach the conclusion.
```

If there are no findings, write:

```text
No blocking findings found.
```

Then still include residual risks and verification status.

## Verification

List commands run and outcomes:

```text
Command: cd backend && ./mvnw test
Result: Passed/Failed/Not run
Notes: Relevant failure or reason not run.
```

## Residual Risks

List anything not proven by the review:

- Tests not run because tooling was unavailable or too expensive.
- Areas not reviewed because they are outside the changed files.
- Behavior that needs product, security, or architecture confirmation.

## Review Boundaries

State the base branch, reviewed commit range, and whether uncommitted files were included or excluded.
