“So I'm trying to think what protected means in Java Spring Boot. It doesn't, it means it's different from private and public in a way that it belongs to the class. It's not like completely private, but it, so you can use a protected field or method if it, I don't know, if you instantiate the class or no.”
00:23

In Java, the "protected" access modifier sits between "public" and "private" in terms of visibility. A protected member is accessible within its own class, within any subclass (even if that subclass is in another package), and also within the same package. It does not allow just any class to access it (like public does), but it's not as restrictive as private. So if you subclass a class, you can access its protected fields or methods directly, even if the subclass is in a different package. But just instantiating a class is not enough to gain access to protected members; you need to be in the same package or a subclass. In Spring Boot, this is often relevant when structuring your domain, entities, or service hierarchies, where controlled access might be needed for extension but not full public exposure.

“So basically, okay, so let's say I have two packages, service and controller, and I have protected in, and then in service I have user service, location service, and in user service I have protected field, so I can access that from location service, but not from, let's say, location controller that is in another package, yeah?”
00:28

Exactly. If both UserService and LocationService are in the same package, they can access each other’s protected fields or methods. But if LocationController is in a different package (which is typically the case in a clean architecture), it won’t have access to those protected members. In other words, protected ensures a form of scoped visibility—it’s open to the same package and subclasses, but not to unrelated classes in different packages.

“So that's kind of Java treats it in a, it's kind of directory-based as well, the protected, how it knows that it's like a folder-based system in a way, yeah. Although it's not entirely correct, package is not like a folder, it's something else, but I don't know what it is.”
00:16

Yes, you’re right that it’s not literally about folders, but it does appear that way at first glance. In Java, packages are a namespace mechanism. While packages often correspond to directory structures (e.g., a package named “com.example.service” maps to a directory structure like com/example/service), what actually matters is the declared package at the top of each Java file. The Java compiler and runtime use this declared package to determine visibility rules. So “protected” is tied to the package name, not the physical folder. It’s a logical grouping of classes that the language enforces, ensuring that protected members are accessible within their package namespace or through inheritance.

“But a private class, a private class you can, or private field, or...”
00:06

A private field or method

“Or a private method, you can only access when it's inside the class. Yeah, not even instantiating the class wouldn't allow you to use it, right?”
00:12

That's exactly right. A private field or method is strictly encapsulated within its own class. No other class, even subclasses or classes in the same package, can access it directly. Instantiating the class only gives you access to its public or protected members. Private members are strictly internal to the class that declares them, ensuring full encapsulation.

“So, what, wait, but when I use like an entity field, I usually put private string ID, private ID, name, but then I can use it. I mean, I can set it and get it, I think, or are you used to use public? I don't remember.”
00:18

What you're likely doing is using getter and setter methods (or a framework like Lombok that generates them for you). Even if a field is private, you can provide public methods

“Ah, yeah. Yeah, yeah, yeah, of course, I'll get the setter method will allow me to you because it's using this public method to get a private field, yeah?”
00:09

Exactly! The getters and setters are public methods that provide controlled access to private fields. By keeping the fields private, you encapsulate the internal state of your object, ensuring that any access or modification occurs through these methods. This gives you flexibility—like adding validation, logic, or constraints—while still maintaining encapsulation.

“So regarding JWT tokens, I'm thinking again, when I have access tokens and refresh tokens on the backend, I send a refresh token as a HTTP-only cookie that the browser received, but the JavaScript cannot read it. But does the JavaScript then store the access token in a memory, right? It's in a like a variable, right? So the backend is sending over the access token, or which one is in the HTTP-only cookie?”
00:32

The HTTP-only cookie is typically used to store the refresh token. The reason is that refresh tokens last longer and you want them protected from JavaScript access to mitigate cross-site scripting risks. The access token, on the other hand, is typically returned from the backend and handled in memory by your frontend code (like in a JavaScript variable or state). The frontend uses that access token to make API requests until it expires. When the access token expires, the frontend sends the refresh token (automatically with the cookie) to request a new access token. So, in short: the refresh token sits in the HTTP-only cookie, and the access token resides in memory on the client side.

“But how it's sending over the access token? It is sending, you make a post request, login, your credentials are correct or whatever, Google OAuth redirects you, and then backend sends you an access token. In which format or how it's sending it?”
00:22

