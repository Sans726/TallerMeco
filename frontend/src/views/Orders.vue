<script setup lang="ts">
import {ref,computed,onMounted,watch} from 'vue'
import {useRoute,useRouter} from 'vue-router'
import {api,session,statuses,date,money,notify,type Row} from '../api'
import VehiclePicker from '../modules/vehicles/components/VehiclePicker.vue'
import LoadingRows from '../components/LoadingRows.vue'
import Icon from '../components/Icon.vue'
import Badge from '../components/Badge.vue'
import Modal from '../components/Modal.vue'

const route=useRoute(),router=useRouter()
const rows=ref<Row[]>([]),options=ref<Row[]>([]),workshops=ref<Row[]>([])
const workshopId=ref(''),customerId=ref(''),vehicleId=ref(''),query=ref(''),filter=ref('')
const show=ref(false),busy=ref(false),error=ref(''),pageError=ref(''),loading=ref(true)
const canCreate=computed(()=>['ADMIN','RECEPTIONIST'].includes(session.user?.role))
const internal=computed(()=>session.user?.role!=='CLIENT')
const form=ref({vehicleId:'' as number|'',workshopId:'' as number|'',complaint:'',odometer:'',vehicleType:'',jackPresent:false,spareTirePresent:false,customerDefects:false,defectsDescription:''})
const photos=ref<File[]>([])
function selectPhotos(event:Event){photos.value=Array.from((event.target as HTMLInputElement).files||[])}
const scopedOptions=computed(()=>options.value.filter(r=>!workshopId.value||String(r.workshop_id)===workshopId.value))
const customers=computed(()=>[...new Map(scopedOptions.value.map(r=>[r.customer_id,{id:r.customer_id,name:r.customer_name}])).values()])
const vehicles=computed(()=>[...new Map(scopedOptions.value.filter(r=>!customerId.value||String(r.customer_id)===customerId.value).map(r=>[r.vehicle_id,{id:r.vehicle_id,name:`${r.make} ${r.model} · ${r.license_plate||'Sin matrícula'}`}])).values()])
const filtered=computed(()=>rows.value.filter(r=>(!filter.value||r.status===filter.value)&&JSON.stringify(r).toLowerCase().includes(query.value.toLowerCase())))
watch(workshopId,()=>{customerId.value='';vehicleId.value=''})
watch(customerId,()=>{vehicleId.value=''})
let generation=0
async function load(initial=false){
  const request=++generation
  loading.value=true;pageError.value=''
  try{
    const params=new URLSearchParams()
    if(workshopId.value)params.set('workshopId',workshopId.value)
    if(customerId.value)params.set('customerId',customerId.value)
    if(vehicleId.value)params.set('vehicleId',vehicleId.value)
    const result=await api<Row[]>('/orders?'+params)
    if(request===generation){rows.value=result;if(initial)options.value=result}
  }catch(e){if(request===generation)pageError.value=(e as Error).message}
  finally{if(request===generation)loading.value=false}
}
function open(){show.value=true;error.value=''}
async function save(){
  if(busy.value)return
  busy.value=true;error.value=''
  try{
    if(!photos.value.length)throw new Error('Adjunta al menos una fotografía de recepción')
    const data=new FormData();data.append('order',new Blob([JSON.stringify({...form.value,vehicleId:Number(form.value.vehicleId),workshopId:Number(form.value.workshopId),odometer:form.value.odometer===''?null:Number(form.value.odometer)})],{type:'application/json'}));for(const photo of photos.value)data.append('photos',photo)
    const result=await api<{id:number}>('/orders','POST',data)
    show.value=false;notify('Orden creada');await router.push('/orders/'+result.id)
  }catch(e){error.value=(e as Error).message}
  finally{busy.value=false}
}
onMounted(async()=>{
  await load(true)
  workshopId.value=typeof route.query.workshopId==='string'?route.query.workshopId:''
  customerId.value=typeof route.query.customerId==='string'?route.query.customerId:''
  vehicleId.value=typeof route.query.vehicleId==='string'?route.query.vehicleId:''
  if(workshopId.value||customerId.value||vehicleId.value)await load()
  if(internal.value){try{workshops.value=await api<Row[]>('/workshops')}catch(e){pageError.value=(e as Error).message}}
  if(route.query.new&&canCreate.value)open()
})
</script>

