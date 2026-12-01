ALTER TABLE service_order
 ADD COLUMN vehicle_type VARCHAR(80) NULL,
 ADD COLUMN jack_present BOOLEAN NULL,
 ADD COLUMN spare_tire_present BOOLEAN NULL,
 ADD COLUMN customer_defects BOOLEAN NULL,
 ADD COLUMN defects_description TEXT NULL,
 ADD COLUMN delivered_at DATETIME(6) NULL;
-- Existing records retain unknown inventory; only a recorded delivery is an exit.
UPDATE service_order SET delivered_at=closed_at WHERE status='DELIVERED';