The access token is typically sent in the body of the response (often in JSON format) when you log in or when you refresh. For example, the backend might respond with a JSON payload like {"accessToken": "your.jwt.token", "expiresIn": 3600}. Your frontend code (like JavaScript) then extracts the token and stores it in memory—like in a variable or state management. When making subsequent API requests, you send this access token in the Authorization header as a bearer token—for example, Authorization: Bearer your.jwt.token. This keeps the access token in a secure, temporary location—memory—while refresh token management remains in the HTTP-only cookie.

“Ah, so it's sending just a response, but that response could be a DTO and the response is, is it enough? It is a string, the front-end doesn't need to know what is the expiry date. It only needs the access token. I mean, the expiry date, but how you check then the expiry date from the backend?”
00:20

Yes, the backend typically sends the access token as a string in a response, often as part of a DTO (Data Transfer Object). The frontend doesn’t need to know the expiration date directly; instead, the expiration time is encoded inside the JWT (JSON Web Token) itself. A JWT has a payload containing claims, and one standard claim is "exp" (expiration time). The backend sets this when it generates the token. On the frontend, you typically track the time when the token was issued or simply catch the 401/403 responses (unauthorized) if the token expires. When the token is expired, the frontend can initiate a refresh flow, sending the refresh token (via the cookie) to get a new access token. On the backend side, the server checks the expiration claim of the token during validation and rejects it if it’s expired.

“So basically, so basically the backend is just, when it's checking the validation, it's taking time now and just deducting the time that it was issued on the frontend or the backend.”
00:19

Exactly. On the backend, the token itself contains an "exp" (expiration) claim, which is a timestamp. When the backend receives a request with a token, it checks the current time against that "exp" timestamp. If the current time is beyond the expiration time, the token is invalid. On the frontend, you don't directly calculate this. Instead, you either rely on the token failing (e.g., the backend responds with an unauthorized status) or you track when you received it and its duration. But the actual authoritative check is always on the backend when it validates the token.

“So the backend, you need the refresh endpoint to also do something. It needs to take, it needs to receive from the browser the HTTP-only cookie as a refresh token, and then return as a response once again a JWT token. And then it needs to invalidate the refresh token, I don't know, if delete it or from the database, and then put, I guess, ah no, the response needs to be a new JWT access token and HTTP-only new refresh token.”
00:33

You've got the right idea. When the frontend calls the refresh endpoint, the backend reads the refresh token from the HTTP-only cookie. If the refresh token is valid, the backend issues a new access token and typically a new refresh token as well. The new access token is returned in the response, while the new refresh token is set as a new HTTP-only cookie. If you’re implementing more secure flows, you might also invalidate or rotate the refresh token, meaning the old refresh token can’t be reused. In short, each successful refresh typically results in a new access token and a new refresh token. The backend checks the refresh token’s validity—often against a database or through cryptographic verification—before issuing new tokens.

“And usually the refresh token has its own table, right? And does it also have a deleted refresh token table, or how many tables are there? And do we need to join the table with the user, right?”
00:17

There’s no universal rule, but a common approach is to have a table that stores refresh tokens, often with columns like the token itself (or a hashed version), the user ID, issued time, expiration time, and maybe a status flag (like valid/invalid). When you invalidate a refresh token, you can simply mark it as invalid in the same table. Some systems prefer to delete the used refresh token, while others just mark it invalid and clean up periodically. Usually, this refresh token table is linked to your user table via a user ID. When validating or issuing tokens, the backend often joins the refresh token to the user (or queries by user ID) to confirm ownership and validity. How many tables depends on complexity: a single refresh token table often suffices, but some systems add audit tables if you need historical tracking of refresh token usage.

“Yeah, but the question is again, is it, I don't understand, there's the, should we use the now one-to-one or do we just store the ID on the token with the user ID and the token side?”
00:17

The most common and practical approach is to store a user ID (or a user reference) directly on the refresh token record. In other words, the refresh token table would have a column like "user_id" or "user_reference" that links it back to the user. This is a many-to-one relationship: one user can have multiple refresh tokens (for example, one per device or session). In that structure, there’s no need for a separate one-to-one entity. Instead, you query by the refresh token, check its validity, and use the user_id from that record to identify the user. A strict one-to-one relationship between a user and a single refresh token is generally too limiting since users often need multiple sessions. So, a many-to-one setup with a user ID stored in the refresh token record is the norm.

