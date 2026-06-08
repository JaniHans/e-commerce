# Testing Plan Review

Date: 2026-06-08

Branch: `feature/security-password-recovery/SC-3.1`

Reviewed source documents:

- `AGENTS.md`
- `agentic-workflows/testing/TESTING.md`
- `agentic-workflows/testing/TESTING-PLAN.md`
- `PASSWORD_RECOVERY.md`
- `FUNCTIONAL-REQUIREMENTS.md`
- Backend implementation under `backend/src/main/java`
- Frontend implementation under `frontend/src`

## Review Outcome

The testing plan is aligned with the current backend-to-frontend auth pipeline and the SC-3.2 password recovery plan.

The plan correctly keeps speculative password recovery tests out of the automated suite until production behavior exists. It adds a concrete test matrix so each implementation chunk has matching tests when the files are created.

## Password Recovery Coverage Added

The updated testing plan now covers these upcoming password recovery risks:

- Account enumeration through forgot-password responses.
- Raw reset-token persistence or logging.
- Reset-token expiry, single-use behavior, and invalid-token failure handling.
- Google-only accounts without `PasswordCredential` receiving no local reset token.
- Existing local password hash replacement through `PasswordEncoder`.
- User-wide refresh-token revocation after successful reset.
- Narrow public security permits for only forgot/reset endpoints.
- Frontend reset-token handling outside `AuthProvider`.
- Frontend missing-token and password-confirmation behavior.

## Requirements Gap Alignment

`FUNCTIONAL-REQUIREMENTS.md` still marks password recovery and reset by email as incomplete. The testing plan now lists the acceptance-oriented tests needed to close that gap once SC-3.2 is implemented.

## Remaining Risk

Backend tests compile and pass in the last documented run, but the suite is still mostly unit and slice style. It does not yet validate the full PostgreSQL/Flyway runtime path with Testcontainers.

Frontend lint remains failing from existing production-code issues. Password recovery frontend work should avoid adding new lint issues and may reduce existing lint failures in touched files.

## Recommendation

Proceed with SC-3.2 implementation after the test plan compile gate runs. Commit this testing-plan update if backend tests still compile and the current known frontend check status is documented.
