package mx.tallermeco.customer;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class OrderMigrationCompatibilityTest {
 @Test void upgradesV7WithoutGuessingHistoricalWorkshopsAndProtectsNewIdentity()throws Exception{
  String url=System.getenv("ORDER_MIGRATION_TEST_URL"),user=System.getenv("AUTH_TEST_OWNER"),password=System.getenv("AUTH_TEST_OWNER_PASSWORD");
  Flyway.configure().dataSource(url,user,password).target("7").load().migrate();
  try(var c=DriverManager.getConnection(url,user,password);var s=c.createStatement()){
   s.executeUpdate("INSERT INTO app_user(id,email,password_hash) VALUES (1,'legacy@example.invalid','not-a-login-hash')");
   s.executeUpdate("INSERT INTO company(id,name) VALUES (1,'Empresa ficticia')");
   s.executeUpdate("INSERT INTO workshop(id,company_id,name) VALUES (1,1,'Taller A'),(2,1,'Taller B')");
   s.executeUpdate("INSERT INTO customer(id,full_name) VALUES (1,'Sin asociación'),(2,'Una asociación'),(3,'Varias asociaciones')");
   s.executeUpdate("INSERT INTO customer_workshop(customer_id,workshop_id) VALUES (2,1),(3,1),(3,2)");
   for(int id=1;id<=3;id++){
    s.executeUpdate("INSERT INTO vehicle(id,customer_id,make,model) VALUES ("+id+","+id+",'Honda','Anterior')");
    s.executeUpdate("INSERT INTO service_order(id,vehicle_id,customer_id,complaint,created_by) VALUES ("+id+","+id+","+id+",'Ingreso anterior',1)");
    s.executeUpdate("INSERT INTO order_status_history(order_id,new_status,actor_id,reason) VALUES ("+id+",'RECEIVED',1,'Anterior')");
   }
  }
  Flyway.configure().dataSource(url,user,password).target("8").load().migrate();
  try(var c=DriverManager.getConnection(url,user,password);var s=c.createStatement()){
   s.executeUpdate("INSERT INTO service_order(id,workshop_id,folio,vehicle_id,customer_id,complaint,diagnosis,estimated_amount,created_by,version) VALUES (10,2,'TM-002-2026-000001',1,1,'Orden V8','Diagnóstico anterior',100.50,1,7)");
  }
  var flyway=Flyway.configure().dataSource(url,user,password).load();assertEquals(1,flyway.migrate().migrationsExecuted);assertTrue(flyway.validateWithResult().validationSuccessful);assertEquals(0,flyway.migrate().migrationsExecuted);
  try(var c=DriverManager.getConnection(url,user,password);var s=c.createStatement()){
   try(var r=s.executeQuery("SELECT COUNT(*) FROM service_order WHERE workshop_id IS NULL AND folio IS NULL")){r.next();assertEquals(3,r.getInt(1));}
   try(var r=s.executeQuery("SELECT folio,workshop_id,diagnosis,estimated_amount,version,handoff_state,current_quotation_id FROM service_order WHERE id=10")){
    assertTrue(r.next());assertEquals("TM-002-2026-000001",r.getString(1));assertEquals(2,r.getLong(2));assertEquals("Diagnóstico anterior",r.getString(3));assertEquals(new java.math.BigDecimal("100.50"),r.getBigDecimal(4));assertEquals(7,r.getLong(5));assertEquals("UNASSIGNED",r.getString(6));assertNull(r.getObject(7));
   }
   try(var r=s.executeQuery("SELECT COUNT(*) FROM order_status_history")){r.next();assertEquals(3,r.getInt(1));}
   assertThrows(java.sql.SQLException.class,()->s.executeUpdate("INSERT INTO service_order(vehicle_id,customer_id,complaint,created_by) VALUES (1,1,'Sin identidad',1)"));
   assertThrows(java.sql.SQLException.class,()->s.executeUpdate("UPDATE service_order SET workshop_id=1,folio='TM-001-2026-000001' WHERE id=1"));
   s.executeUpdate("INSERT INTO service_order(workshop_id,folio,vehicle_id,customer_id,complaint,created_by) VALUES (1,'TM-001-2026-000001',1,1,'Nuevo',1)");
   assertThrows(java.sql.SQLException.class,()->s.executeUpdate("INSERT INTO service_order(workshop_id,folio,vehicle_id,customer_id,complaint,created_by) VALUES (1,'TM-001-2026-000001',1,1,'Duplicado',1)"));
   assertThrows(java.sql.SQLException.class,()->s.executeUpdate("UPDATE service_order SET folio='TM-001-2026-000002' WHERE folio='TM-001-2026-000001'"));
   assertThrows(java.sql.SQLException.class,()->s.executeUpdate("UPDATE service_order SET workshop_id=2 WHERE folio='TM-001-2026-000001'"));
   try(var r=s.executeQuery("SELECT COUNT(*) FROM role WHERE code='SERVICE_ADVISOR'")){r.next();assertEquals(1,r.getInt(1));}
   s.executeUpdate("INSERT INTO employee(user_id,full_name,job_title) VALUES (1,'Anterior','Mecánica')");
   s.executeUpdate("INSERT INTO user_workshop(user_id,workshop_id) VALUES (1,1)");
   s.executeUpdate("INSERT INTO order_assignment(order_id,employee_id,assigned_by) SELECT id,1,1 FROM service_order");
   var store=new mx.tallermeco.shared.Store(new org.springframework.jdbc.core.JdbcTemplate(new org.springframework.jdbc.datasource.DriverManagerDataSource(url,user,password)));
   for(String role:java.util.List.of("ADMIN","RECEPTIONIST","SERVICE_ADVISOR","MECHANIC","CLIENT")){
    var actor=new mx.tallermeco.identity.Actor(store){
     @Override public boolean is(String requested){return requested.equals(role);}
     @Override public long id(){return 1;}
     @Override public long customer(){return 1;}
    };
    var service=new mx.tallermeco.workshop.WorkshopService(store,actor,null,null,null,null);
    assertEquals(role.equals("ADMIN")?5:role.equals("CLIENT")?2:1,service.orders().size(),role);
    if(role.equals("ADMIN"))assertNull(service.detail(1).get("workshop_id"));
    else assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.detail(1),role);
   }
   try(var r=s.executeQuery("SELECT diagnosis_enabled FROM employee WHERE user_id=1")){r.next();assertFalse(r.getBoolean(1));}
  }
 }
}