“And then the problem is also the database optimization, and I didn't understand exactly what the professor was talking. If you don't join tables and you iterate over, let's say, users to find all the access tokens, you're just doing so too many queries against the database one by one, where in fact you can do something in the database, like join tables, and then you would have only like one query.”
00:29

Your professor was highlighting the difference between what's known as the "N+1 query problem" and an optimized relational approach. If you retrieve users first and then make separate queries for each user’s tokens (one query per user), you end up with N+1 queries—one for the users, then one for each user’s tokens. That’s inefficient and can drastically increase load. Instead, you use a join: you write one query that combines users and their tokens in a single result set. The database does the heavy lifting internally, matching users with their tokens, and returns everything in one go. In short, joining tables is a database optimization that reduces the number of queries, improves efficiency, and avoids unnecessary back-and-forth between your application and the database.

“But that would mean you need to do a join via repository interface that extends JPA repository, an example, in Spring Boot. So basically, you couldn't, if you want, even if you had join or one-to-one or one-to-many join tables with users and profiles, you could not, you shouldn't do find all users and then start iterating all the profiles, right?”
00:30

Exactly. You should avoid fetching all users and then iterating over each one to find associated profiles or tokens. Instead, you define a method in your repository interface that leverages relationships. With Spring Data JPA, if you have an entity relationship (like one-to-many or many-to-one), you can use JPQL or derived queries. For example, you could write a method that fetches users with their profiles or tokens in one query. When you call that method, the query joins the tables at the database level and returns all the needed data in one round trip. This is far more efficient than querying each related entity individually. So yes, you should structure your repository methods to leverage joins and fetch relationships in one go.

“But what would it return? And it would return like a, what, a profile DTO, or how can it, how can the database, I mean, the database is storing entities, so it would just, what would it return? Profiles or entities?”
00:17

When you use Spring Data JPA to join related entities, the database still returns raw result sets. But on the application side, JPA maps those results back into entity objects or DTOs. If you’re returning entities, you’ll receive fully populated entity objects—like User entities with their Profile entities loaded according to your relationship mappings. If you prefer not to return entities (for example, to decouple the database structure from your API), you can use a projection or a DTO. In that case, you’d define a query that selects only the fields you need, and Spring Data JPA can map those results into a DTO or projection interface. So, depending on your design, the query can return entities or map directly to lightweight DTOs. Both are possible with proper configuration.

“But when can you use find all? Find all, you can only use if you, let's say, have users, user entities, you use find all, and then you can just, you want to iterate or use data for the user that is not, let's say, tied to a refresh token table, not tied to a profile table, it is just tied to, let's say, user emails, user passwords, whatever, yeah?”
00:27

Exactly. You can use a simple findAll when you're dealing with standalone data directly tied to the entity itself, without needing related entities. For example, if you just need a list of all users to access their emails, usernames, or other fields stored directly on the user entity, findAll is efficient. It returns the entities as they are, without pulling in relationships. However, when you have related data—like refresh tokens or profiles—then you avoid calling findAll on the main entity and instead use a query or relationship-aware fetch strategy to bring back all the needed data in one go. In short, findAll is fine when you’re just dealing with the main entity’s direct data.

“So when storing, let's say, user ID in the refresh token table, you would just do, in the refresh token service, you would just do user repository find by ID, user ID from the refresh token table, that is a user ID, and then you wouldn't, you wouldn't fetch, even you wouldn't even fetch probably a refresh token table necessarily. Yeah, that's fine. So you're using another table's ID and then using another repository ID to fetch that specific user.”
00:37

Yes, that approach is perfectly fine. When you have the user ID stored in the refresh token table, you can indeed use it to fetch the user directly via the user repository, without needing to load the refresh token first unless there’s a reason to. The refresh token’s primary purpose is to handle token validity and refreshing, but once you have the user’s ID, you can pivot straight to the user entity. This is a common pattern: you use foreign keys (like user ID) to navigate between tables. The key point is to avoid unnecessary queries—if you only need the user at that point, fetching it directly from the user repository using the ID is efficient and clean.

“Okay, so why would you use then a one-to-many relationship if you can just store the user ID and what's the point then?”
00:07

