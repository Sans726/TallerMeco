INSERT INTO role(code) VALUES ('SERVICE_ADVISOR');
ALTER TABLE employee ADD COLUMN diagnosis_enabled boolean NOT NULL DEFAULT false CHECK(diagnosis_enabled IN (0,1));

-- Current customer/workshop associations are not historical proof of reception.
-- Preserve ALL legacy rows without inferred attribution or fabricated folios.
ALTER TABLE service_order
 ADD COLUMN workshop_id bigint NULL,
 ADD COLUMN folio varchar(80) COLLATE utf8mb4_bin NULL,
 ADD CONSTRAINT fk_order_workshop FOREIGN KEY(workshop_id) REFERENCES workshop(id),
 ADD CONSTRAINT uq_order_folio UNIQUE(folio),
 ADD CONSTRAINT ck_order_identity CHECK((workshop_id IS NULL AND folio IS NULL) OR (workshop_id IS NOT NULL AND folio IS NOT NULL));
CREATE INDEX ix_order_workshop ON service_order(workshop_id,received_at,id);
CREATE TABLE order_folio_counter (
 workshop_id bigint NOT NULL REFERENCES workshop(id),
 folio_year smallint NOT NULL CHECK(folio_year BETWEEN 1900 AND 9999),
 last_value integer NOT NULL DEFAULT 0 CHECK(last_value BETWEEN 0 AND 999999),
 PRIMARY KEY(workshop_id,folio_year)
);
DELIMITER $$
CREATE TRIGGER require_new_order_identity BEFORE INSERT ON service_order FOR EACH ROW
BEGIN
 IF NEW.workshop_id IS NULL OR NEW.folio IS NULL OR NEW.folio NOT REGEXP '^TM-[0-9]{3,}-[0-9]{4}-[0-9]{6}$' THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='New orders require workshop and folio';
 END IF;
END$$
CREATE TRIGGER immutable_order_identity BEFORE UPDATE ON service_order FOR EACH ROW
BEGIN
 IF NOT (NEW.workshop_id <=> OLD.workshop_id) OR NOT (NEW.folio <=> OLD.folio)
    OR NEW.customer_id<>OLD.customer_id OR NEW.vehicle_id<>OLD.vehicle_id THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Order identity is immutable';
 END IF;
END$$
DELIMITER ;
