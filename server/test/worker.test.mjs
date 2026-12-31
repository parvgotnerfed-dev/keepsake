import {test} from 'node:test'
import assert from 'node:assert/strict'
import worker,{KeepSake} from '../src/worker.mjs'
import {storage} from './local.mjs'
import {digest,secret} from '../src/identity.mjs'

const base='https://worker.example',redirect='https://client.example/mcp/callback'
const db=new Map()
const env={ORIGIN:base,REDIRECTS:redirect,GOOGLE_CLIENT_ID:'web.apps.googleusercontent.com',
  ANDROID_AUDIENCE:'phone.apps.googleusercontent.com',GOOGLE_CLIENT_SECRET:secret(),
  ACCOUNTS:{idFromName:name=>name,get(name){
    if(!db.has(name))db.set(name,new KeepSake({storage:storage()}))
    return {fetch:(url,init)=>db.get(name).fetch(new Request(url,init))}
  }}}
const pair=await crypto.subtle.generateKey({name:'RSASSA-PKCS1-v1_5',hash:'SHA-256',modulusLength:2048,publicExponent:new Uint8Array([1,0,1])},true,['sign','verify'])
const jwk={...await crypto.subtle.exportKey('jwk',pair.publicKey),kid:'testing',use:'sig',alg:'RS256'}
const enc=a=>Buffer.from(JSON.stringify(a)).toString('base64url')
const now=Math.floor(Date.now()/1000)
async function jwt(sub,nonce,extra={}) {
  const raw=enc({alg:'RS256',kid:jwk.kid})+'.'+enc({iss:'https://accounts.google.com',aud:env.ANDROID_AUDIENCE,
    sub,email:'identical@example.com',nonce,iat:now,exp:now+600,...extra})
  const sig=await crypto.subtle.sign('RSASSA-PKCS1-v1_5',pair.privateKey,Buffer.from(raw))
  return raw+'.'+Buffer.from(sig).toString('base64url')
}
let googleToken
globalThis.fetch=async url=>{
  if(url==='https://www.googleapis.com/oauth2/v3/certs')return Response.json({keys:[jwk]})
  if(url==='https://oauth2.googleapis.com/token')return Response.json({id_token:googleToken})
  throw Error('Network not permitted')
}
function request(path,data,token,headers={}) {
  const form=data instanceof URLSearchParams
  return worker.fetch(new Request(base+path,{method:data?'POST':'GET',headers:{
    'content-type':form?'application/x-www-form-urlencoded':'application/json',
    ...(token?{authorization:'Bearer '+token}:{}),...headers},body:form?data:JSON.stringify(data)}),env)
}
const json=async (...args)=>(await request(...args)).json()
async function phone(sub,action='login',opts={},claims={}) {
  const {nonce}=await json('/phone/challenge',{action})
  const token=await jwt(sub,nonce,claims)
  return json('/phone/'+action,{token,nonce,...opts})
}
const rpc=(token,method,params)=>json('/mcp',{id:2,jsonrpc:'2.0',method,params},token)
const call=async(token,name,args)=> (await rpc(token,'tools/call',{name,arguments:args})).result?.structuredContent
async function oauth(sub) {
  const {client_id}=await json('/register',{redirect_uris:[redirect]})
  const verifier=secret(),state=secret()
  const query=new URLSearchParams({client_id,redirect_uri:redirect,state,code_challenge:await digest(verifier),response_type:'code',code_challenge_method:'S256',resource:base+'/mcp'})
  const login=await request('/authorize?'+query)
  const cookie=login.headers.get('set-cookie').split(';')[0]
  const g=new URL(login.headers.get('location')).searchParams
  googleToken=await jwt(sub,g.get('nonce'),{aud:env.GOOGLE_CLIENT_ID,email:'changed@example.com'})
  const path='/callback?code=test&state='+g.get('state')
  assert.equal((await request(path)).status,400)
  const page=await request(path,undefined,null,{cookie})
  assert.equal(page.headers.get('referrer-policy'),'strict-origin')
  const csrf=(await page.text()).match(/name=csrf value="([^"]+)"/)[1]
  assert.equal((await request(path,undefined,null,{cookie})).status,401)
  const form=new URLSearchParams({csrf,decision:'yes'})
  assert.equal((await request('/allow',form,null,{cookie,origin:'https://wrong.example'})).status,403)
  assert.equal((await request('/allow',form,null,{cookie,origin:'null'})).status,403)
  assert.equal((await request('/allow',form,null,{origin:base})).status,403)
  const back=await request('/allow',form,null,{cookie,origin:base})
  assert.equal(back.headers.get('referrer-policy'),'no-referrer')
  const dest=new URL(back.headers.get('location'))
  assert.equal(dest.searchParams.get('state'),state)
  assert.equal(dest.searchParams.get('iss'),base)
  const data={grant_type:'authorization_code',code:dest.searchParams.get('code'),client_id,redirect_uri:redirect,code_verifier:verifier}
  for(const bad of [{code_verifier:secret()},{client_id:secret()},{redirect_uri:base},{resource:'https://other.example/mcp'}])
    assert.equal((await request('/token',new URLSearchParams({...data,...bad}))).status,400)
  const tokens=await json('/token',new URLSearchParams(data))
  assert.ok(tokens.access_token)
  assert.equal((await request('/token',new URLSearchParams(data))).status,400)
  return {...tokens,client_id}
}
test('reject spoofed claims, invalid signatures, wrong audience/issuer, stale tokens and nonce reuse',async()=>{
  for(const claims of [{aud:'wrong'},{iss:'wrong'},{exp:now-1},{iat:now+700},{nonce:secret()},{sub:''}])
    assert.equal((await phone('A','login',{},claims)).error,'invalid_google_identity')
  const {nonce}=await json('/phone/challenge',{action:'login'})
  const token=await jwt('A',nonce)
  assert.equal((await request('/phone/login',{nonce,token:token.slice(0,-8)+'invalidA'})).status,401)
  assert.equal((await request('/phone/login',{nonce,token})).status,401)
})
test('discovery, consent, two accounts, revision safety, rotation and isolated erase',async()=>{
  const unauthorized=await request('/mcp',{})
  assert.match(unauthorized.headers.get('www-authenticate'),/oauth-protected-resource/)
  for(const suffix of ['','/mcp']){
    const info=await json('/.well-known/oauth-protected-resource'+suffix)
    assert.equal(info.resource,base+'/mcp')
    assert.equal(info.resource_name,'KeepSake')
    assert.equal(info.resource_logo_uri,base+'/icon.png')
  }
  assert.equal((await json('/.well-known/oauth-authorization-server')).issuer,base)
  assert.equal((await request('/register',{redirect_uris:['https://wrong.example']})).status,400)
  const a=await phone('a'),b=await phone('b')
  const first=await oauth('a'),second=await oauth('b')
  const x=first.access_token,y=second.access_token
  const info=(await rpc(x,'initialize',{})).result.serverInfo
  assert.equal(info.name,'KeepSake')
  assert.deepEqual(info.icons,[{src:base+'/icon.png',mimeType:'image/png',sizes:['128x128']}])
  assert.equal((await rpc(x,'tools/list',{})).result.tools.length,10)
  assert.equal((await request('/mcp',{jsonrpc:'2.0',method:'notifications/initialized'},x)).status,202)
  assert.equal((await request('/mcp',{},x,{origin:'https://bad.example'})).status,403)
  assert.equal((await request('/mcp',{},a.token)).status,401)
  assert.equal((await request('/phone/sync',{after:0,changes:[]},x)).status,401)
  const t=await call(x,'add_todo',{day:'2026-12-30',label:'A only'})
  assert.deepEqual((await call(y,'list_todos',{})).items,[])
  assert.equal((await rpc(y,'tools/call',{name:'delete_todo',arguments:{id:t.id,rev:t.rev}})).result.isError,true)
  assert.equal((await request('/mcp',{},b.owner+'.'+x.split('.')[1])).status,401)
  assert.equal((await phone('b','login',{owner:a.owner})).error,'account_mismatch')
  const sync=(token,changes=[])=>json('/phone/sync',{after:0,changes},token)
  assert.deepEqual((await sync(a.token)).items,[t])
  assert.deepEqual((await sync(b.token)).items,[])
  assert.equal((await sync(a.token,[{...t,done:true},{...t,html:'secret'}])).error,'invalid_request')
  assert.deepEqual((await sync(a.token)).items,[t])
  await sync(a.token,[{...t,done:true}])
  assert.equal((await call(x,'list_todos',{})).items[0].done,true)
  const refresh=new URLSearchParams({grant_type:'refresh_token',client_id:first.client_id,refresh_token:first.refresh_token})
  const rotated=await json('/token',refresh)
  assert.ok(rotated.access_token)
  assert.equal((await request('/token',refresh)).status,400)
  await call(y,'add_milestone',{day:t.day,title:'B only'})
  assert.equal((await phone('b','erase',{owner:a.owner,confirm:'ERASE_SERVER_ONLY'})).error,'account_mismatch')
  assert.equal((await phone('a','erase',{owner:a.owner})).error,'account_mismatch')
  assert.equal((await phone('a','erase',{owner:a.owner,confirm:'ERASE_SERVER_ONLY'})).erased,true)
  assert.equal((await request('/mcp',{},rotated.access_token)).status,401)
  assert.equal((await sync(a.token)).error,'invalid_token')
  const newA=await phone('a')
  assert.notEqual(newA.generation,a.generation)
  assert.deepEqual((await sync(newA.token)).items,[])
  assert.equal((await sync(b.token)).items[0].title,'B only')
  await json('/phone/disconnect',{},b.token)
  assert.equal((await request('/mcp',{},y)).status,401)
  const newB=await phone('b')
  assert.equal(newB.generation,b.generation)
  assert.equal((await sync(newB.token)).items[0].title,'B only')
})
test('phone to MCP and back, untrusted settings, journal injection, recoverable deletion and revocation',async()=>{
  const p=await phone('C'),{access_token:x}=await oauth('C')
  const todo={kind:'todo',id:crypto.randomUUID(),label:'New',day:'2026-12-30',done:false,deleted:false,rev:0}
  const m={kind:'milestone',id:crypto.randomUUID(),title:'Title only',day:todo.day,deleted:false,rev:0}
  const sync=(changes,after=0)=>json('/phone/sync',{after,changes},p.token)
  const initial=await sync([todo,m])
  assert.equal(initial.items.length,2)
  const t=(await call(x,'list_todos',{})).items[0]
  assert.equal(t.label,'New')
  assert.equal((await call(x,'list_milestones',{})).items[0].title,m.title)
  assert.equal((await sync([{...m,body:'MUST_NEVER_STORE'}])).error,'invalid_request')
  const settings=await call(x,'change_settings',{rev:0,skin:8})
  assert.equal(settings.value,8)
  assert.equal((await rpc(x,'tools/call',{name:'change_settings',arguments:{rev:0,vault:false}})).result.isError,true)
  assert.equal((await rpc(x,'tools/call',{name:'delete_server_data'})).result.isError,true)
  const del=await call(x,'delete_todo',{id:t.id,rev:t.rev})
  const delta=await sync([],settings.rev)
  assert.deepEqual(delta.items,[del])
  assert.equal(del.deleted,true)
  await sync([{...del,deleted:false}])
  assert.equal((await call(x,'list_todos',{})).items.length,1)
  const now=await sync([])
  assert.ok(!JSON.stringify(now).includes('MUST_NEVER_STORE'))
  await request('/revoke',new URLSearchParams({token:x}))
  assert.equal((await request('/mcp',{},x)).status,401)
})

