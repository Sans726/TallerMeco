package mx.tallermeco.workshop;

import org.openpdf.text.*;
import org.openpdf.text.pdf.*;
import org.springframework.stereotype.Service;
import java.awt.Color;
import java.io.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

@Service
public class QuotationPdf {
 private static final Color GREEN=new Color(25,75,56),INK=new Color(43,48,47),MUTED=new Color(108,120,114),PALE=new Color(242,247,243),BORDER=new Color(217,228,220);
 private static final Locale ES=Locale.forLanguageTag("es-MX");
 private static final String AUTHORIZATION="Mediante mi firma, manifiesto mi conformidad con los conceptos e importes descritos y autorizo la realización de los trabajos incluidos en esta cotización.";
 private final BaseFont regular,bold;
 public QuotationPdf(){try{regular=font("DejaVuSans.ttf");bold=font("DejaVuSans-Bold.ttf");}catch(Exception e){throw new IllegalStateException("No se pudieron cargar las fuentes PDF",e);}}
 private BaseFont font(String name)throws Exception{try(var in=getClass().getResourceAsStream("/fonts/"+name)){if(in==null)throw new IOException("Fuente faltante");return BaseFont.createFont(name,BaseFont.IDENTITY_H,BaseFont.EMBEDDED,true,in.readAllBytes(),null);}}
 private Font style(float size,boolean strong,Color color){return new Font(strong?bold:regular,size,Font.NORMAL,color);}
 @SuppressWarnings("unchecked") public byte[] render(Map<String,Object> data){
  try(var output=new ByteArrayOutputStream()){
   Document doc=new Document(PageSize.A4,36,36,26,40);PdfWriter writer=PdfWriter.getInstance(doc,output);
   writer.setPageEvent(new PdfPageEventHelper(){@Override public void onEndPage(PdfWriter w,Document d){
    var cb=w.getDirectContent();cb.setColorStroke(BORDER);cb.moveTo(36,32);cb.lineTo(559,32);cb.stroke();
    ColumnText.showTextAligned(cb,Element.ALIGN_LEFT,new Phrase(text(data,"folio")+" · Documento comercial · No es una factura fiscal.",style(7,false,MUTED)),36,20,0);
    ColumnText.showTextAligned(cb,Element.ALIGN_RIGHT,new Phrase("Página "+w.getPageNumber(),style(7,false,MUTED)),559,20,0);
   }});
   doc.addTitle("Cotización "+text(data,"code"));doc.addAuthor("TallerMeco");doc.open();
   var workshop=(Map<String,Object>)data.get("workshop");var customer=(Map<String,Object>)data.get("customer");var vehicle=(Map<String,Object>)data.get("vehicle");
   PdfPTable header=table(3,2);header.setSpacingAfter(6);
   var brand=plain();brand.addElement(paragraph("TALLERMECO",17,true,GREEN,2));
   brand.addElement(paragraph(name(text(workshop,"name")),9,false,INK,2));
   brand.addElement(paragraph(join(workshop,"legal_name","rfc"),7.5f,false,MUTED,2));
   brand.addElement(paragraph(join(workshop,"street","municipality","state","postal_code"),7.5f,false,MUTED,2));
   brand.addElement(paragraph(join(workshop,"phone","email"),7.5f,false,MUTED,5));
   brand.setBorder(Rectangle.BOTTOM);brand.setBorderWidth(1.8f);brand.setBorderColor(GREEN);header.addCell(brand);
   var heading=plain();var title=paragraph("Cotización",22,true,INK,4);title.setAlignment(Element.ALIGN_RIGHT);heading.addElement(title);
   var code=paragraph(text(data,"code"),7.7f,false,MUTED,0);code.setAlignment(Element.ALIGN_RIGHT);heading.addElement(code);
   heading.setBorder(Rectangle.BOTTOM);heading.setBorderWidth(1.8f);heading.setBorderColor(GREEN);header.addCell(heading);doc.add(header);
   PdfPTable dates=table(1,1);dates.setSpacingAfter(6);
   dates.addCell(info("FECHA DE EMISIÓN",spanishDate(text(data,"date")),null,Color.WHITE));
   dates.addCell(info("VÁLIDA HASTA",spanishDate(text(data,"validUntil")),null,Color.WHITE));doc.add(dates);
   PdfPTable identity=table(1,1);identity.setKeepTogether(true);identity.setSpacingAfter(8);
   identity.addCell(info("CLIENTE",name(text(customer,"full_name")),lines(customer,"phone","email"),PALE));
   identity.addCell(info("VEHÍCULO",name(join(vehicle,"make","model","model_year")),"Placas: "+text(vehicle,"license_plate")+"\nVIN: "+text(vehicle,"vin"),PALE));
   var order=cell("Orden de reparación: "+text(data,"folio"),8,false,GREEN,PALE,5);order.setColspan(2);identity.addCell(order);doc.add(identity);
   doc.add(paragraph("Resumen del servicio",9.5f,false,GREEN,4));doc.add(paragraph(text(data,"summary"),8.7f,false,INK,10));
   PdfPTable items=table(5.1f,1.1f,1.9f,1.9f);items.setHeaderRows(1);items.setSplitLate(true);items.setSplitRows(true);items.setSpacingAfter(6);
   for(String label:List.of("Concepto","Cant.","P. unit.","Importe")){var h=cell(label,8,false,Color.WHITE,GREEN,7);if(!label.equals("Concepto"))h.setHorizontalAlignment(Element.ALIGN_RIGHT);items.addCell(h);}
   int n=0;for(var item:(List<Map<String,Object>>)data.get("items")){
    Color bg=n++%2==0?Color.WHITE:PALE;
    var concept=plain();concept.setPadding(5);concept.setBackgroundColor(bg);concept.setBorder(Rectangle.BOTTOM);concept.setBorderColor(BORDER);concept.setBorderWidth(.3f);
    concept.addElement(paragraph(text(item,"description"),8.5f,false,INK,2));
    String category=switch(text(item,"kind")){case "PART"->"Refacción";case "LABOR"->"Mano de obra";default->"Otro concepto";};
    concept.addElement(paragraph(category,7.2f,false,MUTED,0));items.addCell(concept);
    items.addCell(number(new BigDecimal(text(item,"quantity")).stripTrailingZeros().toPlainString(),bg));
    items.addCell(number(money(item.get("unitPrice")),bg));items.addCell(number(money(item.get("amount")),bg));
   }doc.add(items);
   PdfPTable totals=table(2,2);totals.setWidthPercentage(52);totals.setHorizontalAlignment(Element.ALIGN_RIGHT);totals.setKeepTogether(true);totals.setSpacingAfter(7);
   totals.addCell(cell("Subtotal",8.5f,false,INK,Color.WHITE,4));totals.addCell(number(money(data.get("subtotal")),Color.WHITE));
   totals.addCell(cell("IVA ("+new BigDecimal(data.get("taxRate").toString()).multiply(new BigDecimal("100")).stripTrailingZeros().toPlainString()+"%)",8.5f,false,INK,Color.WHITE,4));totals.addCell(number(money(data.get("tax")),Color.WHITE));
   var total=plain();total.setPadding(8);total.setBackgroundColor(GREEN);total.setColspan(2);total.addElement(paragraph("TOTAL COTIZADO · MXN",8,false,Color.WHITE,3));
   var amount=paragraph(money(data.get("total")),22,true,Color.WHITE,0);amount.setAlignment(Element.ALIGN_RIGHT);total.addElement(amount);totals.addCell(total);doc.add(totals);
   doc.add(paragraph("Condiciones comerciales",9,false,GREEN,4));
   String observations=text(data,"observations");if(observations.isBlank())observations="Cotización sujeta a disponibilidad de refacciones. Cualquier trabajo adicional requerirá autorización previa del cliente.";
   doc.add(paragraph(observations,8,false,INK,11));
   doc.add(authorization(name(text(customer,"full_name"))));
   doc.close();return output.toByteArray();
  }catch(Exception e){throw new IllegalStateException("No se pudo generar el PDF comercial",e);}
 }
 private PdfPTable authorization(String customer){
  PdfPTable block=table(1,1);block.setKeepTogether(true);block.setSplitRows(false);block.setSpacingBefore(3);
  var label=cell("Autorización del cliente",9,false,GREEN,Color.WHITE,0);label.setPaddingTop(9);label.setPaddingBottom(5);label.setBorder(Rectangle.TOP);label.setBorderColor(BORDER);label.setBorderWidth(.5f);label.setColspan(2);block.addCell(label);
  var declaration=cell(AUTHORIZATION,8,false,INK,Color.WHITE,0);declaration.setPaddingBottom(4);declaration.setColspan(2);block.addCell(declaration);
  block.addCell(signature(customer,"Nombre y firma del cliente"));block.addCell(signature("","Nombre y firma del responsable del taller"));
  var date=cell("Fecha de autorización: __________________________",8,false,MUTED,Color.WHITE,0);date.setPaddingTop(9);date.setColspan(2);block.addCell(date);return block;
 }
 private PdfPCell signature(String name,String label){
  var cell=plain();cell.setFixedHeight(70);cell.setVerticalAlignment(Element.ALIGN_BOTTOM);cell.setPaddingLeft(3);cell.setPaddingRight(12);
  if(!name.isBlank()){var p=paragraph(name,8,false,INK,1);p.setAlignment(Element.ALIGN_CENTER);cell.addElement(p);}
  var p=paragraph(label,7.3f,false,MUTED,0);p.setAlignment(Element.ALIGN_CENTER);cell.addElement(p);
  cell.setCellEvent((c,position,canvases)->{var cb=canvases[PdfPTable.LINECANVAS];cb.setColorStroke(MUTED);cb.setLineWidth(.45f);float y=position.getBottom()+27;cb.moveTo(position.getLeft()+3,y);cb.lineTo(position.getRight()-12,y);cb.stroke();});return cell;
 }
 private PdfPTable table(float...widths){var table=new PdfPTable(widths);table.setWidthPercentage(100);return table;}
 private Paragraph paragraph(String text,float size,boolean strong,Color color,float after){var p=new Paragraph(text,style(size,strong,color));p.setLeading(size*1.25f);p.setSpacingAfter(after);return p;}
 private PdfPCell plain(){var c=new PdfPCell();c.setBorder(Rectangle.NO_BORDER);c.setPadding(0);return c;}
 private PdfPCell cell(String text,float size,boolean strong,Color color,Color bg,float padding){var c=new PdfPCell(new Phrase(text,style(size,strong,color)));c.setPadding(padding);c.setBackgroundColor(bg);c.setBorder(Rectangle.NO_BORDER);c.setLeading(0,1.4f);return c;}
 private PdfPCell info(String label,String main,String details,Color bg){var c=plain();c.setPadding(5);c.setBackgroundColor(bg);c.addElement(paragraph(label,7.3f,false,MUTED,3));c.addElement(paragraph(main,9,true,INK,details==null?0:3));if(details!=null&&!details.isBlank())c.addElement(paragraph(details,8,false,INK,0));return c;}
 private PdfPCell number(String text,Color bg){var c=cell(text,8,false,INK,bg,5);c.setHorizontalAlignment(Element.ALIGN_RIGHT);return c;}
 private static String money(Object value){return String.format(Locale.US,"$%,.2f",new BigDecimal(value.toString()));}
 private static String text(Map<String,Object> value,String key){return Objects.toString(value.get(key),"");}
 private static String join(Map<String,Object> value,String...keys){var out=new ArrayList<String>();for(String key:keys){String text=text(value,key);if(!text.isBlank())out.add(text);}return String.join(" · ",out);}
 private static String lines(Map<String,Object> value,String...keys){return join(value,keys).replace(" · ","\n");}
 private static String spanishDate(String value){return LocalDate.parse(value).format(DateTimeFormatter.ofPattern("dd 'de' MMMM 'de' yyyy",ES));}
 private static String name(String raw){var words=raw.toLowerCase(ES).split(" ");for(int i=0;i<words.length;i++)if(!words[i].isBlank()&&(i==0||!Set.of("de","del","la","las","los","y").contains(words[i])))words[i]=words[i].substring(0,1).toUpperCase(ES)+words[i].substring(1);return String.join(" ",words);}
}
