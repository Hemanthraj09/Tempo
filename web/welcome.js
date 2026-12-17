import {key} from './core.js'
import {logo,icon} from './icons.js'
import {revise} from './training.js'

import {builderMarkup,mountBuilder,planDraft} from './builder.js'
import {matchSplit,splitSlots,defaultSplit} from './splits.js'

export function welcome(root,{cfg,byDay,days,save,esc,native}) {
  let selected=days.map((_,i)=>i<3)
  let draft
  let carry=false
  const shell=(step,html)=>{
    root.innerHTML=`<article class="welcome"><div class="between">${logo}<small>SETUP &nbsp; 0${step} / 02</small></div>${html}</article>`
    window.scrollTo(0,0)
  }
  const firstStep=()=>{
    shell(1,`<div class="introArt"><span>YOUR<br>WEEK.</span></div>
      <h1>When do you train?</h1><p>Pick your gym days. The other days are for rest.</p>
      <div class="daypicker">${days.map((d,i)=>`<button aria-pressed="${selected[i]}" type="button" data-index="${i}">${d}<span>${selected[i]?icon('check',18):'–'}</span></button>`).join('')}</div>
      <div id="restInfo"></div><button class="primary wide" id="continuePlan">Choose your split ${icon('arrow')}</button>
      ${native?'':`<button class="link wide" data-do="switch">Explore demo history</button>`}`)
    const next=root.querySelector('#continuePlan')
    function reflect(){
      const n=selected.filter(Boolean).length
      const rest=days.filter((_,i)=>!selected[i])
      root.querySelector('#restInfo').innerHTML=`<b>${n} training day${n===1?'':'s'}</b><small>${n?rest.length?'Rest · '+rest.join(', '):'No scheduled rest days':'Pick at least one gym day'}</small>`
      next.disabled=!n
    }
    reflect()
    root.querySelectorAll('[data-index]').forEach(el=>el.onclick=()=>{
      const i=Number(el.dataset.index)
      selected[i]=!selected[i]
      el.setAttribute('aria-pressed',String(selected[i]))
      el.querySelector('span').innerHTML=selected[i]?icon('check',18):'–'
      reflect()
    })
    next.onclick=secondStep
  }
  const secondStep=()=>{
    if(!draft) draft=planDraft(selected)
    else if(draft.selected.some((v,i)=>v!==selected[i])){
      const previous=matchSplit(draft.slots)
      if(previous.id!=='custom'){
        const n=selected.filter(Boolean).length
        draft.slots=splitSlots(previous.counts.includes(n)?previous:defaultSplit(n),selected)
      }
      draft.selected=[...selected]
    }
    shell(2,`<h1>Build your split</h1>
      <p>We’ll match each visit to the workout planned for that day.</p>
      <form id="newPlan">
        ${builderMarkup()}
        <div><label class="option"><span>Carry missed workouts forward</span><input type="checkbox" role="switch" name="carry" ${carry?'checked':''}></label>
        <small id="carryInfo"></small></div>
        <button class="primary wide"><span id="startLabel"></span> ${icon('arrow')}</button>
        <button class="link wide" type="button" id="backDays">Change training days</button>
      </form>`)
    const form=root.querySelector('#newPlan')
    const collect=mountBuilder(form,draft,days,esc,n=>{
      root.querySelector('#startLabel').textContent='Start my '+n+'-day plan'
    })
    const explain=()=>{
      carry=form.elements.carry.checked
      root.querySelector('#carryInfo').textContent=carry?'If you miss a session, do it on your next gym day and shift the split forward. Rest days stay fixed.':'If you miss a session, skip it and keep the schedule above.'
    }
    form.elements.carry.onchange=explain
    explain()
    root.querySelector('#backDays').onclick=()=>{selected=[...draft.selected];firstStep()}
    form.onsubmit=e=>{
      e.preventDefault()
      const result=collect()
      if(!result) return
      const goal=draft.selected.filter(Boolean).length
      save({...cfg,goal,plans:revise([],result.slots,carry,key(new Date()),byDay),onboarded:true})
    }
  }
  firstStep()
}
