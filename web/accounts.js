export function accountUI({a,cfg,btn,logo,modal,save,close,toast,esc,native,refresh,icon}) {
  const find=s=>document.querySelector(s)
  const button=(id,label,style='link')=>btn('account:'+id,label,style+' wide')
  const feedback='<small class="authFeedback" role="status"></small>'
  const message=text=>{
    const output=find('#sheet .authFeedback')||find('main .authFeedback')
    if(output) output.textContent=text
    else toast(text)
  }
  window.accountResult=text=>{refresh();message(text)}
  function send(id,fields={}){
    message('Working…')
    native.account(id,JSON.stringify(fields))
  }
  function options(){
    return `<div class="authStack">
    ${a.guestVisits||a.guestPlan?`<label class="option migrate"><span>Copy my guest history<small>${a.guestVisits} ${a.guestVisits===1?'visit':'visits'} and your plan. Originals stay here. Existing account settings take priority.</small></span><input type="checkbox" id="copyGuest" role="switch"></label>`:''}
    ${button('google','Continue with Google','primary')}
    ${button('login','Sign in with email','soft')}
    ${button('register','Create an account')}
    <small>Verified accounts sync visits, gym names, profile and training settings. Your exact gym pin stays on this phone.</small>${feedback}</div>`
  }
  function gate(){
    if(find('#syncLabel')) find('#syncLabel').textContent=a.verified?a.cloud:'Verify your email to sync'
    if(a.guest || a.signed&&(a.synced||cfg.onboarded||cfg.plans?.length)) return false
    find('header').hidden=true
    if(!a.signed && find('.authStart')) return true
    find('main').innerHTML=`<article class="welcome authStart"><div class="between">${logo}<small>GYM TRACKER</small></div>
      <div class="introArt"><span>SHOW<br>UP.</span></div>
      ${a.signed?`<h1>${a.verified?'Restore your plan':'Check your inbox'}</h1>
      <p>${a.verified?esc(a.cloud):'Verify '+esc(a.email)+' to start syncing.'}</p>
      <div class="authStack">${button('sync',a.verified?'Retry sync':'I verified my email','primary')}
      ${!a.verified?button('verify','Resend verification','soft'):''}
      ${button('logout','Sign out')}${feedback}</div>`:
      `<h1>Make every visit count.</h1><p>Track your training and take your progress with you.</p>
      ${options()}${button('guest','Continue as guest')}`}</article>`
    return true
  }
  function row(){
    const name=cfg.profile?.name||a.name||a.email||'Your account',photo=cfg.profile?.photo||''
    const portrait=/^data:image\/jpeg;base64,[a-zA-Z0-9+/=]+$/.test(photo)?`<img src="${photo}" alt="">`:esc(Array.from(name)[0].toUpperCase())
    return btn('account:open',(a.signed?`<span class="avatar">${portrait}</span><span class="grow">${esc(name)}<small>${a.verified?esc(a.cloud):'Verify your email'}</small></span>`:'<span class="grow">Sign in or create account<small>Back up your progress</small></span>')+icon('next',18),'visit identity')
  }
  function profile(){
    modal('Edit profile',`<form id="profileForm">
      <label>Display name<input name="display" required maxlength="42" value="${esc(cfg.profile?.name||a.name||'')}"></label>
      <label>Profile picture<input type="file" accept="image/*"></label>
      <label><input type="checkbox" name="remove"> Remove photo</label>
      <button class="primary wide">Save profile</button></form>`)
    find('#profileForm').onsubmit=async e=>{
      e.preventDefault()
      const form=e.target,name=form.elements.display.value.trim(),file=form.querySelector('[type=file]').files[0]
      let photo=cfg.profile?.photo||''
      if(!name) return toast('Enter your name')
      if(form.elements.remove.checked) photo=''
      else if(file){
        try{
          const bitmap=await createImageBitmap(file)
          const canvas=document.createElement('canvas'),size=Math.min(bitmap.width,bitmap.height)
          canvas.width=canvas.height=144
          canvas.getContext('2d').drawImage(bitmap,(bitmap.width-size)/2,(bitmap.height-size)/2,size,size,0,0,144,144)
          bitmap.close()
          photo=canvas.toDataURL('image/jpeg',.8)
        }catch{return toast('Choose a readable image')}
      }
      if(!form.isConnected) return
      save({name,photo})
      close()
      toast('Profile saved')
    }
  }
  function action(id){
    const copy=!!find('#copyGuest')?.checked
    if(id==='open'){
      if(!a.signed) return modal('Save your progress',options())
      return modal('Your account',`<div class="authStack"><div class="deviceStatus">
        <strong>${esc(a.email)}</strong><small id="syncLabel">${a.verified?esc(a.cloud):'Verify your email to sync'}</small>
        ${a.verified?'':button('verify','Resend verification')}
        ${button('sync','Sync now')}</div>
        ${button('profile','Edit profile','soft')}
        ${(a.guestVisits||a.guestPlan)&&!a.imported?button('bring','Copy guest visits','soft'):''}
        ${feedback}${button('logout','Sign out') + button('remove','Delete account','danger')}</div>`)
    }
    if(id==='profile') return profile()
    if(id==='google') return send(id,{copy})
    if(['login','register','reset'].includes(id)){
      const reset=id==='reset',register=id==='register'
      const email=find('#accountForm input[type=email]')?.value||''
      modal(reset?'Reset password':register?'Create account':'Welcome back',`<form id="accountForm">
        <label>Email<input type="email" name="email" required autocomplete="email" value="${esc(email)}"></label>
        ${reset?'':`<label>Password<input type="password" name="password" required minlength="6" autocomplete="${register?'new':'current'}-password" placeholder="At least 6 characters"></label>`}
        ${copy&&!reset?'<small>Your guest history will be copied into this account.</small>':''}
        <button class="primary wide">${reset?'Send reset link':register?'Create account':'Sign in'}</button>
        ${id==='login'?button('reset','Forgot password?'):''}${feedback}</form>`)
      find('#accountForm').onsubmit=e=>{
        e.preventDefault()
        send(id,{...Object.fromEntries(new FormData(e.target)),copy})
      }
      return
    }
    if(id==='bring') return modal('Copy guest visits?',`<p>Merge ${a.guestVisits} guest visits into ${esc(a.email)}. Your local guest copy stays intact.</p>${button('import','Copy visits','primary')}${feedback}`)
    if(id==='remove'){
      modal('Delete account?',`<p>This permanently deletes your cloud record, sign-in and this account’s local data on this phone. Guest history stays separate.</p>
        <form id="deleteAccount"><label>Type DELETE to confirm<input required pattern="DELETE"></label>
        <button class="danger wide">Delete permanently</button>${feedback}</form>`)
      find('#deleteAccount').onsubmit=e=>{e.preventDefault();send('delete')}
      return
    }
    send(id)
  }
  return {gate,row,action}
}
