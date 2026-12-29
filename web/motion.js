// Only animate transforms, and only when a pointer or scroll is moving.
export function motion(native){
  const reduce=matchMedia('(prefers-reduced-motion: reduce)')
  const coarse=matchMedia('(pointer: coarse)')
  const menu=document.querySelector('#context')
  const tap=kind=>native?.feedback?.(kind)
  document.addEventListener('click',e=>{
    const b=e.target.closest('button')
    if(b && !b.disabled && b.type!=='submit') tap('pick')
  },true)
  document.addEventListener('change',e=>{
    if(e.target.matches('select,input[type=checkbox]')) tap('pick')
  })
  document.addEventListener('submit',e=>{
    if(e.target.checkValidity()) tap('confirm')
  },true)
  function dismiss(){
    if(!menu.open) return false
    menu.close()
    menu.replaceChildren()
    return true
  }
  function popup(trigger,html){
    dismiss()
    const rect=trigger.getBoundingClientRect()
    menu.innerHTML=html
    menu.showModal()
    const w=menu.offsetWidth,h=menu.offsetHeight
    const center=rect.left+rect.width/2
    const x=Math.max(8,Math.min(innerWidth-w-8,rect.right-w))
    const above=rect.bottom+h+14>innerHeight && rect.top>h+10
    const y=Math.max(8,Math.min(innerHeight-h-8,above?rect.top-h-5:rect.bottom+5))
    Object.assign(menu.style,{top:y+'px',left:x+'px',transformOrigin:(center-x)+'px '+(rect.top+rect.height/2-y)+'px'})
    if(!reduce.matches) menu.animate([{opacity:0,transform:'scale(.64)'},{opacity:1,transform:'scale(1)'}],{duration:165,easing:'cubic-bezier(.2,.85,.25,1)'})
  }
  menu.addEventListener('click',e=>{if(e.target===menu||e.target.closest('button')) dismiss()})
  menu.addEventListener('cancel',e=>{e.preventDefault();dismiss()})
  menu.addEventListener('keydown',e=>{
    if(!['ArrowDown','ArrowUp'].includes(e.key)) return
    e.preventDefault()
    const items=[...menu.querySelectorAll('button')]
    items[(items.indexOf(document.activeElement)+(e.key==='ArrowDown'?1:-1)+items.length)%items.length].focus()
  })
  window.addEventListener('resize',dismiss)

  let card,prevX,prevY,prevT,frame=0,stopTimer
  const bound=n=>Math.min(4,Math.max(-4,n))
  function settle(){
    clearTimeout(stopTimer)
    cancelAnimationFrame(frame)
    frame=0
    if(card) card.style.removeProperty('transform')
    card=null
  }
  function tilt(el,vx,vy){
    if(card!==el) settle()
    if(frame || !el) return
    card=el
    frame=requestAnimationFrame(()=>{
      el.style.transform=`perspective(900px) rotateX(${bound(-vy*3)}deg) rotateY(${bound(vx*3)}deg)`
      frame=0
    })
    clearTimeout(stopTimer)
    stopTimer=setTimeout(settle,110)
  }
  document.addEventListener('pointermove',e=>{
    if(reduce.matches) return
    const el=e.target.closest('.poster,.replay,.stamp,.introArt')
    const dt=e.timeStamp-prevT
    if(!el) {if(card) settle()}
    else if(dt>0 && dt<100) tilt(el,(e.clientX-prevX)/dt,(e.clientY-prevY)/dt)
    prevX=e.clientX;prevY=e.clientY;prevT=e.timeStamp
  },{passive:true})
  let lastScroll=scrollY,lastTime=performance.now()
  window.addEventListener('scroll',()=>{
    const t=performance.now(),dy=scrollY-lastScroll,dt=t-lastTime
    lastScroll=scrollY;lastTime=t
    if(reduce.matches || dt>100 || dt<=0 || !coarse.matches || document.hidden || frame || Math.abs(dy)>innerHeight/3) return
    const el=document.elementFromPoint(innerWidth/2,innerHeight*.43)?.closest('.poster,.replay,.introArt')
    if(el) tilt(el,0,dy/dt)
  },{passive:true})
  document.addEventListener('pointercancel',settle)
  document.addEventListener('visibilitychange',()=>{if(document.hidden) settle()})
  reduce.addEventListener?.('change',settle)
  return {popup,dismiss}
}

// The first WebView navigation carries a one-shot flag. Account reloads reuse the clean URL.
export function launchLogo(el,native){
  const launch=location.hash==='#launch'
  if(native && launch) history.replaceState(null,'',location.pathname+location.search)
  if((native && !launch) || document.hidden || matchMedia('(prefers-reduced-motion: reduce)').matches){
    el.remove()
    return
  }
  function finish(){
    clearTimeout(fallback)
    document.removeEventListener('visibilitychange',finish)
    el.remove()
  }
  const fallback=setTimeout(finish,1200)
  document.addEventListener('visibilitychange',finish)
  el.addEventListener('animationend',event=>{
    if(event.target===el) finish()
  })
  el.classList.add('play')
}

// Remove the map placeholder when the first tiles are ready.
export function handoff(el){
  if(!el || el.dataset.done) return
  el.dataset.done='true'
  if(matchMedia('(prefers-reduced-motion: reduce)').matches) el.remove()
  else el.animate([{opacity:1},{opacity:0}],{duration:160,easing:'ease-out'}).finished.then(()=>el.remove())
}
