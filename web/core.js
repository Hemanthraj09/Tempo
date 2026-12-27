export const pad = n => String(n).padStart(2,'0')
export const key = d => `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}`
export const date = k => new Date(k+'T12:00:00')
export function add(k,n) {
  const d = date(k)
  d.setDate(d.getDate()+n)
  return key(d)
}
export const monday = k => add(k,-((date(k).getDay()+6)%7))
export function shift(k,unit,n) {
  const d = date(k)
  if(unit==='week') return add(monday(k),7*n)
  if(unit==='month') return key(new Date(d.getFullYear(),d.getMonth()+n,1))
  return (d.getFullYear()+n)+'-01-01'
}
export const first = (k,unit) => shift(k,unit,0)
export const sequence = (n,fn) => Array.from({length:n},(_,i)=>fn(i))
export const duration = mins => mins<60 ? mins+'m' : Math.floor(mins/60)+'h'+(mins%60?' '+mins%60+'m':'')
export const defaultConfig = {name:'My gym',goal:4,radius:100,minutes:20,enabled:false}
export function uid() {
  if(globalThis.crypto?.randomUUID) return globalThis.crypto.randomUUID()
  const bytes=new Uint8Array(16)
  if(globalThis.crypto?.getRandomValues) globalThis.crypto.getRandomValues(bytes)
  else for(let i=0;i<16;i++) bytes[i]=Math.floor(Math.random()*256)
  bytes[6]=(bytes[6]&0x0f)|0x40
  bytes[8]=(bytes[8]&0x3f)|0x80
  const hex=[...bytes].map(b=>b.toString(16).padStart(2,'0')).join('')
  return `${hex.slice(0,8)}-${hex.slice(8,12)}-${hex.slice(12,16)}-${hex.slice(16,20)}-${hex.slice(20)}`
}
export function parseBackup(text) {
  const data=JSON.parse(text)
  if(!data || typeof data!=='object' || !Array.isArray(data.visits) || (data.config!=null && typeof data.config!=='object'))
    throw Error('Not a valid Tempo backup file')
  const validDay=s=>typeof s==='string' && /^[1-9]\d{3}-\d{2}-\d{2}$/.test(s) && key(date(s))===s
  const timeRe=/^(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d)?$/
  const seen=new Set()
  const visits=[]
  for(const v of data.visits) {
    if(!v || typeof v!=='object') continue
    if(!validDay(v.day) || !timeRe.test(String(v.time||''))) continue
    const mins=Math.round(Number(v.mins))
    if(!Number.isFinite(mins) || mins<1 || mins>1440) continue
    let id=String(v.id||'').trim()
    if(!id || seen.has(id)) id=uid()
    seen.add(id)
    visits.push({
      id,
      name:String(v.name||'My gym').trim().slice(0,55)||'My gym',
      city:String(v.city||'').trim().slice(0,50),
      country:String(v.country||'').trim().slice(0,50),
      day:String(v.day),
      time:String(v.time).slice(0,5),
      mins,
      auto:!!v.auto,
      ...(v.estimated?{estimated:true}:{})
    })
  }
  const rawCfg=data.config||{}
  const config={...defaultConfig}
  if(typeof rawCfg.profile?.name==='string'){
    const photo=rawCfg.profile.photo
    config.profile={name:rawCfg.profile.name.trim().slice(0,42),
      photo:typeof photo==='string' && photo.length<90000 && /^data:image\/jpeg;base64,[a-zA-Z0-9+/=]+$/.test(photo)?photo:''}
  }
  if(typeof rawCfg.name==='string' && rawCfg.name.trim()) config.name=rawCfg.name.trim().slice(0,55)
  if(typeof rawCfg.city==='string') config.city=rawCfg.city.trim().slice(0,50)
  if(typeof rawCfg.country==='string') config.country=rawCfg.country.trim().slice(0,50)
  if(Number.isInteger(rawCfg.goal) && rawCfg.goal>=1 && rawCfg.goal<=7) config.goal=rawCfg.goal
  if(Number.isFinite(rawCfg.lat) && rawCfg.lat>=-90 && rawCfg.lat<=90 && Number.isFinite(rawCfg.lng) && rawCfg.lng>=-180 && rawCfg.lng<=180) {
    config.lat=rawCfg.lat; config.lng=rawCfg.lng
  }
  if([50,75,100,150,200,300,500].includes(rawCfg.radius)) config.radius=rawCfg.radius
  if([10,15,20,30,45,60].includes(rawCfg.minutes)) config.minutes=rawCfg.minutes
  config.enabled=!!rawCfg.enabled && Number.isFinite(config.lat)
  if(rawCfg.adaptiveTracking===true) {
    config.adaptiveTracking=true
    config.learnAllDay=rawCfg.learnAllDay===true
  }
  if(Array.isArray(rawCfg.plans)) {
    const plans=rawCfg.plans
      .filter(p=>p && validDay(p.from) && Array.isArray(p.slots) && p.slots.length===7)
      .map(p=>({
        from:String(p.from),
        slots:p.slots.map(s=>String(s||'').trim().slice(0,48)),
        carry:!!p.carry,
        offset:Math.max(0,Math.floor(Number(p.offset)||0)),
        exercises:Array.isArray(p.exercises)?p.exercises.slice(0,7).map(list=>
          Array.isArray(list)?list.filter(r=>r && String(r.name||'').trim()).map(r=>({
            name:String(r.name).trim().slice(0,70),
            sets:String(r.sets||'').trim().slice(0,6),
            reps:String(r.reps||'').trim().slice(0,24)
          })):[]
        ):[]
      }))
      .sort((a,b)=>a.from.localeCompare(b.from))
    if(plans.length) config.plans=plans
  }
  if(rawCfg.reminders && typeof rawCfg.reminders==='object' && timeRe.test(String(rawCfg.reminders.time||'17:30'))) {
    config.reminders={on:!!rawCfg.reminders.on,adaptive:rawCfg.reminders.adaptive!==false,time:String(rawCfg.reminders.time||'17:30').slice(0,5)}
    const r=rawCfg.reminders
    for(const k of ['prompt','late','summary','changes','weekly','comeback']) if(typeof r[k]==='boolean') config.reminders[k]=r[k]
    if(typeof r.quietFrom==='string' && typeof r.quietTo==='string' && timeRe.test(r.quietFrom) && timeRe.test(r.quietTo)){
      config.reminders.quietFrom=r.quietFrom.slice(0,5)
      config.reminders.quietTo=r.quietTo.slice(0,5)
      config.reminders.quiet=r.quiet===true && r.quietFrom!==r.quietTo
    }
  }
  config.onboarded=Boolean(rawCfg.onboarded || config.plans?.length || visits.length)
  return {visits,config}
}
export function index(visits) {
  const days = new Map(), weeks = new Map()
  for(const v of visits) {
    if(!days.has(v.day)) {
      days.set(v.day,[])
      const week = monday(v.day)
      weeks.set(week,(weeks.get(week)||0)+1)
    }
    days.get(v.day).push(v)
  }
  return {days,weeks}
}
export function streak(weeks,today,goal) {
  let start=monday(today), count=0
  if((weeks.get(start)||0)<goal) start=add(start,-7)
  while((weeks.get(start)||0)>=goal) {
    count++
    start=add(start,-7)
  }
  return count
}
export function stats(visits,k,unit) {
  const start=first(k,unit), end=shift(start,unit,1)
  const rows=visits.filter(v=>v.day>=start && v.day<end)
  const days=new Set(rows.map(v=>v.day))
  const mins=rows.reduce((sum,v)=>sum+v.mins,0)
  const weekdays=Array(7).fill(0), months=Array(12).fill(0)
  for(const day of days) {
    weekdays[date(day).getDay()]++
    months[date(day).getMonth()]++
  }
  return {rows,days,mins,weekdays,months,avg:Math.round(mins/(rows.length||1))}
}
// Synthesized history is only used in the browser sandbox.
export function demo(today) {
  const visits=[]
  let seed=25
  const random=()=>((seed=seed*16807%2147483647)/2147483647)
  for(let week=56;week>=0;week--) {
    const start=add(monday(today),-7*week)
    if(week===18 || week===19) continue
    const count=week===0?3:week===9?2:week<9?4:2+Math.floor(random()*4)
    const offsets=week===0?[0,1,3]:[0,1,3,5,6,2,4].slice(0,count)
    for(const offset of offsets) {
      const day=add(start,offset)
      if(day>today) continue
      const time=(random()>.3?'18':'07')+':'+pad(Math.floor(random()*55))
      const [name,city,country]=week===4?['Forge','Mumbai','India']:week===14?['Lift Lab','London','UK']:week===27?['The Yard','Pune','India']:['Iron House Gym','Bengaluru','India']
      visits.push({day,time,mins:40+Math.floor(random()*50),name,city,country,id:day,auto:true})
    }
  }
  return {visits,config:{...defaultConfig,name:'Iron House Gym',city:'Bengaluru',country:'India',
    plans:[{from:add(monday(today),-56*7),slots:['Push','Pull','','Legs','','Full body',''],carry:false,offset:0},
      {from:monday(today),slots:['Push','Pull','Legs','Push','Pull','Legs',''],carry:true,offset:0}]}}
}
