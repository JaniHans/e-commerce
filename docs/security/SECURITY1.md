# Security Theory Discussion

*A cleaned and structured theory dialogue based on the raw security discussion. The original transcript remains untouched in `SECURITY-DISCUSSIONS.md`.*

---

## 1. Java Access Modifiers and Encapsulation

> **Student:** I am trying to understand what `protected` means in Java, especially in a Spring Boot project. It feels like it sits somewhere between `public` and `private`, but I am not fully sure how access actually works.
>
> **Professor:** That is the right starting point. In Java, `protected` does indeed sit between `public` and `private`.
>
> A `protected` member can be accessed:
> - inside its own class,
> - inside subclasses, even if those subclasses are in another package,
> - and by other classes in the same package.
>
> It is not accessible to unrelated classes in other packages.
>
> **Student:** So if I have a `service` package and a `controller` package, and two service classes are in the same package, then one service can access another service's `protected` field, but a controller in another package cannot?
>
> **Professor:** Correct. If `UserService` and `LocationService` belong to the same package, they can access each other's `protected` members. But a `LocationController` in another package would not be allowed to access them unless it were part of an inheritance relationship that permits it.
>
> **Student:** So Java treats this as package-based visibility, not literally folder-based visibility?
>
> **Professor:** Exactly. What matters is the declared package at the top of the Java file, not the physical folder by itself. Packages often map to folders, which is why the two ideas can seem connected, but the real rule is based on the package namespace.
>
> **Student:** And `private` is only accessible inside the class itself, right? Even if I create an object of that class, I still cannot directly access the private field.
>
> **Professor:** Exactly right. `private` members are fully encapsulated inside the declaring class. Instantiating an object does not change that. You interact with private fields through methods such as getters and setters.
>
> **Student:** So when I declare entity fields like `private String id;` and `private String name;`, I can still use them because I expose them through public getters and setters?
>
> **Professor:** Yes. That is the standard object-oriented pattern. Keep the field private, then expose controlled access through methods. That protects encapsulation and gives you a place for validation or business rules.

---

## 2. JWT Basics: Access Tokens and Refresh Tokens

> **Student:** I want to make sure I understand JWT authentication. If I use access tokens and refresh tokens, the refresh token usually goes into an HTTP-only cookie, so JavaScript cannot read it. Then where does the access token live?
>
> **Professor:** In a common setup, the refresh token is stored in an HTTP-only cookie and the access token is returned in the response body. The frontend stores the access token in memory, such as application state or a variable, and uses it for API calls.
>
> **Student:** So during login, the frontend sends credentials, the backend validates them, and then the backend sends back the access token in the response?
>
> **Professor:** Correct. The access token is often returned in JSON, for example as part of a DTO. The frontend extracts it and sends it in the `Authorization` header as a bearer token on later requests.
>
> **Student:** Does the frontend need to know the expiration time?
>
> **Professor:** Not necessarily as an absolute requirement. The JWT itself usually contains an `exp` claim. The backend is always the authority that checks whether the token is expired. The frontend may track expiration for user experience reasons, but the security decision belongs to the backend.
>
> **Student:** So when the backend validates a token, it compares the current time to the `exp` timestamp in the token?
>
> **Professor:** Exactly. If the current time is past the expiration time, the token is rejected.

---

## 3. The Refresh Flow

> **Student:** Then the refresh endpoint has to receive the refresh token from the browser, usually through the cookie, and return a new access token. Does it also issue a new refresh token?
>
> **Professor:** In a secure design, yes. The backend reads the refresh token from the HTTP-only cookie, validates it, and if it is valid, it returns a new access token and often rotates the refresh token by setting a new cookie.
>
> **Student:** So the old refresh token may be invalidated?
>
> **Professor:** Yes. That is called refresh token rotation. It reduces the risk of replay if an old refresh token is stolen.
>
> **Student:** What does the frontend do when the access token expires?
>
> **Professor:** Usually the frontend detects a `401 Unauthorized` response from a protected API call. It then calls the refresh endpoint. If refresh succeeds, it stores the new access token in memory and retries or continues the session.
>
> **Student:** So the refresh token stays hidden from JavaScript, while the access token is used actively by the frontend?
>
> **Professor:** Precisely. That separation is intentional. The long-lived credential is protected from direct JavaScript access, while the short-lived credential is used for normal authorization.

---

## 4. Error Handling and Security Messaging

> **Student:** But if the frontend reacts to a `401`, how does it avoid confusion? A `401` could happen during login because the password is wrong, and it could also happen later because the token expired.
>
> **Professor:** Good question. The meaning depends on context.
>
> During login:
> - a `401` means authentication failed.
>
> During normal authenticated API usage:
> - a `401` usually means the access token is missing, invalid, or expired.
>
> **Student:** So the frontend should not blindly refresh in every place where a `401` appears?
>
> **Professor:** Correct. It should refresh only for protected requests that already belong to an authenticated session flow. Login failure should be handled separately.
>
> **Student:** Should the backend return detailed messages such as "user not found" or "wrong password"?
>
> **Professor:** Usually no. For security reasons, the safer response is a generic message such as `Invalid credentials`. Otherwise, an attacker can learn whether a username exists.