A one-to-many relationship in your entity model is about more than just storing an ID—it enables you to treat related data as part of the domain model, allowing you to navigate the relationship naturally. With a one-to-many mapping, you can load a user and their related tokens (or other entities) in a single query or fetch them lazily when needed. It also ensures that relationships are defined at the model level, keeping your logic cleaner. If you rely solely on storing IDs and manually fetching related data, you’re essentially replicating what the ORM can do for you. The relationship mapping helps maintain data integrity (e.g., cascading deletes or updates) and provides a more expressive, object-oriented way to deal with related data. In short, the relationship allows the ORM to handle consistency, eager or lazy loading, and makes your code more expressive and maintainable.

“So by default, you would need to set it to lazy loading if you do those joined tables or relationships, whether it's one-to-many, one-to-one, many-to-many.”
00:13

Yes, by default, many JPA implementations (like Hibernate) set relationships to lazy loading. This means related entities aren’t fetched until you explicitly access them. This is efficient when you don’t always need the related data. If you know you want the related entities immediately (e.g., users with all their tokens), you can specify eager fetching in your mapping or write a query to join and fetch everything at once. The key is to balance it—defaulting to lazy prevents unnecessary data loading, but when you truly need related data, eager fetching or explicit join queries ensure you get everything in a single optimized call.

“Because if you set it to lazy, then again, if you need more data from other tables, you'll be again doing the N plus 1 problem.”
00:07

Precisely. If you leave it as lazy loading and later access related entities in a loop or repeatedly, you risk triggering the N+1 problem again—each access might generate another query. To avoid that, if you know upfront that you need related data (like associated tokens or profiles), you should use a fetch join in your query or explicitly configure eager loading for that case. The key is to plan your data needs—fetch eagerly or join in advance when you need related data, but keep it lazy when you don’t. That way, you avoid unnecessary queries while preventing inefficiencies.

“What else?”
00:00

It seems like you’ve had a deep dive into how relational data and your domain logic connect. If you have any other practical scenarios you want to talk through—whether it’s structuring repositories, handling token flows, or optimizing queries—feel free to ask. I’m here to help you reason through the next steps or clarify anything further!

“But so for each entity, you need to have a different repository as well, yeah?”
00:05

Yes, typically each aggregate root or primary entity you want to manage directly will have its own repository. In Spring Data JPA, you often define a repository interface per entity (or aggregate root) that extends something like JpaRepository or CrudRepository. This gives you out-of-the-box methods for that entity—like saving, finding by ID, or finding all. You don’t necessarily need a repository for every small related entity if it’s managed strictly through the aggregate, but for entities you work with directly—like User, RefreshToken, Profile, etc.—separate repositories keep your logic modular and clear.

“So, ah, okay. But then on the other hand, the refresh token is always related to the user domain. I mean, yes, you could have two different repositories, user repository and a refresh token repository, but then wouldn't you, then what's the point of joining them? Wouldn't you, wouldn't you anyway always, first you get an income request, login or refresh or whatever you use, check the user repository, and then you check the refresh token repository. So you're doing again two queries. Well, actually, in fact, the JWT token point is that it is stateless, so you wouldn't have to do a check anyway afterwards. So many things, complicated.”
00:47

It’s normal for it to feel complex because you’re balancing concerns like security, performance, and design clarity. In practice, the separation of repositories gives you flexibility. Yes, for a refresh flow, you’ll validate the refresh token and then confirm the user. But you might have other scenarios where you deal with users or tokens independently. The point of the join is to optimize queries when you need data from both sides in one go. But you don’t always have to join them. A JWT is stateless, so it often avoids database checks on every request. You only check the refresh token when you need a new access token. In short, the separation of concerns keeps your logic clean, and joins are used when you need combined data. Otherwise, the structure allows you to handle each domain area appropriately.

“So whenever someone is using a JWT token, to review it from the database perspective, we should always check that when he is logging in, obviously then he needs to put the credentials, it needs to be checked in the backend and there is a query on the database, but after, once you're authenticated, once you navigate through the pages, the backend shouldn't, the JWT should be enough, there shouldn't be any database queries whether this user exists or not from that JWT token, right? Because that is the whole point, the whole benefit of the JWT token, it's stateless.”
00:40

