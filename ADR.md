# Architecture Decision Records - log important choices and the reasoning

### [SC-1] complete database design and entity relationships – 7 days
  - a - OneToMany - The many side is the owner with an extra column with the user_id(FK) on Orders
    - while the User is the One Side and is (mappedBy) Order class field called user - updated 2026-04-13
  - removed double controllers methods and DTO constructor annotations for non fielded DTOS - - updated 2026-04-13
  - [x] Finalize Order associations with OrderItem
  - [x] Review associations with Product and User
  - [x] Cart holds CartItem
  - [x] Map Payment to Order - Order is the owner side 
  - [x] a lot of relationships played around to OneToMany and ManyToOne
  - [ ] Review relationships and fields
  - [ ] Inventory relationships and fields
  - [ ] All fields in place for entities
  - [ ] User fields
  - [ ] Profile fields
  - updated 2026-04/15