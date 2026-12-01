package mx.tallermeco.workshop;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class QuotationMathTest {
 private QuotationMath.Item item(String quantity,String price){return new QuotationMath.Item("PART","Refacción",new BigDecimal(quantity),new BigDecimal(price));}
 @Test void roundsEachLineThenVatWithDecimalArithmetic(){
  var total=QuotationMath.calculate(List.of(item("1.5","100.10"),item("0.333","0.05"),item("1","250.00")),new BigDecimal("0.1600"));
  assertEquals(new BigDecimal("150.15"),total.items().get(0).amount());assertEquals(new BigDecimal("0.02"),total.items().get(1).amount());
  assertEquals(new BigDecimal("400.17"),total.subtotal());assertEquals(new BigDecimal("64.03"),total.tax());assertEquals(new BigDecimal("464.20"),total.total());
 }
 @Test void rejectsNegativeExcessPrecisionOverflowAndUnboundedInputs(){
  for(var line:List.of(item("0","10"),item("-1","10"),item("1","-1"),item("1.0001","10"),item("1","1.001"),item("999999.999","99999999.99")))assertThrows(RuntimeException.class,()->QuotationMath.calculate(List.of(line),new BigDecimal("0.16")));
  assertThrows(RuntimeException.class,()->QuotationMath.calculate(List.of(item("1","1")),new BigDecimal("1.01")));
  assertThrows(RuntimeException.class,()->QuotationMath.calculate(Collections.nCopies(151,item("1","1")),new BigDecimal("0")));
 }
}