Yes, you’re spot on. Once the user is authenticated and holds a valid JWT, the main benefit is that the backend doesn’t need to query the database on every request to check if the user exists or is valid. The JWT itself carries the claims (like user ID, roles, etc.) and is cryptographically signed, meaning the backend can validate the token’s signature without a database call. As long as the token is valid (not expired, signature correct, etc.), you trust it. You only hit the database again when you need to refresh tokens (via the refresh token) or when the user explicitly re-authenticates. In short, during normal authenticated use, the backend relies on the JWT alone, with no database check per request.

“And when we're using like a one-to-many or these join table relationships, so basically, the primary key is the, you know, user ID, preferred stroke ID, whatever, but once we start joining them, does it, do we automatically in Spring Boot with the user ID, for example, becomes the foreign key?”
00:22

Yes, that’s right. When you define a relationship—for example, a one-to-many from User to RefreshToken—Spring Data JPA, via the ORM (like Hibernate), will map the user ID as a foreign key in the related table (in this case, the refresh token table). You define the relationship in the entity class (e.g., with annotations like @OneToMany and @ManyToOne), and the ORM manages the foreign key mapping under the hood. So when you join them, the user ID (or whatever primary key) acts as the foreign key, and JPA will generate the appropriate SQL joins for you. In other words, yes, the foreign key relationship is automatically handled once you properly define the entity relationships.

“But does the foreign key also create actually like a separate third table in the database, or what is going on under the hood? Why we need, how this foreign key works exactly?”
00:12

No, a foreign key doesn’t create a separate table. Instead, it’s simply a column in the related table that references the primary key of another table. In a one-to-many relationship, for instance, the "many" side (like a refresh token table) has a column (e.g., user_id) that points back to the primary key (e.g., the user table’s id). The database enforces this relationship, ensuring that every referenced user_id in the refresh token table corresponds to a valid user in the user table. So, under the hood, the foreign key is just a column in the existing table, often with a constraint to ensure referential integrity. There’s no third table unless you’re dealing with a many-to-many relationship, which is a different scenario.

“But it does take more space, right? So basically, this reference, it's almost like a, we create a const object equals object, a new object. And then we make a new variable, const object1 references object variable that holds the new instantiation of the object. So basically, the foreign key is like a variable in the database sense, a reference, it references the other table, yeah?”
00:30

Yes, that’s a good analogy. The foreign key is essentially a reference—just like a variable in code pointing to an object. In the database, it’s a column that stores the primary key value of the related record. It doesn’t duplicate the entire record—it just holds that ID. Yes, it takes a bit more space—storing that extra ID in each related row—but it’s minimal. This referencing allows the database to link rows across tables efficiently, much like a pointer or reference in programming.

“Yeah, this is super interesting. The analogy is so important to get across. I always need those analogies. This is so important. The reference, yeah, the reference. That means everything. It's not a new object, it's a reference to the old object.”
00:13

I’m glad the analogy clicked! It’s always easier when you can relate these concepts to something familiar. If you keep thinking of foreign keys as references or pointers between tables, you’ll have a clear mental model. If you ever need more analogies—or deeper dives—just let me know.

“So let's think about JWT tokens once again. Just ask me some questions again about that. Let's see if I can at least understand how it works, how is the flow backend, frontend. Ask me questions, just one by one.”
00:16

All right, let’s walk through it step-by-step. First, how does the frontend initially obtain a JWT access token? What’s the process that leads to the backend issuing one?

“Ah, well, basically the longer flow is that it does a POST, let's say, login endpoint request with the credentials. Once everything is fine, it will, and then it will do a wait, async await response from the back end, and it must receive the JWT token as a response. It stores it in memory, it stores it in memory, and while it's, so yeah, and while it's navigating through other pages, so it must carry the variable with it. It doesn't, well, it reads it, but it's carrying it around, the same react. It must carry maybe it around as a props or something, whatever, and then it's always passing it then back to the back end, yes?”
00:54

Exactly. On login, the backend returns the access token, and the frontend stores it in memory (or state management). As you navigate, the frontend attaches the token to each API request, typically in an authorization header. The backend validates the token’s signature and claims, and if all is well, it authorizes the request. Now, once the token expires, how does the frontend renew it?

“So basically, I think there must be an API call, there must be a, well, there must be like a catch error, right? You need to catch whenever the backend says the response that the access token is invalid with a standardized HTTP 404 or whatever, the frontend must catch it, and then it must need to redirect to a refresh API call, and then the backend will get the HTTP only refresh token, and then you will get another access token. I think it's something like that.”
00:42

