<script setup lang="ts">
import {ref,computed} from 'vue'
import type {Quotation,QuoteLine,Draft} from '../types/repair'
import {repairApi} from '../api/repairApi'
import {quotePreview,taxRate} from '../quoteMath'
import {money} from '../../../api'
import Icon from '../../../components/Icon.vue'
const props=defineProps<{orderId:number;summary:string;quote:Quotation|null}>(),emit=defineEmits<{saved:[id:number];cancel:[];working:[busy:boolean]}>()
const snapshot=props.quote?.snapshot
const localDate=(date:Date)=>date.toLocaleDateString('en-CA',{timeZone:'America/Mexico_City'})
const today=localDate(new Date()),later=new Date();later.setDate(later.getDate()+30)
const date=ref(snapshot?.date||today),validUntil=ref(snapshot?.validUntil||localDate(later)),summary=ref(snapshot?.summary||props.summary),observations=ref(snapshot?.observations||''),percent=ref(String(Number(snapshot?.taxRate??.16)*100)),busy=ref(false),error=ref('')
let key=0
const lines=ref<(QuoteLine&{key:number})[]>((snapshot?.items||[{kind:'LABOR',description:'',quantity:'1',unitPrice:'0.00'}]).map(line=>({...line,key:++key})))
const preview=computed(()=>{try{return {...quotePreview(lines.value,percent.value),error:''}}catch(e){return {amounts:[],subtotal:0,tax:0,total:0,error:(e as Error).message}}})
function add(){lines.value.push({key:++key,kind:'PART',description:'',quantity:'1',unitPrice:'0.00'})}
async function save(){if(busy.value)return;busy.value=true;emit('working',true);error.value='';try{
 const payload:Draft={date:date.value,validUntil:validUntil.value,summary:summary.value,observations:observations.value,taxRate:taxRate(percent.value),items:lines.value.map(({kind,description,quantity,unitPrice})=>({kind,description,quantity,unitPrice})),version:props.quote?.version??0}
 let id=props.quote?.id
 if(id)await repairApi.update(props.orderId,id,payload);else id=(await repairApi.create(props.orderId,payload)).id
 emit('saved',id)
}catch(e){error.value=(e as Error).message}finally{busy.value=false;emit('working',false)}}
</script>
<template>
 <form class="quotation-editor" @submit.prevent="save">
  <p class="muted">Organiza los conceptos del servicio. El borrador seguirá siendo privado hasta su emisión.</p>
  <div class="form-grid quote-dates"><label>Fecha<input v-model="date" type="date" required :disabled="busy"></label><label>Válida hasta<input v-model="validUntil" type="date" :min="date" required :disabled="busy"></label></div>
  <label>Resumen comercial<textarea v-model="summary" required maxlength="5000" :disabled="busy" placeholder="Explica al cliente el servicio recomendado, sin notas internas."></textarea></label>
  <div class="line-heading"><div><p class="eyebrow">DESGLOSE DEL SERVICIO</p><h3>Partidas <span class="count-pill">{{lines.length}}</span></h3></div><button type="button" class="text-link" :disabled="busy||lines.length>=150" @click="add"><Icon name="plus" :size="16"/>Agregar partida</button></div>
  <article v-for="(line,index) in lines" :key="line.key" class="quote-line">
   <div class="line-top"><strong>Concepto {{index+1}}</strong><button type="button" class="text-link" :aria-label="'Quitar partida '+(index+1)" :disabled="busy||lines.length===1" @click="lines.splice(index,1)">Quitar</button></div>
   <div class="line-fields"><label>Tipo<select v-model="line.kind" :disabled="busy"><option value="PART">Refacción</option><option value="LABOR">Mano de obra</option><option value="OTHER">Otro concepto</option></select></label><label class="line-description">Descripción<textarea v-model="line.description" required maxlength="2000" :disabled="busy" rows="2" placeholder="Describe el concepto o la refacción"></textarea></label><label>Cantidad<input v-model="line.quantity" type="number" min="0.001" max="999999.999" step="0.001" required :disabled="busy"></label><label>Precio unitario<input v-model="line.unitPrice" type="number" min="0" max="99999999.99" step="0.01" required :disabled="busy"></label><div class="line-amount"><span>Importe</span><strong>{{money(preview.amounts[index]??0)}}</strong></div></div>
  </article>
  <div class="quote-bottom"><div><label>Observaciones<textarea v-model="observations" maxlength="5000" :disabled="busy" placeholder="Condiciones del servicio, disponibilidad o recomendaciones."></textarea></label><label class="tax-input">IVA (%)<input v-model="percent" type="number" min="0" max="100" step="0.01" required :disabled="busy"></label></div><aside class="quote-calculation"><div><span>Subtotal</span><strong>{{money(preview.subtotal)}}</strong></div><div><span>IVA</span><strong>{{money(preview.tax)}}</strong></div><div class="calculation-total"><span>Total MXN</span><strong>{{money(preview.total)}}</strong></div><small>El servidor valida y confirma todos los importes al guardar.</small></aside></div>
  <p v-if="error||preview.error" class="error" role="alert">{{error||preview.error}}</p>
  <div class="editor-actions"><button type="button" class="btn secondary" :disabled="busy" @click="emit('cancel')">Cancelar</button><button class="btn primary" :disabled="busy||!!preview.error">{{busy?'Guardando…':'Guardar borrador'}}</button></div>
 </form>
</template>
<style scoped>
.quotation-editor{color:#435e47}.quote-dates{margin:22px 0}.line-heading,.line-top,.editor-actions{display:flex;justify-content:space-between;gap:12px;align-items:center}.line-heading{margin:28px 0 14px}.quote-line{background:#f8faf6;border:1px solid var(--border);border-radius:12px;padding:16px;margin-bottom:14px}.line-top{margin-bottom:14px;font-size:12px;color:#74856c}.line-fields{display:grid;grid-template-columns:1.2fr 2.5fr .85fr 1.1fr 1fr;gap:12px;align-items:start}.line-fields label{margin:0;min-width:0;font-size:12px}.line-description textarea{min-height:72px;margin:0}.line-amount{display:flex;flex-direction:column;gap:13px;text-align:right;font-size:12px}.line-amount strong{font-size:15px;color:#244c38}.quote-bottom{display:grid;grid-template-columns:1.3fr 1fr;gap:24px;margin-top:24px}.tax-input{max-width:120px}.quote-calculation{background:#eff4e9;border-radius:12px;padding:22px;align-self:start}.quote-calculation>div{display:flex;justify-content:space-between;gap:16px;margin-bottom:16px}.calculation-total{border-top:1px solid #d6dfcd;padding-top:20px;font-size:20px}.quote-calculation small{font-size:11px;line-height:1.6;color:#7b8a72}.editor-actions{justify-content:flex-end;padding-top:24px;margin-top:24px;border-top:1px solid var(--border)}
@media(max-width:1000px){.line-fields{grid-template-columns:1fr 1fr}.line-description{grid-column:1/-1;grid-row:1}.line-amount{grid-column:1/-1;text-align:left;flex-direction:row;justify-content:space-between}.quote-bottom{grid-template-columns:1fr}}@media(max-width:550px){.quote-dates{grid-template-columns:1fr}.editor-actions{flex-direction:column-reverse;align-items:stretch}.line-fields{grid-template-columns:1fr 1fr}.line-fields label:first-child{grid-column:1/-1}.quote-line{padding:13px}.line-heading{align-items:start}}
</style>
