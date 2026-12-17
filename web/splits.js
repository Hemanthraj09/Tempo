// Weekly session templates. Frequencies describe how the outline fits a calendar.
// See docs/splits.md for sources and Tempo variations.
const pairs=['Chest + Triceps','Back + Biceps','Legs + Shoulders']
const arnold=['Chest + Back','Shoulders + Arms','Legs + Calves']
const ppl=['Push','Pull','Legs']
const ul=['Upper','Lower']
export const library=[
  ['ppl','Push / Pull / Legs',ppl,[3,6],'PPL chest shoulders triceps back biceps'],
  ['pairs','Two muscles a day',pairs,[3,6],'classic pairs chest triceps back biceps'],
  ['pairs4','Two muscles a day · 4 days',[...pairs.slice(0,2),'Shoulders + Abs','Legs + Calves'],[4]],
  ['upper','Upper / Lower',ul,[2,4,6]],
  ['full','Full body',['Full body'],[1,2,3,4,5,6,7]],
  ['fullab','Full body A / B',['Full body A','Full body B'],[2,4,6]],
  ['pushpull','Push / Pull',['Push + Quads','Pull + Hamstrings'],[2,4,6],'whole body'],
  ['ulf','Upper / Lower / Full body',[...ul,'Full body'],[3],'ULF'],
  ['opposing','Opposing muscle groups',['Chest + Back','Biceps + Triceps','Quads + Hamstrings','Shoulders + Core'],[4],'antagonist antagonistic'],
  ['cross','Cross-paired arms',['Chest + Biceps','Back + Triceps','Legs + Shoulders'],[3,6]],
  ['torso','Torso / Limbs',['Chest + Back + Shoulders','Legs + Arms'],[2,4,6]],
  ['bodypart','One muscle group a day',['Chest','Back','Legs','Shoulders','Arms'],[5],'body part bro split'],
  ['arnold','Arnold split',arnold,[6]],
  ['ppla','PPL × Arnold',[...ppl,...arnold],[6]],
  ['pplul','PPL + Upper / Lower',[...ppl,...ul],[5],'PPLUL'],
  ['ulppl','Upper / Lower + PPL',[...ul,...ppl],[5],'ULPPL'],
  ['pplfull','PPL + Full body',[...ppl,'Full body'],[4]],
  ['ulplus','Upper / Lower + Arms',[...ul,...ul,'Arms + Core'],[5]],
  ['phul','PHUL · Power & hypertrophy',['Upper power','Lower power','Upper hypertrophy','Lower hypertrophy'],[4]],
  ['phat','PHAT · Power & hypertrophy',['Upper power','Lower power','Back + Shoulders','Lower hypertrophy','Chest + Arms'],[5]],
  ['big3','Big three · Lift focus',['Squat focus','Bench press focus','Deadlift focus'],[3],'powerlifting SBD'],
  ['four','Four main lifts',['Squat focus','Bench press focus','Deadlift focus','Overhead press focus'],[4],'strength'],
  ['hybrid','Strength + cardio',['Full body A','Cardio','Full body B','Cardio'],[4],'hybrid'],
  ['custom','Design my own',[''],[1,2,3,4,5,6,7],'blank custom']
].map(([id,name,cycle,counts,keywords=''])=>({id,name,cycle,counts,keywords}))

export function assignDays(selected,pattern) {
  let i=0
  return selected.map(on=>on?pattern[i++%pattern.length]:'')
}
export function splitSlots(template,selected) {
  if(!template.counts.includes(selected.filter(Boolean).length)) throw Error('Select a supported number of training days')
  return assignDays(selected,template.cycle)
}
export function defaultSplit(n) {
  const id=({2:'upper',3:'ppl',4:'upper',5:'pplul',6:'ppl'})[n]||'full'
  return library.find(t=>t.id===id)
}
export function matchSplit(slots) {
  const active=slots.filter(Boolean)
  return library.find(t=>t.counts.includes(active.length)&&active.every((s,i)=>s===t.cycle[i%t.cycle.length]))||library[library.length-1]
}
export function splitSearch(query,n) {
  const tokens=query.toLowerCase().split(/[^a-z0-9]+/).filter(Boolean)
  return library.filter(t=>tokens.every(word=>[t.name,...t.cycle,t.keywords].join(' ').toLowerCase().includes(word)))
    .sort((a,b)=>Number(b.counts.includes(n))-Number(a.counts.includes(n)) ||
      Number(b.id==='custom')-Number(a.id==='custom'))
}
