import test from 'node:test'
import assert from 'node:assert/strict'
import {readFile} from 'node:fs/promises'
import {createRequire} from 'node:module'
const require=createRequire(new URL('../frontend/package.json',import.meta.url)),ts=require('typescript')
const source=await readFile(new URL('../frontend/src/modules/repairs/quoteMath.ts',import.meta.url),'utf8')
const compiled=ts.transpileModule(source,{compilerOptions:{target:ts.ScriptTarget.ES2022,module:ts.ModuleKind.ESNext}}).outputText
const {quotePreview,taxRate}=await import('data:text/javascript;base64,'+Buffer.from(compiled).toString('base64'))
test('commercial preview rounds quantities and VAT with exact decimal cents',()=>{
 const items=[{quantity:'1.5',unitPrice:'100.10'},{quantity:'0.333',unitPrice:'0.05'},{quantity:'1',unitPrice:'250.00'}]
 assert.deepEqual(quotePreview(items,'16'),{amounts:[150.15,.02,250],subtotal:400.17,tax:64.03,total:464.20})
 assert.equal(taxRate('16'),'0.1600');assert.equal(taxRate('8.25'),'0.0825')
})
test('preview rejects malformed, negative and excessive tax inputs',()=>{
 for(const percent of ['-1','101','16.001','1e2'])assert.throws(()=>taxRate(percent))
 for(const quantity of ['0','-1','1.0001','1e3'])assert.throws(()=>quotePreview([{quantity,unitPrice:'1'}],'16'))
})
