# PROJECT OVERVIEW

## SECURITY
-[ ] email password and Oauth
-[ ] CAPTCHA
-[ ] JWT
-[ ] Access tokens stored in memory
-[ ] Refresh token rotation is implemented with single use validations
-[ ] Token revocation mechanism is in place for both access and refresh tokens
-[ ] Password recovery and reset functionality via email is implemented
-[ ] 2FA auth as an optional user enabled feature
-[ ] Input validation both client and server side for auth forms

## ENTITY RELATIONSHIP DIAGRAM
-[ ] Student can explain the chosen database's scalability features and how they support potential growth of the e-commerce platform.
-[ ] Student can explain ACID properties and their importance in e-commerce database design.
-[ ] An Entity Relationship Diagram (ERD) is provided, clearly showing entities, attributes, relationships, primary keys, foreign keys, cardinality, and modality.
-[ ] Student can demonstrate and explain the search implementation including database design and basic text search functionality.
-[x] The product data model includes all required fields: id, name, description, price, stock quantity, category, brand, images, and weight/dimensions (in both metric and imperial units).



## Data model
### Product
#### Fields
- id
- name
- description
- price
- stock quantity
- category
- brand
- images
- weight/dimensions (metric/imperial)

### User
#### Fields
- id
- firstName
- lastName
- email
- passwordHash
- DOB
- roles
- oauthAccount
### OAuthAccount
#### Fields
- userId
- provider
- providerUserId

### RefreshToken
Storage HttpOnly cookies
#### Fields
- userId
- tokenValue
- expiry
- revoked/used state
- replacement chain
### PasswordResetToken
#### Fields

## Product Functionalty and Design
-[ ] Products are organized into categories with an intuitive browsing structure
-[ ] Faceted search is implemented, allowing users to refine result by product attributes )price range, brand, category=
-[ ] Product listing includes sorting options for relevance, price and rating
-[ ] Product images are stored with proper file handling and basic serving functionality

## Testing
-[ ] Automated test exist for Unit, API integration and Security tests convering auth and product catalog functionality
-[ ] Student can explain their approach to testing, integration of automated and usage of manual tests throughout the development process.


## SETUP INSTRUCTIONS 

## USAGE

### EXTRA
-[ ] Authentication system implementation quality, security measures, and user experience.
-[ ] Database design quality, ERD completeness, and adherence to ACID properties.
-[ ] Product catalog organization, search functionality, and filtering system implementation.
-[x] Project application is containerized using Docker.
The project uses Docker to containerize the application and its dependencies. Docker is the only host prerequisite - all other dependencies are managed within containers


