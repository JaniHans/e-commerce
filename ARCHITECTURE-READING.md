# Architecture Reading Roadmap

Goal: build the foundation for agentic software development research while becoming a modern software architect. The path is ordered linearly: start with architecture vocabulary, then domain modeling, then data systems, then reliability, security, distributed integration, cloud review, open-source case studies, and finally agentic systems.

Last link review: 2026-06-03.

## Linear Progression

### 1. Software Architecture In Practice, 4th Edition

Start here because you need architecture vocabulary before studying specific technologies. This gives you quality attributes, tradeoffs, architecture documentation, and architecture evaluation.

Primary link: https://www.oreilly.com/library/view/software-architecture-in/9780136885979/

Publisher link: https://www.informit.com/store/software-architecture-in-practice-9780136885887

SEI series overview: https://www.sei.cmu.edu/library/software-architecture-books-from-sei-series-in-software-engineering/

Focus while reading:

- What quality attributes are.
- How architecture decisions create tradeoffs.
- How to evaluate architecture before implementation.

### 2. Domain-Driven Design

Read this after the architecture foundation because architecture should serve the business domain, not the framework. This teaches how business concepts become boundaries, aggregates, modules, APIs, and shared language.

Primary link: https://www.oreilly.com/library/view/domain-driven-design-tackling/0321125215/

Community page: https://www.dddcommunity.org/book/evans_2003/

Focus while reading:

- Ubiquitous language.
- Bounded contexts.
- Aggregates and invariants.
- How domain boundaries shape code boundaries.

### 3. Designing Data-Intensive Applications, 2nd Edition

Read this after DDD because once you understand domain boundaries, you need to understand the data tradeoffs behind those boundaries. This is the main foundation for storage, replication, partitioning, transactions, streams, consistency, and distributed data systems.

Primary link: https://www.oreilly.com/library/view/designing-data-intensive-applications/9781098119058/

Author page: https://martin.kleppmann.com/2017/03/27/designing-data-intensive-applications.html

Focus while reading:

- Reliability, scalability, and maintainability.
- Transactions and isolation.
- Replication and partitioning.
- Batch and stream processing.

### 4. Google Site Reliability Engineering Book

Read this after data systems because production architecture is not finished when the design compiles. This teaches SLIs, SLOs, error budgets, monitoring, incident response, toil, and operational maturity.

Link: https://sre.google/sre-book/table-of-contents/

Focus while reading:

- SLIs and SLOs.
- Error budgets.
- Monitoring and alerting.
- Incident response and postmortems.

### 5. OWASP Application Security Verification Standard, v5.0.0

Read this after reliability because production systems must be both available and secure. ASVS gives you security requirements as a verification model, not vague best practices.

Project link: https://owasp.org/www-project-application-security-verification-standard/

Releases: https://github.com/OWASP/ASVS/releases

Focus while reading:

- Authentication requirements.
- Session management.
- Access control.
- API and data protection requirements.

### 6. Enterprise Integration Patterns

Read this once you understand single-system domain, data, reliability, and security concerns. This teaches messaging, queues, routing, retries, fan-out, dead-letter channels, and integration between systems.

Link: https://www.enterpriseintegrationpatterns.com/

Focus while reading:

- Message channels.
- Message routing.
- Message transformation.
- Retry and dead-letter patterns.

### 7. Microservices Patterns, 2nd Edition MEAP

Read this after integration patterns because microservices are mostly about boundaries, communication, data ownership, and operational cost. This gives you decomposition, distributed transactions, sagas, API composition, and service data ownership.

Note: the second edition is the most current edition, but it is still in Manning Early Access. Use it for up-to-date material; use the previous edition if you want a fully final book.

Most current edition: https://www.manning.com/books/microservices-patterns-second-edition

Pattern catalog: https://microservices.io/

Stable previous edition: https://www.manning.com/books/microservices-patterns

Focus while reading:

- Service decomposition.
- Database per service.
- Saga pattern.
- API gateway and API composition.

### 8. AWS Well-Architected Framework

Read this after the distributed-systems material because it gives you a cloud architecture review vocabulary: operational excellence, security, reliability, performance efficiency, cost optimization, and sustainability.

Current docs: https://docs.aws.amazon.com/wellarchitected/latest/framework/welcome.html

Focus while reading:

- How architecture reviews are structured.
- What questions expose weak production assumptions.
- How reliability, security, cost, and operations interact.

### 9. The Architecture Of Open Source Applications

Read this before agent-specific material so you can study real mature systems and see how architecture decisions appear in actual codebases.

Link: https://aosabook.org/en/

Focus while reading:

- Why each system is shaped the way it is.
- Which constraints drove the design.
- How implementation details reflect architectural tradeoffs.

### 10. Building Effective Agents

Now move into agentic systems. Start here because it separates workflows from agents and keeps the design grounded in simplicity, tool use, orchestration, and evaluation.

Link: https://www.anthropic.com/engineering/building-effective-agents

Focus while reading:

- Workflows vs agents.
- Tool use.
- Agent orchestration.
- Evaluation and failure modes.

### 11. OpenAI Prompting Guide

Read this after the agent architecture overview because prompts are not just text. In agentic systems, prompts define task boundaries, tool contracts, instruction hierarchy, and repeatable behavior.

API guide: https://platform.openai.com/docs/guides/prompting

Help Center best practices: https://help.openai.com/en/articles/10032626-prompt-engineering-best-practices-for-chatgpt

Focus while reading:

- Instruction clarity.
- Context boundaries.
- Tool-use instructions.
- Evaluation-friendly prompts.

### 12. OpenAI Agents SDK Documentation

Read this after prompting because SDK concepts become clearer once you understand the behavioral contract you want. This gives concrete agent construction concepts: tools, handoffs, guardrails, tracing, and orchestration.

API guide: https://platform.openai.com/docs/guides/agents-sdk/

JavaScript SDK docs: https://openai.github.io/openai-agents-js/guides/agents/

2026 SDK update: https://openai.com/index/the-next-evolution-of-the-agents-sdk

Focus while reading:

- Tools.
- Handoffs.
- Guardrails.
- Tracing and observability.

### 13. Agent2Agent Protocol

Read this last because multi-agent interoperability only makes sense once you understand single-agent design, tool boundaries, system security, and distributed-system tradeoffs.

Current specification: https://a2a-protocol.org/latest/

GitHub organization: https://github.com/a2aproject

Linux Foundation project announcement: https://www.linuxfoundation.org/press/linux-foundation-launches-the-agent2agent-protocol-project-to-enable-secure-intelligent-communication-between-ai-agents

Focus while reading:

- Agent interoperability.
- Authentication between agents.
- Protocol boundaries.
- Cross-agent task delegation.

## Project-Relevant First Pass

For this project, use this shorter first pass before attempting the full roadmap:

1. Software Architecture In Practice, 4th Edition
2. Domain-Driven Design
3. Designing Data-Intensive Applications, 2nd Edition
4. OWASP Application Security Verification Standard, v5.0.0
5. Google Site Reliability Engineering Book
6. Building Effective Agents

Reason: the project already touches authentication, sessions, database schema evolution, API contracts, frontend state, and security requirements. Those areas benefit more from strong system-design fundamentals than from starting with agent orchestration.

## Working Principle

Do not study agentic software development as only prompt orchestration. Study it as production software architecture where agents are one kind of runtime component with:

- inputs and outputs
- tool permissions
- state boundaries
- error handling
- observability
- security controls
- evaluation criteria
- rollback and human review paths
