package mx.tallermeco.workshop;

import mx.tallermeco.shared.*;
import mx.tallermeco.identity.Actor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import mx.tallermeco.workshop.QuotationMath.Item;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class QuotationService {
 public record Draft(@NotNull LocalDate date,@NotNull LocalDate validUntil,
  @NotBlank @Size(max=5000) String summary,@NotNull @Size(max=5000) String observations,
  @NotNull @DecimalMin("0") @DecimalMax("1") @Digits(integer=1,fraction=4) BigDecimal taxRate,
  @NotEmpty @Size(max=150) List<@NotNull @Valid Item> items,long version){}
 private final WorkshopService orders;private final RepairFlowService flow;private final Store db;private final Actor actor;private final ObjectMapper json;private final QuotationPdf pdf;
 public QuotationService(WorkshopService orders,RepairFlowService flow,Store db,Actor actor,ObjectMapper json,QuotationPdf pdf){this.orders=orders;this.flow=flow;this.db=db;this.actor=actor;this.json=json;this.pdf=pdf;}
 public List<Map<String,Object>> list(long order){orders.order(order,false);return db.list("SELECT id,code,state,quote_date,valid_until,total,version FROM quotation WHERE order_id=?"+(actor.is("CLIENT")?" AND state='ISSUED'":"")+" ORDER BY id DESC",order);}
 private Map<String,Object> quote(long order,long id,boolean lock){
  return db.one("SELECT * FROM quotation WHERE order_id=? AND id=?"+(actor.is("CLIENT")?" AND state='ISSUED'":"")+(lock?" FOR UPDATE":""),order,id);
 }
 public Map<String,Object> get(long order,long id){
  var o=orders.order(order,false);var q=quote(order,id,false);var result=new LinkedHashMap<String,Object>();
  for(String key:List.of("id","code","state","version","issued_at"))result.put(key,q.get(key));
  result.put("snapshot",q.get("commercial_snapshot")==null?snapshot(o,q):decode(q.get("commercial_snapshot")));
  return result;
 }
 @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED) public long create(long order,Draft draft){
  var o=orders.order(order,true);writable(o);var totals=validate(draft);
  Store.require(db.count("SELECT COUNT(*) FROM quotation WHERE order_id=? AND state='DRAFT'",order)==0,"Ya existe un borrador. Continúa editándolo");
  long number=db.count("SELECT COUNT(*) FROM quotation WHERE order_id=?",order)+1;
  String code="COT-"+o.get("folio")+"-"+String.format(Locale.ROOT,"%02d",number);
  long id=db.id("INSERT INTO quotation(order_id,number,code,quote_date,valid_until,summary,observations,tax_rate,subtotal,tax,total,created_by) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",order,number,code,draft.date(),draft.validUntil(),draft.summary().trim(),draft.observations().trim(),draft.taxRate(),totals.subtotal(),totals.tax(),totals.total(),actor.id());
  items(id,totals);flow.event(order,"QUOTATION_DRAFTED",null,"Borrador "+code);return id;
 }
 @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED) public void update(long order,long id,Draft draft){
  var o=orders.order(order,true);writable(o);var q=quote(order,id,true);editable(q,draft.version());var totals=validate(draft);
  db.update("UPDATE quotation SET quote_date=?,valid_until=?,summary=?,observations=?,tax_rate=?,subtotal=?,tax=?,total=?,version=version+1 WHERE id=?",draft.date(),draft.validUntil(),draft.summary().trim(),draft.observations().trim(),draft.taxRate(),totals.subtotal(),totals.tax(),totals.total(),id);
  db.update("DELETE FROM quotation_item WHERE quotation_id=?",id);items(id,totals);flow.event(order,"QUOTATION_UPDATED",null,"Borrador actualizado");
 }
 @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED) public void issue(long order,long id,long version){
  var o=orders.order(order,true);writable(o);var q=quote(order,id,true);editable(q,version);
  var actual=orders.totals(order);
  Store.require(WorkshopService.money(q.get("total")).compareTo(WorkshopService.money(actual.get("paid")))>=0,"El total no puede ser menor que los cobros existentes");
  var snapshot=snapshot(o,q);byte[] bytes=pdf.render(snapshot);String encoded=encode(snapshot);
  db.update("UPDATE quotation SET state='ISSUED',issued_by=?,issued_at=UTC_TIMESTAMP(6),commercial_snapshot=?,pdf_bytes=?,version=version+1 WHERE id=?",actor.id(),encoded,bytes,id);
  db.update("UPDATE service_order SET current_quotation_id=?,estimated_amount=?,authorized_at=NULL,authorization_method=NULL,authorized_by=NULL,status='AWAITING_APPROVAL',version=version+1 WHERE id=?",id,q.get("total"),order);
  if(!"AWAITING_APPROVAL".equals(o.get("status")))db.update("INSERT INTO order_status_history(order_id,previous_status,new_status,actor_id,reason) VALUES (?,?,'AWAITING_APPROVAL',?,'Cotización emitida; autorización pendiente')",order,o.get("status"),actor.id());
  flow.event(order,"QUOTATION_ISSUED",null,"Cotización "+q.get("code")+" emitida");
 }
 public byte[] download(long order,long id){orders.order(order,false);var q=quote(order,id,false);Store.require("ISSUED".equals(q.get("state")),"Emite la cotización antes de descargar el PDF");return (byte[])q.get("pdf_bytes");}
 private void writable(Map<String,Object> o){
  flow.quoteWriter(o);orders.writable(o);Store.require(o.get("workshop_id")!=null,"La orden histórica no tiene taller confirmado");
  Store.require(Set.of("DIAGNOSIS","AWAITING_APPROVAL","IN_PROGRESS").contains(o.get("status")),"Registra el diagnóstico antes de elaborar la cotización");
  Store.require("ACCEPTED".equals(o.get("handoff_state"))&&o.get("diagnosis")!=null&&o.get("commercial_summary")!=null,"Confirma recepción y registra el diagnóstico y resumen comercial");
 }
 private static void editable(Map<String,Object> q,long version){Store.require("DRAFT".equals(q.get("state")),"La cotización emitida es inmutable");RepairFlowService.version(q,version);}
 private QuotationMath.Totals validate(Draft draft){
  if(draft.date()==null||draft.validUntil()==null||draft.validUntil().isBefore(draft.date())||draft.date().getYear()<1000||draft.validUntil().getYear()>9999)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Vigencia inválida");
  return QuotationMath.calculate(draft.items(),draft.taxRate());
 }
 private void items(long id,QuotationMath.Totals totals){int position=0;for(var line:totals.items())db.update("INSERT INTO quotation_item(quotation_id,position,kind,description,quantity,unit_price,amount) VALUES (?,?,?,?,?,?,?)",id,++position,line.kind(),line.description(),line.quantity(),line.unitPrice(),line.amount());}
 private Map<String,Object> snapshot(Map<String,Object> order,Map<String,Object> q){
  var snapshot=new LinkedHashMap<String,Object>();
  snapshot.put("code",q.get("code"));snapshot.put("date",q.get("quote_date").toString());snapshot.put("validUntil",q.get("valid_until").toString());snapshot.put("folio",order.get("folio"));
  snapshot.put("orderId",order.get("id"));snapshot.put("workshopId",order.get("workshop_id"));snapshot.put("customerId",order.get("customer_id"));snapshot.put("vehicleId",order.get("vehicle_id"));
  snapshot.put("workshop",db.one("SELECT name,legal_name,rfc,phone,email,street,neighborhood,municipality,state,postal_code FROM workshop WHERE id=?",order.get("workshop_id")));
  snapshot.put("customer",db.one("SELECT c.full_name,COALESCE(c.personal_phone,c.phone,c.cell_phone) phone,COALESCE(NULLIF(c.personal_email,''),NULLIF(c.work_email,''),u.email) email FROM customer c LEFT JOIN app_user u ON u.id=c.user_id WHERE c.id=?",order.get("customer_id")));
  snapshot.put("vehicle",db.one("SELECT make,model,model_year,trim_level,license_plate,vin,color FROM vehicle WHERE id=?",order.get("vehicle_id")));
  snapshot.put("summary",q.get("summary"));snapshot.put("observations",q.get("observations"));snapshot.put("taxRate",q.get("tax_rate"));snapshot.put("subtotal",q.get("subtotal"));snapshot.put("tax",q.get("tax"));snapshot.put("total",q.get("total"));
  snapshot.put("items",db.list("SELECT kind,description,quantity,unit_price unitPrice,amount FROM quotation_item WHERE quotation_id=? ORDER BY position",q.get("id")));
  return snapshot;
 }
 private String encode(Object value){try{return json.writeValueAsString(value);}catch(Exception e){throw new IllegalStateException("No se pudo conservar la cotización",e);}}
 private Map<String,Object> decode(Object value){try{return json.readValue(value.toString(),new TypeReference<Map<String,Object>>(){});}catch(Exception e){throw new IllegalStateException("Cotización ilegible",e);}}
}
