# Code review dimensions
Read when performing `code-review` Apply only row relevant to the diff .

## Review order

Work top to bottom when multiple dimensions apply:

1. Change design
2. Correctness
3. Api and contracts
4. Tests
5. Maintainability
6. Readability
7. Operations
8. Consistency
9. Concurrency

## Dimension chceklist

** Change design** - Do the pieces in this change fit together ? Does it belong here vs a shared library ? Does it integrate with the rest of the system ? Wrong layer or module, speculative features not needed now, change fights existing architecture
**Complexity** - Can a reader understand lines, functions and types quickly ? Is anything more generic or elaborate than the problem requires _ Deep nesting , clever one liners
**Correctness** - Does behavior match intent for nomral, empty, null and error cases ? Are resources and lifetimes handled ? Off by one, wrong operator, swallowed erros, partial failure leaves bad state
**API and contracts** - Are public surfaces stable documented and versioned if neede ? Are consumers identified ? Breaking change without migration , leaky internals through public API
**Tests** Do test exist for new or changed behavior ? Any obvious assertion gaps _ behavior change with no tests when project expects them, test that cannot fail 
**Maintainability** - Will the next change be local or spread across many files ? Is duplicaiton introduced without reason ? 
**Readibility** Are names accurates ? Do comments explain why not restate what, Is docs debt addressed when behavior changed ? Misleading names, commented out code, stale docs next to changed behavior
**Operations** If new pathis run in production : logging , metrics, config, feature flags, rollback story ? Silent failure , no observability on critical new path, hard coded env assumptions
**Concistency** Does the change follow patterns already in the repo and rules 
**Concurrency* Shared mutable state without guard, check then act races, blocking in async paths

## Severity guidance

**Blocking** - Bug or security flaw in scope wiht a complete precondition -> code branch -> symptom chain, rule violation marked blocking, missing required test per project rules
**Non-blocking** - Improvement, question ,nitpick, hardening, or incomplete failure chain