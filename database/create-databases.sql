-- Run once as a PostgreSQL superuser:  psql -U postgres -f database/create-databases.sql
-- The passwords are for local development only; change them anywhere else.
-- Tables are created by the application itself when it starts.
CREATE ROLE inventory LOGIN PASSWORD 'inventory';

CREATE DATABASE inventory      OWNER inventory ENCODING 'UTF8' TEMPLATE template0;
-- Used only by the integration tests, which wipe it.
CREATE DATABASE inventory_test OWNER inventory ENCODING 'UTF8' TEMPLATE template0;
