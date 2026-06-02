# API Specification Workspace

This folder is reserved for the machine-readable OpenAPI contract for `i-love-shopping`.

Use `API.md` for the documentation principles and `API-PLAN.md` for the current execution plan before adding or changing files here.

Current entry document:

- `openapi.yaml`

The OpenAPI document uses `x-implementation-status` to separate actual backend routes from planned placeholders:

- `implemented`: controller route exists.
- `implemented-controller-security-gap`: controller route exists, but the documented access model does not fully match the current security configuration.
- `planned`: endpoint is part of the project roadmap and is not implemented yet.

Recommended structure:

```text
docs/api/
  README.md
  openapi.yaml
  paths/
    auth.yaml
  components/
    schemas/
      auth.yaml
      problem.yaml
    responses/
      errors.yaml
    security/
      schemes.yaml
  examples/
    auth/
      register-request.json
      register-response.json
      login-request.json
      login-response.json
      refresh-response.json
      problem-conflict.json
```

`openapi.yaml` should be the entry document. Keep examples fake, deterministic, and free of real tokens, secrets, emails, or production data.
