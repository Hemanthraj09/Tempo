import {chromium} from 'playwright-core'
import {pathToFileURL} from 'node:url'
import assert from 'node:assert/strict'
const browser=await chromium.launch({channel:'chrome'})
try {
  const p=await browser.newPage({viewport:{width:360,height:780},reducedMotion:'reduce'})
  p.setDefaultTimeout(4000)
  const errors=[]
  p.on('pageerror',e=>errors.push(e.message))
  await p.clock.setFixedTime(new Date(2026,11,14,12))
  await p.goto(pathToFileURL('dist/Tempo.html').href)
  await p.click('#continuePlan')
  await p.click('.chooseSplit')
  await p.click('[data-split=custom]')
  await p.click('.applySplit')
  for(const [i,name] of ['Chest & Triceps','Row day','Quads'].entries())
    await p.fill('[data-slot="'+i+'"]',name)
  await p.click('#newPlan .primary')
  await p.reload()
  await p.click('.planstrip')
  assert.equal(await p.inputValue('#planner [data-slot="0"]'),'Chest & Triceps')
  await p.click('#sheet .modalhead button')
  await p.click('nav [data-do=settings]')
  await p.click('[data-do=mode]')
  await p.click('[data-do=switch]')
  await p.click('.replay')
  assert.match(await p.locator('.storybody').innerText(),/161\/214/)
  for(let i=0;i<4;i++) await p.click('.story .primary')
  const download=p.waitForEvent('download')
  await p.click('.story .primary')
  assert.equal((await download).suggestedFilename(),'Tempo-Replay-2026.jpg')
  assert.deepEqual(errors,[])
  console.log('Standalone custom split, saved workout names, attendance and JPEG export passed')
} finally {
  await browser.close()
}
