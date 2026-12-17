// Local emulator only. No real account or production token is used.
import assert from 'node:assert/strict'
const host=process.env.FIRESTORE_EMULATOR_HOST
assert.match(host||'',/^(127\.0\.0\.1|localhost):\d+$/)
const project='demo-tempo'
const url='http://'+host+'/v1/projects/'+project+'/databases/(default)/documents/users'
const encode=o=>Buffer.from(JSON.stringify(o)).toString('base64url')
async function check(owner,uid,expected,method='GET',verified=true){
  const now=Math.floor(Date.now()/1000)
  const token=encode({alg:'none',typ:'JWT'})+'.'+encode({sub:uid,user_id:uid,aud:project,
    iss:'https://securetoken.google.com/'+project,iat:now,exp:now+3600,email_verified:verified})+'.'
  const reply=await fetch(url+owner,{method,headers:uid?{Authorization:'Bearer '+token}:{},
    body:method==='PATCH'?JSON.stringify({fields:{schema:{integerValue:'1'},data:{stringValue:'{}'}}}):undefined})
  assert.equal(reply.status,expected,await reply.text())
}
await check('/alice','alice',200,'PATCH')
await check('/alice','alice',200)
await check('/alice','bob',403)
await check('/alice','bob',403,'PATCH')
await check('/alice','bob',403,'DELETE')
await check('/alice','alice',403,'GET',false)
await check('/alice','',403)
await check('','alice',403)
await check('/alice','alice',200,'DELETE')
console.log('Firestore owner and isolation checks passed')
