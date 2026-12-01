package mx.tallermeco.workshop;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import java.util.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class QuotationPdfTest {
 @Test void rendersSpanishLongTextAndRepeatedHeadersAcrossPages()throws Exception{
  var data=new LinkedHashMap<String,Object>();
  data.put("code","COT-TM-001-2026-000001-01");data.put("folio","TM-001-2026-000001");data.put("date","2026-12-01");data.put("validUntil","2026-12-31");
  data.put("workshop",Map.of("name","Taller Mecánico del Sur","legal_name","Servicios Automotrices S.A. de C.V.","rfc","AAA900203A01","street","Av. Revolución 123","municipality","Ciudad de México","phone","55 1234 5678","email","taller@example.invalid"));
  data.put("customer",Map.of("full_name","María José Muñoz","phone","55 9876 5432","email","maria@example.invalid"));
  data.put("vehicle",Map.of("make","Honda","model","Accord","model_year",2020,"license_plate","ABC-123","vin","1HGCM82633A004352"));
  data.put("summary","Revisión de suspensión, dirección y sistema de frenos. Sustitución de componentes para mejorar la seguridad. ".repeat(18));
  var items=new ArrayList<Map<String,Object>>();
  for(int i=1;i<=48;i++)items.add(Map.of("kind",i%2==0?"LABOR":"PART","description","Concepto "+i+": revisión y reparación. "+"Verificar holguras, presión y alineación del vehículo. ".repeat(i==5?90:3),"quantity","1.000","unitPrice","100.00","amount","100.00"));
  data.put("items",items);data.put("subtotal","4800.00");data.put("taxRate","0.1600");data.put("tax","768.00");data.put("total","5568.00");data.put("observations","Garantía del servicio y disponibilidad de refacciones. ".repeat(70));
  byte[] bytes=new QuotationPdf().render(data);
  try(var reader=new PdfReader(bytes)){
   assertTrue(reader.getNumberOfPages()>=4);var extractor=new PdfTextExtractor(reader);StringBuilder text=new StringBuilder();
   for(int page=1;page<=reader.getNumberOfPages();page++){String content=extractor.getTextFromPage(page);assertTrue(content.contains("Página "+page));text.append(content);}
   boolean signatures=false;
   for(int page=1;page<=reader.getNumberOfPages();page++){
    String content=extractor.getTextFromPage(page);
    if(content.contains("Autorización del cliente")){signatures=true;assertTrue(content.contains("Mediante mi firma"));assertTrue(content.contains("Nombre y firma del cliente"));assertTrue(content.contains("responsable del taller"));assertTrue(content.contains("Fecha de autorización"));}
   }
   assertTrue(signatures);
   for(String expected:List.of("María José Muñoz","Concepto 48","Concepto 5","5,568.00","Condiciones comerciales"))assertTrue(text.toString().contains(expected),expected);
  }
  Path output=Path.of("target/pdf-qa/quotation-multipage.pdf");Files.createDirectories(output.getParent());Files.write(output,bytes);
  data.put("summary","Sustitución de componentes de suspensión y frenos para recuperar las condiciones de seguridad del vehículo.");
  data.put("observations","Cotización sujeta a disponibilidad de refacciones. Cualquier trabajo adicional requerirá autorización previa del cliente.");
  data.put("items",List.of(
   Map.of("kind","PART","description","Amortiguadores delanteros","quantity","2","unitPrice","1250.00","amount","2500.00"),
   Map.of("kind","PART","description","Pastillas de freno","quantity","1","unitPrice","850.00","amount","850.00"),
   Map.of("kind","OTHER","description","Alineación y balanceo","quantity","1","unitPrice","450.00","amount","450.00"),
   Map.of("kind","LABOR","description","Instalación de componentes","quantity","1","unitPrice","1000.00","amount","1000.00")));
  byte[] brief=new QuotationPdf().render(data);
  Files.write(Path.of("target/pdf-qa/quotation-commercial.pdf"),brief);
  try(var reader=new PdfReader(brief)){
   assertEquals(1,reader.getNumberOfPages(),"La cotización breve debe aprovechar una hoja");String content=new PdfTextExtractor(reader).getTextFromPage(1);
   for(String expected:List.of("01 de diciembre de 2026","31 de diciembre de 2026","maria@example.invalid","Mediante mi firma","Nombre y firma del cliente","responsable del taller","Fecha de autorización","5,568.00"))assertTrue(content.contains(expected),expected);
  }
  Files.write(Path.of("target/pdf-qa/quotation-commercial.pdf"),brief);
 }
}
