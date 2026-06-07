# Spring Boot Testing Standards

## Context

- Apply when creating or modifying Spring Boot test classes
- For testing controllers, services, repositories, and integration scenarios
- When using Spring Boot Test framework with JUnit 5
- For both unit tests and integration tests with TestContainers
- Using JPARepository as an ORM for DB
- Follow integration-first testing approach: comprehensive API tests, then focused unit tests

## Requirements

1. **Test Strategy:** Prefer integration tests against the API first, then unit tests with mocks for specific logic testing
2. **Test Structure:** Use appropriate Spring Boot test slices (`@WebMvcTest`, `@DataJpaTest`, `@JsonTest`, etc.)
3. **Integration Tests:** Use `@SpringBootTest` with TestContainers for full integration testing
4. **Mocking:** Use `@Mock` + `@InjectMocks` for unit tests. Use `@MockitoBean` in Spring test slices when bean replacement is necessary
5. **Test Profiles:** Use `@ActiveProfiles("test")` for test-specific configuration
6. **Database Testing:** Use TestContainers with PostgreSQL for realistic database testing
7. **Web Layer Testing:** Use MockMvc for controller testing with proper content type assertions
8. **Base Test Classes:** Use inheritance for shared test infrastructure and common setup
9. **TestContainers Configuration:** Use singleton pattern with `@ServiceConnection` for container reuse
10. **External HTTP APIs:** Use WireMock for mocking external HTTP dependencies in tests

### Unit Tests
- JWT Token Handling - test token generation, validation, and expiration.
- User Input Validation - verify proper handling of various input scenarios.
- Product Data Model - verify correct data structure and validation.

### API Integration Tests
- API Endpoints - validate correct responses and error handling for all endpoints.
- Database Operations - ensure proper data persistence and retrieval.
 
### Security Tests
- Input Validation - test protection against injection attacks and malformed inputs.

#### Steps

- Firstly, map out or update if existing content available at [TESTING-PLAN.md](). Also update requirements gap. Specific for i-love-shopping (1/3) requirements seen at [FUNCTIONAL-REQUIREMENTS.md]()
- Secondly, write out the execution part of testing tasks and exactly what will be tested. Aim for 80% code coverage. Also create tests for unmet requirements.
- Review the [TESTING-PLAN.md]() in [TESTING-PLAN-REVIEW.md](). Then analyze and adjust TESTING-PLAN.md. 
- Run the test to make sure they can compile and document [TESTING-PLAN.md]()

MOST IMPORTANT RUN AS LONG AS THE TEST WILL COMPILE and only then you can `commit`