Yes, that’s the general flow! When the frontend detects a 401 (unauthorized) response—often because the access token expired—it triggers a call to the refresh endpoint. The backend reads the refresh token (from the HTTP-only cookie), verifies it, and if valid, issues a new access token (and often a new refresh token). The frontend then continues using the new access token seamlessly. In other words, the frontend catches token expiration, requests a refresh, and keeps the session going.

“The problem now, I have a little before question. Of course, I already see another problem. So basically, but that means if we are catching on the front end, then let's say some kind of an error, we need to catch the right code and the backend must provide also the right code. I mean, what if we, what if we, what if the backend responds a 404 or 401 and then somewhere else, it's also like in some other API goes for whatever reason, it's responding a 404. So you might get messed up, but how do we unify, structure it?”
00:40

You’re absolutely right that consistency is key. Typically, you standardize your backend to return a clear HTTP status code for token issues—most commonly 401 (Unauthorized) for expired or invalid tokens. You reserve other codes (like 404) strictly for different scenarios. On the frontend, you handle the 401 specifically for token refresh logic. For other errors, you handle them according to what they represent. By keeping these status codes predictable and scoped, you avoid confusion and ensure that your frontend reacts correctly in each case.

“So, ah, so 401, you know, this is an unauthorized request, but sometimes this could come through as, let's say, a wrong password, right, or a user not found. Okay, user not found, you maybe respond a different HTTP code, but there is some overlap. And then, in some cases, would the front-end then just do a refresh and then nothing happens because it never, it didn't get an access token. It didn't get a refresh token, it's just the password was wrong, you know.”
00:30

You’re absolutely right—context matters. While 401 means "unauthorized," you differentiate based on when it occurs. During login, if credentials are wrong, a 401 indicates invalid login (and you’d show an error message). But once logged in, a 401 typically means the token is expired or invalid, so that’s when you’d trigger a refresh flow. The key is to know the context: during login, a 401 means login failed. After login, a 401 means the session token failed. You can also have the backend include clear error messages or specific error codes inside the response body, so the frontend can distinguish intent.

“Ah yes, so you have different, of course, so you have different API calls. One is for login, and then, yeah, yeah, and then once you're on the page, you have different API requests, and if they fail, you trigger a refresh token, and yeah, and you can also trigger, fair enough, you said correctly, you can trigger on a login, you can trigger, and login failed, catch. You can, yeah, you can, you can basically, you can basically, yeah, yeah, you can just also include some kind of a JSON message that says what happened, password wrong or whatever, right?”
00:42

Exactly! On the login endpoint, you can return a 401 with a clear message in the response body, such as "Invalid credentials." On the other hand, for token expiration during regular API calls, a 401 might indicate "Token expired." The frontend can check not only the status code but also the message or error type. This way, you can handle login failures with user feedback and handle token expiration by refreshing. Clear structure keeps both flows distinct and smooth.

“But yeah, and then on the other hand, last thing is that you can't also, you shouldn't say that user not found, or you shouldn't say password wrong. You should just say a generic one, because if some hacker is trying to log in and he finds out that user, if he just receives a message password incorrected, then he knows that the username at least is correct, right?”
00:23

Precisely. To avoid leaking information, it’s best to give a generic response like "Invalid credentials" without specifying whether the username or password was wrong. That way, an attacker can’t deduce which part exists or not. Internally, you still handle the logic, but the frontend just gets a neutral, secure message. This keeps your system secure while still giving users a clear prompt to try again.

“Ask me some more deep dive GPT questions and slow.”
00:04

All right, let’s dig deeper. Once a JWT is issued, it has a signature. What purpose does that signature serve, and how does the backend verify it?

“So the signature, well, it is exactly that. It's called also a secret. And the backend, well, it uses that signature to, I guess, to reveal the whole JWT payload, so it can actually access and validate user details. But basically, it can read the whole JWT token. I don't know exactly whether I miscalculated here, but it needs the secret. With the secret, it can read the entire user details, basically.”
00:38

You’re close! The signature isn’t about revealing the payload—JWT payloads are actually just base64 encoded and readable by anyone. The signature’s purpose is to ensure integrity and authenticity. When the backend issues the token, it signs it with a secret key (or a private key in asymmetric cases). When the token comes back, the backend uses the secret to verify the signature. If the token was altered, the signature won’t match. Thus, the backend knows the data wasn’t tampered with and that it was issued by a trusted party. In short, the signature ensures the token is trustworthy, not that the data is hidden.

