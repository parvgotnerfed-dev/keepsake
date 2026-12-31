import {Problem,requireThat as check} from './data.mjs'
import {google,secret,digest,valid} from './identity.mjs'
export {KeepSake} from './account.mjs'

// 128px rendering of Android cover_fg_0 on icon_bg_0.
const iconPNG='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'
const json=(v,status=200,headers={})=>Response.json(v,{status,headers:{'cache-control':'no-store',...headers}})
const cookieName='__Host-ks'
const cookie=value=>cookieName+'='+value+'; Path=/; Max-Age=600; HttpOnly; Secure; SameSite=Lax'
const redirect=(url,browser)=>new Response(null,{status:303,headers:{
  location:String(url),'cache-control':'no-store','referrer-policy':'no-referrer',...(browser?{'set-cookie':cookie(browser)}:{})}})
const post=r=>check(r.method==='POST',405,'method_not_allowed')
async function input(r,form=false) {
  post(r)
  check(r.headers.get('content-type')?.split(';')[0].trim()===(form?'application/x-www-form-urlencoded':'application/json'),415,'invalid_content_type')
  const max=256*1024
  check(r.body && Number(r.headers.get('content-length')??0)<=max,413,'invalid_size')
  const reader=r.body.getReader(),decoder=new TextDecoder()
  let n=0,text=''
  for(;;){
    const {value,done}=await reader.read()
    if(done)break
    n+=value.byteLength
    check(n<=max,413,'invalid_size')
    text+=decoder.decode(value,{stream:true})
  }
  text+=decoder.decode()
  try {return form?Object.fromEntries(new URLSearchParams(text)):JSON.parse(text)}
  catch {check(false,400,'invalid_request')}
}
async function send(env,name,data) {
  const obj=env.ACCOUNTS.get(env.ACCOUNTS.idFromName(name))
  const response=await obj.fetch('https://internal/',{method:'POST',body:JSON.stringify(data)})
  const v=await response.json()
  check(response.ok,response.status,v?.error)
  return v
}
async function session(token) {
  const parts=typeof token==='string'?token.split('.'):[]
  check(parts.length===2&&parts.every(valid),401,'invalid_token')
  return {owner:parts[0],key:await digest(token)}
}
const clientId=uri=>digest('public:'+uri)
async function challenge(env,data) {
  const key=secret()
  await send(env,'flow:'+await digest(key),{op:'challenge',data})
  return key
}
async function take(env,key,type,browser) {
  check(valid(key))
  const hash=browser?await digest(browser):null
  return send(env,'flow:'+await digest(key),{op:'take',type,cookie:hash})
}
function consent(uri,csrf) {
  // Preserve Origin on form POSTs without sending the Google callback code or state as Referer.
  const host=new URL(uri).host
  return new Response(`<!doctype html><html lang="en"><meta charset=utf-8><meta name="viewport" content="width=device-width,initial-scale=1"><link rel="icon" href="/icon.png"><title>Connect KeepSake</title>
  <main style="max-width:30rem;margin:12vh auto;padding:1.5rem;font:18px/1.55 system-ui;color:#183831"><h1>Connect KeepSake</h1>
  <p>Allow <b>${host}</b> to read and change tasks, list and add public milestone titles, and change Lite mode and your skin?</p>
  <p>Your journal, vault, attachments and other settings stay private. Disconnect in KeepSake to revoke access.</p>
  <form action="/allow" method="post"><input type=hidden name=csrf value="${csrf}"><button style="padding:1em" name=decision value=yes>Allow access</button> <button style="padding:1em" name=decision value=no>Cancel</button></form></main></html>`,
  {headers:{'content-type':'text/html;charset=utf-8','content-security-policy':"default-src 'none'; img-src 'self'; style-src 'unsafe-inline'; frame-ancestors 'none'; form-action 'self' https://"+host+"; base-uri 'none'",'cache-control':'no-store','referrer-policy':'strict-origin','x-frame-options':'DENY'}})
}
async function route(r,e) {
  const u=new URL(r.url),base=e.ORIGIN,resource=base+'/mcp',path=u.pathname
  // Git deployments can finish before the operator has set runtime variables.
  // Refuse every request until the trusted origin and both credentials are present.
  check(base && e.GOOGLE_CLIENT_ID?.endsWith('.apps.googleusercontent.com') &&
    e.ANDROID_AUDIENCE?.endsWith('.apps.googleusercontent.com') && e.GOOGLE_CLIENT_SECRET,
    503,'configuration_required')
  check(u.origin===base && u.protocol==='https:' && !base.includes('REPLACE'),403,'invalid_host')
  if(path==='/'&&['GET','HEAD'].includes(r.method)){
    const page=`<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
    <title>KeepSake</title><link rel="icon" type="image/png" sizes="128x128" href="/icon.png">
    <link rel="apple-touch-icon" href="/apple-touch-icon.png"><meta property="og:title" content="KeepSake">
    <meta property="og:image" content="${base}/icon.png"><meta name="theme-color" content="#b53854">
    <main><img src="/icon.png" width="80" height="80" alt=""><h1>KeepSake</h1>
    <p>Use <code>${resource}</code> as your connector URL. Sign in with the Google account you connected in KeepSake.</p></main></html>`
    return new Response(r.method==='HEAD'?null:page,{headers:{'content-type':'text/html; charset=utf-8','content-security-policy':"default-src 'none'; img-src 'self'; frame-ancestors 'none'"}})
  }
  if(['/icon.png','/favicon.ico','/favicon.png','/apple-touch-icon.png','/logo.png'].includes(path)&&['GET','HEAD'].includes(r.method)){
    const bytes=Uint8Array.from(atob(iconPNG),c=>c.charCodeAt(0))
    return new Response(r.method==='HEAD'?null:bytes,{headers:{'content-type':'image/png',
      'access-control-allow-origin':'*','cross-origin-resource-policy':'cross-origin','content-length':String(bytes.length),'cache-control':'public, max-age=86400','x-content-type-options':'nosniff'}})
  }
  const q=Object.fromEntries(u.searchParams)
  const approved=uri=>typeof uri==='string' && uri.startsWith('https://') && !uri.includes('#') && e.REDIRECTS.split(',').includes(uri)
  const browser=r.headers.get('cookie')?.split('; ').find(x=>x.startsWith(cookieName+'='))?.slice(cookieName.length+1)
  if(path.startsWith('/.well-known/')) {
    if(path==='/.well-known/oauth-protected-resource/mcp'||path==='/.well-known/oauth-protected-resource')
      return json({resource,resource_name:'KeepSake',resource_logo_uri:base+'/icon.png',authorization_servers:[base],scopes_supported:['keepsake'],bearer_methods_supported:['header']})
    if(path==='/.well-known/oauth-authorization-server')
      return json({issuer:base,authorization_response_iss_parameter_supported:true,authorization_endpoint:base+'/authorize',token_endpoint:base+'/token',registration_endpoint:base+'/register',
        revocation_endpoint:base+'/revoke',response_types_supported:['code'],grant_types_supported:['authorization_code','refresh_token'],
        code_challenge_methods_supported:['S256'],token_endpoint_auth_methods_supported:['none'],scopes_supported:['keepsake']})
  }
  if(path==='/phone/challenge'){
    const a=await input(r)
    check(['login','erase'].includes(a?.action))
    return json({nonce:await challenge(e,{type:a.action,cookie:null})})
  }
  if(path==='/phone/login'||path==='/phone/erase'){
    const a=await input(r),action=path.split('/')[2]
    await take(e,a?.nonce,action)
    const owner=await google(a.token,e.ANDROID_AUDIENCE,a.nonce)
    if(action==='erase'){
      check(a.confirm==='ERASE_SERVER_ONLY'&&owner===a.owner,403,'account_mismatch')
      await send(e,owner,{op:'erase'})
      return json({erased:true})
    }
    if(a.owner)check(owner===a.owner,403,'account_mismatch')
    const token=owner+'.'+secret()
    const {generation}=await send(e,owner,{op:'login',key:await digest(token),generation:secret()})
    return json({owner,token,generation})
  }
  if(path==='/register'){
    const a=await input(r)
    check(Array.isArray(a?.redirect_uris)&&a.redirect_uris.length===1&&approved(a.redirect_uris[0]),400,'invalid_redirect_uri')
    const uri=a.redirect_uris[0]
    return json({client_id:await clientId(uri),redirect_uris:[uri],token_endpoint_auth_method:'none',
      grant_types:['authorization_code','refresh_token'],response_types:['code'],scope:'keepsake'},201)
  }
  if(path==='/authorize'){
    check(r.method==='GET'&&approved(q.redirect_uri)&&q.client_id===await clientId(q.redirect_uri))
    check(q.response_type==='code'&&q.code_challenge_method==='S256'&&valid(q.code_challenge))
    check((!q.scope||q.scope==='keepsake')&&(!q.resource||q.resource===resource)&&q.state?.length<=2048)
    const verifier=secret(),nonce=secret(),binding=secret()
    const state=await challenge(e,{type:'oauth',cookie:await digest(binding),nonce,verifier,
      grant:{client:q.client_id,uri:q.redirect_uri,challenge:q.code_challenge,state:q.state}})
    const url=new URL('https://accounts.google.com/o/oauth2/v2/auth')
    url.search=new URLSearchParams({client_id:e.GOOGLE_CLIENT_ID,redirect_uri:base+'/callback',response_type:'code',
      scope:'openid',state,nonce,prompt:'select_account',code_challenge:await digest(verifier),code_challenge_method:'S256'})
    return redirect(url,binding)
  }
  if(path==='/callback'){
    check(r.method==='GET'&&valid(browser)&&q.code)
    const state=await take(e,q.state,'oauth',browser)
    const googleResponse=await fetch('https://oauth2.googleapis.com/token',{method:'POST',redirect:'error',
      body:new URLSearchParams({client_id:e.GOOGLE_CLIENT_ID,client_secret:e.GOOGLE_CLIENT_SECRET,grant_type:'authorization_code',
        code_verifier:state.verifier,redirect_uri:base+'/callback',code:q.code})})
    check(googleResponse.ok,401,'google_login_failed')
    const owner=await google((await googleResponse.json()).id_token,e.GOOGLE_CLIENT_ID,state.nonce)
    const csrf=await challenge(e,{type:'consent',cookie:state.cookie,grant:state.grant,owner})
    return consent(state.grant.uri,csrf)
  }
  if(path==='/allow'){
    check(r.headers.get('origin')===base&&valid(browser),403,'invalid_origin')
    const a=await input(r,true)
    const {owner,grant}=await take(e,a.csrf,'consent',browser)
    const dest=new URL(grant.uri)
    dest.searchParams.set('state',grant.state)
    dest.searchParams.set('iss',base)
    if(a.decision==='yes'){
      const code=owner+'.'+secret()
      await send(e,owner,{op:'code',key:await digest(code),grant})
      dest.searchParams.set('code',code)
    }else dest.searchParams.set('error','access_denied')
    return redirect(dest)
  }
  if(path==='/token'||path==='/revoke'){
    const a=await input(r,true)
    if(path==='/revoke'){
      try{const {owner,key}=await session(a.token);await send(e,owner,{op:'revoke',key})}
      catch(err){if(err.status!==401)throw err}
      return new Response(null,{status:200})
    }
    check(!a.resource||a.resource===resource,400,'invalid_target')
    check(!a.scope||a.scope==='keepsake',400,'invalid_scope')
    const fresh=a.grant_type==='authorization_code'
    check(fresh||a.grant_type==='refresh_token',400,'unsupported_grant_type')
    if(fresh)check(/^[a-zA-Z0-9._~-]{43,128}$/.test(a.code_verifier))
    try{
      const {owner,key}=await session(fresh?a.code:a.refresh_token)
      const access=owner+'.'+secret(),refresh=owner+'.'+secret()
      await send(e,owner,{op:'exchange',key,type:fresh?'code':'refresh',client:a.client_id,uri:a.redirect_uri,
        challenge:fresh?await digest(a.code_verifier):null,access:await digest(access),refresh:await digest(refresh)})
      return json({access_token:access,token_type:'Bearer',expires_in:3600,refresh_token:refresh,scope:'keepsake'})
    }catch(err){if(err instanceof Problem)throw new Problem(400,'invalid_grant');throw err}
  }
  if(['/mcp','/phone/sync','/phone/disconnect'].includes(path)){
    const origin=r.headers.get('origin')
    check(!origin||origin===base,403,'invalid_origin')
    if(r.method==='GET'&&path==='/mcp'&&r.headers.has('authorization'))throw new Problem(405,'method_not_allowed')
    const {owner,key}=await session(r.headers.get('authorization')?.match(/^Bearer (\S+)$/i)?.[1])
    post(r)
    const op=path.split('/').at(-1)
    if(op==='mcp'){
      const version=r.headers.get('mcp-protocol-version')
      check(!version||['2025-11-25','2025-06-18','2025-03-26'].includes(version))
    }
    const result=await send(e,owner,{op,key,body:await input(r)})
    // Old clients reject new skin IDs. Deliver a compatible fallback to them.
    if(op==='sync'&&r.headers.get('X-KeepSake-Format')!=='3'){
      for(const row of [...result.items,...result.replies])
        if(row.kind==='setting'&&row.id==='skin'){
          if(row.value===13)row.value=4
          if(row.value===12&&r.headers.get('X-KeepSake-Format')!=='2')row.value=1
        }
    }
    if(op==='mcp'&&result?.result?.serverInfo){
      result.result.serverInfo.title='KeepSake'
      result.result.serverInfo.websiteUrl=base+'/'
      result.result.serverInfo.version='4.3.2'
      result.result.serverInfo.icons=[{src:base+'/icon.png',mimeType:'image/png',sizes:['128x128']}]
    }
    if(op==='mcp'&&result?.result?.tools){
      const icons=[{src:base+'/icon.png',mimeType:'image/png',sizes:['128x128']}]
      result.result.tools=result.result.tools.map(tool=>({...tool,icons}))
    }
    return result===null?new Response(null,{status:202}):json(result)
  }
  throw new Problem(404,'not_found')
}
export default {async fetch(r,e){
  try{return await route(r,e)}
  catch(err){
    const status=err instanceof Problem?err.status:500
    const headers=status===405?{allow:'POST'}:status===401&&new URL(r.url).pathname==='/mcp'?
      {'www-authenticate':'Bearer resource_metadata="'+e.ORIGIN+'/.well-known/oauth-protected-resource/mcp", scope="keepsake"'}:{}
    return json({error:status===500?'server_error':err.message},status,headers)
  }
}}
