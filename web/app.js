import {pad,key,date,add,monday,shift,first,sequence,duration,defaultConfig,uid,parseBackup,index,streak,stats,demo} from './core.js'
import {motion,handoff,launchLogo} from './motion.js'
import {welcome} from './welcome.js'
import {accountUI} from './accounts.js'
import {features} from './features.js'
import {schedule,journey,periodChart,attendanceReport,weekRemaining} from './training.js'
import {postcard} from './postcard.js'
import {logo,icon,rings} from './icons.js'

const $=s=>document.querySelector(s)
const native=window.TempoNative
const sheet=$('#sheet')
const gestures=motion(native)
const esc=s=>String(s).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;')
const fmt=(k,opts)=>date(k).toLocaleDateString('en-US',opts)
const short=k=>fmt(k,{month:'short',day:'numeric'})
const days=['Mon','Tue','Wed','Thu','Fri','Sat','Sun']
const months='Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec'.split(' ')
const plural=(n,s)=>n+' '+s+(n===1?'':'s')
let accounts,today=key(new Date()), page='home', cursor=today, unit='month', calendar=today,homeMonth=today
// Keep one detached frame per tab. Only the visible frame is in the document.
const tabFrames=new Map(),scrollPositions=new Map()
let sandbox=!native && localStorage.getItem('mode')==='demo'
let extras,plan,journeyData
let state,visits,cfg,byDay,byWeek,story=0,map,toastTimer,pendingBackup
let previousSnapshot,previousMode,midnightTimer
const recapCache=new Map()
function recapData(k,period) {
  const id=period+first(k,period)
  if(!recapCache.has(id)){
    const data=stats(visits,k,period)
    const report=attendanceReport(data,k,period,today,cfg.plans)
    if(recapCache.size>=6) recapCache.delete(recapCache.keys().next().value)
    recapCache.set(id,{data,report})
  }
  return recapCache.get(id)
}
const storage=()=>sandbox?'tempo-preview':'tempo-personal'
const btn=(action,label,cls='',title='')=>`<button type="button" class="${cls}" data-do="${esc(action)}" ${title?'aria-label="'+esc(title)+'"':''}>${label}</button>`
const round=(a,i,title)=>btn(a,icon(i),'round',title)
function hasGymPin(config){
  return Number.isFinite(config.lat) && Math.abs(config.lat)<=90 &&
    Number.isFinite(config.lng) && Math.abs(config.lng)<=180
}
function refresh() {
  const now=key(new Date())
  const raw=native?native.snapshot():localStorage.getItem(storage())
  if(now===today && previousMode===sandbox && previousSnapshot===raw) return
  previousSnapshot=raw
  previousMode=sandbox
  recapCache.clear()
  tabFrames.clear()
  if(today!==now) {
    if(homeMonth===today) homeMonth=now
    if(calendar===today) calendar=now
    if(cursor===today) cursor=now
    today=now
  }
  state=raw?JSON.parse(raw):(sandbox?demo(today):{visits:[],config:{}})
  cfg={...defaultConfig,...state.config}
  // Older local configs can contain numeric strings. Never turn a blank field into zero.
  for(const key of ['lat','lng']){
    if(typeof cfg[key]==='string' && cfg[key].trim()) cfg[key]=Number(cfg[key])
  }
  if(native){
    if(!hasGymPin(cfg)) state.status='setup'
    else if(!cfg.enabled) state.status='paused'
    else if(!state.status || state.status==='setup') state.status='pending'
  }
  accounts=state.account?accountUI({a:state.account,cfg,btn,logo,modal,save:profile=>save({...cfg,profile}),close,toast,esc,native,refresh,icon}):null
  visits=state.visits.sort((a,b)=>(b.day+b.time).localeCompare(a.day+a.time))
  ;({days:byDay,weeks:byWeek}=index(visits))
  plan=schedule(cfg.plans||[],byDay,today)
  journeyData=journey(visits,today)
  extras=features({cfg,today,byDay,plan,journeyData,native,state,sandbox,btn,esc,modal,save,toast,close,short,plural,visitList,days,backupModal,refresh})
  render()
  extras.syncPanels()
  if($('#trackingStatus')) $('#trackingStatus').innerHTML=trackingDetails()
}
function save(config) {
  if(native) native.save(JSON.stringify(config))
  else localStorage.setItem(storage(),JSON.stringify({...state,config}))
  refresh()
}
function change(id,row) {
  if(native) native.manual(id,row?JSON.stringify(row):'')
  else {
    state.visits=visits.filter(v=>v.id!==id)
    if(row) state.visits.push(row)
    localStorage.setItem(storage(),JSON.stringify(state))
  }
  refresh()
}
function restoreData(parsed) {
  if(native?.restore) native.restore(JSON.stringify(parsed))
  else localStorage.setItem(storage(),JSON.stringify(parsed))
  calendar=homeMonth=cursor=today
  scrollPositions.clear()
  refresh()
}
function exportData() {
  const payload=JSON.stringify({app:'Tempo',version:4,exportedAt:new Date().toISOString(),config:cfg,visits},null,2)
  if(native?.exportBackup) native.exportBackup(payload)
  else {
    const url=URL.createObjectURL(new Blob([payload],{type:'application/json'}))
    const link=document.createElement('a')
    link.href=url
    link.download=`Tempo-Backup-${today}.json`
    link.click()
    setTimeout(()=>URL.revokeObjectURL(url),1000)
    toast('Backup exported')
  }
}
function backupModal() {
  const hasPlan=!!cfg.plans?.[cfg.plans.length-1]?.slots.some(Boolean)
  modal('Backup & restore',`<div class="backupStats">
      <div><strong>${visits.length}</strong><small>${visits.length===1?'Visit':'Visits'}</small></div>
      <div><strong>${journeyData.stamps.length}</strong><small>${journeyData.stamps.length===1?'Gym':'Gyms'}</small></div>
      <div><strong>${hasPlan?'Active':'None'}</strong><small>Weekly plan</small></div>
    </div>
    <p>Export a private copy of your visits and settings, including your gym pin. ${state.account?.signed?'Restoring also updates your synced history.':'Keep it safe before switching phones.'}</p>
    <div class="dataActions">
      ${btn('export',icon('download',18)+'Export JSON backup','primary wide')}
      ${sandbox?`<small>Switch to personal history to import or reset your own data.</small>${btn('mode','Switch to personal history','soft wide')}`:`<label class="soft wide fileBtn">${icon('upload',18)}Import JSON backup<input type="file" id="importFile" accept="application/json,.json"></label>
      ${!state.account?.signed&&(visits.length||hasPlan)?btn('confirmreset',icon('trash',16)+'Clear local data','danger wide'):''}`}
    </div>`)
  const input=$('#importFile')
  if(input) input.onchange=async()=>{
    const file=input.files?.[0]
    input.value=''
    if(!file) return
    try {
      const parsed=parseBackup(await file.text())
      pendingBackup=parsed
      const planCount=parsed.config.plans?.length||0
      modal('Restore backup?',`<p>This backup contains <b>${plural(parsed.visits.length,'visit')}</b>${planCount?' and a saved weekly plan':''}. Restoring replaces current local history on this device.${state.account?.signed?' This change also syncs to your account.':''}</p>
        ${btn('applybackup','Restore data','primary wide')}${btn('backup','Cancel','link wide')}`)
    } catch {
      toast('Could not read that file. Choose a Tempo JSON backup.')
    }
  }
}
function toast(msg,action=null) {
  if(sheet.open) {
    let warning=sheet.querySelector('.warning')
    if(!warning) {
      warning=document.createElement('div')
      warning.className='warning'
      warning.setAttribute('role','alert')
      sheet.append(warning)
    }
    warning.textContent=msg
    warning.scrollIntoView({block:'nearest'})
    return
  }
  clearTimeout(toastTimer)
  const el=$('#toast')
  el.replaceChildren()
  const span=document.createElement('span')
  span.textContent=msg
  el.append(span)
  if(action) {
    const b=document.createElement('button')
    b.type='button'
    b.className='toastBtn'
    b.textContent=action.label
    b.onclick=()=>{
      clearTimeout(toastTimer)
      el.classList.remove('on')
      action.onClick()
    }
    el.append(b)
  }
  el.classList.add('on')
  toastTimer=setTimeout(()=>el.classList.remove('on'),action?5000:3000)
}
function close() {
  if(sheet.classList.contains('gymform')) native?.cancelLocation?.()
  if(map) {map.remove(); map=null}
  sheet.close()
  sheet.className=''
  sheet.innerHTML=''
}
function modal(title,body,cls='') {
  close()
  sheet.className=cls
  sheet.innerHTML=`<div class="between modalhead"><h2>${esc(title)}</h2>${round('close','close','Close')}</div>${body}`
  sheet.setAttribute('aria-label',title)
  sheet.showModal()
  sheet.scrollTop=0
}
function header() {
  const tabs={home:'Home',calendar:'Calendar',progress:'Progress',settings:'Settings'}
  $('header').innerHTML=`<div class="frame top">
    ${btn('home',logo,'brand')}
    <nav>${Object.entries(tabs).map(([k,v],i)=>(i===2?btn('add',icon('plus',24),'quick','Log visit'):'')+btn(k,icon(k,19)+v,k===page?'selected':'')).join('')}</nav>
    <div class="actions">${sandbox?btn('mode','Demo','tag'):state.status==='active'?btn('settings','Tracking on','live'):state.status==='paused'?btn('resume','Resume tracking','live paused'):''}${btn('add',icon('plus',18)+'Log visit','primary desktop')}</div>
  </div>`
}
function visitList(list) {
  if(!list.length) return `<div class="empty"><span class="badge">${icon('gym',20)}</span><b>No visits recorded yet</b><small>Log a session manually or set up automatic detection.</small>${btn('add',icon('plus',16)+'Log a visit','soft')}</div>`
  return list.map(v=>`<div class="visitrow">${btn('edit:'+v.id,`<span class="badge">${icon('gym',22)}</span><span class="grow"><strong>${esc(v.name)}</strong>${plan.get(v.day)?`<small class="assignment">Planned · ${esc(plan.get(v.day))}</small>`:''}<small>${v.day===today?'Today':v.day===add(today,-1)?'Yesterday':short(v.day)} · ${v.time} · ${state.active===v.id?'In progress':v.auto?'Automatic':'Manual'}</small></span><b>${duration(v.mins)}${v.estimated?'+':''}</b>`,'visit')}<button class="more" aria-label="Actions for ${esc(v.name)}" aria-haspopup="dialog" data-do="more:${esc(v.id)}"><span>•••</span></button></div>`).join('')
}
function dayButton(k,mini=false) {
  const hit=byDay.has(k), planned=plan.get(k)
  const label=[fmt(k,{month:'long',day:'numeric',year:'numeric'}),hit?'Attended':'',planned||''].filter(Boolean).join(' · ')
  return `<button class="day ${hit?'hit':''} ${k===today?'today':''}" data-do="day:${k}" aria-label="${esc(label)}" ${k>today?'disabled':''}>${mini&&hit?icon('check',19):Number(k.slice(-2))}</button>`
}
function arrows(which,k,u) {
  return `<div class="arrows">${round(which+':-1','prev','Previous '+u)}${first(k,u)<first(today,u)?round(which+':1','next','Next '+u):`<button class="round" disabled aria-label="Next ${u}">${icon('next')}</button>`}</div>`
}
function monthGrid(k) {
  const start=first(k,'month'), end=shift(k,'month',1)
  const offset=(date(start).getDay()+6)%7
  const count=Number(add(end,-1).slice(-2))
  return `<section class="card cal"><div class="between"><h2>${fmt(start,{month:'long',year:'numeric'})}</h2>${arrows('cal',k,'month')}</div>
    <div class="grid7">${days.map(d=>`<small>${d}</small>`).join('')}${'<span></span>'.repeat(offset)}${sequence(count,i=>dayButton(add(start,i))).join('')}</div>
    <div class="legend"><i></i>Attended<i></i>Today <b>${plural(stats(visits,k,'month').days.size,'day')}</b></div>
  </section>`
}
function replay(year=today.slice(0,4),period='year',k=today) {
  if(period!=='year') return btn('recap:'+period+'@'+k,`${rings}<span class="overline">${period==='week'?short(first(k,'week'))+' – '+short(add(first(k,'week'),6)):fmt(k,{month:'long',year:'numeric'})}</span><strong>${period==='week'?'Weekly':'Monthly'} Replay</strong><span class="circle">${icon('up',20)}</span>`,'replay '+period)
  return btn('story:'+year,`${rings}<span class="overline">YEAR IN REVIEW</span><strong>${year} Replay</strong><span class="circle">${icon('up',20)}</span>`,'replay')
}
function metric(i,name,value,detail='',action='') {
  const inner=`<div>${icon(i,19)}${name}</div><strong>${value}</strong>${detail?'<small>'+detail+'</small>':''}`
  return action?btn(action,inner,'card metric interactive'):`<div class="card metric">${inner}</div>`
}
function compactSession(name){
  const shortNames={Triceps:'Tris',Biceps:'Bis',Shoulders:'Delts',Hamstrings:'Hams'}
  return (name||'Rest').split(' + ').map(word=>esc(Object.hasOwn(shortNames,word)?shortNames[word]:word)).join('<br>')
}
function home() {
  const week=monday(today), count=byWeek.get(week)||0
  const run=streak(byWeek,today,cfg.goal)
  const average=stats(visits,today,'week').avg
  const tracking=state.status==='active'
  const location=sandbox||hasGymPin(cfg)?esc(cfg.name):native?'Set up gym':'Manual tracking'
  return `<div class="between title"><h1>This week</h1>
    ${btn(state.status==='paused'?'gym':'tracking',icon('pin',16)+`<span>${location}</span>`+icon('next',15),'location')}</div>
    <div class="dashboard">
    <div class="primarycol">
      <section class="poster">
        <div class="hero">
          <div class="overline">${icon('target',17)} Weekly goal</div>
          <div class="score">${count}<em>/</em>${cfg.goal}<span>days</span></div>
          <div class="segments">${sequence(cfg.goal,i=>`<i class="${i<count?'done':''}"></i>`).join('')}</div>
          <b>${weekRemaining(today,plan,byDay,count,cfg.goal)}</b>
        </div>
        <div class="weekrow">${sequence(7,i=>{
          const k=add(week,i),initial=cfg.plans?.[0]
          const label=plan.get(k)??(initial && k<initial.from?initial.slots[i]:undefined)
          return `<div><small>${days[i]}</small>${dayButton(k,true)}${label===undefined?'':`<small class="dayplan" title="${esc(label||'Rest')}">${compactSession(label)}</small>`}</div>`
        }).join('')}</div>
      </section>
      ${extras.daily()}
      <div class="pair">${metric('fire','Goal streak',plural(run,'week'),'','progress')}${metric('clock','Avg Gym time',duration(average),'','progress')}</div>
      ${native&&!tracking&&state.status!=='paused'?setupCard():''}
    </div>
    <div class="side">${monthGrid(homeMonth)}${replay()}</div>
    <section class="card recent"><div class="between"><h2>Recent visits</h2>${btn('history','View all '+icon('arrow',16),'link')}</div>${visitList(visits.slice(0,3))}</section>
    </div>`
}
function history() {
  const data=stats(visits,calendar,'month')
  return `<div class="between title"><h1>Calendar</h1>${btn('today','Today','soft')}</div>
    <div class="columns"><div>${monthGrid(calendar)}${extras.planCard()}
    <div class="pair">${metric('gym','Visits',data.rows.length)}${metric('clock','Total Gym time',duration(data.mins))}</div></div>
    <section class="card recent"><h2>${fmt(calendar,{month:'long'})} visits</h2>${visitList(data.rows)}</section></div>`
}
function progress() {
  const {data,report}=recapData(cursor,unit), start=first(cursor,unit)
  const label=unit==='year'?start.slice(0,4):unit==='month'?fmt(start,{month:'long',year:'numeric'}):short(start)+' – '+short(add(start,6))+', '+add(start,6).slice(0,4)
  const keys=unit==='year'?months:sequence(unit==='week'?7:Number(add(shift(start,'month',1),-1).slice(-2)),i=>add(start,i))
  const values=unit==='year'?data.months:keys.map(k=>(byDay.get(k)||[]).reduce((sum,r)=>sum+r.mins,0))
  const max=Math.max(1,...values)
  const val=i=>unit==='year'?plural(values[i],'day'):duration(values[i])
  const chart=keys.map((k,i)=>{
    const name=unit==='year'?k.slice(0,1):unit==='week'?days[i]:i%5===0?i+1:''
    const title=(unit==='year'?k:short(k))+' · '+val(i)
    const action=unit==='year'?'month:'+start.slice(0,5)+pad(i+1)+'-01':'day:'+k
    const isPeak=data.rows.length>0 && values[i]===max && values[i]>0
    const isCurrent=unit==='year'?start.slice(0,5)+pad(i+1)===today.slice(0,7):k===today
    return `<button class="${isPeak?'peak':''} ${isCurrent?'current':''}" data-do="${action}" aria-label="${title}" title="${title}" ${action.split(':')[1]>today?'disabled':''}><div><i style="height:${values[i]/max*100}%"></i></div><small>${name}</small></button>`
  }).join('')
  const rate=report?.possible?Math.round(report.attended/report.possible*100):null
  return `<div class="between title progressHead"><h1>Progress</h1><div class="tabs">${['week','month','year'].map(u=>btn('unit:'+u,u,u===unit?'chosen':'')).join('')}</div></div>
  <div class="columns"><div>
  <section class="card chart"><div class="between"><h2>${label}</h2>${arrows('period',cursor,unit)}</div>
  <small>${unit==='year'?'Gym days per month':'Gym time per day'} · ${data.rows.length?'Peak '+val(values.indexOf(max)):'No visits'}</small>
  <div class="bars ${unit}">${chart}</div>
  ${report?`<div class="attendance"><div><small>Training days attended</small><div class="attrow"><b>${report.fraction||'—'}</b>${rate!=null?`<span class="pct">${rate}%</span>`:''}</div>
  ${rate!=null?`<div class="meter"><i style="width:${rate}%"></i></div>`:''}
  <small class="attfoot">${report.possible?plural(report.extra,'extra day'):'No scheduled days'}</small></div>
  <div><small>Most missed</small><strong>${report.missed}</strong><small class="attfoot">Past scheduled days only</small></div></div>`:''}</section></div>
  <div><div class="pair quad">${metric('calendar','Gym days',data.days.size)}${metric('gym','Visits',data.rows.length)}${metric('clock','Total time',duration(data.mins))}${metric('bolt','Avg. visit',duration(data.avg))}</div>
  ${replay(cursor.slice(0,4),unit,cursor)}${extras.achievements()}</div></div>`
}

