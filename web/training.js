import {add,date,key,monday,sequence,first,shift} from './core.js'

export const weekdayIndex=k=>(date(k).getDay()+6)%7

// Count remaining opportunities, independently of the shortfall to the goal.
export function weekRemaining(today,plan,attendance,count,goal){
  if(count>=goal) return 'Goal reached!'
  let open=0
  for(let i=0;i<7-weekdayIndex(today);i++){
    const day=add(today,i)
    if(!attendance.has(day) && plan.get(day)!=='') open++
  }
  const label=plan.has(today)?'training day':'day'
  return `${open||'No'} ${label}${open===1?'':'s'} left`
}

// A plan revision only affects dates from its effective day. Blank slots are rest.
export function revise(plans,slots,carry,from,attendance,exercises=[]) {
  const last=plans[plans.length-1]
  const same=last?.slots.every((s,i)=>s===slots[i])
  if(same && last.carry===carry && JSON.stringify(last.exercises||[])===JSON.stringify(exercises)) return plans
  const history=plans.filter(p=>p.from<from)
  const prior=history[history.length-1]
  const sameMask=prior?.slots.every((s,i)=>!!s===!!slots[i])
  const samePrior=prior?.slots.every((s,i)=>s===slots[i])
  let anchor=from
  if(carry && prior && !prior.carry && (samePrior || (last?.from===from && last.carry && sameMask))) {
    // Enabling carry immediately after a miss picks up the first missed slot.
    for(let d=add(from,-1);d>=prior.from;d=add(d,-1)) {
      if(!slots[weekdayIndex(d)]) continue
      if(attendance.has(d)) break
      anchor=d
    }
  }
  let offset=slots.slice(0,weekdayIndex(anchor)).filter(Boolean).length
  if(carry && prior?.carry && sameMask) {
    // Changing exercise details or names must not restart a delayed rotation.
    offset=prior.offset||0
    for(const d of attendance.keys()) if(d>=prior.from && d<from && slots[weekdayIndex(d)]) offset++
  }
  return [...history,{from,slots,carry,offset,exercises}]
}

export function schedule(plans,attendance,today,details) {
  const sessions=new Map()
  for(let i=0;i<plans.length;i++){
    const p=plans[i], queue=p.slots.map((s,i)=>s?i:-1).filter(i=>i>=0)
    if(!queue.length) continue
    let position=p.offset||0
    const end=plans[i+1]?.from||add(today,15)
    for(let day=p.from;day<end;day=add(day,1)) {
      const fixed=p.slots[weekdayIndex(day)]
      if(!fixed) {sessions.set(day,'');continue}
      const slot=p.carry?queue[position%queue.length]:weekdayIndex(day)
      sessions.set(day,p.slots[slot])
      const exercises=p.exercises?.[slot]
      if(exercises?.length) details?.set(day,exercises)
      // Project upcoming days assuming planned sessions will be completed.
      if(day>=today || attendance.has(day)) position++
    }
  }
  return sessions
}

const ordinal=k=>Date.parse(k+'T00:00:00Z')/86400000
export function journey(visits,today) {
  const gyms=new Map(), returns=[], milestones=[]
  let previous='', minutes=0
  const thresholds=[10,25,50,100,250,500,1000]
  for(const v of [...visits].sort((a,b)=>(a.day+a.time).localeCompare(b.day+b.time))){
    const gap=ordinal(v.day)-ordinal(previous)-1
    if(previous && gap>=7) returns.push({day:v.day,gap})
    previous=v.day
    minutes+=v.mins
    while(minutes>=thresholds[milestones.length]*60) {
      const hours=thresholds[milestones.length]
      milestones.push({day:v.day,hours})
      if(hours>=1000) thresholds.push(hours+500)
    }
    const id=[v.name,v.city,v.country].map(x=>(x||'').trim().toLowerCase().replace(/\s+/g,' ')).join('|')
    if(!gyms.has(id)) gyms.set(id,{name:v.name,city:v.city||'',country:v.country||'',first:v.day,mins:0,visits:[]})
    const place=gyms.get(id)
    place.mins+=v.mins
    place.last=v.day
    place.visits.unshift(v)
  }
  return {minutes,milestones,next:thresholds[milestones.length],returns,
    away:previous?Math.max(0,ordinal(today)-ordinal(previous)-1):0,
    stamps:[...gyms.values()].sort((a,b)=>b.last.localeCompare(a.last))}
}

export function periodChart(data,k,unit) {
  if(unit==='year') return {values:data.months,labels:[...'JFMAMJJASOND']}
  const start=first(k,unit),end=shift(start,unit,1)
  const length=ordinal(end)-ordinal(start)
  const values=sequence(length,()=>0)
  for(const row of data.rows) values[ordinal(row.day)-ordinal(start)]+=row.mins
  const labels=sequence(length,i=>unit==='week'?'MTWTFSS'[i]:i%5===0?String(i+1):'')
  return {values,labels}
}

// Use plan revisions directly. The daily workout preview only covers two weeks
// ahead, while the denominator needs the entire month or year.
export function attendanceReport(data,k,unit,today,plans=[]){
  if(unit==='week') return null
  const start=first(k,unit),end=shift(start,unit,1)
  const misses=Array(7).fill(0)
  const names=['Monday','Tuesday','Wednesday','Thursday','Friday','Saturday','Sunday']
  let possible=0,attended=0,planned=0
  // Use the first weekly pattern as the calendar baseline. Days before
  // setup can contribute to the fraction but never count as absences.
  let revision=0
  const cursor=date(start)
  for(let d=start;plans.length && d<end;d=key(cursor)){
    while(plans[revision+1]?.from<=d) revision++
    const active=plans[revision],i=(cursor.getDay()+6)%7
    cursor.setDate(cursor.getDate()+1)
    if(!active.slots[i]) continue
    possible++
    const hit=data.days.has(d)
    if(hit) attended++
    if(d>=active.from && d<today){
      planned++
      if(!hit) misses[i]++
    }
  }
  const peak=Math.max(...misses)
  const tied=peak?names.filter((_,i)=>misses[i]===peak):[]
  const label=tied.length===1?tied[0]:tied.map(s=>s.slice(0,3)).join(', ')
  const missed=peak?label+' · '+peak+(tied.length>1?' each':peak===1?' time':' times'):
    planned?'No missed workouts':'No past training days'
  return {possible,attended,extra:data.days.size-attended,planned,misses,peak,tied,missed,
    fraction:possible?attended+'/'+possible:null}
}
