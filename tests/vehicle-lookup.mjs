import test from 'node:test'
import assert from 'node:assert/strict'
import {readFile} from 'node:fs/promises'
import {createRequire} from 'node:module'

const require=createRequire(new URL('../frontend/package.json',import.meta.url)),ts=require('typescript')
const source=await readFile(new URL('../frontend/src/modules/vehicles/api/vehicleApi.ts',import.meta.url),'utf8')
const compiled=ts.transpileModule(source,{compilerOptions:{target:ts.ScriptTarget.ES2022,module:ts.ModuleKind.ESNext}}).outputText
const fakeApi=`data:text/javascript,${encodeURIComponent('export const api = (...args) => { globalThis.vehicleLookupCalls.push(args); return Promise.resolve([]) }')}`
const moduleSource=compiled.replace("from '../../../api'",`from '${fakeApi}'`)
const {vehicleApi}=await import('data:text/javascript;base64,'+Buffer.from(moduleSource).toString('base64'))

await test('personal lookup encodes VIN or plate and keeps the existing endpoint',async()=>{
 globalThis.vehicleLookupCalls=[]
 await vehicleApi.personal('abc-123 & x')
 await vehicleApi.personal()
 assert.deepEqual(globalThis.vehicleLookupCalls,[['/self/vehicles?query=abc-123%20%26%20x'],['/self/vehicles?query=']])
})