const statusLabels={setup:'Set up gym',active:'Tracking on',scheduled:'Between windows',precise:'Allow precise location',background:'Allow background access',paused:'Tracking paused',gps:'Turn on location',pending:'Connecting…',error:'Retry tracking'}
const boundaryLabel=()=>state.routine?.boundary?new Date(state.routine.boundary).toLocaleString('en-US',{weekday:'short',hour:'numeric',minute:'2-digit'}):''
function setupCard(){
  if(state.status==='scheduled') return `<section class="card setup"><h2>Between tracking windows</h2>
    <p>${boundaryLabel()?'Next window opens '+boundaryLabel()+'.':'No upcoming window yet. Log visits to teach Tempo your routine.'}</p>
    ${btn('tracknow','Track now · 3 hours','primary')} ${btn('routine','View routine','link')}</section>`
  const next=statusLabels[state.status]||'Set up gym'
  return `<section class="card setup"><h2>${state.status==='setup'?'Track visits automatically':next}</h2>
    <p>${state.status==='setup'?'Pin your gym once. Tempo logs each visit after you stay for '+cfg.minutes+' minutes.':'Automatic visits are off until tracking is active. You can still log visits by hand.'}</p>
    ${btn('tracking',next+icon('arrow',17),'primary')}</section>`
}
function settings() {
  const ready=hasGymPin(cfg)
  const detection=`<span class="rowIcon">${icon('bolt',19)}</span><span class="grow">Automatic detection<small>${statusLabels[state.status]}</small></span>`
  return `<div class="title"><h1>Settings</h1></div><div class="columns">
  <div class="card settings">
    ${accounts?.row()||''}<h2>Your gym</h2>
    ${btn('gym',`<span class="rowIcon">${icon('pin',19)}</span><span class="grow">${esc(cfg.name)}<small>${ready?cfg.radius+' m radius · '+cfg.minutes+' minute minimum':'Choose a gym location'}</small></span>`+icon('next',18),'visit')}
    ${native?ready?`<button type="button" class="visit detection" role="switch" aria-label="Automatic detection for ${esc(cfg.name)}" aria-checked="${!!cfg.enabled}" data-do="${cfg.enabled?'pause':'resume'}">${detection}<span class="trackSwitch"></span></button>`:btn('tracking',detection+icon('next',18),'visit'):''}
    ${native&&ready?btn('health',`<span class="rowIcon">${icon('locate',19)}</span><span class="grow">Tracking status<small>${state.active?'Visit in progress':'Last signal and troubleshooting'}</small></span>`+icon('next',18),'visit'):''}
    ${native&&ready?btn('routine',`<span class="rowIcon">${icon('clock',19)}</span><span class="grow">Smart tracking<small>${!cfg.enabled?'Manual':cfg.adaptiveTracking?'Adaptive':'All day'}${state.status==='scheduled'&&boundaryLabel()?' · Next '+boundaryLabel():''}</small></span>`+icon('next',18),'visit'):''}
    <h2 class="groupTitle">Training</h2>
    ${btn('goal',`<span class="rowIcon">${icon('target',19)}</span><span class="grow">Weekly goal<small>${plural(cfg.goal,'day')} a week</small></span>`+icon('next',18),'visit')}
    ${extras.settingsRows()}
  </div>
  <div class="card settings"><h2>${native?'Privacy & storage':'Browser preview'}</h2>
  <p>${native?(state.account?.signed?'Verified accounts sync visits, gym names, profile and training settings with Firebase. ':'Guest history stays on this phone. ')+'Your exact pin stays here. Android uses background location for visits. Map tiles come from OpenStreetMap.':'This preview supports manual visits. Automatic background detection requires the Android app. '+(sandbox?'Sample visits are separate from personal history.':'Your visits stay in this browser.')}</p>
  <div class="settingsFoot">${native?btn('permission:settings','Android permissions '+icon('up',16),'link'):btn('mode',sandbox?'Leave demo':'Explore demo','primary')}${btn('backup',icon('download',16)+'Backup','soft')}</div>
  </div></div>`
}
function render(reuse=false) {
  if(accounts?.gate()) return
  const onboarding=!sandbox && !cfg.onboarded && !cfg.plans?.length
  $('header').hidden=onboarding
  if(onboarding) {
    if(!$('.welcome')||$('.authStart')) welcome($('main'),{cfg,today,byDay,days,save,esc,native})
    return
  }
  if(!reuse || !$('header nav')) header()
  for(const tab of document.querySelectorAll('header nav button[data-do]')){
    const selected=tab.dataset.do===page
    tab.classList.toggle('selected',selected)
    if(selected) tab.setAttribute('aria-current','page')
    else tab.removeAttribute('aria-current')
  }
  let frame=reuse && tabFrames.get(page)
  if(!frame){
    frame=document.createElement('div')
    frame.className='frame'
    frame.innerHTML=({home,calendar:history,progress,settings})[page]()
    tabFrames.set(page,frame)
  }
  $('main').replaceChildren(frame)
}
function navigate(to,jump=false) {
  close()
  if(page===to && !jump) return
  scrollPositions.set(page,window.scrollY)
  page=to
  if(jump) tabFrames.delete(to)
  render(true)
  window.scrollTo({top:jump?0:scrollPositions.get(to)||0,behavior:'instant'})
}
function placeFields(place) {
  return `<div class="pair"><label>City<input name="city" maxlength="50" placeholder="Optional" value="${esc(place.city||'')}"></label>
    <label>Country<input name="country" maxlength="50" placeholder="Optional" value="${esc(place.country||'')}"></label></div>`
}
function visitForm(v,day=today,place=v||cfg) {
  const start=new Date(Date.now()-3600000)
  const time=day===today?(key(start)===today?pad(start.getHours())+':'+pad(start.getMinutes()):'00:00'):'18:00'
  const currentMins=v?.mins||60
  modal(v?'Edit visit':'Log visit',`<form id="visit">
    <label>Gym name<input required maxlength="55" name="gym" value="${esc(place.name)}"></label>
    ${placeFields(place)}
    <label>Date<input type="date" name="day" min="1900-01-01" max="${today}" required value="${v?.day||day}"></label>
    <div id="visitplan" class="planpill" hidden></div>
    <div class="pair"><label>Start time<input type="time" name="time" required value="${v?.time||time}"></label>
    <label>Minutes<input type="number" name="mins" inputmode="numeric" min="1" max="1440" required value="${currentMins}"></label></div>
    <div class="chips" role="group" aria-label="Quick duration">${[30,45,60,75,90].map(m=>`<button type="button" class="chip ${currentMins===m?'chosen':''}" data-mins="${m}">${m}m</button>`).join('')}</div>
    ${v?.estimated?'<p>Only the minimum stay was confirmed. Adjust the time if needed.</p>':''}
    ${v?.auto?'<p>Saving changes marks this as a manual visit.</p>':''}
    <button class="primary wide">Save visit</button>
    ${v?btn('delete:'+v.id,'Delete visit','danger'):''}</form>`)
  const dayField=$('#visit [name=day]'), minsField=$('#visit [name=mins]')
  const chips=[...sheet.querySelectorAll('.chip')]
  const syncChips=()=>chips.forEach(c=>c.classList.toggle('chosen',Number(c.dataset.mins)===Number(minsField.value)))
  chips.forEach(c=>c.onclick=()=>{minsField.value=c.dataset.mins;syncChips()})
  minsField.oninput=syncChips
  dayField.onchange=()=>{
    const label=plan.get(dayField.value)
    $('#visitplan').textContent=label?'Planned workout · '+label:label===''?'Rest day · extra visit':''
    $('#visitplan').hidden=label==null
  }
  dayField.onchange()
  $('#visit').onsubmit=e=>{
    e.preventDefault()
    const data=Object.fromEntries(new FormData(e.target))
    if(!data.gym.trim()) return toast('Enter a gym name')
    if(new Date(data.day+'T'+data.time)>new Date()) return toast('Pick a start time in the past')
    const id=v?.id||uid()
    change(id,{id,name:data.gym.trim(),city:data.city.trim(),country:data.country.trim(),day:data.day,time:data.time,mins:Number(data.mins),auto:false})
    if(page==='calendar' && calendar.slice(0,7)!==data.day.slice(0,7)){
      calendar=data.day
      render()
    }
    close()
    toast('Visit saved')
  }
}
function goals(){
  modal('Weekly goal',`<p>Choose how many days you want to show up each week. Your streak is calculated against this goal, including past weeks.</p>
    <div class="goals">${sequence(7,i=>btn('setgoal:'+(i+1),i+1,i+1===cfg.goal?'chosen':'')).join('')}</div>`)
}
function routine(){
  const r=state.routine||{}, list=r.days||[], d=list[0]
  const time=ms=>new Date(ms).toLocaleTimeString('en-US',{hour:'numeric',minute:'2-digit'})
  const span=day=>time(day.from)+' – '+time(day.to)+(key(new Date(day.to))!==key(new Date(day.from))?' (+1)':'')
  const mode=!cfg.enabled?'manual':cfg.adaptiveTracking?'adaptive':'always'
  const override=r.until>Date.now()
  modal('Smart tracking',`<form id="routine">
    <section class="deviceStatus"><span class="eyebrow">Today · ${esc(cfg.name)}</span>
      <strong>${d?.rest?'Rest day':d?.arrival?'Usually '+time(date(d.date).setHours(...d.arrival.split(':').map(Number))):d?.count>=3?'Variable start times':'Learning your routine'}</strong>
      <small>${d?.average?duration(d.average)+' average · ':''}${plural(d?.count||0,'recent visit')}${d?.arrival?' · '+(d.spread<=30?'Consistent':'Wider window'):''}</small>
      ${override?`<small>Extra tracking until ${time(r.until)}</small>`:''}
    </section>
    <label>Tracking mode<select name="mode">${[['always','All day'],['adaptive','Adaptive'],['manual','Manual']].map(([v,s])=>`<option value="${v}" ${mode===v?'selected':''}>${s}</option>`).join('')}</select></label>
    <small id="modeHelp"></small>
    <div id="adaptiveOptions">
      <label class="option"><span>Track all day while learning</span><input type="checkbox" name="learn" role="switch" ${cfg.learnAllDay!==false?'checked':''}></label>
      <small>Applies on training days with fewer than three recent visits or inconsistent times. Turn off to keep detection idle on those days.</small>
    </div>
    <button class="primary wide">Save tracking</button>
    ${mode==='adaptive'?btn(override?'stopnow':'tracknow',override?'End extra tracking':'Track now · 3 hours','soft wide'):''}
    <div id="schedulePreview">
      <span class="eyebrow">Next seven days</span>
      <div class="signalList" id="windows"></div>
      <small>Android can delay tracking. A visit can run past the window for up to six hours from arrival. After a recorded exit, use Track now for a second workout.</small>
    </div>
  </form>`)
  const form=$('#routine'), f=form.elements
  function describe(){
    $('#modeHelp').textContent={
      manual:'No background detection. Log visits by hand. Your pin stays saved.',
      always:'Android monitors your gym area all day, including rest days. Tempo learns from recorded visits on this phone.',
      adaptive:'Tempo monitors your gym around your usual start on each training day. Visits outside these windows can be missed.'
    }[f.mode.value]
    $('#adaptiveOptions').hidden=f.mode.value!=='adaptive'
    $('#schedulePreview').hidden=f.mode.value!=='adaptive'
    $('#windows').innerHTML=list.map((day,i)=>`<div>${i?fmt(day.date,{weekday:'short'}):'Today'}<small>${day.complete?'Completed':day.rest?'Rest · Off':day.arrival?span(day):(day.count>=3?'Variable':'Learning')+(f.learn.checked?' · All day':' · Off')}</small></div>`).join('')
  }
  form.onchange=describe
  describe()
  form.onsubmit=e=>{
    e.preventDefault()
    const enabled=f.mode.value!=='manual'
    save({...cfg,enabled,adaptiveTracking:f.mode.value==='adaptive',learnAllDay:f.learn.checked})
    close()
    if(enabled && ['precise','background','gps','error'].includes(state.status)) tracking()
    else toast('Tracking preferences saved')
  }
}
function trackingDetails(){
  const when=ms=>new Date(ms).toLocaleString('en-US',{month:'short',day:'numeric',hour:'numeric',minute:'2-digit'})
  const signal={1:'Entered gym area',2:'Left gym area',4:'Minimum stay reached'}[state.transition]
  const active=state.status==='active'
  const problem=state.status==='error'&&state.fenceError
  return `<section class="deviceStatus">${statusLabels[state.status]?`<span class="eyebrow">${statusLabels[state.status]}</span>`:''}
    <strong>${esc(cfg.name)}</strong><small>${cfg.radius} m radius · ${cfg.minutes} minute minimum</small></section>
    <div class="signalList">
    ${cfg.enabled&&cfg.adaptiveTracking?`<div>Adaptive tracking<small>${boundaryLabel()?(state.status==='scheduled'?'Next start · ':'Review at ')+boundaryLabel():'No upcoming window'}</small></div>`:''}
    <div>Last registration<small>${state.registeredAt?when(state.registeredAt):'No registration yet'}</small></div>
    <div>${signal||'Last gym signal'}<small>${state.lastEvent?when(state.lastEvent):'No signal yet'}</small></div>
    ${state.active?'<div>Visit recorded<small>Waiting for exit</small></div>':''}
    ${state.retryAt?`<div>Automatic retry<small>From ${when(state.retryAt)}</small></div>`:''}
    </div>
    ${problem?`<p>Location service error (${Number(problem)}). Check location and Google Play services.</p>`:''}
    <small>Android can delay gym signals. Keep precise location on and allow access all the time. If visits are missing, check the pin and try a radius of at least 100 m.</small>
    ${active?btn('permission:repair','Reconnect tracking','soft wide'):btn(state.status==='paused'?'resume':'tracking',state.status==='paused'?'Resume tracking':statusLabels[state.status],'primary wide')}
    ${btn('gym','Check gym pin','link wide')}`
}
function tracking(){
  if(state.status==='scheduled') return routine()
  if(native && state.status==='paused') return handle('resume')
  if(!native || ['setup','active'].includes(state.status)) return gymForm()
  const instructions={
    precise:'Allow precise location while using the app first. Android will ask separately about background access.',
    background:'In Android settings, open Permissions → Location and choose Allow all the time. Keep precise location enabled.',
    gps:'Turn on your phone’s location service, then return to Tempo.',
    pending:'Waiting for Google Play services to register your gym. Retry if this takes more than a few seconds.',
    error:'Check that Google Play services and location are enabled on this phone, then retry.'
  }
  modal(statusLabels[state.status],`<p>Tempo uses your location in the background, even when the app is closed, to detect gym visits. Your exact gym pin stays on this device.</p>
    <p>${instructions[state.status]}</p>${btn('permission:'+state.status,statusLabels[state.status],'primary wide')}
    ${btn('permission:settings','Open app settings','link wide')}${btn('pause','Use manual tracking','link wide')}`)
}
async function gymForm() {
  const ready=hasGymPin(cfg)
  modal('Gym location',`<form id="gym">
    <label>Gym name<input name="name" maxlength="55" required value="${esc(cfg.name)}"></label>
    ${placeFields(cfg)}
    <div class="mapslot"><div id="map"></div><div id="tiles" class="shimmer" role="status" aria-label="Loading map"></div></div>
    ${btn('locate',icon('locate',17)+'Use my location','soft wide')}
    <small id="hint">Tap the map to place a pin. Map tiles come from OpenStreetMap.</small>
    <details><summary>Coordinates</summary><div class="pair"><label>Latitude<input name="lat" type="number" step="any" min="-90" max="90" value="${ready?cfg.lat:''}"></label>
    <label>Longitude<input name="lng" type="number" step="any" min="-180" max="180" value="${ready?cfg.lng:''}"></label></div></details>
    <div class="pair"><label>Radius<select name="radius">${[50,75,100,150,200,300,500].map(n=>`<option value="${n}" ${cfg.radius===n?'selected':''}>${n} m</option>`).join('')}</select></label>
    <label>Minimum stay<select name="minutes">${[10,15,20,30,45,60].map(n=>`<option value="${n}" ${cfg.minutes===n?'selected':''}>${n} min</option>`).join('')}</select></label></div>
    <small>Smaller radii can miss visits. Start with 100 m.</small>
    ${native?`<label class="switch"><input type="checkbox" name="enabled" ${cfg.enabled||!ready?'checked':''}>Automatic detection</label>
    <small>Tempo uses your location in the background, even when the app is closed, to log gym visits. Your exact pin stays on your phone.</small>`:'<small>Background detection is available on Android only.</small>'}
    <button class="primary wide">${native&&!ready?'Save and continue':'Save gym'}</button></form>`,'gymform')
  const form=$('#gym'), f=form.elements
  let ring,point
  function setPin(lat,lng,center=true) {
    if(!form.isConnected) return
    if(!Number.isFinite(lat)) {$('#hint').textContent='Couldn’t get a precise location. Tap the map or enter coordinates.';return}
    lat=Math.max(-90,Math.min(90,lat))
    lng=((((lng+180)%360)+360)%360)-180
    f.lat.value=lat.toFixed(6)
    f.lng.value=lng.toFixed(6)
    $('#hint').textContent=ready && +f.lat.value===cfg.lat && +f.lng.value===cfg.lng?
      'Saved pin. Tap the map to move it.':'Pin selected. Save to apply.'
    if(!map) return
    if(ring) {ring.remove();point.remove()}
    const pos=[lat,lng]
    ring=L.circle(pos,{radius:Number(f.radius.value),color:'#fb4d24',weight:2,fillOpacity:.2}).addTo(map)
    point=L.circleMarker(pos,{radius:7,color:'white',weight:3,fillColor:'#191917',fillOpacity:1}).addTo(map)
    if(center) map.setView(pos,16,{animate:false})
  }
  window.tempoPosition=setPin
  f.lat.onchange=f.lng.onchange=()=>{if(f.lat.value&&f.lng.value)setPin(+f.lat.value,+f.lng.value)}
  f.radius.onchange=()=>ring?.setRadius(+f.radius.value)
  form.onsubmit=e=>{
    e.preventDefault()
    const d=Object.fromEntries(new FormData(form))
    if(!d.name.trim()||!d.lat||!d.lng) return toast('Enter a gym name and place a pin')
    const enabled=!!native && !!d.enabled
    const gym={name:d.name.trim(),city:d.city.trim(),country:d.country.trim(),lat:+d.lat,lng:+d.lng,radius:+d.radius,minutes:+d.minutes,enabled}
    // A submitted form is only a draft until the active profile returns the same pin.
    try {
      save({...cfg,...gym})
      if(!hasGymPin(cfg) || Object.keys(gym).some(key=>cfg[key]!==gym[key]))
        return toast('Couldn’t confirm the saved gym. Check the pin and try saving again.')
    } catch {
      return toast('Couldn’t save your gym. Your pin is still here. Try again.')
    }
    close()
    if(enabled && !['active','pending','scheduled'].includes(state.status)) tracking()
    else toast('Gym saved')
  }
  if(!window.L) {
    const link=document.createElement('link')
    link.rel='stylesheet'; link.href='vendor/leaflet.css'
    document.head.append(link)
    await new Promise(resolve=>{
      const script=document.createElement('script')
      script.src='vendor/leaflet.js'
      script.onload=script.onerror=resolve
      document.head.append(script)
    })
  }
  if(!form.isConnected || !window.L) return
  const tiles=$('#tiles')
  setTimeout(()=>handoff(tiles),4500)
  const pinned=f.lat.value && f.lng.value
  map=L.map('map',{attributionControl:false}).setView(pinned?[+f.lat.value,+f.lng.value]:[21,78],pinned?16:4)
  L.control.attribution({prefix:false}).addTo(map)
  L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'})
    .once('load',()=>handoff(tiles))
    .on('tileerror',()=>{handoff(tiles);if(form.isConnected)$('#hint').textContent='Map unavailable. Use your location or enter coordinates.'}).addTo(map)
  map.on('click',e=>{
    native?.cancelLocation?.()
    setPin(e.latlng.lat,e.latlng.lng,map.getZoom()<13)
  })
  if(f.lat.value&&f.lng.value) setPin(+f.lat.value,+f.lng.value)
}

