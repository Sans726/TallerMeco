package mx.tallermeco.workshop;

import jakarta.validation.constraints.*;
import mx.tallermeco.shared.Store;
import java.math.*;
import java.util.*;

public final class QuotationMath {
 private QuotationMath(){}
 public record Item(@NotBlank String kind,@NotBlank @Size(max=2000) String description,
  @NotNull @DecimalMin("0.001") @DecimalMax("999999.999") @Digits(integer=6,fraction=3) BigDecimal quantity,
  @NotNull @DecimalMin("0") @DecimalMax("99999999.99") @Digits(integer=8,fraction=2) BigDecimal unitPrice){}
 public record Line(String kind,String description,BigDecimal quantity,BigDecimal unitPrice,BigDecimal amount){}
 public record Totals(List<Line> items,BigDecimal subtotal,BigDecimal tax,BigDecimal total){}
 public static Totals calculate(List<Item> items,BigDecimal rate){
  Store.require(items!=null&&!items.isEmpty()&&items.size()<=150,"Agrega entre 1 y 150 partidas");
  Store.require(rate!=null&&rate.signum()>=0&&rate.compareTo(BigDecimal.ONE)<=0&&rate.scale()<=4,"IVA inválido");
  var lines=new ArrayList<Line>();BigDecimal subtotal=new BigDecimal("0.00");
  for(var item:items){
   Store.require(item!=null&&Set.of("PART","LABOR","OTHER").contains(item.kind()),"Tipo de partida inválido");
   Store.require(item.description()!=null&&!item.description().isBlank()&&item.description().length()<=2000,"Descripción inválida");
   Store.require(item.quantity()!=null&&item.quantity().signum()>0&&item.quantity().scale()<=3&&item.quantity().compareTo(new BigDecimal("999999.999"))<=0,"Cantidad inválida");
   Store.require(item.unitPrice()!=null&&item.unitPrice().signum()>=0&&item.unitPrice().scale()<=2&&item.unitPrice().compareTo(new BigDecimal("99999999.99"))<=0,"Precio inválido");
   var amount=item.quantity().multiply(item.unitPrice()).setScale(2,RoundingMode.HALF_UP);subtotal=subtotal.add(amount);
   lines.add(new Line(item.kind(),item.description().trim(),item.quantity(),item.unitPrice().setScale(2),amount));
  }
  var tax=subtotal.multiply(rate).setScale(2,RoundingMode.HALF_UP);var total=subtotal.add(tax);
  Store.require(total.compareTo(new BigDecimal("9999999999.99"))<=0,"La cotización excede el importe máximo");
  return new Totals(List.copyOf(lines),subtotal,tax,total);
 }
}
