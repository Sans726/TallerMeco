package mx.tallermeco.identity;

import com.fasterxml.jackson.databind.*;
import mx.tallermeco.TallerApplication;
import mx.tallermeco.workshop.OrderFolios;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes=TallerApplication.class,webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=${AUTH_TEST_URL}","spring.datasource.username=${AUTH_TEST_USER}","spring.datasource.password=${AUTH_TEST_PASSWORD}",
 "spring.flyway.url=${AUTH_TEST_URL}","spring.flyway.user=${AUTH_TEST_OWNER}","spring.flyway.password=${AUTH_TEST_OWNER_PASSWORD}","app.bootstrap.password=","server.servlet.session.cookie.secure=false"})
@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class OrderFoundationsIntegrationTest {
 @LocalServerPort int port;
 @Autowired JdbcTemplate jdbc;
 @Autowired PasswordEncoder passwords;
 @Autowired ObjectMapper json;
 @Autowired OrderFolios folios;
 @Autowired PlatformTransactionManager transactions;
 AuthenticationIntegrationTest helper;
 AuthenticationIntegrationTest.Browser admin,reception,advisor,mechanic,client;
 AuthenticationIntegrationTest.Account receptionist,adviser,technician,owner;
 long a,b,customer,vehicle,employee;
 String tag;
 @BeforeEach void setup()throws Exception{
  tag=UUID.randomUUID().toString();helper=new AuthenticationIntegrationTest();helper.port=port;helper.jdbc=jdbc;helper.passwords=passwords;helper.json=json;
  admin=helper.authenticated(helper.account("ADMIN",true));
  jdbc.update("INSERT INTO company(name) VALUES (?)",tag);
  long company=jdbc.queryForObject("SELECT id FROM company WHERE name=?",Long.class,tag);
  jdbc.update("INSERT INTO workshop(company_id,name) VALUES (?,?),(?,?)",company,tag+"A",company,tag+"B");
  a=jdbc.queryForObject("SELECT id FROM workshop WHERE name=?",Long.class,tag+"A");b=jdbc.queryForObject("SELECT id FROM workshop WHERE name=?",Long.class,tag+"B");
  receptionist=helper.account("RECEPTIONIST",true);adviser=helper.account("SERVICE_ADVISOR",true);technician=helper.account("MECHANIC",true);owner=helper.account("CLIENT",true);
  reception=helper.authenticated(receptionist);advisor=helper.authenticated(adviser);mechanic=helper.authenticated(technician);client=helper.authenticated(owner);
  jdbc.update("INSERT INTO customer(user_id,full_name) VALUES (?,?)",owner.id(),tag);
  customer=jdbc.queryForObject("SELECT id FROM customer WHERE user_id=?",Long.class,owner.id());
  jdbc.update("INSERT INTO customer_workshop(customer_id,workshop_id) VALUES (?,?),(?,?)",customer,a,customer,b);
  vehicle=newVehicle();employee=jdbc.queryForObject("SELECT id FROM employee WHERE user_id=?",Long.class,technician.id());
  for(var account:List.of(receptionist,adviser,technician))associate(account.id(),a,true);
 }
 long newVehicle(){jdbc.update("INSERT INTO vehicle(customer_id,make,model,license_plate) VALUES (?,'Honda',?,'TST-123')",customer,UUID.randomUUID().toString());return jdbc.queryForObject("SELECT MAX(id) FROM vehicle WHERE customer_id=?",Long.class,customer);}
 JsonNode send(AuthenticationIntegrationTest.Browser browser,String method,String path,Object body,int status)throws Exception{
  var response=helper.request(browser,method,path,body,true);assertEquals(status,response.statusCode(),response.body());return response.body().isEmpty()?json.createObjectNode():json.readTree(response.body());
 }
 JsonNode get(AuthenticationIntegrationTest.Browser browser,String path,int status)throws Exception{var response=browser.get(path);assertEquals(status,response.statusCode(),response.body());return json.readTree(response.body());}
 void associate(long user,long workshop,boolean active)throws Exception{send(admin,"PUT","/api/workshops/"+workshop+"/users/"+user,Map.of("active",active),200);}
 Map<String,Object> orderBody(long workshop,long v){return Map.of("vehicleId",v,"workshopId",workshop,"complaint","Revisión ficticia","odometer",1200,"vehicleType","Automóvil","jackPresent",true,"spareTirePresent",true,"customerDefects",false,"defectsDescription","");}
 long create(AuthenticationIntegrationTest.Browser browser,long workshop)throws Exception{return send(browser,"POST","/api/orders",orderBody(workshop,vehicle),200).get("id").asLong();}
 @Test void receptionistCreatesAdvisorReadsAndFiltersCannotCrossWorkshops()throws Exception{
  long id=create(reception,a),other=create(admin,b);var detail=get(reception,"/api/orders/"+id,200);
  assertEquals(a,detail.get("workshop_id").asLong());assertEquals(customer,detail.get("customer_id").asLong());assertEquals(vehicle,detail.get("vehicle_id").asLong());
  assertTrue(detail.get("folio").asText().matches("TM-\\d{3,}-\\d{4}-000001"));get(advisor,"/api/orders/"+id,200);
  for(var browser:List.of(reception,advisor,mechanic))get(browser,"/api/orders/"+other,404);
  assertEquals(1,get(advisor,"/api/orders?workshopId="+a+"&customerId="+customer+"&vehicleId="+vehicle,200).size());
  assertEquals(0,get(reception,"/api/orders?vehicleId="+newVehicle(),200).size());
  get(reception,"/api/orders?workshopId="+b,404);get(reception,"/api/orders?customerId=0",400);get(advisor,"/api/orders?vehicleId=-1",400);
  send(reception,"POST","/api/orders",orderBody(b,vehicle),404);send(advisor,"POST","/api/orders",orderBody(a,vehicle),403);
  send(client,"POST","/api/orders",orderBody(a,vehicle),403);send(mechanic,"POST","/api/orders",orderBody(a,vehicle),403);
  assertEquals(403,helper.request(reception,"POST","/api/orders",orderBody(a,vehicle),false).statusCode());
  associate(receptionist.id(),a,false);get(reception,"/api/orders/"+id,404);assertEquals(0,get(reception,"/api/orders",200).size());
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM audit_event WHERE action='ORDER_CREATED' AND entity_id=? AND JSON_VALUE(changes,'$.workshopId')=?",Integer.class,id,a));
 }
 @Test void assignmentsRequireSameWorkshopAndCapabilityIsExplicitAndAdminManaged()throws Exception{
  long id=create(reception,a);get(mechanic,"/api/orders/"+id,404);
  assertFalse(get(reception,"/api/orders/"+id+"/assignment-candidates",200).get(0).get("diagnosis_enabled").asBoolean());
  send(admin,"PUT","/api/employees/"+technician.id()+"/diagnosis-capability",Map.of("enabled",true),200);
  assertTrue(jdbc.queryForObject("SELECT diagnosis_enabled FROM employee WHERE id=?",Boolean.class,employee));
  send(reception,"PUT","/api/employees/"+technician.id()+"/diagnosis-capability",Map.of("enabled",false),403);
  send(admin,"PUT","/api/employees/"+adviser.id()+"/diagnosis-capability",Map.of("enabled",true),409);
  send(admin,"PUT","/api/employees/"+technician.id()+"/diagnosis-capability",Map.of(),400);
  var foreign=helper.account("MECHANIC",true);associate(foreign.id(),b,true);long foreignEmployee=jdbc.queryForObject("SELECT id FROM employee WHERE user_id=?",Long.class,foreign.id());
  send(reception,"POST","/api/orders/"+id+"/assignments",Map.of("employeeId",foreignEmployee),404);
  send(advisor,"POST","/api/orders/"+id+"/assignments",Map.of("employeeId",employee),200);
  get(mechanic,"/api/orders/"+id,200);assertEquals(1,get(mechanic,"/api/orders?customerId="+customer+"&vehicleId="+vehicle,200).size());
  send(reception,"POST","/api/orders/"+id+"/assignments",Map.of("employeeId",employee),200);
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM order_assignment WHERE order_id=?",Integer.class,id));
  associate(technician.id(),a,false);get(mechanic,"/api/orders/"+id,404);
  assertEquals(0,get(mechanic,"/api/self/vehicles",200).size());
  send(admin,"POST","/api/orders/"+id+"/assignments",Map.of("employeeId",foreignEmployee),404);
  get(client,"/api/orders/"+id+"/assignment-candidates",403);
  var created=send(admin,"POST","/api/employees",Map.of("name","Asesor ficticio","email","advisor-"+tag+"@example.invalid","password",AuthenticationIntegrationTest.PASSWORD,"role","SERVICE_ADVISOR"),200);
  assertEquals("SERVICE_ADVISOR",jdbc.queryForObject("SELECT role_code FROM user_role WHERE user_id=?",String.class,created.get("id").asLong()));
 }
 @Test void clientsReceiveOnlyTheirCommercialProjectionAndNeverDraftOrInternalData()throws Exception{
  long id=create(reception,a);
  send(admin,"PUT","/api/orders/"+id+"/quote",Map.of("diagnosis","SECRETO INTERNO","estimate",9876,"version",0),200);
  var detail=get(client,"/api/orders/"+id,200);
  assertTrue(detail.has("complaint"));assertEquals(1200,detail.get("odometer_km").asInt());
  for(String field:List.of("diagnosis","estimated_amount","authorized_by","authorization_method","created_by","assignments","works","parts","payments","version"))assertFalse(detail.has(field),field);
  assertFalse(detail.get("totals").has("direct_cost"));assertFalse(detail.toString().contains("SECRETO INTERNO"));
  assertFalse(get(client,"/api/orders",200).get(0).has("estimated_amount"));
  var stranger=helper.account("CLIENT",true);jdbc.update("INSERT INTO customer(user_id,full_name) VALUES (?,'Ajeno')",stranger.id());var other=helper.authenticated(stranger);
  get(other,"/api/orders/"+id,404);assertEquals(0,get(other,"/api/orders?customerId="+customer+"&workshopId="+a+"&vehicleId="+vehicle,200).size());
  send(client,"PUT","/api/orders/"+id+"/quote",Map.of("diagnosis","Intento","estimate",1,"version",1),403);
 }
 @Test void combinedStaffRolesDoNotBypassAssignmentAndInactiveWorkshopsRemainIsolated()throws Exception{
  long id=create(reception,a);
  jdbc.update("INSERT INTO user_role(user_id,role_code) VALUES (?,'MECHANIC')",receptionist.id());
  reception=helper.authenticated(receptionist);
  send(reception,"POST","/api/orders/"+id+"/status",Map.of("status","DIAGNOSIS","reason","Sin asignación","version",0),404);
  get(reception,"/api/orders/"+id,200);
  jdbc.update("UPDATE workshop SET active=false WHERE id=?",a);
  for(var browser:List.of(reception,advisor,mechanic)){
   get(browser,"/api/orders/"+id,404);get(browser,"/api/orders?workshopId="+a,404);
  }
  get(admin,"/api/orders/"+id,200);get(client,"/api/orders/"+id,200);
 }
 @Test void foliosAreUniqueUnderConcurrentHttpCreationAndRollbackDoesNotConsumeNumbers()throws Exception{
  int count=12;var vehicles=new ArrayList<Long>();for(int i=0;i<count;i++)vehicles.add(newVehicle());
  try(var executor=Executors.newFixedThreadPool(6)){
   var start=new CountDownLatch(1);var futures=new ArrayList<Future<Long>>();
   for(long v:vehicles)futures.add(executor.submit(()->{start.await();return send(reception,"POST","/api/orders",orderBody(a,v),200).get("id").asLong();}));
   start.countDown();var numbers=new HashSet<String>();
   for(var future:futures){long id=future.get(45,TimeUnit.SECONDS);numbers.add(jdbc.queryForObject("SELECT folio FROM service_order WHERE id=?",String.class,id));}
   assertEquals(count,numbers.size());
   String prefix=String.format(Locale.ROOT,"TM-%03d-%04d-",a,LocalDate.now(ZoneId.of("America/Mexico_City")).getYear());
   for(int i=1;i<=count;i++)assertTrue(numbers.contains(prefix+String.format(Locale.ROOT,"%06d",i)));
  }
  var transaction=new TransactionTemplate(transactions);
  transaction.executeWithoutResult(status->{assertTrue(folios.next(b).endsWith("000001"));status.setRollbackOnly();});
  assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM order_folio_counter WHERE workshop_id=?",Integer.class,b));
  assertTrue(get(admin,"/api/orders/"+create(admin,b),200).get("folio").asText().endsWith("000001"));
  int year=LocalDate.now(ZoneId.of("America/Mexico_City")).getYear();
  jdbc.update("INSERT INTO order_folio_counter(workshop_id,folio_year,last_value) VALUES (?,?,42)",a,year-1);
  assertTrue(get(reception,"/api/orders/"+create(reception,a),200).get("folio").asText().endsWith("000013"));
 }
 @Test void existingOrderLifecyclePaymentsCancellationAndInServiceRemainConsistent()throws Exception{
  long id=create(reception,a);String base="/api/orders/"+id;
  send(reception,"POST",base+"/assignments",Map.of("employeeId",employee),200);
  for(var browser:List.of(reception,advisor)){
   send(browser,"PUT",base+"/quote",Map.of("diagnosis","Intento","estimate",100,"version",0),403);
   send(browser,"POST",base+"/status",Map.of("status","DIAGNOSIS","reason","Intento","version",0),403);
   send(browser,"POST",base+"/works",Map.of("employeeId",employee,"description","Intento","cost",0,"price",0),403);
   send(browser,"POST",base+"/payments",Map.of("kind","PAYMENT","amount",1,"method","CASH","reason","Intento","requestKey",UUID.randomUUID().toString()),403);
  }
  send(admin,"PUT",base+"/quote",Map.of("diagnosis","Diagnóstico anterior","estimate",100,"version",0),200);
  send(admin,"PUT",base+"/quote",Map.of("diagnosis","Obsoleto","estimate",100,"version",0),409);
  status(mechanic,id,"DIAGNOSIS");status(admin,id,"AWAITING_APPROVAL");status(admin,id,"IN_PROGRESS");
  assertTrue(get(reception,"/api/vehicles/"+vehicle+"?workshopId="+a,200).get("inService").asBoolean());
  long work=send(admin,"POST",base+"/works",Map.of("employeeId",employee,"description","Servicio ficticio","cost",40,"price",100),200).get("id").asLong();
  send(mechanic,"PUT",base+"/works/"+work+"/status",Map.of("status","DONE"),200);
  long part=send(admin,"POST","/api/parts",Map.of("sku",tag,"name","Pieza ficticia","unit","UNIT","minimum",0,"price",20),200).get("id").asLong();
  send(admin,"POST","/api/inventory/movements",Map.of("partId",part,"kind","RECEIPT","quantity",5,"cost",10,"reason","Entrada ficticia","requestKey",UUID.randomUUID().toString()),200);
  long consumption=send(mechanic,"POST","/api/inventory/movements",Map.of("partId",part,"orderId",id,"kind","CONSUMPTION","quantity",2,"reason","Consumo ficticio","requestKey",UUID.randomUUID().toString()),200).get("id").asLong();
  long currentVersion=get(admin,base,200).get("version").asLong();
  send(mechanic,"POST",base+"/status",Map.of("status","READY","reason","Supera presupuesto","version",currentVersion),409);
  send(mechanic,"POST","/api/inventory/movements",Map.of("partId",part,"orderId",id,"kind","RETURN","quantity",2,"reversalOf",consumption,"reason","Devolución ficticia","requestKey",UUID.randomUUID().toString()),200);
  assertEquals(5,jdbc.queryForObject("SELECT stock FROM part WHERE id=?",java.math.BigDecimal.class,part).intValue());
  status(mechanic,id,"READY");
  send(admin,"POST",base+"/payments",Map.of("kind","PAYMENT","amount",100,"method","CASH","reason","Pago ficticio","requestKey",UUID.randomUUID().toString()),200);
  assertTrue(get(admin,base,200).get("delivered_at").isNull());status(admin,id,"DELIVERED");assertFalse(get(admin,base,200).get("delivered_at").isNull());assertFalse(get(reception,"/api/vehicles/"+vehicle+"?workshopId="+a,200).get("inService").asBoolean());
  long cancelled=create(reception,a);status(admin,cancelled,"CANCELLED");assertEquals("CANCELLED",get(admin,"/api/orders/"+cancelled,200).get("status").asText());assertTrue(get(admin,"/api/orders/"+cancelled,200).get("delivered_at").isNull());
  assertEquals(6,get(admin,base,200).get("history").size());
 }
 void status(AuthenticationIntegrationTest.Browser browser,long id,String next)throws Exception{
  long version=get(admin,"/api/orders/"+id,200).get("version").asLong();send(browser,"POST","/api/orders/"+id+"/status",Map.of("status",next,"reason","Prueba ficticia","version",version),200);
 }
}
