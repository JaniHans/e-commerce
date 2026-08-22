CREATE SEQUENCE IF NOT EXISTS profile_id_seq START WITH 1 INCREMENT BY 1;
ALTER TABLE profile ALTER COLUMN id SET DEFAULT nextval('profile_id_seq');
SELECT setval(
               'profile_id_seq',
               COALESCE((SELECT MAX(id) FROM profile), 0)::bigint + 1,
               false
       );
CREATE SEQUENCE IF NOT EXISTS address_id_seq START WITH 1 INCREMENT BY 1;
ALTER TABLE address ALTER COLUMN id SET DEFAULT nextval('address_id_seq');
SELECT setval(
               'address_id_seq',
               COALESCE((SELECT MAX(id) FROM address), 0)::bigint + 1,
               false
       );