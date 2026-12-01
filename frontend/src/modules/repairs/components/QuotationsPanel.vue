<script setup lang="ts">
import {ref,onMounted} from 'vue'
import {repairApi} from '../api/repairApi'
import type {QuoteRow,Quotation} from '../types/repair'
import {money,notify} from '../../../api'
import Modal from '../../../components/Modal.vue'
import Icon from '../../../components/Icon.vue'
import QuotationEditor from './QuotationEditor.vue'
import QuotationReport from './QuotationReport.vue'
const props=defineProps<{orderId:number;summary:string;canWrite:boolean;closed:boolean}>(),emit=defineEmits<{changed:[]}>()
const rows=ref<QuoteRow[]>([]),loading=ref(true),busy=ref(false),error=ref(''),selected=ref<Quotation|null>(null),editing=ref(false),editorBusy=ref(false),draft=ref<Quotation|null>(null),confirming=ref(false)
async function load(){loading.value=true;try{rows.value=await repairApi.quotes(props.orderId)}catch(e){error.value=(e as Error).message}finally{loading.value=false}}
async function show(id:number){error.value='';try{selected.value=await repairApi.quote(props.orderId,id)}catch(e){error.value=(e as Error).message}}
function create(){draft.value=null;editing.value=true}
function edit(){draft.value=selected.value;selected.value=null;editing.value=true}
async function saved(id:number){editing.value=false;await load();await show(id);notify('Borrador guardado')}
async function issue(){if(!selected.value||busy.value)return;busy.value=true;error.value='';try{await repairApi.issue(props.orderId,selected.value.id,selected.value.version);confirming.value=false;await show(selected.value.id);await load();emit('changed');notify('Cotización emitida')}catch(e){error.value=(e as Error).message}finally{busy.value=false}}
async function download(id:number){if(busy.value)return;busy.value=true;error.value='';try{await repairApi.download(props.orderId,id)}catch(e){error.value=(e as Error).message}finally{busy.value=false}}
onMounted(load)
</script>
<template>
 <section class="panel detail-panel"><div class="panel-heading"><div><p class="eyebrow">PROPUESTA COMERCIAL</p><h2>Cotizaciones <span class="count-pill">{{rows.length}}</span></h2></div><button v-if="canWrite&&!closed&&!rows.some(q=>q.state==='DRAFT')" class="text-link" @click="create"><Icon name="plus" :size="16"/>Nueva cotización</button></div>
  <p v-if="loading" class="loading" role="status">Cargando cotizaciones…</p>
  <div v-for="q in rows" :key="q.id" class="quotation-row"><span class="stat-icon mint"><Icon name="orders"/></span><div class="grow"><strong>{{q.code}}</strong><small>{{q.state==='ISSUED'?'Emitida':'Borrador privado'}} · Vigente hasta {{q.valid_until}}</small></div><div class="quotation-actions"><strong>{{money(q.total)}}</strong><div class="button-row"><button class="text-link" @click="show(q.id)">Ver cotización</button><button v-if="q.state==='ISSUED'" class="text-link" :disabled="busy" @click="download(q.id)">PDF</button></div></div></div>
  <div v-if="!loading&&!rows.length" class="empty compact"><Icon name="orders" :size="32"/><p>Aún no hay cotizaciones disponibles.</p><small v-if="canWrite" class="muted">Completa el diagnóstico y el resumen comercial para elaborar la propuesta.</small></div>
  <p v-if="error&&!selected&&!editing" class="error panel-error" role="alert">{{error}}</p>
 </section>
 <Modal v-if="editing" :busy="editorBusy" title="Elaborar cotización" embedded-form wide scroll-content @close="editing=false"><QuotationEditor :order-id="orderId" :summary="summary" :quote="draft" @saved="saved" @cancel="editing=false" @working="editorBusy=$event"/></Modal>
 <Modal v-if="selected&&!confirming" title="Reporte de cotización" embedded-form wide scroll-content @close="selected=null"><QuotationReport :snapshot="selected.snapshot" :issued="selected.state==='ISSUED'"/><p v-if="error" class="error" role="alert">{{error}}</p><div class="report-actions"><template v-if="selected.state==='DRAFT'&&canWrite&&!closed"><button class="btn secondary" @click="edit">Editar borrador</button><button class="btn primary" @click="confirming=true">Revisar y emitir<Icon name="arrow" :size="16"/></button></template><button v-if="selected.state==='ISSUED'" class="btn primary" :disabled="busy" @click="download(selected.id)">{{busy?'Descargando…':'Descargar PDF'}}</button></div></Modal>
 <Modal v-if="confirming&&selected" title="Emitir cotización" submit-label="Emitir cotización" :busy="busy" :error="error" @close="confirming=false" @submit="issue"><p class="issue-copy">Se emitirá <strong>{{selected.code}}</strong> por <strong>{{money(selected.snapshot.total)}}</strong>, con vigencia hasta {{selected.snapshot.validUntil}}.</p><p class="issue-copy">Las partidas, importes y datos comerciales quedarán bloqueados. El cliente podrá consultar y descargar esta propuesta. La orden quedará pendiente de autorización.</p></Modal>
</template>
<style scoped>
.quotation-row{display:flex;gap:14px;align-items:center;padding:20px 22px;border-top:1px solid var(--border)}.quotation-row .grow{min-width:0}.quotation-row strong{font-size:12px;overflow-wrap:anywhere}.quotation-row small{display:block;font-size:11px;color:#8a9b7e;margin-top:7px}.quotation-actions{text-align:right;flex-shrink:0}.quotation-actions>.button-row{margin-top:10px;justify-content:flex-end}.report-actions{display:flex;gap:12px;justify-content:flex-end;padding-top:22px;margin-top:24px;border-top:1px solid var(--border)}.issue-copy{font-size:14px;line-height:1.8;margin-bottom:18px;color:#5f7457}@media(max-width:550px){.quotation-row{flex-wrap:wrap}.quotation-actions{width:100%;display:flex;justify-content:space-between;align-items:center}.quotation-actions>.button-row{margin:0}.report-actions{flex-direction:column}}
</style>
