package mx.tallermeco.workshop;
import mx.tallermeco.identity.Actor;
import mx.tallermeco.shared.*;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import java.util.*;
@Service
public class OrderPhotoService {
 private final WorkshopService orders;private final RepairFlowService flow;private final Store db;private final Actor actor;private final SafeImageStorage images;
 public OrderPhotoService(WorkshopService orders,RepairFlowService flow,Store db,Actor actor,@Value("${app.order-photo-dir:.local/uploads/order-photos}")String dir){this.orders=orders;this.flow=flow;this.db=db;this.actor=actor;images=new SafeImageStorage(dir);}
 public List<Map<String,Object>> list(long id){orders.order(id,false);return db.list("SELECT id,caption,created_at FROM order_photo WHERE order_id=? ORDER BY id",id);}
 @Transactional public long upload(long id,MultipartFile file,String caption){
  var o=orders.order(id,true);orders.writable(o);
  if(actor.is("MECHANIC"))orders.operationalOrder(id);else flow.manager();
  Store.require(db.count("SELECT COUNT(*) FROM order_photo WHERE order_id=?",id)<50,"Máximo 50 fotografías por orden");
  if(caption==null||caption.length()>300)InputRules.fail("caption","Máximo 300 caracteres");
  String ref=images.store(file);long photo=db.id("INSERT INTO order_photo(order_id,reference,caption,uploaded_by) VALUES (?,?,?,?)",id,ref,caption,actor.id());
  flow.event(id,"PHOTO_ATTACHED",null,"Evidencia fotográfica registrada");return photo;
 }
 public ResponseEntity<Resource> read(long id,long photo){orders.order(id,false);var p=db.one("SELECT reference FROM order_photo WHERE order_id=? AND id=?",id,photo);return images.read(p.get("reference").toString());}
}