---

## 5. Refresh Tokens in the Database

> **Student:** Does the refresh token usually have its own table in the database?
>
> **Professor:** Often yes. A common design is a `refresh_tokens` table that stores:
> - the token value or, better, a hashed representation,
> - the associated user ID,
> - issued and expiration timestamps,
> - and possibly a status such as valid, revoked, or used.
>
> **Student:** Do I need a separate deleted-tokens table as well?
>
> **Professor:** Not necessarily. Many systems simply mark a token as invalid in the same table or delete it and clean up later. A separate audit table is optional and depends on your requirements.
>
> **Student:** Should the token record store a direct reference to the user?
>
> **Professor:** Yes. The most practical structure is to store a `user_id` foreign key in the refresh token table. That creates a many-to-one relationship: many refresh tokens can belong to one user.
>
> **Student:** So a strict one-to-one relationship between user and refresh token would usually be too limited?
>
> **Professor:** Exactly. Users often log in from multiple devices or sessions, so one user may need multiple refresh tokens.

---

## 6. Stateless JWTs and When the Database Is Used

> **Student:** One thing still confuses me. JWT is supposed to be stateless, so after login, should the backend still query the database on every request just to confirm that the user exists?
>
> **Professor:** In the typical JWT design, no. That is one of the main benefits.
>
> Once the backend has issued a valid access token, later protected requests can usually be validated by checking:
> - the token signature,
> - the token claims,
> - and the expiration time.
>
> No database query is required for every ordinary request.
>
> **Student:** So the database is mainly involved during login, refresh, re-authentication, or revocation logic?
>
> **Professor:** Exactly. JWT reduces the need for database-backed session checks on every request. The database comes back into the picture when you are dealing with refresh tokens, account state changes, or revocation strategies.

---

## 7. Repositories, Relationships, and Query Design

> **Student:** If I have users, profiles, and refresh tokens, should each main entity have its own repository in Spring Data JPA?
>
> **Professor:** Usually yes. It is common to define a repository for each aggregate root or main entity that your application needs to manage directly.
>
> **Student:** Then what is the point of joins if I already have multiple repositories? Would I not still end up making separate queries?
>
> **Professor:** Sometimes yes, and that is acceptable. Repositories represent separation of concerns. Joins are not there to eliminate all separate repositories; they are there to optimize the cases where you need related data together.
>
> **Student:** So if I validate a refresh token and then need the user, I might still touch both domains, but that does not mean every case must be a join?
>
> **Professor:** Correct. Use joins when you need combined data in one efficient query. Use separate repository calls when that is simpler and still appropriate.

---

## 8. The N+1 Query Problem

> **Student:** My professor mentioned a performance problem: if I load users and then iterate over them to fetch related records one by one, that becomes inefficient. Is that the N+1 problem?
>
> **Professor:** Exactly.
>
> The pattern looks like this:
> 1. One query loads all users.
> 2. Then one additional query is executed for each user's related data.
>
> If you load 100 users and then fetch tokens or profiles individually, you create 101 queries. That is the classic N+1 problem.
>
> **Student:** So the better approach is to join the tables and let the database assemble the combined result in one query?
>
> **Professor:** Precisely. The database is optimized for relational operations. If you know you need related data, a join or fetch join is often the right choice.

---

## 9. `findAll`, DTOs, and What Queries Return

> **Student:** Then when is `findAll()` actually appropriate?
>
> **Professor:** `findAll()` is fine when you only need the direct fields of the main entity and do not need related data. For example, if you only need user email addresses or usernames, `findAll()` may be enough.
>
> **Student:** But if I need related data such as profiles or refresh tokens, I should prefer a relationship-aware query?
>
> **Professor:** Yes. In those cases, write a query that fetches what you actually need instead of loading a base entity and then causing extra queries later.
>
> **Student:** And what does such a query return? Raw rows? Entities? DTOs?
>
> **Professor:** At the database level, it returns rows. JPA then maps those results into Java structures. Depending on your design, the result can become:
> - entities,
> - projection interfaces,
> - or DTOs.
>
> **Student:** So both full entities and custom DTOs are possible?
>
> **Professor:** Exactly. It depends on whether you want domain objects or a narrower data shape.

---

## 10. Entity Relationships and Foreign Keys

> **Student:** If I define a one-to-many relationship in Spring Boot, does the user ID automatically become a foreign key on the related table?
>
> **Professor:** Conceptually, yes. When you declare a relationship such as `User` to `RefreshToken`, the ORM maps the primary key of the user as a foreign key in the refresh token table.
>
> **Student:** Does that create a third table automatically?
>
> **Professor:** Not for one-to-many. A foreign key is usually just a column in the child table that references the parent table's primary key.
>
> **Student:** So there is no extra table unless I am dealing with many-to-many?
>
> **Professor:** Correct. Many-to-many relationships often require a join table. One-to-many usually does not.
>
> **Student:** Can I think of the foreign key as a reference, similar to a variable pointing to another object?
>
> **Professor:** That is an excellent analogy. A foreign key does not copy the whole related record. It stores the identifier of the related record, much like a reference points to something already defined elsewhere.

