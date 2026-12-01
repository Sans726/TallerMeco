package mx.tallermeco.workshop;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
import org.springframework.core.io.Resource;
import java.util.*;

@RestController
@RequestMapping("/api/orders/{order}")
public class RepairController {
 private final RepairFlowService flow;private final OrderPhotoService photos;private final QuotationService quotes;
 public RepairController(RepairFlowService flow,OrderPhotoService photos,QuotationService quotes){this.flow=flow;this.photos=photos;this.quotes=quotes;}
 public record Intake(@NotBlank @Size(max=3000) String complaint,@NotNull @Min(0) Integer odometer,@NotBlank String fuelLevel,@NotNull @Size(max=3000) String condition,long version,@Size(max=80) String vehicleType,Boolean jackPresent,Boolean spareTirePresent,Boolean customerDefects,@Size(max=3000) String defectsDescription){}
 public record Responsible(@Positive long employeeId,long version){}
 public record Handoff(@NotNull @Size(max=1000) String note,long version){}
 public record Version(long version){}
 public record Diagnosis(@NotBlank @Size(max=10000) String internal,@NotBlank @Size(max=5000) String summary,long version){}
 @GetMapping("/workflow") public Object workflow(@PathVariable long order){return flow.context(order);}
 @PutMapping("/intake") public void intake(@PathVariable long order,@Valid @RequestBody Intake r){flow.intake(order,r.complaint(),r.odometer(),r.fuelLevel(),r.condition(),r.version(),r.vehicleType(),r.jackPresent(),r.spareTirePresent(),r.customerDefects(),r.defectsDescription());}
 @PutMapping("/responsible") public void responsible(@PathVariable long order,@Valid @RequestBody Responsible r){flow.responsible(order,r.employeeId(),r.version());}
 @PostMapping("/handoff") public void handoff(@PathVariable long order,@Valid @RequestBody Handoff r){flow.handoff(order,r.note(),r.version());}
 @PostMapping("/acceptance") public void accept(@PathVariable long order,@Valid @RequestBody Version r){flow.accept(order,r.version());}
 @PutMapping("/diagnosis") public void diagnose(@PathVariable long order,@Valid @RequestBody Diagnosis r){flow.diagnose(order,r.internal(),r.summary(),r.version());}
 @GetMapping("/photos") public Object photos(@PathVariable long order){return photos.list(order);}
 @PostMapping(value="/photos",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) public Object upload(@PathVariable long order,@RequestPart("file") MultipartFile file,@RequestParam(defaultValue="") @Size(max=300) String caption){return Map.of("id",photos.upload(order,file,caption));}
 @GetMapping("/photos/{photo}") public ResponseEntity<Resource> photo(@PathVariable long order,@PathVariable long photo){return photos.read(order,photo);}
 @GetMapping("/quotations") public Object quotes(@PathVariable long order){return quotes.list(order);}
 @PostMapping("/quotations") public Object create(@PathVariable long order,@Valid @RequestBody QuotationService.Draft r){return Map.of("id",quotes.create(order,r));}
 @GetMapping("/quotations/{quote}") public Object get(@PathVariable long order,@PathVariable long quote){return quotes.get(order,quote);}
 @PutMapping("/quotations/{quote}") public void update(@PathVariable long order,@PathVariable long quote,@Valid @RequestBody QuotationService.Draft r){quotes.update(order,quote,r);}
 @PostMapping("/quotations/{quote}/issue") public void issue(@PathVariable long order,@PathVariable long quote,@Valid @RequestBody Version r){quotes.issue(order,quote,r.version());}
 @GetMapping("/quotations/{quote}/pdf") public ResponseEntity<byte[]> pdf(@PathVariable long order,@PathVariable long quote){
  byte[] bytes=quotes.download(order,quote);
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_PDF).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"cotizacion-"+quote+".pdf\"").body(bytes);
 }
}
