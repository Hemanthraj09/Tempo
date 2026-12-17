import test from 'node:test'
import assert from 'node:assert/strict'
import {stats} from '../web/core.js'
import {revise,schedule,attendanceReport} from '../web/training.js'
import {library,defaultSplit,splitSlots,splitSearch} from '../web/splits.js'

test('all presets produce complete rotations without reassigning rest days',()=>{
  assert.equal(library.length,24)
  for(let n=1;n<=7;n++){
    assert(defaultSplit(n).counts.includes(n))
    for(const t of library){
      const selected=Array.from({length:7},(_,i)=>i>=7-n)
      if(!t.counts.includes(n)){
        assert.throws(()=>splitSlots(t,selected))
        continue
      }
      const result=splitSlots(t,selected)
      assert.equal(result.length,7)
      if(t.id!=='custom') assert.deepEqual(result.map(Boolean),selected)
      assert.equal(n%t.cycle.length,0)
    }
  }
})
test('muscle search finds the two-muscle rotation for selected days',()=>{
  const match=splitSearch('chest triceps',3).find(t=>t.id==='pairs')
  assert.deepEqual(splitSlots(match,[true,false,true,false,true,false,false]),
    ['Chest + Triceps','','Back + Biceps','','Legs + Shoulders','',''])
})
test('exercise details follow missed sessions, even across edits and duplicate names',()=>{
  const days=new Set(['2026-12-15'])
  const slots=['Full body','Full body','Full body','','','','']
  const moves=[[{name:'Rows'}],[{name:'Squats'}],[{name:'Push-ups'}]]
  const v1=revise([],slots,true,'2026-12-14',days,moves)
  const v2=revise(v1,slots,true,'2026-12-16',days,[moves[0],[{name:'Leg press'}],moves[2]])
  const details=new Map()
  schedule(v2,days,'2026-12-16',details)
  assert.equal(details.get('2026-12-15')[0].name,'Rows')
  assert.equal(details.get('2026-12-16')[0].name,'Leg press')
})
function report(k,unit,dates=[],plans=[],today='2035-01-01'){
  const data=stats(dates.map(day=>({day,mins:60})),k,unit)
  return attendanceReport(data,k,unit,today,plans)
}
function pattern(from,mask){
  return {from,slots:[...mask].map(active=>active==='1'?'Gym':'')}
}
test('a Monday to Friday plan counts the full calendar month and year',()=>{
  const plans=[pattern('2026-12-17','1111100')]
  const dates=['2026-12-16','2026-12-17','2026-12-17','2026-12-19','2026-12-20']
  const r=report('2026-12-20','month',dates,plans,'2026-12-21')
  assert.equal(r.fraction,'2/23')
  assert.equal(r.extra,2)
  assert.equal(r.planned,2)
  assert.equal(r.missed,'Friday · 1 time')
  assert.equal(report('2026-12-17','year',dates,plans,'2026-12-21').fraction,'2/261')
})
test('nonstandard rest days exclude weekdays and allow Sundays',()=>{
  const r=report('2026-12-01','month',['2026-12-06','2026-12-07','2026-12-08'],
    [pattern('2026-01-01','0011111')],'2026-12-09')
  assert.equal(r.fraction,'1/22')
  assert.equal(r.extra,2)
  assert.deepEqual(r.tied,['Wednesday','Thursday','Friday','Saturday'])
})
test('Sunday rest schedules still handle 53 Sundays and leap years',()=>{
  for(const [year,total] of [[2026,313],[2023,312],[2024,314],[2012,313]]){
    assert.equal(report(year+'-02-01','year',[],[pattern(year+'-01-01','1111110')]).possible,total)
  }
  assert.equal(report('2024-02-01','month',[],[pattern('2024-01-01','1111100')]).possible,21)
})
test('plan switches, removal and restart keep the correct historical weekdays',()=>{
  const plans=[pattern('2026-01-01','1111100'),pattern('2026-12-14','0000011'),
    pattern('2026-12-21','0000000'),pattern('2026-12-28','1010100')]
  const dates=['2026-12-01','2026-12-14','2026-12-19','2026-12-21','2026-12-30']
  const r=report('2026-12-01','month',dates,plans)
  assert.equal(r.fraction,'3/13')
  assert.equal(r.extra,2)
  assert.equal(r.misses[6],1)
  assert.equal(report('2026-12-01','year',dates,plans).possible,251)
})
test('no plan means no fraction and no invented missed days',()=>{
  for(const plans of [[],[pattern('2026-01-01','0000000')]]){
    const r=report('2026-12-01','year',['2026-12-01'],plans)
    assert.equal(r.fraction,null)
    assert.equal(r.planned,0)
    assert.equal(r.extra,1)
    assert.equal(r.peak,0)
  }
})
test('today and future training days count toward the target but cannot be missed',()=>{
  const plans=[pattern('2026-12-01','1111111')]
  const r=report('2026-12-17','month',['2026-12-01'],plans,'2026-12-03')
  assert.equal(r.planned,2)
  assert.equal(r.fraction,'1/31')
  assert.deepEqual(r.tied,['Wednesday'])
  assert.equal(report('2026-12-01','month',['2026-12-01'],plans,'2026-12-02').missed,'No missed workouts')
})
