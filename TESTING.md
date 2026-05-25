### Unit Tests

- JWT Token Handling - test token generation, validation, and expiration.
- User Input Validation - verify proper handling of various input scenarios.
- Product Data Model - verify correct data structure and validation.

### API Integration Tests
- API Endpoints - validate correct responses and error handling for all endpoints.
- Database Operations - ensure proper data persistence and retrieval.
 
### Security Tests
- Input Validation - test protection against injection attacks and malformed inputs.

Firstly, map out and review or re-create [TESTING-PLAN.md]() for the required dependencies and libraries for the current stack what is needed. We have Maven project in Spring-Boot not Gradle.

- Secondly, write out the execution part of testing tasks and exactly what will be tested. We don't need to test everything only that the correct API flows work for the existing codebase.
- Focus should not be quantity, but specific to testing points for Testing points for i-love-shopping (1/3) given the 3 modules in hand Unit Tests, API Integration Tests and Security Tests while combining the fundamentals such as log in , registration, refreshing token, access token access.

Review the [TESTING-PLAN.md]() in [TESTING-PLAN-REVIEW.md](). Then analyze and adjust TESTING-PLAN.md. 

Thirdly, execute test hard and test smart. Use up-to-date, reputable testing frameworks and libraries to enhance the quality and efficiency. If you need to change some of the Java code for configuration purposes thats fine

Finally, run through the tests and see if they are actually executable that there arent any errors and the testing methods are actually working. Do not focus on the testing output errors, that just means there is a bug. The important point is that tests are running, the result i will analyze myself.