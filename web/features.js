import {add,monday,sequence,duration} from './core.js'
import {builderMarkup,mountBuilder,planDraft} from './builder.js'
import {revise,weekRemaining} from './training.js'
import {icon} from './icons.js'

export function features(ctx){
  const {cfg,today,byDay,plan,journeyData,native,state,sandbox,btn,esc,modal,save,toast,close,short,plural,visitList,days,backupModal}=ctx
  const plans=cfg.plans||[], current=plans[plans.length-1]
  const {minutes,milestones,next,returns,away,stamps}=journeyData
  const latest=returns[returns.length-1]
  const hasPlan=!!current?.slots.some(Boolean)
  const workout=plan.get(today)
  const check=(key,label,on)=>`<label class="option"><span>${label}</span><input type="checkbox" role="switch" name="${key}" ${on?'checked':''}></label>`
  const row=(action,i,title,sub)=>btn(action,`<span class="rowIcon">${icon(i,19)}</span><span class="grow">${title}<small>${sub}</small></span>`+icon('next',18),'visit')
  const dateLabel=k=>short(k)+', '+k.slice(0,4)
  const upcoming=sequence(7,i=>add(today,i+1)).find(d=>plan.get(d))
  const tag=(text)=>`<span class="eyebrow">${text}</span>`
  function daily(){
    const done=byDay.has(today)
    const info=done?(workout?'Visit recorded':'Extra visit recorded'):workout?'Today’s workout':'Recovery day'
    const title=hasPlan?esc(workout||'Rest day'):'Set your weekly plan'
    const subtitle=hasPlan?`${info} · ${current.carry?'Carry forward':'Fixed split'}`:'Push, pull, legs or your own split'
    const pill=hasPlan&&done?'<span class="pill ok">Done</span>':''
    return btn('plan',`<span class="badge">${icon(done?'check':'gym',22)}</span><span class="grow"><strong>${title}</strong><small>${subtitle}</small></span>${pill}${icon('next',17)}`,'card planstrip')+
      (latest?.day===today?btn('returns',`${icon('fire')} Welcome back after ${latest.gap} days! ${icon('next',15)}`,'celebrate'):'')
  }
  function planCard(){
    const heading=hasPlan?'Weekly plan':'Plan your week'
    return `<section class="card agenda"><div class="between"><h2>${heading}</h2>${btn('plan',hasPlan?'Edit plan':'Get started','link')}</div>
    ${hasPlan?`<small>${current.carry?'Carry forward':'Fixed schedule'} · Next up · ${esc(plan.get(upcoming))} on ${short(upcoming)}</small>
    <div class="lineup">${sequence(7,i=>{
      const k=add(monday(today),i),name=plan.get(k)??current.slots[i]
      const attended=byDay.has(k)
      return `<div class="${k===today?'now':''}"><small>${days[i]} ${Number(k.slice(-2))}</small><b>${esc(name??'—')||'Rest'}</b><span>${attended?icon('check',18):k===today?'Today':plan.get(k)&&k<today?'Missed':''}</span></div>`
    }).join('')}</div>`:'<p>Choose a split and decide what happens after a missed session.</p>'}</section>`
  }
  function editPlan(){
    const draft=planDraft(hasPlan?current.slots.map(Boolean):days.map((_,i)=>i<3),hasPlan?current:null)
    modal('Weekly plan',`<form id="planner">
      ${builderMarkup()}
      <small>Tap a weekday to switch between training and rest. Your weekly goal can be changed separately in Settings.</small>
      <div>${check('carry','Carry missed workouts forward',current?.carry)}
      <small id="rule"></small></div>
      ${!current && monday(today)!==today?`<label>Start from<select name="from"><option value="${today}">Today</option><option value="${monday(today)}">This Monday · ${short(monday(today))}</option></select></label>`:'<small>Changes apply from today. Previous days keep their plan.</small>'}
      <button class="primary wide">Save plan</button>${hasPlan?btn('stopplan','Remove plan','danger'):''}</form>`)
    const form=document.querySelector('#planner'), fields=form.elements
    const collect=mountBuilder(form,draft,days,esc,()=>{})
    const explain=()=>document.querySelector('#rule').textContent=fields.carry.checked?
        'A missed workout moves to your next training day. The split continues in order across weeks. Rest days stay free.':
        'Skip a missed workout and follow the weekday schedule above.'
    explain()
    fields.carry.onchange=explain
    form.onsubmit=e=>{
      e.preventDefault()
      const result=collect()
      if(!result) return
      save({...cfg,plans:revise(plans,result.slots,fields.carry.checked,fields.from?.value||today,byDay,current?.exercises)})
      close()
      toast('Weekly plan saved')
    }
  }
  function achievements(){
    const progress=Math.min(100,Math.floor(minutes/(next*60)*100))
    return `<section class="card achievements"><div class="between"><h2>Lifetime</h2>${tag(duration(minutes))}</div>
      <div class="milestoneWrap">${row('milestones','trophy','Time milestones',progress+'% · '+duration(next*60-minutes)+' to '+next+'h')}
      <div class="meter"><i style="width:${progress}%"></i></div></div>
      ${row('returns','fire','Comeback tracker',away>=7?plural(away,'day')+' away':latest?'Returned '+dateLabel(latest.day)+' after '+latest.gap+' days':'Track returns after a week away')}
      ${row('passport','pin','Gym passport',plural(stamps.length,'stamp')+' collected')}</section>`
  }
  function gallery(){
    const unique=field=>new Set(stamps.map(s=>s[field].toLowerCase()).filter(Boolean)).size
    modal('Gym passport',`<div class="passport"><div class="between">${tag('TEMPO / PASSPORT') }${icon('pin',22)}</div>
    <strong>${plural(stamps.length,'gym')}</strong>
    <span>${unique('city')} ${unique('city')===1?'city':'cities'} · ${unique('country')} ${unique('country')===1?'country':'countries'}</span></div>
    <p>Every gym earns a stamp on its first visit. Add city and country in your gym or visit details.</p>
    ${stamps.length?`<div class="stamps">${stamps.map((s,i)=>btn('stamp:'+i,`<span class="seal">${esc(Array.from(s.city||s.name).slice(0,3).join('').toUpperCase())}</span><b>${esc(s.name)}</b><small>${esc([s.city,s.country].filter(Boolean).join(' · '))||'Location unspecified'}</small><small>${plural(s.visits.length,'visit')} · ${duration(s.mins)}</small>`,'stamp')).join('')}</div>`:'<div class="empty"><span class="badge">'+icon('pin',20)+'</span><b>No stamps collected yet</b><small>Log your first visit to stamp your passport.</small></div>'}
    ${btn('add',icon('plus',17)+'Log a visit','soft wide')}`,'passportSheet')
  }
  const stampTime=ms=>new Date(ms).toLocaleString('en-US',{weekday:'short',month:'short',day:'numeric',hour:'numeric',minute:'2-digit'})
  const widgetCount=type=>state[type+'Widgets']||0
  function widgets(){
    const count=sequence(7,i=>byDay.has(add(monday(today),i))).filter(Boolean).length
    const name=byDay.has(today)?(workout?workout+' ✓':'Visit recorded'):workout===undefined?"Today's plan":workout||'Rest day'
    const tile=(type,title,amount,detail,progress)=>`
      <div class="widgetsample ${type==='today'?'purple':''}">
        <div class="between">${tag('TEMPO   /   '+title)}${native?`<b data-installed="${type}">${widgetCount(type)} added</b>`:''}</div>
        <strong>${esc(amount)}</strong><div class="meter"><i style="width:${Math.min(100,progress)}%"></i></div>${detail}
      </div>
      ${native&&state.pin?btn('pin:'+type,'Add '+(type==='week'?'weekly':'today')+' widget','soft wide'):''}`
    modal('Home screen widgets',`
      ${tile('week','THIS WEEK',count+' / '+cfg.goal+' days',weekRemaining(today,plan,byDay,count,cfg.goal),100*count/cfg.goal)}
      ${tile('today','TODAY',name,duration(minutes)+' · Next '+next+'h',100*minutes/(next*60))}
      <div id="widgetResult" role="status">${native&&!state.pin?'Your launcher supports manual placement. ':!native?'Preview only. ':''}</div>
      <small>To add manually, long-press an empty space on your Android home screen. Choose Widgets → Tempo and drag a widget onto the screen.</small>
      ${native?btn('refreshWidgets','Refresh widgets','link wide'):''}`)
  }
  function reminderSummary(){
    if(!native) return '<small>Preview only. Notifications run in the Android app.</small>'
    const on=cfg.reminders?.on
    const headline=!state.notifications?'Notifications blocked':!on?'Reminders off':cfg.reminders.prompt===false?'Workout updates only':state.due?stampTime(state.due):'No reminder scheduled'
    return `<section class="deviceStatus">${tag(on&&state.notifications?'Next reminder':'Notification status')}
      <strong>${headline}</strong>
      ${on&&state.notifications&&state.skip?`<small>${esc(state.skip)}</small>`:''}
      ${state.notifications?'':btn('allowNotify','Allow notifications','link')}
    </section>`
  }
  function syncPanels(){
    const summary=document.querySelector('#reminderStatus')
    if(summary) summary.innerHTML=reminderSummary()
    const result=document.querySelector('#widgetResult')
    if(result) for(const b of document.querySelectorAll('[data-installed]')){
      const n=widgetCount(b.dataset.installed)
      if(n>parseInt(b.textContent,10)) result.textContent='Widget added to your home screen.'
      b.textContent=n+' added'
    }
  }
  function reminders(){
    const prefs=cfg.reminders||{}
    modal('Smart reminders',`<form id="reminders">
      <div id="reminderStatus" role="status">${reminderSummary()}</div>
      ${check('on','Smart notifications',prefs.on)}
      ${check('adaptive','Learn my usual time',prefs.adaptive!==false)}
      <label><span id="timeLabel">Reminder time</span><input type="time" required name="time" value="${esc(prefs.time||'17:30')}"></label>
      <div id="adaptiveHelp">
        <label>Remind me<select name="timing">
          <option value="before">30 min before my usual start</option>
          <option value="late" ${prefs.late?'selected':''}>45 min after if I’m still away</option>
        </select></label>
        <small>Tempo needs three consistent visits on the same weekday. Otherwise it uses the fallback time.</small>
      </div>
      <small>One reminder per day. Skip rest days, gym arrivals, recorded days and completed goals. Android may delay alerts.</small>
      <details class="alertOptions"><summary>Messages &amp; workout updates</summary>
        ${check('prompt','Training reminder',prefs.prompt!==false)}
        ${check('weekly','Weekly goal progress',prefs.weekly!==false)}
        ${check('comeback','Comeback encouragement',prefs.comeback!==false)}
        ${check('summary','Workout summary',prefs.summary)}
        ${check('changes','Routine changes',prefs.changes)}
        <small>Progress and encouragement personalize your reminder. After a detected exit, Tempo can send one extra update per day with your duration or a change in routine.</small>
      </details>
      ${check('quiet','Quiet hours',prefs.quiet)}
      <div id="quietHours" class="pair">
        <label>From<input name="quietFrom" type="time" required value="${esc(prefs.quietFrom||'22:00')}"></label>
        <label>Until<input name="quietTo" type="time" required value="${esc(prefs.quietTo||'07:00')}"></label>
      </div>
      <button class="primary wide">Save reminders</button>
      ${native?btn('testReminder','Send test notification','soft wide')+'<small id="testResult" role="status"></small>':''}
      ${state.reminderLog?.length?`<details><summary>Recent reminders</summary>${[...state.reminderLog].reverse().map(t=>`<small>Sent · ${stampTime(t)}</small>`).join('')}</details>`:''}
      </form>`)
    const f=document.querySelector('#reminders'),d=f.elements
    function describe(){
      document.querySelector('#timeLabel').textContent=d.adaptive.checked?'Fallback time':'Reminder time'
      document.querySelector('#adaptiveHelp').hidden=!d.adaptive.checked
      document.querySelector('#quietHours').hidden=!d.quiet.checked
    }
    d.adaptive.onchange=describe
    d.quiet.onchange=describe
    describe()
    f.onsubmit=e=>{
      e.preventDefault()
      if(d.quiet.checked && d.quietFrom.value===d.quietTo.value) return toast('Choose different start and end times')
      const prefs={on:d.on.checked,adaptive:d.adaptive.checked,time:d.time.value,late:d.timing.value==='late',
        quietFrom:d.quietFrom.value,quietTo:d.quietTo.value}
      for(const key of ['prompt','weekly','comeback','summary','changes','quiet']) prefs[key]=d[key].checked
      if(prefs.on&&!prefs.prompt&&!prefs.summary&&!prefs.changes) return toast('Choose at least one notification')
      save({...cfg,reminders:prefs})
      close()
      if(native&&prefs.on&&!state.notifications) native.permission('notify')
      else toast(native?'Reminder settings saved':'Preview saved · Android only')
    }
  }
  function settingsRows(){
    const r=cfg.reminders
    return row('plan','calendar','Weekly plan',hasPlan?(current.carry?'Carry forward':'Fixed schedule'):'Set your workout split')+
      row('reminders','clock','Smart reminders',!r?.on?'Off':native&&!state.notifications?'Allow notifications':r.prompt===false?'Workout updates only':native?(state.due?'Next · '+stampTime(state.due):'Check schedule'):(r.adaptive?'Adaptive · ':'')+r.time+' · Preview')+
      row('widgets','home','Home screen widgets',native?plural(widgetCount('today')+widgetCount('week'),'widget')+' added':'This week and Today')+
      row('passport','pin','Gym passport',plural(stamps.length,'stamp'))+
      row('backup','download','Backup & restore',sandbox?'Switch to personal history to import':'Export or import local JSON')+
      (native?.updates?row('updates','download','Check for updates','Daily GitHub checks · Download settings'):'')
  }
  function handleFeature(action,value){
    switch(action){
      case 'plan':editPlan();break
      case 'stopplan':modal('Remove weekly plan?',`<p>Past workouts will stay in your history. New visits will have no planned workout.</p>${btn('clearplan','Remove plan','primary wide')}`);break
      case 'clearplan':save({...cfg,plans:revise(plans,Array(7).fill(''),false,today,byDay)});close();toast('Weekly plan removed');break
      case 'widgets':widgets();break
      case 'pin':{
        const result=document.querySelector('#widgetResult')
        result.textContent='Requesting widget…'
        window.tempoPinResult=ok=>{
          if(!result.isConnected || result.textContent.includes('added')) return
          result.textContent=ok?'Confirm on your home screen. If no prompt appears, use the steps below.':'Use the steps below to add this widget manually.'
        }
        native.pin(value)
        break
      }
      case 'refreshWidgets':{
        const ok=native.refreshWidgets()
        ctx.refresh()
        const installed=[...document.querySelectorAll('[data-installed]')].some(b=>parseInt(b.textContent,10)>0)
        document.querySelector('#widgetResult').textContent=!ok?'Refresh failed. Try adding the widget again.':
          installed?'Widgets refreshed.':'No widgets installed yet.'
        break
      }
      case 'allowNotify':native.permission('notify');break
      case 'testReminder':
        if(!state.notifications) native.permission('notify')
        document.querySelector('#testResult').textContent=!state.notifications?'Allow notifications, then try again.':
          native.testReminder()?'Test sent. Check your notification shade.':'Could not send. Check Android notification settings.'
        break
      case 'reminders':reminders();break
      case 'updates':native.updates();break
      case 'backup':backupModal();break
      case 'passport':gallery();break
      case 'stamp':{
        const s=stamps[+value]
        modal(s.name,`<small>First visit · ${dateLabel(s.first)}</small><p>${plural(s.visits.length,'visit')} · ${duration(s.mins)}</p>${btn('passport','All stamps','link')}${visitList(s.visits)}`)
        break
      }
      case 'milestones':
        modal('Time milestones',`<p>${duration(minutes)} total · ${duration(next*60-minutes)} until ${next} hours</p>
        <div class="awards">${[...milestones,{hours:next}].map(m=>`<div class="${m.day?'earned':''}">${icon('trophy',27)}<strong>${m.hours}h</strong><small>${m.day?dateLabel(m.day):'Next milestone'}</small></div>`).join('')}</div>`);break
      case 'returns':
        modal('Comeback tracker',`<p>Each first visit after seven or more full days away counts as a comeback.</p>
        <h2>${plural(returns.length,'comeback')}</h2>
        ${away>=7?'<p>'+away+' days away. Your next visit starts a comeback.</p>':''}
        ${[...returns].reverse().map(r=>row('day:'+r.day,'fire',dateLabel(r.day),'Back after '+r.gap+' days')).join('')}${btn('add','Log a visit','soft wide')}`);break
    }
  }
  return {daily,planCard,achievements,settingsRows,handleFeature,syncPanels}
}
