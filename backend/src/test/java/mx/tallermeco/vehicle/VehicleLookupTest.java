package mx.tallermeco.vehicle;

import mx.tallermeco.identity.Actor;
import mx.tallermeco.shared.FieldValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class VehicleLookupTest {
 static class TestActor extends Actor {
  String role;TestActor(String role){super(null);this.role=role;}
  @Override public boolean is(String role){return this.role.equals(role);}
  @Override public long customer(){return 42L;}
  @Override public long employee(){return 8L;}
 }
 static class TestRepository extends VehicleRepository {
  String scope,query;long id;
  final List<Map<String,Object>> result=List.of(Map.of("id",7L));
  TestRepository(){super(null);}
  @Override public List<Map<String,Object>> personal(long customer,String query){scope="customer";id=customer;this.query=query;return result;}
  @Override public List<Map<String,Object>> assigned(long employee,String query){scope="employee";id=employee;this.query=query;return result;}
 }
 private final TestRepository repository=new TestRepository();
 private VehicleService service(String role){return new VehicleService(repository,null,null,null,new TestActor(role),null);}

 @Test void clientSearchUsesOnlyOwnCustomerAndNormalizesQuery(){
  assertSame(repository.result,service("CLIENT").personal("  ABC-123  "));
  assertEquals("customer",repository.scope);assertEquals(42L,repository.id);assertEquals("abc-123",repository.query);
 }
 @Test void mechanicSearchUsesAssignedEmployeeAndEmptyQueryPreservesList(){
  assertSame(repository.result,service("MECHANIC").personal(null));
  assertEquals("employee",repository.scope);assertEquals(8L,repository.id);assertEquals("",repository.query);
 }
 @Test void otherRolesCannotUsePersonalLookupAndInvalidSearchIsRejected(){
  assertThrows(AccessDeniedException.class,()->service("ADMIN").personal("ABC"));
  assertThrows(FieldValidationException.class,()->service("CLIENT").personal("A".repeat(161)));
  assertThrows(FieldValidationException.class,()->service("CLIENT").personal("VIN\n123"));
  assertNull(repository.scope);
 }
}
