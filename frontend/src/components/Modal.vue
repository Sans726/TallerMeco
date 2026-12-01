<script setup lang="ts">
import {onMounted,onUnmounted,ref,useId} from 'vue';import Icon from './Icon.vue'
defineProps<{title:string;busy?:boolean;error?:string;embeddedForm?:boolean;wide?:boolean;submitLabel?:string;scrollContent?:boolean}>();const emit=defineEmits(['close','submit']);const dialog=ref<HTMLDialogElement>();const titleId=useId();let previous:Element|null=null
onMounted(()=>{previous=document.activeElement;dialog.value?.showModal()});onUnmounted(()=>{if(previous instanceof HTMLElement)previous.focus()})
</script>
<template><dialog ref="dialog" class="modal" :class="{'modal-wide':wide,'content-scroll':scrollContent}" :aria-labelledby="titleId" :aria-busy="busy" @cancel.prevent="!busy&&emit('close')"><component :is="embeddedForm?'div':'form'" @submit.prevent="!embeddedForm&&emit('submit')"><header><div><p class="eyebrow">TALLERMECO</p><h2 :id="titleId">{{title}}</h2></div><button type="button" class="icon-button" aria-label="Cerrar" :disabled="busy" @click="emit('close')"><Icon name="close"/></button></header><div class="modal-body"><slot/><p v-if="error" class="error" role="alert">{{error}}</p></div><footer v-if="!embeddedForm"><button type="button" class="btn secondary" :disabled="busy" @click="emit('close')">Cancelar</button><button class="btn primary" :disabled="busy"><span v-if="busy" class="loader small-loader" aria-hidden="true"></span>{{busy?'Guardando…':submitLabel||'Guardar cambios'}}</button></footer></component></dialog></template>

<style scoped>
.modal.content-scroll{overflow:hidden;max-height:calc(100dvh - 32px)}
.modal.content-scroll>div,.modal.content-scroll>form{display:flex;flex-direction:column;max-height:calc(100dvh - 34px)}
.modal.content-scroll :deep(.modal-body){min-height:0;max-height:none;overflow:auto;flex:1}
.modal.content-scroll :deep(header),.modal.content-scroll :deep(footer){flex-shrink:0}
</style>
