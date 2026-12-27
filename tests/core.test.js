import {test} from 'node:test'
import assert from 'node:assert/strict'
import {index,add,stats,streak,shift,monday,demo,duration,uid,parseBackup} from '../web/core.js'
const visit=(day,mins=45)=>({day,mins})

test('multiple sessions count once toward attendance but all minutes count',()=>{
  const rows=[visit('2026-01-03'),visit('2026-01-03',25),visit('2026-01-04',20)]
  const data=stats(rows,'2026-01-04','week')
  assert.equal(data.days.size,2)
  assert.equal(data.avg,30)
  assert.equal(duration(data.mins),'1h 30m')
  assert.equal(index(rows).weeks.get('2025-12-29'),2)
})
test('weeks start on Monday across year boundaries',()=>{
  assert.equal(monday('2027-01-03'),'2026-12-28')
  assert.equal(monday('2027-01-04'),'2027-01-04')
  assert.equal(shift('2024-01-31','month',1),'2024-02-01')
  assert.equal(add('2024-02-28',1),'2024-02-29')
})
test('incomplete current week preserves streak, completed missed week breaks it',()=>{
  const {weeks}=index(['2026-11-30','2026-12-01','2026-12-07','2026-12-10','2026-12-14'].map(d=>visit(d)))
  assert.equal(streak(weeks,'2026-12-15',2),2)
  assert.equal(streak(weeks,'2026-12-21',2),0)
  assert.equal(streak(weeks,'2026-12-15',1),3)
})
test('yearly breakdown excludes adjacent years and counts leap days',()=>{
  const rows=['2023-12-31','2024-01-01','2024-02-29','2024-02-29','2024-12-31','2025-01-01'].map(d=>visit(d))
  const data=stats(rows,'2024-11-15','year')
  assert.equal(data.days.size,3)
  assert.equal(data.rows.length,4)
  assert.equal(data.months[1],1)
  assert.equal(data.weekdays.reduce((a,b)=>a+b),3)
})
test('empty and sample history',()=>{
  assert.equal(stats([],'2026-01-01','month').avg,0)
  const {visits}=demo('2026-12-17')
  assert.ok(visits.every(v=>v.day<='2026-12-17'))
  assert.equal(streak(index(visits).weeks,'2026-12-17',4),8)
})
test('bad dates and out-of-range times cannot break Android reminders or widgets on restore',()=>{
  const data=parseBackup(JSON.stringify({
    visits:[['2026-02-29','07:00'],['2024-02-29','23:59:59'],['2026-05-01','25:00'],['2026-05-01','12:60']]
      .map(([day,time])=>({day,time,mins:42})),
    config:{plans:[{from:'2026-04-31',slots:Array(7).fill('Push')}],reminders:{on:true,time:'24:30'}}
  }))
  assert.deepEqual(data.visits.map(v=>v.day),['2024-02-29'])
  assert.equal(data.config.plans,undefined)
  assert.equal(data.config.reminders,undefined)
})
test('smart tracking and reminder options restore without transient overrides',()=>{
  const reminders={on:true,time:'16:00',adaptive:true,late:true,weekly:false,comeback:false,summary:true,changes:true,quiet:true,quietFrom:'22:10',quietTo:'07:00'}
  const {config}=parseBackup(JSON.stringify({visits:[],config:{adaptiveTracking:true,learnAllDay:false,trackNow:true,reminders}}))
  assert.equal(config.adaptiveTracking,true)
  assert.equal(config.learnAllDay,false)
  assert.equal(config.trackNow,undefined)
  assert.deepEqual(config.reminders,reminders)
})
test('uid and backup parsing validate and sanitize payloads',()=>{
  const a=uid(), b=uid()
  assert.notEqual(a,b)
  assert.match(a,/^[0-9a-f-]{36}$/)
  const parsed=parseBackup(JSON.stringify({
    config:{name:'  Iron Lab  ',goal:5,radius:150,minutes:30,lat:12.9,lng:77.6,enabled:true,
      plans:[{from:'2026-12-01',slots:['Push','Pull','Legs','','','',''],carry:true,offset:1,exercises:[[{name:'Bench',sets:'3',reps:'8'}]]}]},
    visits:[
      {id:'v1',name:'Iron Lab',day:'2026-12-10',time:'18:30',mins:55,auto:false},
      {id:'v1',name:'Iron Lab',day:'2026-12-11',time:'07:15',mins:45},
      {id:'bad',day:'invalid',time:'08:00',mins:40},
      {id:'zero',day:'2026-12-12',time:'08:00',mins:0}
    ]
  }))
  assert.equal(parsed.visits.length,2)
  assert.notEqual(parsed.visits[0].id,parsed.visits[1].id)
  assert.equal(parsed.config.name,'Iron Lab')
  assert.equal(parsed.config.goal,5)
  assert.equal(parsed.config.plans[0].exercises[0][0].name,'Bench')
  assert.throws(()=>parseBackup('{"visits":"nope"}'))
  assert.throws(()=>parseBackup('not json'))
})
