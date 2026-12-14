import test from 'node:test'
import assert from 'node:assert/strict'
import { units, percent, decimal } from '../src/components/ui/money.ts'
import { csvCell } from '../src/components/ui/csv.ts'

test('financial display aggregation retains four decimals beyond Number precision',()=>{
 assert.equal(units('999999999999999.9999'),9999999999999999999n)
 assert.equal(units('0.1')+units('0.2'),units('0.3'))
 assert.equal(units('-118.00'),-1180000n)
 assert.equal(decimal(units('18.0001')),'18.0001')
 assert.equal(decimal(units('118.00')),'118.00')
 assert.equal(decimal(units('-0.0001')),'-0.0001')
})
test('invalid or excessive precision never silently rounds money',()=>{
 for(const value of ['NaN','1e3','1,000.00','1.00001','','--1','Infinity'])assert.throws(()=>units(value))
})
test('chart coordinates handle empty reports and large exact totals',()=>{
 assert.equal(percent(0n,0n),0)
 assert.equal(percent(units('118'),units('472')),25)
 assert.equal(percent(9999999999999999999n,9999999999999999999n),100)
})
test('CSV escaping preserves quotes and neutralizes spreadsheet formulas',()=>{
 assert.equal(csvCell('Merchant "A"'),'"Merchant ""A"""')
 assert.equal(csvCell('118.0001'),'"118.0001"')
 for(const value of ['=SUM(A1:A2)','+cmd','-118.00','@SUM(1)','  =1','\t=1','\n@1'])assert.ok(csvCell(value).startsWith('"\''))
 assert.equal(csvCell('ordinary, text'),'"ordinary, text"')
})
