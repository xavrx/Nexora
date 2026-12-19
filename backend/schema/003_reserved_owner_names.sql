-- Reserve the project-owner handle and normalized lookalikes from public/player accounts.
-- The private owner bootstrap is the only supported path that creates xavrx as administrator.
ALTER TABLE users
  ADD CONSTRAINT users_reserved_xavrx_aliases
  CHECK (
    role = 'administrator'
    OR lower(regexp_replace(regexp_replace(username, '[^a-zA-Z0-9]', '', 'g'), '(.)\\1+', '\\1', 'g')) NOT LIKE '%xavrx%'
  ) NOT VALID;
