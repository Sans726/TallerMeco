<script setup lang="ts">
import {ref,onMounted,onUnmounted,watch} from 'vue'
import {session} from '../../../api'
import Modal from '../../../components/Modal.vue'
import VehicleForm from '../components/VehicleForm.vue'
import {vehicleFacade} from '../facade/vehicleFacade'
import type {PersonalVehicle} from '../types/vehicle'
import {displayText} from '../../shared/presentation'

const rows=ref<PersonalVehicle[]>([]),workshops=ref<{id:number;name:string}[]>([]),workshop=ref<number|''>(''),query=ref(''),show=ref(false),busy=ref(false),loading=ref(false),error=ref(''),workshopError=ref('')
let generation=0,timer:ReturnType<typeof setTimeout>|undefined

async function load(){
 const request=++generation
 loading.value=true;error.value=''
 try{const data=await vehicleFacade.personal(query.value);if(request===generation)rows.value=data}
 catch(e){if(request===generation){rows.value=[];error.value=(e as Error).message}}
 finally{if(request===generation)loading.value=false}
}
async function loadWorkshops(){
 if(session.user?.role!=='CLIENT')return
 try{workshopError.value='';workshops.value=await vehicleFacade.personalWorkshops();if(!workshops.value.some(w=>w.id===workshop.value))workshop.value=workshops.value[0]?.id??''}
 catch(e){workshops.value=[];workshop.value='';workshopError.value=(e as Error).message}
}
async function saved(){show.value=false;await Promise.all([load(),loadWorkshops()])}
watch(query,()=>{generation++;loading.value=true;clearTimeout(timer);timer=setTimeout(()=>void load(),300)})
onMounted(()=>{void load();void loadWorkshops()})
onUnmounted(()=>{generation++;clearTimeout(timer)})
</script>

<template>
 <section class="page">
  <div class="page-heading"><h1>{{session.user?.role==='CLIENT'?'Mis vehículos':'Vehículos asignados'}}</h1><button v-if="session.user?.role==='CLIENT'" class="btn primary" :disabled="!workshop" @click="show=true">Registrar mi vehículo</button></div>
  <p v-if="error" class="error" role="alert">{{error}} <button class="text-link" @click="load">Reintentar</button></p>
  <p v-if="workshopError" class="error" role="alert">No se pudieron consultar los talleres: {{workshopError}} <button class="text-link" @click="loadWorkshops">Reintentar</button></p>
  <div v-if="session.user?.role==='CLIENT' && !workshopError" class="field-hint">
   <p v-if="workshops.length">Talleres vinculados a tu cuenta: <span v-for="(w,index) in workshops" :key="w.id">{{index?', ':''}}{{displayText(w.name)}}</span>.</p>
   <p v-else>Recepción debe asociar tu ficha a un taller para registrar vehículos.</p>
  </div>
  <section class="panel">
   <div class="table-toolbar"><label>Buscar por VIN o placa<input v-model="query" maxlength="160" placeholder="VIN o placa"></label></div>
   <p v-if="loading" role="status">Buscando vehículos…</p>
   <div v-else-if="!error" class="table-wrap">
    <table><thead><tr><th>Vehículo</th><th>Placa</th><th>VIN</th><th>Propietario</th><th>Estatus</th></tr></thead><tbody>
     <tr v-for="v in rows" :key="v.id"><td>{{displayText(v.make)}} {{displayText(v.model)}}<small>{{v.model_year||'Año no registrado'}} · {{displayText(v.color)||'Color no registrado'}}</small></td><td>{{v.license_plate||'No registrada'}}</td><td>{{v.vin||'No registrado'}}</td><td>{{displayText(v.customer_name)}}</td><td>{{v.status_code}}</td></tr>
    </tbody></table>
    <p v-if="!rows.length" class="empty">Sin vehículos para esta consulta.</p>
   </div>
  </section>
  <Modal v-if="show" title="Registrar mi vehículo" :busy="busy" embedded-form @close="show=false"><label>Taller<select v-model="workshop" :disabled="busy"><option v-for="w in workshops" :key="w.id" :value="w.id">{{displayText(w.name)}}</option></select></label><VehicleForm :key="Number(workshop)" personal :workshop-id="Number(workshop)" @saved="saved" @busy="busy=$event" @cancel="show=false"/></Modal>
 </section>
</template>
