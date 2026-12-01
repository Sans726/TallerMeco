package mx.tallermeco.workshop;

import mx.tallermeco.identity.Actor;
import mx.tallermeco.shared.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.util.*;

@Service
public class RepairFlowService {
 private final WorkshopService orders;private final Store db;private final Actor actor;private final Audit audit;
 public RepairFlowService(WorkshopService orders,Store db,Actor actor,Audit audit){this.orders=orders;this.db=db;this.actor=actor;this.audit=audit;}
 public void manager(){if(!actor.is("ADMIN")&&!actor.is("RECEPTIONIST")&&!actor.is("SERVICE_ADVISOR"))throw new AccessDeniedException("Recepción, asesoría o administración requerida");}
 public static void version(Map<String,Object> order,long version){Store.require(Store.number(order.get("version"))==version,"La orden cambió. Recarga antes de guardar");}
 public void technician(Map<String,Object> order){
  if(!actor.is("MECHANIC")||order.get("primary_employee_id")==null)throw new AccessDeniedException("Técnico responsable requerido");
  var e=db.one("SELECT id,diagnosis_enabled FROM employee WHERE user_id=? AND active=true",actor.id());
  if(Store.number(e.get("id"))!=Store.number(order.get("primary_employee_id"))||!enabled(e.get("diagnosis_enabled")))throw new AccessDeniedException("Solo el responsable habilitado para diagnóstico");
 }
 public void quoteWriter(Map<String,Object> order){
  if(actor.is("ADMIN")||actor.is("RECEPTIONIST"))return;
  if(actor.is("MECHANIC")&&db.count("SELECT COUNT(*) FROM employee e JOIN order_assignment a ON a.employee_id=e.id WHERE e.user_id=? AND e.active=true AND e.diagnosis_enabled=true AND a.order_id=?",actor.id(),order.get("id"))>0)return;
  throw new AccessDeniedException("No puedes elaborar cotizaciones");
 }
 private static boolean enabled(Object value){return Boolean.TRUE.equals(value)||"1".equals(String.valueOf(value));}
 public Map<String,Object> context(long id){
  var o=orders.order(id,false);var result=new LinkedHashMap<String,Object>();
  result.put("canManage",actor.is("ADMIN")||actor.is("RECEPTIONIST")||actor.is("SERVICE_ADVISOR"));
  boolean tech=false;try{technician(o);tech=true;}catch(AccessDeniedException ignored){}
  boolean writer=false;try{quoteWriter(o);writer=true;}catch(AccessDeniedException ignored){}
  result.put("canDiagnose",tech&&"ACCEPTED".equals(o.get("handoff_state")));result.put("canAccept",tech&&"HANDED_OVER".equals(o.get("handoff_state")));result.put("canQuote",writer);
  if(actor.is("CLIENT"))return result;
  result.put("handoffState",o.get("handoff_state"));result.put("handedAt",o.get("handed_at"));result.put("acceptedAt",o.get("accepted_at"));
  result.put("responsible",o.get("primary_employee_id")==null?null:db.one("SELECT id,full_name FROM employee WHERE id=?",o.get("primary_employee_id")));
  result.put("events",db.list("SELECT h.id,h.kind,h.note,h.created_at,u.display_name,u.email actor,e.full_name responsible FROM order_event h JOIN app_user u ON u.id=h.actor_id LEFT JOIN employee e ON e.id=h.employee_id WHERE h.order_id=? ORDER BY h.id DESC",id));
  return result;
 }
 @Transactional public void intake(long id,String complaint,Integer odometer,String fuel,String condition,long version,String vehicleType,Boolean jack,Boolean spare,Boolean defects,String description){
  actor.admin();var o=orders.order(id,true);orders.writable(o);version(o,version);
  Store.require(Set.of("UNKNOWN","EMPTY","QUARTER","HALF","THREE_QUARTERS","FULL").contains(fuel),"Nivel de combustible inválido");
  db.update("UPDATE service_order SET complaint=?,odometer_km=?,fuel_level=?,intake_condition=?,version=version+1 WHERE id=?",complaint,odometer,fuel,condition,id);
  if(vehicleType!=null){Store.require(!vehicleType.isBlank()&&jack!=null&&spare!=null&&defects!=null&&description!=null,"Completa el inventario de recepción");Store.require(!defects||!description.isBlank(),"Describe los desperfectos reportados");db.update("UPDATE service_order SET vehicle_type=?,jack_present=?,spare_tire_present=?,customer_defects=?,defects_description=? WHERE id=?",vehicleType,jack,spare,defects,defects?description:"",id);}
  event(id,"INTAKE_UPDATED",null,"Datos de ingreso actualizados");
 }
 @Transactional public void responsible(long id,long employee,long version){
  manager();var o=orders.order(id,true);orders.writable(o);version(o,version);
  Store.require(Set.of("RECEIVED","DIAGNOSIS").contains(o.get("status")),"Reasigna al responsable antes de cotizar");
  db.one("SELECT e.id FROM employee e JOIN app_user u ON u.id=e.user_id JOIN user_workshop uw ON uw.user_id=u.id WHERE e.id=? AND e.active=true AND e.diagnosis_enabled=true AND u.enabled=true AND uw.workshop_id=? AND uw.active=true AND EXISTS(SELECT 1 FROM user_role r WHERE r.user_id=u.id AND r.role_code='MECHANIC') FOR UPDATE",employee,o.get("workshop_id"));
  orders.assign(id,employee);
  db.update("UPDATE service_order SET primary_employee_id=?,handoff_state='ASSIGNED',handed_at=NULL,handed_by=NULL,accepted_at=NULL,accepted_by=NULL,version=version+1 WHERE id=?",employee,id);
  event(id,"RESPONSIBLE_ASSIGNED",employee,"Responsable principal de diagnóstico");
 }
 @Transactional public void handoff(long id,String note,long version){
  manager();var o=orders.order(id,true);orders.writable(o);version(o,version);
  Store.require("ASSIGNED".equals(o.get("handoff_state")),"Asigna al responsable antes de entregar");
  // Recheck current capability, workshop membership and account at the actual handoff.
  db.one("SELECT e.id FROM employee e JOIN app_user u ON u.id=e.user_id JOIN user_workshop uw ON uw.user_id=u.id WHERE e.id=? AND e.active=true AND e.diagnosis_enabled=true AND u.enabled=true AND uw.workshop_id=? AND uw.active=true FOR UPDATE",o.get("primary_employee_id"),o.get("workshop_id"));
  db.update("UPDATE service_order SET handoff_state='HANDED_OVER',handed_by=?,handed_at=UTC_TIMESTAMP(6),version=version+1 WHERE id=?",actor.id(),id);
  event(id,"HANDED_OVER",Store.number(o.get("primary_employee_id")),note);
 }
 @Transactional public void accept(long id,long version){
  var o=orders.order(id,true);orders.writable(o);technician(o);version(o,version);
  Store.require("HANDED_OVER".equals(o.get("handoff_state")),"La orden no está pendiente de recepción");
  Store.require(Set.of("RECEIVED","DIAGNOSIS").contains(o.get("status")),"La orden no está disponible para diagnóstico");
  db.update("UPDATE service_order SET handoff_state='ACCEPTED',accepted_by=?,accepted_at=UTC_TIMESTAMP(6),status='DIAGNOSIS',version=version+1 WHERE id=?",actor.id(),id);
  if(!"DIAGNOSIS".equals(o.get("status")))db.update("INSERT INTO order_status_history(order_id,previous_status,new_status,actor_id,reason) VALUES (?,?,'DIAGNOSIS',?,'Recepción confirmada por diagnóstico')",id,o.get("status"),actor.id());
  event(id,"DIAGNOSIS_ACCEPTED",Store.number(o.get("primary_employee_id")),"Recepción interna confirmada");
 }
 @Transactional public void diagnose(long id,String internal,String summary,long version){
  var o=orders.order(id,true);orders.writable(o);technician(o);version(o,version);
  Store.require("ACCEPTED".equals(o.get("handoff_state"))&&"DIAGNOSIS".equals(o.get("status")),"Confirma la recepción y vuelve a diagnóstico antes de editar");
  db.update("UPDATE service_order SET diagnosis=?,commercial_summary=?,version=version+1 WHERE id=?",internal,summary,id);
  event(id,"DIAGNOSIS_SAVED",Store.number(o.get("primary_employee_id")),"Diagnóstico interno y resumen comercial actualizados");
 }
 public void event(long id,String kind,Long employee,String note){
  db.update("INSERT INTO order_event(order_id,kind,actor_id,employee_id,note) VALUES (?,?,?,?,?)",id,kind,actor.id(),employee,note);
  audit.record(actor.id(),kind,"order",id,Map.of("employeeId",employee==null?0:employee));
 }
}