<template>
  <div class="page-heading">
    <div><p class="eyebrow">DEL INGRESO A LA ENTREGA</p><h1>Órdenes de servicio</h1><p class="muted">Cada vehículo tiene una historia. Aquí puedes seguirla.</p></div>
    <button v-if="canCreate" class="btn primary" @click="open"><Icon name="plus"/>Nueva orden</button>
  </div>
  <div class="tabs">
    <button :class="{active:!filter}" @click="filter=''">Todas las órdenes <span>{{rows.length}}</span></button>
    <button :class="{active:filter==='IN_PROGRESS'}" @click="filter='IN_PROGRESS'">En reparación</button>
    <button :class="{active:filter==='READY'}" @click="filter='READY'">Listas para entrega</button>
    <button :class="{active:filter==='DELIVERED'}" @click="filter='DELIVERED'">Entregadas</button>
  </div>
  <section class="panel" :aria-busy="loading">
    <form class="order-filters" @submit.prevent="load()">
      <label v-if="internal">Taller<select v-model="workshopId"><option value="">Todos los autorizados</option><option v-for="w in workshops" :key="w.id" :value="String(w.id)">{{w.name}}</option></select></label>
      <label v-if="internal">Cliente<select v-model="customerId"><option value="">Todos los clientes</option><option v-for="c in customers" :key="c.id" :value="String(c.id)">{{c.name}}</option></select></label>
      <label>Vehículo<select v-model="vehicleId"><option value="">Todos los vehículos</option><option v-for="v in vehicles" :key="v.id" :value="String(v.id)">{{v.name}}</option></select></label>
      <button class="btn secondary" :disabled="loading"><Icon name="search" :size="16"/>Aplicar filtros</button>
    </form>
    <div class="table-toolbar">
      <div class="search"><Icon name="search"/><input v-model="query" placeholder="Buscar vehículo, cliente o folio…" aria-label="Buscar órdenes"></div>
      <select v-model="filter" aria-label="Estado"><option value="">Todos los estados</option><option v-for="(label,key) in statuses" v-show="!['DONE','PENDING'].includes(key)" :key="key" :value="key">{{label}}</option></select>
    </div>
    <p v-if="pageError" class="error panel-error" role="alert">{{pageError}} <button class="text-link" @click="load()">Reintentar</button></p>
    <LoadingRows v-if="loading"/>
    <div v-else-if="!pageError" class="table-wrap">
      <table>
        <thead><tr><th>Orden</th><th>Vehículo</th><th>Cliente</th><th>Ingreso</th><th v-if="internal">Presupuesto</th><th>Estado</th><th></th></tr></thead>
        <tbody><tr v-for="r in filtered" :key="r.id">
          <td><RouterLink class="order-number" :to="'/orders/'+r.id">{{r.folio||('Histórica #'+r.id)}}</RouterLink><small v-if="!r.workshop_id">Sin taller confirmado</small></td>
          <td><strong>{{r.make}} {{r.model}}</strong><small>{{r.license_plate||'Sin matrícula'}}</small></td><td>{{r.customer_name}}</td><td>{{date(r.received_at)}}</td>
          <td v-if="internal">{{r.estimated_amount==null?'Por definir':money(r.estimated_amount)}}</td><td><Badge :status="r.status"/></td>
          <td><RouterLink class="icon-button" :to="'/orders/'+r.id" :aria-label="'Abrir orden '+(r.folio||r.id)"><Icon name="arrow"/></RouterLink></td>
        </tr></tbody>
      </table>
      <div v-if="!filtered.length" class="empty"><Icon name="orders" :size="38"/><h3>No hay órdenes con estos filtros</h3><p>Prueba otra búsqueda o cambia los filtros.</p></div>
    </div>
    <div v-if="!loading&&!pageError" class="table-footer">{{filtered.length}} órdenes · Mostrando hasta 500 registros</div>
  </section>
  <Modal v-if="show" title="Recibir un vehículo" submit-label="Registrar orden" wide scroll-content :busy="busy" :error="error" @close="show=false" @submit="save">
    <section class="reception-section"><h3>1. Cliente y vehículo</h3><VehiclePicker v-model="form.vehicleId" v-model:workshop="form.workshopId" :disabled="busy"/><p class="field-hint">Las placas y el cliente corresponden al vehículo seleccionado.</p></section>
    <section class="reception-section"><h3>2. Inventario y condiciones de ingreso</h3><div class="form-grid"><label>Kilometraje<input v-model="form.odometer" required type="number" min="0" max="2147483647" step="1"></label><label>Tipo de vehículo<select v-model="form.vehicleType" required><option disabled value="">Selecciona un tipo</option><option>Automóvil</option><option>SUV</option><option>Camioneta</option><option>Motocicleta</option><option>Vehículo comercial</option><option>Otro</option></select></label><label>¿Cuenta con gato?<select v-model="form.jackPresent"><option :value="true">Sí</option><option :value="false">No</option></select></label><label>¿Cuenta con llanta de refacción?<select v-model="form.spareTirePresent"><option :value="true">Sí</option><option :value="false">No</option></select></label></div><label>¿El cliente reporta desperfectos?<select v-model="form.customerDefects"><option :value="true">Sí</option><option :value="false">No</option></select></label><label v-if="form.customerDefects">Desperfectos reportados<textarea v-model="form.defectsDescription" required maxlength="3000"></textarea></label></section>
    <section class="reception-section"><h3>3. Servicio solicitado</h3><label>Descripción del servicio<textarea v-model="form.complaint" required maxlength="3000" placeholder="Describe el motivo de la visita…"></textarea></label></section>
    <section class="reception-section"><h3>4. Evidencia fotográfica</h3><label>Condiciones de recepción<input type="file" accept="image/jpeg,image/png" multiple required @change="selectPhotos"></label><p class="field-hint">{{photos.length}} fotografía(s) seleccionada(s). JPG o PNG; máximo 15 MB por imagen.</p><ul v-if="photos.length"><li v-for="(photo,index) in photos" :key="index">{{photo.name}}</li></ul></section>
    <section class="reception-section"><h3>5. Control de recepción</h3><p>Recibe: <strong>{{session.user?.displayName||session.user?.email}}</strong></p><p class="field-hint">El folio y la fecha y hora de entrada se registran automáticamente. La salida queda pendiente hasta la entrega efectiva al cliente.</p></section>
  </Modal>
</template>

<style scoped>
.reception-section{padding-bottom:18px;margin-bottom:20px;border-bottom:1px solid var(--border)}.reception-section h3{color:var(--primary,#36583d);margin-bottom:18px;font-size:15px}.reception-section li{font-size:12px;margin:6px 0;overflow-wrap:anywhere}
.order-filters{display:flex;flex-wrap:wrap;align-items:end;gap:16px;padding:20px 22px;border-bottom:1px solid var(--border);background:#fbfcfa}
.order-filters label{flex:1;min-width:170px;margin:0}
.order-filters select{width:100%;max-width:100%}
.order-filters .btn{flex-shrink:0}
@media(max-width:700px){.order-filters{padding:16px}.order-filters label{min-width:100%}.order-filters .btn{width:100%}}
</style>
