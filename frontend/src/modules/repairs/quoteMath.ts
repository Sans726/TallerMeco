import type {QuoteLine} from './types/repair'
function scaled(raw:string|number,places:number):bigint{
 const value=String(raw)
 if(!new RegExp(`^\\d{1,10}(?:\\.\\d{1,${places}})?$`).test(value))throw new Error('Revisa cantidades, precios e IVA')
 const [integer,fraction='']=value.split('.')
 return BigInt(integer!)*10n**BigInt(places)+BigInt(fraction.padEnd(places,'0'))
}
export function taxRate(percent:string):string{
 const value=scaled(percent,2);if(value>10000n)throw new Error('El IVA debe estar entre 0 y 100%')
 return `${value/10000n}.${(value%10000n).toString().padStart(4,'0')}`
}
export function quotePreview(items:QuoteLine[],percent:string){
 let subtotal=0n
 const amounts=items.map(line=>{const quantity=scaled(line.quantity,3);if(quantity<=0n)throw new Error('La cantidad debe ser mayor a cero');const cents=(quantity*scaled(line.unitPrice,2)+500n)/1000n;subtotal+=cents;return Number(cents)/100})
 const tax=(subtotal*scaled(percent,2)+5000n)/10000n
 taxRate(percent)
 return {amounts,subtotal:Number(subtotal)/100,tax:Number(tax)/100,total:Number(subtotal+tax)/100}
}
