package mx.tallermeco.workshop;

import mx.tallermeco.shared.Store;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

@Service
public class OrderFolios {
 private final Store db;
 public OrderFolios(Store db){this.db=db;}
 // The counter lock is retained until the enclosing order transaction commits.
 @Transactional(propagation=Propagation.MANDATORY)
 public String next(long workshop){
  int year=LocalDate.now(ZoneId.of("America/Mexico_City")).getYear();
  db.update("INSERT INTO order_folio_counter(workshop_id,folio_year,last_value) VALUES (?,?,1) ON DUPLICATE KEY UPDATE last_value=last_value+1",workshop,year);
  long next=Store.number(db.one("SELECT last_value FROM order_folio_counter WHERE workshop_id=? AND folio_year=? FOR UPDATE",workshop,year).get("last_value"));
  return String.format(Locale.ROOT,"TM-%03d-%04d-%06d",workshop,year,next);
 }
}
