import {defaultSplit,matchSplit,splitSearch,splitSlots,library} from './splits.js'
import {icon} from './icons.js'

export function planDraft(selected,existing) {
  const initial=defaultSplit(selected.filter(Boolean).length)
  return {
    selected:[...selected],
    slots:existing?[...existing.slots]:splitSlots(initial,selected)
  }
}
export function builderMarkup(){
  return `<div class="splitbuilder">
    <button class="chooseSplit" type="button"><span class="badge">${icon('gym')}</span><span class="grow"><small>WORKOUT SPLIT</small><strong></strong></span><span class="browse">Browse ${icon('next',14)}</span></button>
    <div class="sessionRows"></div>
    <small>Tap a workout name to change it.</small>
  </div>`
}
export function mountBuilder(form,draft,days,esc,onChange) {
  const dialog=document.querySelector('#builder')
  const picker=form.querySelector('.chooseSplit')
  const container=form.querySelector('.sessionRows')
  const count=()=>draft.selected.filter(Boolean).length
  const heading=()=>{
    const training=draft.slots.map((s,i)=>draft.selected[i]?s.trim():'')
    picker.querySelector('strong').textContent=training.filter(Boolean).length===count()?
      matchSplit(training).name:'Design my own'
  }
  function paint(){
    heading()
    container.innerHTML=days.map((d,i)=>{
      return `<div class="sessionDay">
        <button type="button" aria-label="${d} training day" aria-pressed="${draft.selected[i]}" data-active="${i}">${d}</button>
        ${draft.selected[i]?`<input aria-label="${d} workout" name="slot" data-slot="${i}" value="${esc(draft.slots[i])}" required maxlength="48" placeholder="Workout name">`:'<small>Rest day</small>'}
      </div>`
    }).join('')
    container.querySelectorAll('[data-slot]').forEach(el=>el.oninput=()=>{
      draft.slots[el.dataset.slot]=el.value
      el.setCustomValidity('')
      heading()
    })
    container.querySelectorAll('[data-active]').forEach(el=>el.onclick=()=>{
      const i=+el.dataset.active
      if(draft.selected[i] && count()===1) return
      draft.selected[i]=!draft.selected[i]
      paint()
    })
    onChange(count())
  }
  if(!dialog.dataset.backdropBound){
    dialog.dataset.backdropBound='1'
    dialog.addEventListener('click',e=>{
      if(e.target!==dialog) return
      const r=dialog.getBoundingClientRect()
      if(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom) dialog.close()
    })
  }
  function popup(title,html){
    dialog.innerHTML=`<div class="between modalhead"><h2>${esc(title)}</h2><button type="button" aria-label="Close" class="round dismissBuilder">${icon('close')}</button></div>${html}`
    dialog.setAttribute('aria-label',title)
    dialog.querySelector('.dismissBuilder').onclick=()=>dialog.close()
    if(!dialog.open) dialog.showModal()
    dialog.scrollTop=0
  }
  function browse(query=''){
    popup('Split library',`<input type="search" class="filterSplits" aria-label="Search splits" placeholder="Search splits or muscles" value="${esc(query)}">
    <div class="libraryList"></div>`)
    const search=dialog.querySelector('input')
    const list=dialog.querySelector('.libraryList')
    function filter(){
      const matches=splitSearch(search.value,count())
      list.innerHTML=[true,false].map(fit=>{
        const items=matches.filter(t=>t.counts.includes(count())===fit)
        if(!items.length) return ''
        return `<h3>${fit?'Fits your '+count()+'-day week':'Other schedules'}</h3>`+items.map(t=>`<button type="button" class="splitChoice" data-split="${t.id}">
          <span class="grow"><strong>${esc(t.name)}</strong><small>${t.id==='custom'?'Start with blank workouts':esc(t.cycle.join(' · '))}</small></span>
          <span class="freq">${t.counts.length===7?'Flexible':t.counts.join('/')+' days'}</span></button>`).join('')
      }).join('')||'<p>No matches. Try a muscle name or choose Custom.</p>'
      list.scrollTop=0
      list.querySelectorAll('[data-split]').forEach(el=>el.onclick=()=>preview(library.find(t=>t.id===el.dataset.split),search.value))
    }
    search.oninput=filter
    filter()
  }
  function preview(t,query){
    const chosen=[...draft.selected]
    const isBlank=t.id==='custom'
    popup(t.name,`<small>${isBlank?'Name your workouts from scratch.':esc(t.cycle.join(' → '))}</small>
      <p>Choose ${t.counts.length===7?'your':t.counts.join(' or ')} training days. Tap a day to change it.</p>
      <div class="daypicker">${days.map((d,i)=>`<button data-pick="${i}" type="button">${d}<span></span></button>`).join('')}</div>
      <div class="previewWeek" aria-live="polite"></div>
      <button class="primary wide applySplit">Use this split</button><button class="link wide backLibrary">Back to library</button>`)
    const apply=dialog.querySelector('.applySplit')
    const buttons=dialog.querySelectorAll('[data-pick]')
    function update(){
      const n=chosen.filter(Boolean).length
      buttons.forEach((el,i)=>{
        el.setAttribute('aria-pressed',chosen[i])
        el.querySelector('span').innerHTML=chosen[i]?icon('check',17):'–'
      })
      apply.disabled=!t.counts.includes(n)
      dialog.querySelector('.previewWeek').innerHTML=apply.disabled?
        `<p>${n} selected. Choose ${t.counts.length===7?'at least one':t.counts.join(' or ')} to fit the full split.</p>`:
        splitSlots(t,chosen).map((name,i)=>chosen[i]?`<div><small>${days[i]}</small><b>${esc(name)||'Your workout'}</b></div>`:'').join('')
    }
    update()
    buttons.forEach((el,i)=>el.onclick=()=>{chosen[i]=!chosen[i];update()})
    apply.onclick=()=>{
      const slots=splitSlots(t,chosen)
      draft.selected=chosen
      draft.slots=slots
      dialog.close()
      paint()
    }
    dialog.querySelector('.backLibrary').onclick=()=>browse(query)
  }
  picker.onclick=()=>browse()
  paint()
  return ()=>{
    for(const input of container.querySelectorAll('[data-slot]')){
      if(!input.value.trim()){
        input.setCustomValidity('Add a workout or switch this day to rest')
        input.reportValidity()
        return null
      }
    }
    return {
      slots:draft.slots.map((s,i)=>draft.selected[i]?s.trim():'')
    }
  }
}
