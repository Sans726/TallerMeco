package mx.tallermeco.workshop;
import mx.tallermeco.identity.Actor;
import mx.tallermeco.shared.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.util.*;
import java.math.BigDecimal;
import mx.tallermeco.workshop.management.WorkshopAccess;
@Service
public class WorkshopService {
 public final Store db; private final Actor actor; private final Audit audit;private final mx.tallermeco.vehicle.VehicleService vehicles;
 private final WorkshopAccess access;private final OrderFolios folios;
 public WorkshopService(Store db,Actor actor,Audit audit,mx.tallermeco.vehicle.VehicleService vehicles,WorkshopAccess access,OrderFolios folios){this.db=db;this.actor=actor;this.audit=audit;this.vehicles=vehicles;this.access=access;this.folios=folios;}
 public String scope(){
  if(actor.is("ADMIN"))return "1=1";
  if(actor.is("CLIENT"))return "o.workshop_id IS NOT NULL AND o.customer_id="+actor.customer();
  String workshop="EXISTS(SELECT 1 FROM user_workshop uw JOIN workshop sw ON sw.id=uw.workshop_id JOIN company co ON co.id=sw.company_id WHERE uw.workshop_id=o.workshop_id AND uw.user_id="+actor.id()+" AND uw.active=true AND sw.active=true AND co.active=true)";
  if(actor.is("RECEPTIONIST")||actor.is("SERVICE_ADVISOR"))return workshop;
  if(actor.is("MECHANIC"))return workshop+" AND EXISTS(SELECT 1 FROM order_assignment a JOIN employee e ON e.id=a.employee_id WHERE a.order_id=o.id AND e.user_id="+actor.id()+" AND e.active=true)";
  throw new AccessDeniedException("Rol no permitido");
 }
 public Map<String,Object> order(long id,boolean lock){
  var o=db.one("SELECT o.* FROM service_order o WHERE o.id=? AND "+scope()+(lock?" FOR UPDATE":""),id);return o;
 }
 public Map<String,Object> operationalOrder(long id){
  staff();var o=order(id,true);
  if(!actor.is("ADMIN"))db.one("SELECT a.order_id FROM order_assignment a JOIN employee e ON e.id=a.employee_id WHERE a.order_id=? AND e.user_id=? AND e.active=true",id,actor.id());
  return o;
 }
 public void writable(Map<String,Object> o){Store.require(!Set.of("DELIVERED","CANCELLED").contains(o.get("status").toString()),"La orden está cerrada. Un administrador debe reabrirla.");}
 public void staff(){if(!actor.is("ADMIN")&&!actor.is("MECHANIC"))throw new AccessDeniedException("Solo administración o mecánica");}
 public List<Map<String,Object>> orders(){return orders(null,null,null);}
 public List<Map<String,Object>> orders(Long workshopId,Long customerId,Long vehicleId){
  for(Long value:Arrays.asList(workshopId,customerId,vehicleId))if(value!=null&&value<=0)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Filtro inválido");
  if(workshopId!=null&&!actor.is("CLIENT"))access.requireOrderWorkshop(workshopId,!actor.is("ADMIN"));
  String filter="";var args=new ArrayList<Object>();
  if(workshopId!=null){filter+=" AND o.workshop_id=?";args.add(workshopId);}
  if(customerId!=null){filter+=" AND o.customer_id=?";args.add(customerId);}
  if(vehicleId!=null){filter+=" AND o.vehicle_id=?";args.add(vehicleId);}
  var rows=db.list("SELECT o.id,o.folio,o.workshop_id,o.customer_id,o.vehicle_id,o.status,o.complaint,o.received_at,o.estimated_amount,o.version,c.full_name customer_name,v.make,v.model,v.license_plate FROM service_order o JOIN customer c ON c.id=o.customer_id JOIN vehicle v ON v.id=o.vehicle_id WHERE ("+scope()+")"+filter+" ORDER BY o.id DESC LIMIT 500",args.toArray());
  if(actor.is("CLIENT"))rows.forEach(r->{r.remove("estimated_amount");r.remove("version");});
  return rows;
 }
 public Map<String,Object> totals(long id){var result=new LinkedHashMap<>(db.one("""
  SELECT COALESCE((SELECT SUM(sale_price) FROM work_entry WHERE order_id=? AND status<>'CANCELLED'),0)
  + COALESCE((SELECT SUM(-quantity*unit_price) FROM inventory_movement WHERE order_id=?),0) total,
  COALESCE((SELECT SUM(direct_cost) FROM work_entry WHERE order_id=? AND status<>'CANCELLED'),0)
  + COALESCE((SELECT SUM(-quantity*unit_cost) FROM inventory_movement WHERE order_id=?),0) direct_cost,
  COALESCE((SELECT SUM(CASE WHEN kind='PAYMENT' THEN amount ELSE -amount END) FROM payment WHERE order_id=?),0) paid
  """,id,id,id,id,id));
  var quoted=db.one("SELECT o.status,q.total,q.subtotal FROM service_order o LEFT JOIN quotation q ON q.id=o.current_quotation_id WHERE o.id=?",id);
  if(quoted.get("total")!=null){result.put("recorded_total",result.get("total"));result.put("approved_subtotal",quoted.get("subtotal"));result.put("total","CANCELLED".equals(quoted.get("status"))?BigDecimal.ZERO:quoted.get("total"));}
  return result;
 }
 public Map<String,Object> detail(long id){
  var o=new LinkedHashMap<>(order(id,false));
  if(actor.is("CLIENT"))return clientDetail(o);

  o.put("received_by",db.one("SELECT COALESCE(NULLIF(u.display_name,''),(SELECT e.full_name FROM employee e WHERE e.user_id=u.id),u.email) display_name FROM app_user u WHERE u.id=?",o.get("created_by")).get("display_name"));
  o.put("vehicle",db.one("SELECT id,make,model,model_year,license_plate,vin FROM vehicle WHERE id=?",o.get("vehicle_id")));
  o.put("customer",db.one("SELECT id,full_name FROM customer WHERE id=?",o.get("customer_id")));
  o.put("assignments",db.list("SELECT a.employee_id,e.full_name FROM order_assignment a JOIN employee e ON e.id=a.employee_id WHERE a.order_id=?",id));
  o.put("works",db.list("SELECT w.id,w.employee_id,w.description,w.status,w.started_at,w.finished_at,w.sale_price"+(actor.is("ADMIN")?",w.direct_cost":"")+",e.full_name mechanic FROM work_entry w JOIN employee e ON e.id=w.employee_id WHERE w.order_id=? ORDER BY w.id",id));
  o.put("parts",db.list("SELECT m.id,m.part_id,m.kind,m.quantity,m.unit_price,m.reason,m.created_at"+(actor.is("ADMIN")?",m.unit_cost":"")+",p.name,p.sku FROM inventory_movement m JOIN part p ON p.id=m.part_id WHERE m.order_id=? ORDER BY m.id",id));
  o.put("payments",db.list("SELECT id,kind,amount,method,reference,reason,created_at FROM payment WHERE order_id=? ORDER BY id",id));
  o.put("history",db.list("SELECT h.*,u.email actor FROM order_status_history h JOIN app_user u ON u.id=h.actor_id WHERE order_id=? ORDER BY h.id",id));
  var t=new LinkedHashMap<>(totals(id)); if(!actor.is("ADMIN"))t.remove("direct_cost");o.put("totals",t);return o;
 }
 private Map<String,Object> clientDetail(Map<String,Object> raw){
  var result=new LinkedHashMap<String,Object>();
  for(String field:List.of("id","folio","workshop_id","customer_id","vehicle_id","status","complaint","odometer_km","received_at","closed_at","currency","fuel_level","intake_condition","commercial_summary","current_quotation_id","vehicle_type","jack_present","spare_tire_present","customer_defects","defects_description","delivered_at"))result.put(field,raw.get(field));
  result.put("received_by",db.one("SELECT COALESCE(NULLIF(u.display_name,''),(SELECT e.full_name FROM employee e WHERE e.user_id=u.id),u.email) display_name FROM app_user u WHERE u.id=?",raw.get("created_by")).get("display_name"));
  long id=Store.number(raw.get("id"));
  result.put("vehicle",db.one("SELECT id,make,model,model_year,license_plate,vin FROM vehicle WHERE id=?",raw.get("vehicle_id")));
  result.put("customer",db.one("SELECT id,full_name FROM customer WHERE id=?",raw.get("customer_id")));
  var totals=new LinkedHashMap<>(totals(id));totals.remove("direct_cost");totals.remove("recorded_total");totals.remove("approved_subtotal");result.put("totals",totals);
  result.put("history",db.list("SELECT new_status,created_at FROM order_status_history WHERE order_id=? ORDER BY id",id));
  // No issued quotation resource exists yet: never publish the legacy draft estimate.
  return result;
 }
 // READ_COMMITTED lets a waiting creator see counters committed after its initial identity reads.
 @Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED) public long create(long vehicleId,long workshopId,String complaint,Integer odometer){if(!actor.is("ADMIN")&&!actor.is("RECEPTIONIST"))throw new AccessDeniedException("Solo administración o recepción");vehicles.get(vehicleId,workshopId);
  var v=db.one("SELECT v.* FROM vehicle v JOIN vehicle_status vs ON vs.id=v.status_id JOIN customer c ON c.id=v.customer_id JOIN customer_status cs ON cs.id=c.status_id WHERE v.id=? AND vs.allows_operations=true AND cs.allows_operations=true FOR UPDATE",vehicleId);
  Store.require(v.get("license_plate")!=null&&!v.get("license_plate").toString().isBlank(),"Registra las placas del vehículo antes de recibirlo");
  String folio=folios.next(workshopId);
  long id=db.id("INSERT INTO service_order(workshop_id,folio,vehicle_id,customer_id,complaint,odometer_km,created_by) VALUES (?,?,?,?,?,?,?)",workshopId,folio,vehicleId,v.get("customer_id"),complaint,odometer,actor.id());
  db.update("INSERT INTO order_status_history(order_id,new_status,actor_id,reason) VALUES (?,'RECEIVED',?,'Recepción de vehículo')",id,actor.id());
  audit.record(actor.id(),"ORDER_CREATED","order",id,Map.of("vehicleId",vehicleId,"customerId",v.get("customer_id"),"workshopId",workshopId,"folio",folio));return id;
 }
 @Transactional public void diagnosis(long id,String diagnosis,BigDecimal estimate,long version){actor.admin();var o=order(id,true);writable(o);
  Store.require(o.get("primary_employee_id")==null,"Usa el espacio de diagnóstico del técnico responsable");
  Store.require(o.get("current_quotation_id")==null,"El presupuesto proviene de la cotización emitida; crea otra cotización para cambiarlo");
  Store.require(Store.number(o.get("version"))==version,"La orden cambió. Actualiza antes de guardar.");
  Store.require(Set.of("RECEIVED","DIAGNOSIS","AWAITING_APPROVAL").contains(o.get("status")),"Para modificar el presupuesto vuelve a solicitar autorización");
  db.update("UPDATE service_order SET diagnosis=?,estimated_amount=?,version=version+1 WHERE id=?",diagnosis,estimate,id);
  audit.record(actor.id(),"QUOTE_UPDATED","order",id,Map.of("before",o,"diagnosis",diagnosis,"estimate",estimate));
 }
 private void assignmentManager(){if(!actor.is("ADMIN")&&!actor.is("RECEPTIONIST")&&!actor.is("SERVICE_ADVISOR"))throw new AccessDeniedException("Solo administración, recepción o asesoría");}
 public List<Map<String,Object>> assignmentCandidates(long id){
  assignmentManager();var o=order(id,false);
  if(o.get("workshop_id")==null)return List.of();
  return db.list("SELECT e.id,e.full_name,e.diagnosis_enabled FROM employee e JOIN app_user u ON u.id=e.user_id JOIN user_workshop uw ON uw.user_id=u.id WHERE uw.workshop_id=? AND uw.active=true AND e.active=true AND u.enabled=true AND EXISTS(SELECT 1 FROM user_role r WHERE r.user_id=u.id AND r.role_code='MECHANIC') ORDER BY e.full_name,e.id",o.get("workshop_id"));
 }
 @Transactional public void assign(long id,long employee){
  assignmentManager();var o=order(id,true);writable(o);
  Store.require(o.get("workshop_id")!=null,"La orden histórica no tiene taller confirmado");
  access.requireOrderWorkshop(Store.number(o.get("workshop_id")),true);
  db.one("SELECT e.id FROM employee e JOIN app_user u ON u.id=e.user_id JOIN user_workshop uw ON uw.user_id=u.id WHERE e.id=? AND e.active=true AND u.enabled=true AND uw.workshop_id=? AND uw.active=true AND EXISTS(SELECT 1 FROM user_role r WHERE r.user_id=u.id AND r.role_code='MECHANIC') FOR UPDATE",employee,o.get("workshop_id"));
  if(db.count("SELECT COUNT(*) FROM order_assignment WHERE order_id=? AND employee_id=?",id,employee)>0)return;
  db.update("INSERT INTO order_assignment(order_id,employee_id,assigned_by) VALUES (?,?,?)",id,employee,actor.id());
  audit.record(actor.id(),"ORDER_ASSIGNED","order",id,Map.of("employeeId",employee,"workshopId",o.get("workshop_id")));
 }
 @Transactional public void status(long id,String next,String reason,long version){var o=operationalOrder(id);String prev=o.get("status").toString();
  Store.require(Store.number(o.get("version"))==version,"La orden cambió. Actualiza antes de continuar.");
  Map<String,Set<String>> transitions=Map.of("RECEIVED",Set.of("DIAGNOSIS","CANCELLED"),"DIAGNOSIS",Set.of("AWAITING_APPROVAL","CANCELLED"),"AWAITING_APPROVAL",Set.of("IN_PROGRESS","DIAGNOSIS","CANCELLED"),"IN_PROGRESS",Set.of("READY","AWAITING_APPROVAL","CANCELLED"),"READY",Set.of("DELIVERED","IN_PROGRESS","CANCELLED"),"DELIVERED",Set.of("IN_PROGRESS"),"CANCELLED",Set.of());
  Store.require(transitions.get(prev).contains(next),"Transición de estado no permitida");
  if(!actor.is("ADMIN"))Store.require((prev.equals("RECEIVED")&&next.equals("DIAGNOSIS"))||(prev.equals("IN_PROGRESS")&&next.equals("READY")),"Este cambio requiere administrador");
  if(next.equals("DIAGNOSIS")&&o.get("primary_employee_id")!=null)Store.require("ACCEPTED".equals(o.get("handoff_state")),"El técnico debe confirmar la recepción interna");
  if(next.equals("AWAITING_APPROVAL"))Store.require(o.get("estimated_amount")!=null && o.get("diagnosis")!=null,"Registra diagnóstico y presupuesto");
  if(prev.equals("AWAITING_APPROVAL") && next.equals("IN_PROGRESS")){
   actor.admin();Store.require(o.get("estimated_amount")!=null,"Falta presupuesto");
   db.update("UPDATE service_order SET authorized_at=UTC_TIMESTAMP(6),authorization_method=?,authorized_by=? WHERE id=?",reason,actor.id(),id);
  }
  if(next.equals("READY")){
   Store.require(db.count("SELECT COUNT(*) FROM work_entry WHERE order_id=? AND status IN ('PENDING','IN_PROGRESS')",id)==0,"Hay trabajos pendientes");
   Store.require(db.count("SELECT COUNT(*) FROM work_entry WHERE order_id=? AND status='DONE'",id)>0,"Registra al menos un trabajo terminado");
   var amounts=totals(id);
   Store.require(o.get("estimated_amount")!=null && money(amounts.getOrDefault("recorded_total",amounts.get("total"))).compareTo(money(amounts.getOrDefault("approved_subtotal",o.get("estimated_amount"))))<=0,"El total supera el presupuesto autorizado; solicita una nueva autorización");
  }
  if(next.equals("DELIVERED")){var t=totals(id);Store.require(money(t.get("paid")).compareTo(money(t.get("total")))==0,"Liquida el saldo antes de entregar");}
  if(next.equals("CANCELLED")){
   Store.require(db.count("SELECT COUNT(*) FROM (SELECT part_id FROM inventory_movement WHERE order_id=? GROUP BY part_id HAVING SUM(quantity)<>0) remaining",id)==0,"Devuelve las piezas consumidas antes de cancelar");
   Store.require(money(totals(id).get("paid")).signum()==0,"Reembolsa los cobros antes de cancelar");
   db.update("UPDATE work_entry SET status='CANCELLED' WHERE order_id=?",id);
  }
  db.update("UPDATE service_order SET status=?,closed_at="+(Set.of("DELIVERED","CANCELLED").contains(next)?"UTC_TIMESTAMP(6)":"NULL")+",delivered_at="+("DELIVERED".equals(next)?"UTC_TIMESTAMP(6)":"NULL")+",version=version+1 WHERE id=?",next,id);
  db.update("INSERT INTO order_status_history(order_id,previous_status,new_status,actor_id,reason) VALUES (?,?,?,?,?)",id,prev,next,actor.id(),reason);
  audit.record(actor.id(),"ORDER_STATUS_CHANGED","order",id,Map.of("before",prev,"after",next,"reason",reason));
 }
 @Transactional public long work(long id,long employee,String description,BigDecimal cost,BigDecimal price){var o=operationalOrder(id);writable(o);
  Store.require(o.get("status").equals("IN_PROGRESS"),"La orden debe estar autorizada y en reparación");
  if(!actor.is("ADMIN")){employee=actor.employee();cost=BigDecimal.ZERO;price=BigDecimal.ZERO;}
  long w=db.id("INSERT INTO work_entry(order_id,employee_id,description,status,started_at,direct_cost,sale_price) VALUES (?,?,?,'IN_PROGRESS',UTC_TIMESTAMP(6),?,?)",id,employee,description,cost,price);
  audit.record(actor.id(),"WORK_CREATED","order",id,Map.of("workId",w));return w;
 }
 @Transactional public void workStatus(long orderId,long workId,String next){var o=operationalOrder(orderId);writable(o);
  Store.require(o.get("status").equals("IN_PROGRESS"),"La orden debe estar en reparación");
  var w=db.one("SELECT * FROM work_entry WHERE id=? AND order_id=?",workId,orderId);
  if(!actor.is("ADMIN"))Store.require(Store.number(w.get("employee_id"))==actor.employee(),"Solo puedes modificar tus trabajos");
  Store.require(Set.of("IN_PROGRESS","DONE","CANCELLED").contains(next),"Estado inválido");
  Store.require(!w.get("status").equals("CANCELLED"),"Trabajo cancelado");
  db.update("UPDATE work_entry SET status=?,finished_at="+(next.equals("DONE")?"UTC_TIMESTAMP(6)":"NULL")+" WHERE id=?",next,workId);
  audit.record(actor.id(),"WORK_STATUS_CHANGED","work",workId,Map.of("before",w.get("status"),"after",next));
 }
 @Transactional public void price(long orderId,long workId,BigDecimal cost,BigDecimal price){actor.admin();writable(order(orderId,true));
  var w=db.one("SELECT * FROM work_entry WHERE order_id=? AND id=?",orderId,workId);
  db.update("UPDATE work_entry SET direct_cost=?,sale_price=? WHERE id=?",cost,price,workId);
  audit.record(actor.id(),"WORK_PRICE_CHANGED","work",workId,Map.of("before",w,"cost",cost,"price",price));
 }
 @Transactional public void pay(long id,String kind,BigDecimal amount,String method,String reference,String reason,String requestKey){actor.admin();var o=order(id,true);
  Store.require(!o.get("status").equals("CANCELLED"),"La orden está cancelada");
  Store.require(Set.of("PAYMENT","REFUND").contains(kind)&&Set.of("CASH","CARD","TRANSFER").contains(method),"Tipo de cobro inválido");
  var t=totals(id);BigDecimal paid=money(t.get("paid"));
  if(kind.equals("REFUND"))Store.require(amount.compareTo(paid)<=0,"El reembolso supera lo cobrado");
  else {BigDecimal cap=money(t.get("total")).max(o.get("estimated_amount")==null?BigDecimal.ZERO:money(o.get("estimated_amount")));Store.require(paid.add(amount).compareTo(cap)<=0,"El pago supera el total o presupuesto");}
  long payment=db.id("INSERT INTO payment(order_id,kind,amount,method,reference,reason,actor_id,request_key) VALUES (?,?,?,?,?,?,?,?)",id,kind,amount,method,reference,reason,actor.id(),requestKey);
  audit.record(actor.id(),"PAYMENT_RECORDED","payment",payment,Map.of("orderId",id,"kind",kind,"amount",amount));
 }
 public static BigDecimal money(Object x){return new BigDecimal(x.toString());}
}
