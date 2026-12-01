export interface RepairOrder {
 vehicle_type?:string;jack_present?:boolean;spare_tire_present?:boolean;customer_defects?:boolean;defects_description?:string;received_by?:string;received_at?:string;delivered_at?:string
 id:number;folio:string|null;version?:number;status:string;workshop_id:number|null;customer_id:number;vehicle_id:number
 complaint:string;odometer_km:number|null;fuel_level:string;intake_condition:string|null
 diagnosis?:string|null;commercial_summary:string|null;handoff_state?:string;current_quotation_id?:number|null
}
export interface Employee {id:number;full_name:string;diagnosis_enabled:boolean}
export interface FlowEvent {id:number;kind:string;note:string;created_at:string;actor:string;responsible:string|null}
export interface Workflow {canManage:boolean;canDiagnose:boolean;canAccept:boolean;canQuote:boolean;handoffState?:string;responsible?:{id:number;full_name:string}|null;events?:FlowEvent[];handedAt?:string|null;acceptedAt?:string|null}
export interface Photo {id:number;caption:string;created_at:string}
export type ItemKind='PART'|'LABOR'|'OTHER'
export interface QuoteLine {kind:ItemKind;description:string;quantity:string|number;unitPrice:string|number;amount?:string|number}
export interface QuoteSnapshot {
 code:string;date:string;validUntil:string;folio:string;orderId:number;workshopId:number;customerId:number;vehicleId:number
 workshop:Record<string,string|null>;customer:Record<string,string|null>;vehicle:Record<string,string|number|null>
 summary:string;observations:string;taxRate:number|string;subtotal:number|string;tax:number|string;total:number|string;items:QuoteLine[]
}
export interface Quotation {id:number;code:string;state:'DRAFT'|'ISSUED';version:number;snapshot:QuoteSnapshot}
export interface QuoteRow {id:number;code:string;state:'DRAFT'|'ISSUED';version:number;quote_date:string;valid_until:string;total:number|string}
export interface Draft {date:string;validUntil:string;summary:string;observations:string;taxRate:string;items:QuoteLine[];version:number}
