import {api,ApiError,session} from '../../../api'
import type {Workflow,Employee,Photo,Quotation,QuoteRow,Draft} from '../types/repair'
const path=(id:number)=>`/orders/${id}`
export const repairApi={
 workflow:(id:number)=>api<Workflow>(path(id)+'/workflow'),
 employees:(id:number)=>api<Employee[]>(path(id)+'/assignment-candidates'),
 intake:(id:number,data:unknown)=>api<void>(path(id)+'/intake','PUT',data),
 responsible:(id:number,employeeId:number,version:number)=>api<void>(path(id)+'/responsible','PUT',{employeeId,version}),
 handoff:(id:number,note:string,version:number)=>api<void>(path(id)+'/handoff','POST',{note,version}),
 accept:(id:number,version:number)=>api<void>(path(id)+'/acceptance','POST',{version}),
 diagnose:(id:number,internal:string,summary:string,version:number)=>api<void>(path(id)+'/diagnosis','PUT',{internal,summary,version}),
 photos:(id:number)=>api<Photo[]>(path(id)+'/photos'),
 upload:(id:number,file:File,caption:string)=>{const data=new FormData();data.append('file',file);data.append('caption',caption);return api<{id:number}>(path(id)+'/photos','POST',data)},
 quotes:(id:number)=>api<QuoteRow[]>(path(id)+'/quotations'),
 quote:(id:number,q:number)=>api<Quotation>(path(id)+`/quotations/${q}`),
 create:(id:number,data:Draft)=>api<{id:number}>(path(id)+'/quotations','POST',data),
 update:(id:number,q:number,data:Draft)=>api<void>(path(id)+`/quotations/${q}`,'PUT',data),
 issue:(id:number,q:number,version:number)=>api<void>(path(id)+`/quotations/${q}/issue`,'POST',{version}),
 async download(id:number,q:number){
  const response=await fetch('/api'+path(id)+`/quotations/${q}/pdf`,{credentials:'same-origin',cache:'no-store'})
  if(!response.ok){if(response.status===401){session.user=null;location.hash='/login'}const error=await response.json().catch(()=>({message:'No se pudo descargar el PDF'}));throw new ApiError(error.message,{},response.status)}
  const url=URL.createObjectURL(await response.blob());const link=document.createElement('a');link.href=url;link.download=`cotizacion-${q}.pdf`;link.click();setTimeout(()=>URL.revokeObjectURL(url),1000)
 }
}