---

## 11. Why Model Relationships Instead of Only Storing IDs?

> **Student:** If I can just store a user ID in the refresh token table and manually fetch the user, why bother defining one-to-many relationships in JPA at all?
>
> **Professor:** Because relationships do more than store IDs. They make the domain model more expressive and allow the ORM to help with navigation, consistency, and loading strategy.
>
> **Student:** So the benefit is not just persistence, but also cleaner application design?
>
> **Professor:** Exactly. With proper relationships, the model communicates intent. The ORM can also help with cascading operations and controlled loading behavior.

---

## 12. Lazy Loading, Eager Loading, and Practical Tradeoffs

> **Student:** By default, should these relationships be lazy-loaded?
>
> **Professor:** In many JPA scenarios, yes. Lazy loading avoids pulling related data unless it is actually needed.
>
> **Student:** But if I later access related data in a loop, do I risk the N+1 problem again?
>
> **Professor:** Yes. That is the tradeoff. Lazy loading is a good default when related data is optional, but if you know in advance that you need it, you should fetch it explicitly with a join or fetch strategy designed for that use case.
>
> **Student:** So the real rule is not "always lazy" or "always eager," but "load according to the query use case"?
>
> **Professor:** Exactly. Good data access design is contextual.

---

## 13. A Walkthrough of the Frontend-Backend JWT Flow

> **Professor:** Let us test your understanding. How does the frontend first obtain an access token?
>
> **Student:** The frontend sends a `POST` request to a login endpoint with credentials. If authentication succeeds, the backend returns an access token in the response. The frontend stores it in memory and sends it back on later API calls.
>
> **Professor:** Good. And how is the access token usually sent on those later calls?
>
> **Student:** In the `Authorization` header as `Bearer <token>`.
>
> **Professor:** Correct. Now what happens when it expires?
>
> **Student:** A protected request returns `401`, the frontend catches that, calls the refresh endpoint, and the backend uses the HTTP-only refresh token cookie to issue a new access token.
>
> **Professor:** Exactly. That is the standard mental model.

---

## 14. JWT Signatures: Integrity, Not Secrecy

> **Student:** I used to think the JWT signature was there so the backend could read the payload. Is that correct?
>
> **Professor:** Not quite. The payload is not secret simply because the token is signed. In a normal JWT, the payload is base64-encoded, not encrypted. Anyone holding the token can read the payload.
>
> **Student:** Then what does the signature actually do?
>
> **Professor:** It proves integrity and authenticity. The backend signs the token when it creates it. Later, when the token is presented again, the backend verifies that the token has not been altered and that it was issued by a trusted signer.
>
> **Student:** So the signature tells us whether the token is trustworthy, not whether the payload is hidden?
>
> **Professor:** Exactly.

---

## 15. Symmetric and Asymmetric Signing

> **Student:** My professor also talked about private keys and public keys. Who signs what in that model?
>
> **Professor:** In asymmetric cryptography:
> - the private key signs,
> - the public key verifies.
>
> **Student:** So the backend keeps the private key secret, signs the JWT, and other systems can use the public key to verify that the token really came from the backend?
>
> **Professor:** Precisely. That is why the private key must remain protected. If it leaks, an attacker could create apparently valid tokens.
>
> **Student:** So the public key can be shared openly because it can only verify, not sign?
>
> **Professor:** Correct. That is the core advantage of asymmetric signing.

---

## 16. Where Sensitive Keys Are Stored

> **Student:** Then where do private keys live in a real system? In a `.env` file?
>
> **Professor:** In production, that is usually not the best approach. Sensitive keys are commonly stored in dedicated secret-management systems such as cloud secret managers, vault systems, or hardware security modules.
>
> **Student:** And how does the application read them?
>
> **Professor:** At runtime, the backend authenticates itself to the secrets system and requests the key through a secure API. The secret is then made available to the service in memory for as long as needed.
>
> **Student:** But if a secret is in memory, could it still be leaked?
>
> **Professor:** In theory, yes. That is why operational security matters. Restrict access, sanitize logs, and ensure ordinary developers do not have unnecessary access to production environments or production secrets.
>
> **Student:** So secure secret storage is not just about where the key is saved, but also about who can access the runtime environment?
>
> **Professor:** Exactly. Security is both technical and operational.

---

## 17. Closing Summary

> **Student:** So if I summarize:
> - `protected` is package-aware and inheritance-aware,
> - `private` is only for the declaring class,
> - access tokens are usually short-lived and kept in memory,
> - refresh tokens are usually stored in HTTP-only cookies,
> - refresh tokens often live in their own table with a `user_id`,
> - JWTs are stateless for normal request validation,
> - joins help avoid the N+1 problem,
> - foreign keys are references, not copies,
> - and JWT signatures prove integrity rather than secrecy.
>
> **Professor:** That is a strong summary. If you keep those ideas connected, the architecture becomes much easier to reason about. The key is to see how language design, database design, and authentication design all work together rather than as isolated topics.
