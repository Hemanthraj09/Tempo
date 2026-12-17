import {test} from 'node:test'
import assert from 'node:assert/strict'
import {assignDays} from '../web/splits.js'
import {journey,periodChart,revise,schedule,weekRemaining} from '../web/training.js'
import {stats} from '../web/core.js'
const mon='2026-12-14',tue='2026-12-15',wed='2026-12-16',fri='2026-12-18',next='2026-12-21'
const slots=['Push','Pull','Legs','','','','']
test('weekly card counts unused training dates, excluding missed days, visits and scheduled rest',()=>{
  const thu='2026-12-17',sat='2026-12-19',sun='2026-12-20'
  const days=new Set()
  const plan=schedule([{from:thu,slots:['Push','Pull','Legs','Push','Pull','Legs','']}],days,thu)
  assert.equal(weekRemaining(thu,plan,days,0,6),'3 training days left')
  days.add(thu)
  assert.equal(weekRemaining(thu,plan,days,1,6),'2 training days left')
  assert.equal(weekRemaining(sat,plan,days,1,6),'1 training day left')
  assert.equal(weekRemaining(sun,plan,days,1,6),'No training days left')
  assert.equal(weekRemaining(thu,plan,days,1,1),'Goal reached!')
  assert.equal(weekRemaining(thu,new Map(),days,1,6),'3 days left')
  plan.set(fri,'')
  plan.set(sun,'Push')
  assert.equal(weekRemaining(sat,plan,days,1,6),'2 training days left')
})
test('split assignment follows selected days only',()=>{
  assert.deepEqual(assignDays([true,false,true,false,true,false,false],['Push','Pull','Legs']),['Push','','Pull','','Legs','',''])
})
test('missed Monday shifts Tuesday only when carry enabled',()=>{
  for(const carry of [true,false]) {
    const days=new Set([tue])
    const plans=revise([],slots,carry,mon,days)
    const actual=schedule(plans,days,wed)
    assert.equal(actual.get(tue),carry?'Push':'Pull')
    assert.equal(actual.get(wed),carry?'Pull':'Legs')
    days.add(mon)
    assert.equal(schedule(plans,days,wed).get(wed),'Legs')
  }
})
test('rest visits never consume rotation, multiple missed days survive week rollover',()=>{
  const days=new Set([mon,fri])
  const actual=schedule(revise([],slots,true,mon,days),days,next)
  assert.equal(actual.get(fri),'')
  assert.equal(actual.get(next),'Pull')
  assert.equal(actual.get('2026-12-22'),'Legs')
})
test('switching to carry immediately after a miss and changing plan preserves prior labels',()=>{
  const days=new Set([mon])
  const initial=revise([],slots,false,mon,days)
  const carry=revise(initial,slots,true,wed,days)
  assert.equal(schedule(carry,days,wed).get(wed),'Pull')
  const changed=revise(carry,['A','B','C','D','E','',''],false,fri,days)
  const updated=schedule(changed,days,fri)
  assert.equal(updated.get(wed),'Pull')
  assert.equal(updated.get(fri),'E')
})
test('same-day plan edits preserve carry-forward lookback and delayed rotation',()=>{
  const days=new Set([mon])
  // Fixed plan started Monday, missed Tuesday.
  const base=revise([],slots,false,mon,days)
  // First edit on Wednesday adds exercises while carry is still false.
  const edited=revise(base,slots,false,wed,days,[[{name:'Bench'}],[],[]])
  // Second edit on Wednesday turns carry on -> must still pick up missed Tuesday (Pull).
  const enabled=revise(edited,slots,true,wed,days,[[{name:'Bench'}],[],[]])
  assert.equal(schedule(enabled,days,wed).get(wed),'Pull')
  // Third edit on Wednesday tweaks a workout name while carry stays on -> still Pull.
  const renamed=revise(enabled,['Push','Pull','Legs + Abs','','','',''],true,wed,days,[[{name:'Bench'}],[],[]])
  assert.equal(schedule(renamed,days,wed).get(wed),'Pull')
  // Disabling then re-enabling carry on the same day after a prior carried plan keeps rotation.
  const carriedBase=revise([],slots,true,mon,days)
  const pausedCarry=revise(carriedBase,slots,false,wed,days)
  const restoredCarry=revise(pausedCarry,slots,true,wed,days)
  assert.equal(schedule(restoredCarry,days,wed).get(wed),'Pull')
})
test('midweek setup starts on the matching weekday without historic penalties',()=>{
  const actual=schedule(revise([],slots,true,wed,new Set()),new Set(),wed)
  assert.equal(actual.get(wed),'Legs')
  assert.equal(actual.get(mon),undefined)
})
test('passport, milestones and comebacks rebuild after a correction',()=>{
  const rows=[{day:mon,time:'11:00',name:'ABC',city:'Delhi',mins:580},
    {day:next,time:'07:00',name:' abc ',city:'delhi',mins:20},
    {day:'2026-12-29',time:'18:00',name:'ABC',city:'Mumbai',mins:45}]
  const j=journey(rows,'2026-12-30')
  assert.equal(j.stamps.length,2)
  assert.equal(j.stamps[1].mins,600)
  assert.deepEqual(j.returns,[{day:'2026-12-29',gap:7}])
  assert.deepEqual(j.milestones,[{day:next,hours:10}])
  assert.equal(j.next,25)
  assert.equal(journey(rows.slice(0,1),next).milestones.length,0)
})
test('weekly and monthly posters aggregate all sessions by day',()=>{
  const rows=[{day:mon,mins:24},{day:mon,mins:36},{day:wed,mins:58}]
  for(const unit of ['month','week']){
    const result=periodChart(stats(rows,mon,unit),mon,unit)
    assert.equal(result.values.length,unit==='month'?31:7)
    assert.equal(result.values[unit==='week'?0:13],60)
  }
})
