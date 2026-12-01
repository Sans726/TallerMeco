package mx.tallermeco.identity;

import com.fasterxml.jackson.databind.*;
import mx.tallermeco.TallerApplication;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.annotation.DirtiesContext;
import java.util.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes=TallerApplication.class,webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
 "spring.datasource.url=${AUTH_TEST_URL}","spring.datasource.username=${AUTH_TEST_USER}","spring.datasource.password=${AUTH_TEST_PASSWORD}",
 "spring.flyway.url=${AUTH_TEST_URL}","spring.flyway.user=${AUTH_TEST_OWNER}","spring.flyway.password=${AUTH_TEST_OWNER_PASSWORD}","app.bootstrap.password=","server.servlet.session.cookie.secure=false"})
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class RepairJourneyIntegrationTest {
 static final Path photoDir;
 static {try{photoDir=Files.createTempDirectory("tallermeco-repair-photos-");}catch(IOException e){throw new ExceptionInInitializerError(e);}}
 @DynamicPropertySource static void storage(DynamicPropertyRegistry r){r.add("app.order-photo-dir",photoDir::toString);}
 @AfterAll static void cleanup()throws IOException{try(var files=Files.walk(photoDir)){for(var path:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}}
 @LocalServerPort int port;@Autowired JdbcTemplate jdbc;@Autowired PasswordEncoder passwords;@Autowired ObjectMapper json;
 OrderFoundationsIntegrationTest f;long id;
 @BeforeEach void setup()throws Exception{f=new OrderFoundationsIntegrationTest();f.port=port;f.jdbc=jdbc;f.passwords=passwords;f.json=json;f.setup();id=f.create(f.reception,f.a);}
 String path(){return "/api/orders/"+id;}
 long version()throws Exception{return f.get(f.reception,path(),200).get("version").asLong();}
 void setupDiagnosis()throws Exception{
  f.send(f.admin,"PUT","/api/employees/"+f.technician.id()+"/diagnosis-capability",Map.of("enabled",true),200);
  f.send(f.advisor,"PUT",path()+"/responsible",Map.of("employeeId",f.employee,"version",version()),200);
  f.send(f.reception,"POST",path()+"/handoff",Map.of("note","NOTA INTERNA SECRETA","version",version()),200);
  f.send(f.mechanic,"POST",path()+"/acceptance",Map.of("version",version()),200);
  f.send(f.mechanic,"PUT",path()+"/diagnosis",Map.of("internal","DIAGNÓSTICO INTERNO SECRETO","summary","Revisar suspensión y sustituir componentes dañados.","version",version()),200);
 }
 Map<String,Object> draft(){
  var items=List.of(
   Map.of("kind","PART","description","Buje de suspensión","quantity","1.5","unitPrice","100.10"),
   Map.of("kind","OTHER","description","Consumible","quantity","0.333","unitPrice","0.05"),
   Map.of("kind","LABOR","description","Revisión y mano de obra","quantity","1","unitPrice","250.00"));
  return new LinkedHashMap<>(Map.of("date","2026-12-01","validUntil","2026-12-31","summary","Reparación de suspensión y revisión de frenos.","observations","Precios en pesos mexicanos. Garantía del servicio.","taxRate","0.1600","version",0,"items",items));
 }
 @Test void mandatoryReceptionInventoryAndInitialPhotographsAreAtomic()throws Exception{
  var payload=new LinkedHashMap<>(f.orderBody(f.a,f.vehicle));payload.remove("odometer");f.send(f.reception,"POST","/api/orders",payload,400);
  payload.put("odometer",74000);payload.put("customerDefects",true);f.send(f.reception,"POST","/api/orders",payload,409);payload.put("defectsDescription","Rayón en puerta derecha");
  String boundary="reception-"+UUID.randomUUID();var body=new ByteArrayOutputStream();
  body.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"order\"\r\nContent-Type: application/json\r\n\r\n"+json.writeValueAsString(payload)+"\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"photos\"; filename=\"recepcion.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
  var image=new BufferedImage(60,40,BufferedImage.TYPE_INT_RGB);ImageIO.write(image,"png",body);body.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));
  var response=f.reception.client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/orders")).header("Content-Type","multipart/form-data; boundary="+boundary).header(f.reception.header,f.reception.token).POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build(),HttpResponse.BodyHandlers.ofString());
  assertEquals(200,response.statusCode(),response.body());long created=json.readTree(response.body()).get("id").asLong();var order=f.get(f.reception,"/api/orders/"+created,200);
  assertEquals("Automóvil",order.get("vehicle_type").asText());assertTrue(order.get("jack_present").asBoolean());assertTrue(order.get("spare_tire_present").asBoolean());assertEquals("Rayón en puerta derecha",order.get("defects_description").asText());assertEquals(f.receptionist.id(),order.get("created_by").asLong());assertFalse(order.get("received_at").isNull());assertTrue(order.get("delivered_at").isNull());assertEquals(1,f.get(f.reception,"/api/orders/"+created+"/photos",200).size());
 }
 @Test void receptionEditingPrimaryHandoffAndDiagnosisAreVersionedAndPrivate()throws Exception{
  String folio=f.get(f.reception,path(),200).get("folio").asText();
  var intake=Map.of("complaint","Ruido al circular","odometer",65000,"fuelLevel","HALF","condition","Fascia con rayón previo","version",0);
  f.send(f.reception,"PUT",path()+"/intake",intake,403);f.send(f.admin,"PUT",path()+"/intake",intake,200);f.send(f.admin,"PUT",path()+"/intake",intake,409);
  assertEquals(folio,f.get(f.reception,path(),200).get("folio").asText());
  f.send(f.reception,"PUT",path()+"/responsible",Map.of("employeeId",f.employee,"version",version()),404);
  f.send(f.admin,"PUT","/api/employees/"+f.technician.id()+"/diagnosis-capability",Map.of("enabled",true),200);
  f.send(f.advisor,"PUT",path()+"/responsible",Map.of("employeeId",f.employee,"version",version()),200);
  f.send(f.mechanic,"PUT",path()+"/diagnosis",Map.of("internal","Aún no","summary","No recibido","version",version()),409);
  f.send(f.admin,"PUT",path()+"/quote",Map.of("diagnosis","Intento","estimate",1,"version",version()),409);
  f.send(f.advisor,"POST",path()+"/handoff",Map.of("note","NOTA INTERNA SECRETA","version",version()),200);
  long before=version();f.send(f.mechanic,"POST",path()+"/acceptance",Map.of("version",before),200);f.send(f.mechanic,"POST",path()+"/acceptance",Map.of("version",before),409);
  f.send(f.mechanic,"PUT",path()+"/diagnosis",Map.of("internal","DIAGNÓSTICO INTERNO SECRETO","summary","Revisión de suspensión recomendada.","version",version()),200);
  assertTrue(f.get(f.reception,path(),200).get("delivered_at").isNull());
  var visible=f.get(f.client,path(),200);assertEquals("Ruido al circular",visible.get("complaint").asText());assertEquals("HALF",visible.get("fuel_level").asText());assertTrue(visible.has("commercial_summary"));assertFalse(visible.has("diagnosis"));assertFalse(visible.toString().contains("SECRETO"));assertFalse(f.get(f.client,path()+"/workflow",200).has("events"));
  assertEquals(5,jdbc.queryForObject("SELECT COUNT(*) FROM order_event WHERE order_id=?",Integer.class,id));
  for(var user:List.of(f.client,f.reception,f.advisor))f.send(user,"PUT",path()+"/diagnosis",Map.of("internal","Intento","summary","Intento","version",version()),403);
  f.get(f.helper.new Browser(),path(),401);
 }
 @Test void photographsPersistReencodeAndEnforceObjectAuthorization()throws Exception{
  var image=new BufferedImage(60,40,BufferedImage.TYPE_INT_RGB);var output=new ByteArrayOutputStream();ImageIO.write(image,"png",output);
  var response=upload(f.reception,output.toByteArray(),"Evidencia de recepción");assertEquals(200,response.statusCode(),response.body());long photo=json.readTree(response.body()).get("id").asLong();
  var rows=f.get(f.client,path()+"/photos",200);assertEquals(1,rows.size());assertFalse(rows.get(0).has("reference"));
  var downloaded=f.client.get(path()+"/photos/"+photo);assertEquals(200,downloaded.statusCode());assertEquals("image/png",downloaded.headers().firstValue("content-type").orElse(""));
  String reference=jdbc.queryForObject("SELECT reference FROM order_photo WHERE id=?",String.class,photo);assertTrue(Files.isRegularFile(photoDir.resolve(reference)));
  assertNotNull(ImageIO.read(photoDir.resolve(reference).toFile()));
  assertEquals(400,upload(f.reception,"not an image".getBytes(StandardCharsets.UTF_8),"Inválida").statusCode());assertEquals(403,upload(f.client,output.toByteArray(),"Intento").statusCode());
  long foreign=f.create(f.admin,f.b);f.get(f.reception,"/api/orders/"+foreign+"/photos/"+photo,404);f.get(f.client,"/api/orders/"+foreign+"/photos/"+photo,404);
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM order_photo WHERE order_id=?",Integer.class,id));
  try(var files=Files.list(photoDir)){assertEquals(1,files.count());}
 }
 HttpResponse<String> upload(AuthenticationIntegrationTest.Browser browser,byte[] bytes,String caption)throws Exception{
  String boundary="photo-"+UUID.randomUUID();var body=new ByteArrayOutputStream();
  body.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"caption\"\r\n\r\n"+caption+"\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"../../evidence.exe\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));body.write(bytes);body.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));
  return browser.client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path()+"/photos")).header("Content-Type","multipart/form-data; boundary="+boundary).header(browser.header,browser.token).POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build(),HttpResponse.BodyHandlers.ofString());
 }
 @Test void quotationIssueIsAtomicImmutableSnapshotAndCommercialSourceOfTruth()throws Exception{
  setupDiagnosis();long q=f.send(f.reception,"POST",path()+"/quotations",draft(),200).get("id").asLong();String qp=path()+"/quotations/"+q;
  f.get(f.client,qp,404);f.get(f.client,qp+"/pdf",404);assertEquals(0,f.get(f.client,path()+"/quotations",200).size());
  var view=f.get(f.advisor,qp,200);assertEquals(f.owner.email(),view.get("snapshot").get("customer").get("email").asText());assertEquals("400.17",view.get("snapshot").get("subtotal").asText());assertEquals("64.03",view.get("snapshot").get("tax").asText());assertEquals(0,new java.math.BigDecimal("464.20").compareTo(view.get("snapshot").get("total").decimalValue()));
  f.send(f.advisor,"POST",path()+"/quotations",draft(),403);f.send(f.advisor,"PUT",qp,draft(),403);
  f.send(f.mechanic,"PUT",qp,draft(),200);f.send(f.mechanic,"PUT",qp,draft(),409);
  try(var executor=Executors.newFixedThreadPool(2)){
   var gate=new CountDownLatch(1);var futures=new ArrayList<Future<Integer>>();
   for(int n=0;n<2;n++)futures.add(executor.submit(()->{gate.await();return f.helper.request(f.reception,"POST",qp+"/issue",Map.of("version",1),true).statusCode();}));gate.countDown();
   var codes=new ArrayList<Integer>();for(var future:futures)codes.add(future.get(30,TimeUnit.SECONDS));Collections.sort(codes);assertEquals(List.of(200,409),codes);
  }
  assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM order_event WHERE order_id=? AND kind='QUOTATION_ISSUED'",Integer.class,id));
  f.send(f.reception,"PUT",qp,draft(),409);assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.update("UPDATE quotation SET total=total+1 WHERE id=?",q));
  assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.update("DELETE FROM quotation_item WHERE quotation_id=?",q));
  var issued=f.get(f.client,qp,200);assertFalse(issued.toString().contains("SECRETO"));assertEquals("ISSUED",issued.get("state").asText());
  var pdf1=pdf(f.client,qp+"/pdf");assertEquals(200,pdf1.statusCode());assertTrue(new String(pdf1.body(),0,5,StandardCharsets.US_ASCII).equals("%PDF-"));
  jdbc.update("UPDATE customer SET full_name='Nombre maestro modificado' WHERE id=?",f.customer);jdbc.update("UPDATE workshop SET name=? WHERE id=?","Taller cambiado "+f.tag,f.a);jdbc.update("UPDATE vehicle SET make='Marca modificada' WHERE id=?",f.vehicle);
  assertEquals(issued.get("snapshot"),f.get(f.client,qp,200).get("snapshot"));assertArrayEquals(pdf1.body(),pdf(f.client,qp+"/pdf").body());
  long other=f.create(f.admin,f.b);f.get(f.advisor,"/api/orders/"+other+"/quotations/"+q,404);f.get(f.client,"/api/orders/"+other+"/quotations/"+q+"/pdf",404);
  f.status(f.admin,id,"IN_PROGRESS");long work=f.send(f.admin,"POST",path()+"/works",Map.of("employeeId",f.employee,"description","Servicio cotizado","cost",40,"price","400.17"),200).get("id").asLong();
  f.send(f.mechanic,"PUT",path()+"/works/"+work+"/status",Map.of("status","DONE"),200);f.status(f.mechanic,id,"READY");
  var totals=f.get(f.client,path(),200).get("totals");assertEquals(0,new java.math.BigDecimal("464.20").compareTo(totals.get("total").decimalValue()));
  f.send(f.admin,"POST",path()+"/payments",Map.of("kind","PAYMENT","amount","464.20","method","CASH","reason","Pago con IVA","requestKey",UUID.randomUUID().toString()),200);f.status(f.admin,id,"DELIVERED");
  Path output=Path.of("target/pdf-qa/quotation-issued.pdf");Files.createDirectories(output.getParent());Files.write(output,pdf1.body());
 }
 HttpResponse<byte[]> pdf(AuthenticationIntegrationTest.Browser user,String path)throws Exception{return user.client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).GET().build(),HttpResponse.BodyHandlers.ofByteArray());}
 @Test void quotationRejectsInvalidAmountsDraftRacesAndWrongRoles()throws Exception{
  setupDiagnosis();var invalid=draft();invalid.put("validUntil","2026-11-01");f.send(f.reception,"POST",path()+"/quotations",invalid,400);
  invalid=draft();invalid.put("items",List.of(Map.of("kind","PART","description","Inválida","quantity","-1","unitPrice","12")));f.send(f.reception,"POST",path()+"/quotations",invalid,400);
  var normal=draft();long q=f.send(f.admin,"POST",path()+"/quotations",normal,200).get("id").asLong();f.send(f.reception,"POST",path()+"/quotations",normal,409);
  f.send(f.client,"POST",path()+"/quotations/"+q+"/issue",Map.of("version",0),403);
  f.send(f.advisor,"POST",path()+"/quotations/"+q+"/issue",Map.of("version",0),403);
  f.send(f.admin,"PUT","/api/employees/"+f.technician.id()+"/diagnosis-capability",Map.of("enabled",false),200);
  f.send(f.mechanic,"PUT",path()+"/quotations/"+q,normal,403);
 }
}
