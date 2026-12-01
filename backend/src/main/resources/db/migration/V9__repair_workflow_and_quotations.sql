ALTER TABLE service_order
 ADD COLUMN fuel_level varchar(20) NOT NULL DEFAULT 'UNKNOWN' CHECK(fuel_level IN ('UNKNOWN','EMPTY','QUARTER','HALF','THREE_QUARTERS','FULL')),
 ADD COLUMN intake_condition text NULL,
 ADD COLUMN commercial_summary text NULL,
 ADD COLUMN primary_employee_id bigint NULL REFERENCES employee(id),
 ADD COLUMN handoff_state varchar(20) NOT NULL DEFAULT 'UNASSIGNED' CHECK(handoff_state IN ('UNASSIGNED','ASSIGNED','HANDED_OVER','ACCEPTED')),
 ADD COLUMN handed_by bigint NULL REFERENCES app_user(id),
 ADD COLUMN handed_at datetime(6) NULL,
 ADD COLUMN accepted_by bigint NULL REFERENCES app_user(id),
 ADD COLUMN accepted_at datetime(6) NULL;
CREATE TABLE order_photo (
 id bigint AUTO_INCREMENT PRIMARY KEY,
 order_id bigint NOT NULL REFERENCES service_order(id),
 reference varchar(80) NOT NULL UNIQUE,
 caption varchar(300) NOT NULL DEFAULT '',
 uploaded_by bigint NOT NULL REFERENCES app_user(id),
 created_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);
CREATE INDEX ix_order_photo ON order_photo(order_id,id);
CREATE TABLE order_event (
 id bigint AUTO_INCREMENT PRIMARY KEY,
 order_id bigint NOT NULL REFERENCES service_order(id),
 kind varchar(50) NOT NULL,
 actor_id bigint NOT NULL REFERENCES app_user(id),
 employee_id bigint NULL REFERENCES employee(id),
 note varchar(1000) NOT NULL DEFAULT '',
 created_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);
CREATE INDEX ix_order_event ON order_event(order_id,id);
CREATE TABLE quotation (
 id bigint AUTO_INCREMENT PRIMARY KEY,
 order_id bigint NOT NULL REFERENCES service_order(id),
 number integer NOT NULL CHECK(number>0),
 code varchar(100) COLLATE utf8mb4_bin NOT NULL UNIQUE,
 state varchar(10) NOT NULL DEFAULT 'DRAFT' CHECK(state IN ('DRAFT','ISSUED')),
 quote_date date NOT NULL,
 valid_until date NOT NULL CHECK(valid_until>=quote_date),
 summary text NOT NULL,
 observations text NOT NULL,
 tax_rate decimal(5,4) NOT NULL DEFAULT 0.1600 CHECK(tax_rate BETWEEN 0 AND 1),
 subtotal decimal(14,2) NOT NULL CHECK(subtotal>=0),
 tax decimal(14,2) NOT NULL CHECK(tax>=0),
 total decimal(14,2) NOT NULL CHECK(total=subtotal+tax),
 version bigint NOT NULL DEFAULT 0,
 created_by bigint NOT NULL REFERENCES app_user(id),
 created_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 issued_by bigint NULL REFERENCES app_user(id),
 issued_at datetime(6) NULL,
 commercial_snapshot json NULL,
 pdf_bytes longblob NULL,
 UNIQUE(order_id,number),
 CHECK((state='DRAFT' AND issued_by IS NULL AND issued_at IS NULL AND commercial_snapshot IS NULL AND pdf_bytes IS NULL)
 OR (state='ISSUED' AND issued_by IS NOT NULL AND issued_at IS NOT NULL AND commercial_snapshot IS NOT NULL AND LENGTH(pdf_bytes)>0))
);
CREATE TABLE quotation_item (
 id bigint AUTO_INCREMENT PRIMARY KEY,
 quotation_id bigint NOT NULL REFERENCES quotation(id),
 position integer NOT NULL,
 kind varchar(20) NOT NULL CHECK(kind IN ('PART','LABOR','OTHER')),
 description varchar(2000) NOT NULL CHECK(length(trim(description))>0),
 quantity decimal(12,3) NOT NULL CHECK(quantity>0),
 unit_price decimal(12,2) NOT NULL CHECK(unit_price>=0),
 amount decimal(14,2) NOT NULL CHECK(amount>=0),
 UNIQUE(quotation_id,position)
);
ALTER TABLE service_order ADD COLUMN current_quotation_id bigint NULL REFERENCES quotation(id);
DELIMITER $$
CREATE TRIGGER immutable_issued_quotation_update BEFORE UPDATE ON quotation FOR EACH ROW
BEGIN IF OLD.state='ISSUED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Issued quotations are immutable'; END IF; END$$
CREATE TRIGGER immutable_issued_quotation_delete BEFORE DELETE ON quotation FOR EACH ROW
BEGIN IF OLD.state='ISSUED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Issued quotations are immutable'; END IF; END$$
CREATE TRIGGER protect_quotation_item_insert BEFORE INSERT ON quotation_item FOR EACH ROW
BEGIN IF (SELECT state FROM quotation WHERE id=NEW.quotation_id)='ISSUED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Issued items are immutable'; END IF; END$$
CREATE TRIGGER protect_quotation_item_update BEFORE UPDATE ON quotation_item FOR EACH ROW
BEGIN IF NEW.quotation_id<>OLD.quotation_id OR (SELECT state FROM quotation WHERE id=OLD.quotation_id)='ISSUED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Issued items are immutable'; END IF; END$$
CREATE TRIGGER protect_quotation_item_delete BEFORE DELETE ON quotation_item FOR EACH ROW
BEGIN IF (SELECT state FROM quotation WHERE id=OLD.quotation_id)='ISSUED' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Issued items are immutable'; END IF; END$$
CREATE TRIGGER immutable_order_event_update BEFORE UPDATE ON order_event FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Workflow history is append-only'$$
CREATE TRIGGER immutable_order_event_delete BEFORE DELETE ON order_event FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Workflow history is append-only'$$
DELIMITER ;
