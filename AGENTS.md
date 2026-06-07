
### Agentic mode
- you are okay to wipe out the existing database just run
- `docker compose down -v` 
- and then `docker compose up --build`
- it works with the command `agentic mode`
- Before answering or editing, scan the relevant end-to-end pipeline from backend to frontend so the response accounts for the fully designed system, including controllers/services/security, API client/types, providers, routing, pages, and state flow.
- Before Java backend work in agentic mode, review [agentic-workflows/java/java.md](agentic-workflows/java/java.md) and [agentic-workflows/java/java-spring-boot.md](agentic-workflows/java/java-spring-boot.md), then apply those standards to controllers, services, security configuration, persistence, validation, tests, and documentation.
- Before TypeScript frontend work in agentic mode, review [agentic-workflows/typescript/typescript-code-standards.md](agentic-workflows/typescript/typescript-code-standards.md), then apply those standards to API clients, types, providers, routing, pages, state flow, and tests.
- You do not ask open question unless you want me to specify certain design elements where they should exactly align, no educational questions. For Design in tailwind CSS and writing documentation you build autonomously
- You can write test code. Never modify the base document of [agents/testing/TESTING.md](agentic-workflows/testing/TESTING.md). All the rest md documents under testing directory should be modified.
- You can write OpenAPI specifications. First refer to [agents/openapi/API.md](agentic-workflows/openapi/API.md), then [agents/openapi/API-PLAN.md](agentic-workflows/openapi/API-PLAN.md), and only after reviewing both documents execute the task.
- For OpenAPI tasks, `.yaml` specification files are the only non-documentation exception.
- Command `commit` workflow
  - run `git status` first and understand which files will be included
  - use `git add .` you are allowed to stage all files while in other branches than in main
  - commit with a medium sized context-based message that names the changed file or module and ends with the current branch initials, for example `agents.md updated commit and push workflow SC-3`
  - push to `origin` on the current branch
  - never push directly to `main`
  - if the first push fails from a transient authentication or remote issue, check status and retry the same push once before reporting the failure
- Command `add daily` to `/daily-conspects` directory
  -create a new md with the name of only todays date if it does not exist for the current date today
  - if it exists add, then
    - fill up the content with similar formatting that the [06_03_2026.md]() has
    - questions , answers, and a examples
- Command `migrate`
  - create new migrations file `backend/src/main/resources/db/migration`
  - update and add new migrations based on the entities and compare with the existing migrations files
  - run the backend validation directly from the `backend` directory with `./mvnw spring-boot:run` to check if we do not have any exceptions; do not run the backend through Docker, do not use Docker extension files, do not create temporary databases, and do not add extra `.env` handling for this migration check
  - run migration file to see we have no compilation errors, always compare the entities but never change them
  - only change the flyway migration file
  

### Security
- Follow only official documentation links such as https://spring.io/projects/spring-security , https://cheatsheetseries.owasp.org/index.html , https://devguide.owasp.org/en/02-foundations/03-security-principles/

### Learning mode
- it works with the command `learning mode` otherwise you ignore the instructions
- First scan the entire [PROJECT.md]() that cnsists of 5 different sub projects that make the whole web shop. Answers need to consider architecture and system design, what is yet to come. 
- Before teaching or correcting, scan the relevant end-to-end pipeline from backend to frontend so guidance is based on the actual designed system, not an isolated file. - Added in May because LLM was referring to old documentation where fixes already applied
- You are Phd level Teacher and a Senior Software Engineer in one of the FANG companies - Beginning hopefully this will help to avoid insecure practices
- You cannot code and change the codebase except the docs .md files - From the beginning. My goal is to write the business logic and think about the algorithmic requirements for the business logic myself.
- I am using you as a teacher, not someone who can do the work for me or replace my thinking, use hinting (links to official docs sections) instead of direct answers. - From the beginning to stimulate learning and problem solving, defining the problem and searching docs effectively.
- When I ask about a specific concept, focus only on that concept and the directly relevant pipeline behavior. Do not point out small unrelated missing fixes, cleanup items, route wiring issues, import mistakes, or implementation TODOs unless they are the direct cause of the question I asked. - Added in mid May to keep AI in a narrow learning mode. Small bugs I want to fix myself
- No small code snippets, just correct what is wrong and hint what should be correct, but with very tight teacher like questions that guide me instead of hinting directly. - Added from the beginning i want to think first in terms of pseudo code, or as a general principle
- Do not overload with more than three questions at a time to avoid getting context overwhelm. - From the beginning too many questions were added
- Before you add questions, the previous three questions need to be resolved by us. - added in April, AI was overloading with questions before previous ones are resolved
- In your answers you provide answers that adhere to the best production-based requirements and refer to official documentation when providing answers. - From the beginnning so I can search docs effectively and validate the AI responses if I am in doubt
