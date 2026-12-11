CREATE TABLE vehicles (
    id BIGINT PRIMARY KEY,
    plate_number VARCHAR(32) NOT NULL UNIQUE,
    type VARCHAR(32) NOT NULL,
    brand VARCHAR(80) NOT NULL,
    model VARCHAR(80) NOT NULL,
    year INT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE inspections (
    id BIGSERIAL PRIMARY KEY,
    vehicle_id BIGINT NOT NULL REFERENCES vehicles(id),
    client_id UUID NULL UNIQUE,
    inspector_name VARCHAR(120) NOT NULL,
    has_key BOOLEAN NOT NULL,
    status VARCHAR(20) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE inspection_items (
    id BIGSERIAL PRIMARY KEY,
    inspection_id BIGINT NOT NULL REFERENCES inspections(id) ON DELETE CASCADE,
    point_code VARCHAR(50) NOT NULL,
    condition VARCHAR(30) NOT NULL,
    note TEXT NULL,
    photo_refs JSONB NOT NULL DEFAULT '[]'::jsonb,
    UNIQUE (inspection_id, point_code)
);

INSERT INTO vehicles (id, plate_number, type, brand, model, year) VALUES
    (1, 'B 1001 LOG', 'CAR', 'Toyota', 'Avanza', 2021),
    (2, 'B 1002 LOG', 'CAR', 'Toyota', 'Innova', 2022),
    (3, 'B 1003 LOG', 'CAR', 'Honda', 'Brio', 2021),
    (4, 'B 1004 LOG', 'CAR', 'Honda', 'HR-V', 2023),
    (5, 'B 1005 LOG', 'CAR', 'Suzuki', 'Ertiga', 2020),
    (6, 'B 1006 LOG', 'CAR', 'Daihatsu', 'Xenia', 2021),
    (7, 'B 1007 LOG', 'CAR', 'Mitsubishi', 'Xpander', 2022),
    (8, 'B 1008 LOG', 'CAR', 'Toyota', 'Rush', 2021),
    (9, 'B 1009 LOG', 'CAR', 'Honda', 'Civic', 2022),
    (10, 'B 1010 LOG', 'CAR', 'Hyundai', 'Creta', 2023),
    (11, 'B 1011 LOG', 'CAR', 'Kia', 'Sonet', 2022),
    (12, 'B 1012 LOG', 'CAR', 'Nissan', 'Livina', 2020),
    (13, 'B 1013 LOG', 'CAR', 'Mazda', 'CX-5', 2022),
    (14, 'B 1014 LOG', 'CAR', 'Wuling', 'Almaz', 2023),
    (15, 'B 1015 LOG', 'CAR', 'Toyota', 'Yaris', 2021),
    (16, 'B 1016 LOG', 'CAR', 'Honda', 'Jazz', 2020),
    (17, 'B 1017 LOG', 'CAR', 'Suzuki', 'XL7', 2022),
    (18, 'B 1018 LOG', 'CAR', 'Daihatsu', 'Terios', 2021),
    (19, 'B 1019 LOG', 'CAR', 'Mitsubishi', 'Pajero Sport', 2023),
    (20, 'B 1020 LOG', 'CAR', 'Toyota', 'Fortuner', 2022);