test('Git deployment stays inactive until runtime configuration is complete',async()=>{
  for(const missing of ['ORIGIN','GOOGLE_CLIENT_ID','ANDROID_AUDIENCE','GOOGLE_CLIENT_SECRET']){
    const res=await worker.fetch(new Request(base+'/phone/challenge',{
      method:'POST',headers:{'content-type':'application/json'},body:'{"action":"login"}'
    }),{...env,[missing]:undefined})
    assert.equal(res.status,503)
    assert.deepEqual(await res.json(),{error:'configuration_required'})
  }
  const wrong=await worker.fetch(new Request('https://other.example/.well-known/oauth-authorization-server'),env)
  assert.equal(wrong.status,403)
})

test('the Android icon is public for MCP clients and favicon lookups',async()=>{
  for(const path of ['/icon.png','/favicon.ico']){
    const res=await request(path)
    assert.equal(res.status,200)
    assert.equal(res.headers.get('content-type'),'image/png')
    const bytes=Buffer.from(await res.arrayBuffer())
    assert.equal(bytes.subarray(0,8).toString('hex'),'89504e470d0a1a0a')
    assert.equal(bytes.readUInt32BE(16),128)
    assert.equal(bytes.readUInt32BE(20),128)
  }
})
test('connector discovery page and icon aliases',async()=>{
  const page=await (await request('/')).text()
  assert.match(page,/apple-touch-icon/)
  assert.match(page,/og:image/)
  for(const path of ['/favicon.png','/apple-touch-icon.png','/logo.png']){
    const res=await request(path)
    assert.equal(res.status,200)
    assert.equal(res.headers.get('access-control-allow-origin'),'*')
  }
})
