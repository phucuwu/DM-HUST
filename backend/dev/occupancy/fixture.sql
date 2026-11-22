-- SYNTHETIC + DEV-ONLY. Run explicitly on a disposable development database.
-- Reporting inputs only. The application never creates or updates these relations.
BEGIN;
CREATE SCHEMA IF NOT EXISTS occupancy_demo;
CREATE TABLE IF NOT EXISTS occupancy_demo.room (
    id integer PRIMARY KEY,
    building text NOT NULL,
    floor integer NOT NULL,
    number text NOT NULL,
    status text NOT NULL,
    reservations_known boolean NOT NULL,
    physical_known boolean NOT NULL,
    UNIQUE (building, floor, number)
);
CREATE TABLE IF NOT EXISTS occupancy_demo.capacity_version (
    id integer PRIMARY KEY,
    type_name text NOT NULL,
    type_status text NOT NULL,
    beds integer NOT NULL CHECK (beds > 0)
);
CREATE TABLE IF NOT EXISTS occupancy_demo.association (
    room_id integer REFERENCES occupancy_demo.room,
    effective_at timestamptz NOT NULL,
    version_id integer NOT NULL REFERENCES occupancy_demo.capacity_version,
    PRIMARY KEY (room_id, effective_at)
);
CREATE TABLE IF NOT EXISTS occupancy_demo.stay (
    id integer PRIMARY KEY,
    room_id integer NOT NULL REFERENCES occupancy_demo.room,
    starts_at timestamptz NOT NULL,
    expected_end date,
    checked_in timestamptz,
    checked_out timestamptz,
    cancelled timestamptz
);
CREATE TABLE IF NOT EXISTS occupancy_demo.staff_building (
    account_id uuid NOT NULL,
    building text NOT NULL,
    PRIMARY KEY (account_id, building)
);
INSERT INTO occupancy_demo.room VALUES
    (1,'A',1,'101','Available',true,true),
    (2,'A',1,'102','UnderMaintenance',true,true),
    (3,'B',2,'201','Available',true,true),
    (4,'B',2,'202','Inactive',false,false)
ON CONFLICT DO NOTHING;
INSERT INTO occupancy_demo.capacity_version VALUES
    (1,'Triple','Active',3),(2,'Quad','Active',4),(3,'Double','Active',2)
ON CONFLICT DO NOTHING;
INSERT INTO occupancy_demo.association VALUES
    (1,'2000-01-01 00:00Z',1),(1,'2026-11-22 00:00Z',2),
    (2,'2000-01-01 00:00Z',3),(3,'2000-01-01 00:00Z',3),(4,'2000-01-01 00:00Z',1)
ON CONFLICT DO NOTHING;
INSERT INTO occupancy_demo.stay VALUES
    (1,1,'2026-01-01 00:00Z',NULL,'2026-01-02 00:00Z',NULL,NULL),
    (2,1,'2026-01-01 00:00Z',NULL,NULL,NULL,NULL),
    (3,1,'2026-12-01 00:00Z',NULL,NULL,NULL,NULL),
    (4,1,'2026-01-01 00:00Z',NULL,NULL,NULL,'2026-02-01 00:00Z'),
    (5,1,'2026-01-01 00:00Z',NULL,'2026-01-01 00:00Z','2026-02-01 00:00Z',NULL),
    (6,3,'2026-01-01 00:00Z',NULL,NULL,NULL,NULL),
    (7,3,'2026-01-01 00:00Z',NULL,'2026-01-01 00:00Z',NULL,NULL)
ON CONFLICT DO NOTHING;
INSERT INTO occupancy_demo.staff_building VALUES
    ('00000000-0000-4000-8000-000000000001','A')
ON CONFLICT DO NOTHING;
CREATE TABLE IF NOT EXISTS occupancy_demo.type_rent (
    type_name text NOT NULL,
    effective_at timestamptz NOT NULL,
    monthly_vnd numeric(14,0) NOT NULL CHECK (monthly_vnd >= 0),
    PRIMARY KEY (type_name, effective_at)
);
INSERT INTO occupancy_demo.type_rent VALUES
    ('Triple','1999-01-01 00:00Z',300000),('Triple','2024-01-01 00:00Z',350000),
    ('Quad','2020-01-01 00:00Z',250000),('Quad','2099-01-01 00:00Z',280000),
    ('Double','1999-01-01 00:00Z',500000)
ON CONFLICT DO NOTHING;
COMMIT;
