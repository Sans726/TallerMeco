<script setup lang="ts">
import {ref,onMounted,onUnmounted} from 'vue'
import {repairApi} from '../api/repairApi'
import type {Photo} from '../types/repair'
import {date,notify} from '../../../api'
import Modal from '../../../components/Modal.vue'
import Icon from '../../../components/Icon.vue'
const props=defineProps<{orderId:number;canUpload:boolean}>()
const rows=ref<Photo[]>([]),loading=ref(true),busy=ref(false),error=ref(''),file=ref<File|null>(null),preview=ref(''),caption=ref(''),selected=ref<Photo|null>(null),input=ref<HTMLInputElement>()
const source=(photo:Photo)=>`/api/orders/${props.orderId}/photos/${photo.id}`
async function load(){loading.value=true;try{rows.value=await repairApi.photos(props.orderId)}catch(e){error.value=(e as Error).message}finally{loading.value=false}}
function choose(event:Event){error.value='';const value=(event.target as HTMLInputElement).files?.[0];if(preview.value)URL.revokeObjectURL(preview.value);preview.value='';file.value=null;if(!value)return;if(!['image/png','image/jpeg'].includes(value.type)||value.size>15*1024*1024){error.value='Selecciona una fotografía JPG o PNG de hasta 15 MB';return}file.value=value;preview.value=URL.createObjectURL(value)}
async function upload(){if(!file.value||busy.value)return;busy.value=true;error.value='';try{await repairApi.upload(props.orderId,file.value,caption.value);file.value=null;URL.revokeObjectURL(preview.value);preview.value='';caption.value='';if(input.value)input.value.value='';await load();notify('Evidencia guardada')}catch(e){error.value=(e as Error).message}finally{busy.value=false}}
onMounted(load);onUnmounted(()=>{if(preview.value)URL.revokeObjectURL(preview.value)})
</script>
<template>
 <section class="panel detail-panel">
  <div class="panel-heading"><div><p class="eyebrow">RECEPCIÓN DOCUMENTADA</p><h2>Evidencia fotográfica <span class="count-pill">{{rows.length}}</span></h2></div><Icon name="car"/></div>
  <div class="photo-content">
   <p v-if="loading" class="muted" role="status">Cargando fotografías…</p>
   <div v-else-if="rows.length" class="photo-grid"><button v-for="photo in rows" :key="photo.id" type="button" class="photo-card" @click="selected=photo"><img :src="source(photo)" :alt="photo.caption||'Evidencia del vehículo'" loading="lazy"><span>{{photo.caption||'Fotografía del vehículo'}}</span><small>{{date(photo.created_at)}}</small></button></div>
   <div v-else class="empty compact"><Icon name="car" :size="32"/><p>Las fotografías de recepción aparecerán aquí.</p></div>
   <form v-if="canUpload" class="photo-upload" @submit.prevent="upload"><label class="file-field">Agregar fotografía<input ref="input" type="file" accept="image/jpeg,image/png" :disabled="busy" @change="choose"><small class="field-hint">JPG o PNG · Hasta 15 MB</small></label><template v-if="file"><img class="photo-preview" :src="preview" alt="Vista previa antes de guardar"><label>Descripción<input v-model="caption" maxlength="300" placeholder="Ej. Fascia delantera al recibir el vehículo" :disabled="busy"></label><button class="btn secondary" :disabled="busy">{{busy?'Guardando…':'Guardar fotografía'}}</button></template></form>
   <p v-if="error" class="error" role="alert">{{error}}</p>
  </div>
 </section>
 <Modal v-if="selected" title="Evidencia del vehículo" embedded-form wide scroll-content @close="selected=null"><img class="photo-full" :src="source(selected)" :alt="selected.caption||'Evidencia del vehículo'"><p>{{selected.caption}}</p><small class="muted">{{date(selected.created_at)}}</small></Modal>
</template>
<style scoped>
.photo-content{padding:0 22px 22px}.photo-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(140px,1fr));gap:14px}.photo-card{text-align:left;background:#f8faf6;border:1px solid var(--border);border-radius:10px;padding:0;overflow:hidden;color:var(--text)}.photo-card img{width:100%;height:135px;object-fit:cover}.photo-card span,.photo-card small{display:block;margin:9px 10px;overflow-wrap:anywhere}.photo-card small{color:#83927c}.photo-upload{padding-top:20px;margin-top:16px;border-top:1px solid var(--border)}.photo-upload input[type=file]{padding:10px;background:#f7f9f4}.photo-preview{max-height:190px;max-width:100%;border-radius:8px;margin:12px 0}.photo-full{width:100%;max-height:65vh;object-fit:contain}.file-field small{display:block;margin-top:8px}
</style>