“Ah, so basically the backend signs, basically in a way, it's a signature, but it's not a signature. Like, no, usually in the passports world, every person has its own signature and they sign it with. In the analogy, in the backend case, backend signs all the JWT tokens. The backend is signing everyone's signature, and then it's rechecking once again if the signature is correct, it is by in fact signed by itself, like moments ago, yeah?”
00:38

Exactly! The backend acts as the trusted authority. It signs each token with its own secret (or private key) when it issues them. Later, it verifies that signature using the same secret (or a public key in asymmetric cases) to ensure the token is genuine and unaltered. It’s not a personal signature, but a cryptographic assurance that the token was issued by the backend and hasn’t been tampered with since.

“But how does, I know the professor says that this secret holding this story, the secret is very important and he uses private and public keys. Public keys are visible for everyone, but the private key is stored somewhere and nobody can see it. How does that work? Where is he storing it? And why? Why it matters and why the public key then works the way it works? Who's signing what?”
00:23

Your professor is referring to asymmetric cryptography. In that case, there’s a private key and a public key pair. The backend uses the private key to sign the token. This private key must be kept secure—only the backend knows it. The public key, on the other hand, can be shared openly. Any party with the public key can verify that the token’s signature was created by the private key. This means you can distribute the public key widely (for example, to other services or clients) so they can verify the tokens, but only the backend can create them. That’s why keeping the private key safe is paramount—it’s the key to trust. In short, the private key signs, the public key verifies.

“Ah, okay, so the private key is the stamp and the public key is the, I don't know, the key that is not able to open the lock that is stamped. But where are the private keys held? Is it in .env or how is it withheld? Like you said, it's even if private keys can be held even away from local devs to see them, you know, they wouldn't even see them. Where would they hold them?”
00:26

You're right that private keys must be kept very secure. They should never be exposed in source code or environment files that developers might easily access. In production, private keys are often stored in dedicated secret management systems or hardware security modules (HSMs). These systems protect the keys and restrict access to only authorized processes. During development, developers might use a local secure vault or a separate development key. But the real production private key is securely managed and only accessed by the backend processes that need to sign tokens.

“So the private key is not even held in any .env file, yeah? Where? Aha, okay.”
00:06

Correct, you definitely wouldn't store a sensitive private key in a simple .env file, because those are often accessible to developers and risk accidental leaks. Instead, in a production environment, private keys are typically stored in a dedicated secrets management system (like AWS Secrets Manager, HashiCorp Vault, or Azure Key Vault). Alternatively, they might be stored in hardware security modules or cloud key management services. In short, you keep them in secure, purpose-built

“How do you read them? How do you read them then if it is stored in AWS Secret Manager? Does it read it through Docker or what is the flow there?”
00:09

In practice, the backend application communicates with the secrets manager through secure API calls. When the service starts up (or when it needs the key), it requests the secret securely. The secrets manager authenticates the service (for example, using its cloud identity or role) and then provides the private key at runtime. The key stays in memory only as long as needed, never hardcoded into the app. Whether the app is in Docker or another environment, it’s all about securely fetching secrets at runtime when needed.

“But the private key with this, then again, read through an API call if, in theory, the developer finds the in-memory variable and logs it, it can't see it, right? In theory.”
00:12

Yes, in theory, any secret in memory can be exposed if a developer or process deliberately logs it. That’s why strong operational security practices are critical. You limit who can deploy and access production environments, ensure logging is sanitized, and enforce strict access control. Secrets managers and runtime environments are designed to minimize exposure, but ultimately it’s about trust and policy. In short, memory is safer than hardcoding, but you still need discipline to avoid leaks.

“Ah, yes, because there wouldn't be a usual any day that they have that access, even that branch or that module or those files, so the usual developer couldn't, they would be working in another branch, in another repository, in another project. They would never get access to these files to even log it, right?”
00:21

Exactly. In a well-structured environment, access to sensitive keys is strictly controlled. Developers work on the codebase and typically don’t need direct access to production secrets. Only the deployed backend—via its runtime permissions—accesses the keys. Proper permission boundaries ensure that everyday developers can do their work, while sensitive secrets remain protected and out of reach.