let year,summary,storyUnit='year',storyDate
function storyLabel() {
  if(storyUnit==='year') return year
  if(storyUnit==='month') return fmt(storyDate,{month:'short',year:'numeric'})
  return short(storyDate)+' – '+short(add(storyDate,6))
}
async function shareReplay(){
  const shareBtn=sheet.querySelector('[data-do="share"]')
  const prev=shareBtn?.innerHTML
  if(shareBtn){shareBtn.disabled=true;shareBtn.textContent='Preparing…'}
  try {
    const {data,report}=recapData(storyDate,storyUnit)
    const jpeg=await postcard(storyLabel(),data,storyUnit,periodChart(data,storyDate,storyUnit),report)
    if(native) native.share(summary,jpeg.split(',')[1])
    else {
      const link=document.createElement('a')
      link.href=jpeg
      link.download='Tempo-Replay-'+(storyUnit==='year'?year:storyUnit+'-'+storyDate)+'.jpg'
      link.click()
    }
  } catch {
    if(native) native.share(summary,'')
    else toast('Could not save image. Try again.')
  } finally {
    if(shareBtn?.isConnected){shareBtn.disabled=false;shareBtn.innerHTML=prev}
  }
}
function showStory() {
  const {data,report}=recapData(storyDate,storyUnit)
  const title=storyLabel()+' Replay'
  const count=data.days.size
  if(!count && !report?.possible) return modal(title,'<p>Log a visit during this '+storyUnit+' to unlock your highlights.</p>'+btn('add:'+storyDate,'Log visit','primary wide'))
  const best=arr=>arr.indexOf(Math.max(...arr))
  const month=months[best(data.months)]
  const weekday=['Sunday','Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'][best(data.weekdays)]
  summary=`My ${year} Tempo Replay · ${plural(count,'gym day')} · ${duration(data.mins)} at the gym · Top month: ${month} (${Math.max(...data.months)} days)`
  const pages=[
    ['You showed up.',count,plural(count,'gym day').split(' ').slice(1).join(' ')+' in '+year,plural(data.rows.length,'visit')+' on the books.'],
    ['Time well spent.',duration(data.mins),'at the gym',duration(data.avg)+' per visit on average.'],
    ['Your rhythm.',weekday,'was a favourite',plural(Math.max(...data.weekdays),'visit day')+' on this weekday.'],
    ['Your top month.',month,plural(Math.max(...data.months),'gym day'),`<div class="mini">${data.months.map((n,i)=>`<i style="height:${Math.max(4,n/Math.max(1,...data.months)*100)}%">${months[i][0]}</i>`).join('')}</div>`],
    ['Your year in motion.',year,'Tempo Replay',`${plural(count,'gym day')} · ${duration(data.mins)}<br>${plural(data.rows.length,'visit')} · Top month · ${month}`]
  ]
  if(storyUnit!=='year'){
    const label=storyLabel(),week=storyUnit==='week'
    const {data:prior}=recapData(shift(storyDate,storyUnit,-1),storyUnit)
    const {values,labels}=periodChart(data,storyDate,storyUnit)
    const peak=best(values),peakVal=Math.max(1,values[peak]),diff=count-prior.days.size
    const comparison=diff===0?'Same number of days as last '+storyUnit:plural(Math.abs(diff),'day')+(diff>0?' more':' fewer')+' than last '+storyUnit
    const goal=week?(count>=cfg.goal?'Weekly goal reached':plural(cfg.goal-count,'day')+' short of goal'):plural(data.rows.length,'visit')
    pages[0]=['You showed up.',count,count===1?'gym day':'gym days',label+' · '+goal]
    pages[2]=['Your busiest day.',short(add(storyDate,peak)),duration(values[peak])+' at the gym',comparison]
    pages[3]=['Daily gym time.',duration(data.avg),'average per visit',`<div class="mini ${storyUnit}">${values.map((n,i)=>`<i style="height:${Math.max(4,n/peakVal*100)}%">${labels[i]}</i>`).join('')}</div>`]
    pages[4]=['Your '+storyUnit+' in motion.',week?'Weekly':'Monthly','Tempo Replay',label+'<br>'+plural(count,'gym day')+' · '+duration(data.mins)]
    summary=`My Tempo Replay · ${label} · ${plural(count,'gym day')} · ${duration(data.mins)} at the gym · ${comparison}`
  }
  if(report){
    const total=plural(count,'gym day')+' overall · '+plural(report.extra,'extra day')
    const score=report.possible?report.fraction+' scheduled days':plural(count,'gym day')
    pages[0]=['Attendance',report.fraction??count,report.possible?'Scheduled days':'Gym days',
      (report.possible?total:'No scheduled days')+'<br><b>Most missed</b> · '+report.missed]
    pages[4][3]=score+' · '+duration(data.mins)+'<br>Most missed · '+report.missed
    if(!count){
      pages[1]=['Ready to begin.','0m','logged so far','Log your first session to kick off your stats.']
      pages[2]=['Your schedule',report.planned,'past training days','Most missed · '+report.missed]
      pages[3]=['Your visits',0,'visits logged','You can add a past visit in Calendar.']
    }
    summary='My Tempo Replay · '+storyLabel()+' · '+score+(report.possible?' · '+total:'')+' · '+duration(data.mins)+' · Most missed · '+report.missed
  }
  const [heading,number,caption,detail]=pages[story]
  modal(title,`<div class="tracks" role="tablist" aria-label="Replay slides">${pages.map((_,i)=>`<button type="button" class="track" data-do="slide:${i}" aria-label="Slide ${i+1} of ${pages.length}" aria-current="${i===story?'step':'false'}"><i class="${i<=story?'done':''}"></i></button>`).join('')}</div>
  <div class="motif">${rings}</div><div class="storybody"><h3>${heading}</h3><strong style="font-size:${report&&story===0?'clamp(56px,21vw,100px)':number.toString().length>6?'clamp(44px,14vw,79px)':'clamp(66px,22vw,114px)'}">${number}</strong>
  <h2>${caption}</h2><div>${detail}</div></div>
  <div class="between">${story?round('prev','prev','Back'):logo}${story===4?btn('share',icon('share',18)+(native?'Share':'Save image'),'primary'):btn('next','Next'+icon('arrow',18),'primary')}</div>`,'story slide'+story)
}
function handle(command,trigger) {
  const cut=command.indexOf(':')
  const action=cut<0?command:command.slice(0,cut)
  const value=cut<0?undefined:command.slice(cut+1)
  switch(action) {
    case 'account':accounts.action(value);break
    case 'home': case 'calendar': case 'settings': case 'progress':
      navigate(action);break
    case 'history':calendar=visits[0]?.day||today;navigate('calendar',true);break
    case 'today':calendar=today;render();break
    case 'cal':
      if(page==='home') homeMonth=shift(homeMonth,'month',+value)
      else calendar=shift(calendar,'month',+value)
      render();break
    case 'unit':if(unit!==value){unit=value;cursor=today;render()}break
    case 'period':cursor=shift(cursor,unit,+value);render();break
    case 'month':calendar=value;navigate('calendar',true);break
    case 'day':{
      if(byDay.has(value)) {
        const label=plan.get(value)
        const tag=label?`<div class="planpill">Planned workout · ${esc(label)}</div>`:label===''?'<div class="planpill">Rest day · extra visit</div>':''
        modal(fmt(value,{dateStyle:'long'}),tag+visitList(byDay.get(value))+btn('add:'+value,'Add another visit','soft wide'))
      } else visitForm(null,value)
      break
    }
    case 'add':visitForm(null,value);break
    case 'more':gestures.popup(trigger,
      btn('edit:'+value,icon('gym',18)+'Edit visit')+
      btn('copy:'+value,icon('plus',18)+'Log here today')+
      btn('delete:'+value,icon('close',18)+'Delete visit','danger'));break
    case 'copy':visitForm(null,today,visits.find(v=>v.id===value));break
    case 'edit':visitForm(visits.find(v=>v.id===value));break
    case 'delete':modal('Delete visit?',`<p>This will remove the visit from your history and update your progress.</p>${btn('remove:'+value,'Delete visit','primary wide')}${btn('edit:'+value,'Cancel','link wide')}`);break
    case 'remove':{
      const removed=visits.find(v=>v.id===value)
      change(value,null)
      close()
      toast('Visit removed',removed?{label:'Undo',onClick:()=>{change(removed.id,removed);toast('Visit restored')}}:null)
      break
    }
    case 'export':exportData();break
    case 'applybackup':
      if(pendingBackup) {
        restoreData(pendingBackup)
        pendingBackup=null
        close()
        toast('Backup restored')
      }
      break
    case 'confirmreset':
      modal('Clear local data?',`<p>This erases your personal visits, gym settings, and weekly plan from this device. Export a JSON backup first if you want a copy.</p>${btn('resetdata','Erase everything','primary wide')}${btn('backup','Cancel','link wide')}`)
      break
    case 'resetdata':
      restoreData({visits:[],config:{}})
      close()
      toast('Local data cleared')
      break
    case 'goal':goals();break
    case 'setgoal':save({...cfg,goal:+value});close();toast('Weekly goal updated');break
    case 'gym':gymForm();break
    case 'routine':routine();break
    case 'tracknow':
    case 'stopnow':
      close()
      save({...cfg,[action==='tracknow'?'trackNow':'stopNow']:true})
      if(['precise','background','gps','error'].includes(state.status)) tracking()
      else toast(action==='tracknow'?'Extra tracking requested':'Back to your routine')
      break
    case 'health':modal('Tracking status','<div id="trackingStatus">'+trackingDetails()+'</div>');break
    case 'tracking':tracking();break
    case 'resume':
      if(!hasGymPin(cfg)) return gymForm()
      close()
      save({...cfg,enabled:true})
      if(['precise','background','gps','error'].includes(state.status)) tracking()
      else toast(state.status==='active'?'Tracking on':'Reconnecting to '+cfg.name)
      break
    case 'pause':save({...cfg,enabled:false});close();toast('Tracking paused');break
    case 'permission':
      if(value!=='repair') close()
      native.permission(value)
      break
    case 'locate':
      $('#hint').textContent='Finding your location…'
      if(native) native.locate()
      else {
        const cb=window.tempoPosition
        navigator.geolocation.getCurrentPosition(p=>cb(p.coords.latitude,p.coords.longitude),()=>cb(null),{timeout:15000,enableHighAccuracy:true})
      }
      break
    case 'mode':modal(sandbox?'Demo history':'Explore Tempo',`<p>${sandbox?'These are sample visits. Switch to a separate personal history to log your own visits in this browser.':'Try a year of sample visits. Your personal history will stay separate.'}</p>${btn('switch',sandbox?'Use personal history':'Start demo','primary wide')}`);break
    case 'switch':
      close()
      sandbox=!sandbox
      localStorage.setItem('mode',sandbox?'demo':'blank')
      calendar=homeMonth=cursor=today
      page='home'
      unit='month'
      scrollPositions.clear()
      refresh()
      window.scrollTo(0,0)
      break
    case 'story':year=value;storyUnit='year';storyDate=year+'-01-01';story=0;showStory();break
    case 'recap':{
      const [period,k]=value.split('@')
      storyUnit=period;storyDate=first(k,period);year=storyDate.slice(0,4);story=0;showStory();break
    }
    case 'next':if(story<4){story++;showStory()}break
    case 'prev':if(story>0){story--;showStory()}break
    case 'slide':story=Math.max(0,Math.min(4,+value));showStory();break
    case 'share':shareReplay();break
    case 'close':close();break
    default:extras.handleFeature(action,value)
  }
}
document.addEventListener('click',e=>{
  const target=e.target.closest('[data-do]')
  if(target && !target.disabled) handle(target.dataset.do,target)
  if(e.target===sheet) {
    const r=sheet.getBoundingClientRect()
    if(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom) close()
  }
})
sheet.addEventListener('cancel',e=>{e.preventDefault();close()})
document.addEventListener('keydown',e=>{
  if(!sheet.open || !sheet.classList.contains('story')) return
  if(e.key==='ArrowRight' && story<4) {e.preventDefault();story++;showStory()}
  else if(e.key==='ArrowLeft' && story>0) {e.preventDefault();story--;showStory()}
})
let swipeStartX=0,swipeStartY=0
sheet.addEventListener('touchstart',e=>{
  if(!sheet.classList.contains('story') || e.touches.length!==1) return
  swipeStartX=e.touches[0].clientX; swipeStartY=e.touches[0].clientY
},{passive:true})
sheet.addEventListener('touchend',e=>{
  if(!sheet.classList.contains('story') || !swipeStartX) return
  const dx=e.changedTouches[0].clientX-swipeStartX, dy=e.changedTouches[0].clientY-swipeStartY
  swipeStartX=0
  if(Math.abs(dx)>45 && Math.abs(dx)>Math.abs(dy)*1.3) {
    if(dx<0 && story<4) {story++;showStory()}
    else if(dx>0 && story>0) {story--;showStory()}
  }
},{passive:true})
window.backTempo=()=>{
  if(gestures.dismiss()) return true
  if($('#builder').open) {$('#builder').close();return true}
  if(sheet.open){close();return true}
  if($('.welcome')) {
    if(!$('#backDays')) return false
    $('#backDays').click()
    return true
  }
  if(page!=='home') navigate('home')
  else return false
  return true
}
window.refreshTempo=refresh
window.tempoCloud=label=>{
  const a=state?.account
  if(!a?.signed || !a.verified || !a.synced) return refresh()
  a.cloud=label
  const row=tabFrames.get('settings')?.querySelector('.identity small')
  if(row) row.textContent=label
  if($('#syncLabel')) $('#syncLabel').textContent=label
}
// Refresh the current week if the dashboard stays open overnight.
function nextDay() {
  clearTimeout(midnightTimer)
  if(document.hidden) return
  const tomorrow=new Date()
  tomorrow.setHours(24,0,1,0)
  midnightTimer=setTimeout(()=>{refresh();nextDay()},tomorrow-new Date())
}
nextDay()
document.addEventListener('visibilitychange',()=>{
  nextDay()
  if(!document.hidden && (!native || key(new Date())!==today)) refresh()
})
refresh()
launchLogo($('#boot'),native)
