# Architecture Decision Records

This file tracks important project decisions, the current status of larger tasks, and the reasoning behind them.

## [SC-1] Database Design And Entity Relationships

- Status: In progress
- Estimated effort: 7 days
- Started: 2026-04-13
- Last updated: 2026-04-17

### Summary

This workstream covers the core backend data model for the e-commerce platform. The current focus is on getting entity relationships, ownership, and field design into a coherent state before building more service logic on top.

### Decisions Finalized

- `User` to `Order` is `OneToMany` / `ManyToOne`.
- `Order` is the owning side of the `User` relationship and holds `user_id` as the foreign key.
- `Order` to `OrderItem` is `OneToMany` / `ManyToOne`.
- `Cart` to `CartItem` is `OneToMany` / `ManyToOne`.
- `Review` belongs to one `Product` and one `User`.
- `Order` to `Payment` is `OneToOne`, with `Order` as the owning side via `payment_id`.
- `Product` to `OrderItem and CartItem` is `OneToMany`, but `Product` do not hold `CartItems and OrderItems`
- Duplicate controller methods were removed.
- DTO constructor annotations were removed from DTOs without fields.

### Progress

#### Completed

- [x] Finalize `Order` associations with `OrderItem`
- [x] Review associations with `Product` and `User`
- [x] `Cart` holds `CartItem`
- [x] Map `Payment` to `Order` with `Order` as the owning side
- [x] Rework several relationships toward clearer `OneToMany` / `ManyToOne` mappings

#### Remaining

- [x] Finalize `Review` relationships and fields
- [x] Finalize `Inventory` relationships and fields
- [x] Finalize `Inventory` relationships and fields
- [ ] Complete all required entity fields
- [ ] Complete `User` fields
- [x] Complete `Profile` fields
- [ ] Complete `Profile` missing fields
- [ ] Complete `User` missing fields
- [x] Complete `RefreshToken` missing fields

### Notes

- Overall progress is a rough estimate, not a strict percentage.
- The relationship backbone is much clearer than before, but several entities still need field-level completion and cleanup.
## [SC-2] Security

-[ ] email password and Oauth - [SC-2.1]
-[ ] CAPTCHA - [SC-2.2]
-[ ] JWT - [SC-2.3]
-[ ] Access tokens stored in memory - [SC-2.4]
-[ ] Refresh token rotation is implemented with single use validations - [SC-2.5]
-[ ] Token revocation mechanism is in place for both access and refresh tokens - [SC-2.6]
-[ ] Password recovery and reset functionality via email is implemented - [SC-2.7] 
-[ ] 2FA auth as an optional user enabled feature - [SC-2.8]
-[ ] Input validation both client and server side for auth forms - [SC-2.9] 

## [SC-3] Endpoints

## [SC-4] Storing into database and frontend-backend flow

