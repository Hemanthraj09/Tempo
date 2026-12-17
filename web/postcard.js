import {duration} from './core.js'

// Render only when sharing. No location, visit timestamps, or gym names leave the app.
export async function postcard(label,data,unit,chart,report) {
  const art=new Image()
  art.src='media/tempo.webp'
  await Promise.all([art.decode(),document.fonts.load('800 180px Display'),document.fonts.ready])
  const canvas=document.createElement('canvas')
  canvas.width=1080
  canvas.height=1350
  const c=canvas.getContext('2d')
  const ink='#191a18', orange='#fc5027', purple='#c6b7ff'
  function block(x,y,w,h,fill) {
    c.fillStyle=fill
    c.fillRect(x,y,w,h)
  }
  function text(value,x,y,size,fill=ink,font='DM',limit=960) {
    c.fillStyle=fill
    c.font='800 '+size+'px '+font
    c.fillText(value,x,y,limit)
  }
  block(0,0,1080,1350,ink)
  c.drawImage(art,0,0,1080,470)
  text('Tempo',56,84,54)
  if(unit==='year') text(label,50,305,185,ink,'Display')
  else {
    text(unit.toUpperCase(),50,250,128,ink,'Display',365)
    text(label,56,310,42,ink,'DM',360)
  }
  text('REPLAY',59,390,68)
  text('MY '+unit.toUpperCase()+' IN MOTION',60,565,36,purple)
  text(report?.fraction??data.days.size,55,765,report?152:190,'white','Display',415)
  text(report?.possible?'SCHEDULED DAYS':'GYM DAYS',60,828,34,purple)
  text(duration(data.mins).toUpperCase(),511,765,144,'white','Display',508)
  text('AT THE GYM',518,828,34,purple)
  if(report){
    text('Most missed · '+report.missed,60,886,31,'white','DM',954)
    text(report.possible?data.days.size+' gym days overall · '+report.extra+' outside the plan':'No scheduled days',60,1310,28,purple)
  }
  const max=Math.max(1,...chart.values)
  const step=970/chart.values.length
  chart.values.forEach((count,i)=>{
    const x=60+step*i
    const height=270*count/max
    block(x,918,step*.78,270,'#333432')
    block(x,1188-height,step*.78,height,count===max?orange:purple)
    text(chart.labels[i],x+step*.16,1251,unit==='month'?23:36,'white')
  })
  return canvas.toDataURL('image/jpeg',.92)
}
