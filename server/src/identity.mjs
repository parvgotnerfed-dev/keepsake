import {requireThat as check} from './data.mjs'
const enc=new TextEncoder()
const b64=b=>btoa(String.fromCharCode(...new Uint8Array(b))).replaceAll('+','-').replaceAll('/','_').replaceAll('=','')
export const secret=()=>b64(crypto.getRandomValues(new Uint8Array(32)))
export const digest=async s=>b64(await crypto.subtle.digest('SHA-256',enc.encode(s)))
export const valid=s=>typeof s==='string'&&/^[\w-]{43}$/.test(s)
const unpack=s=>Uint8Array.from(atob(s.replaceAll('-','+').replaceAll('_','/')),c=>c.charCodeAt(0))
const parse=s=>JSON.parse(new TextDecoder().decode(unpack(s)))
let keys=[],until=0
export async function google(token,aud,nonce) {
  try {
    const parts=token.split('.')
    check(parts.length===3 && valid(nonce) && aud?.endsWith('.apps.googleusercontent.com'))
    const [h,p,s]=parts,header=parse(h)
    check(header.alg==='RS256' && typeof header.kid==='string')
    if(Date.now()>=until) {
      const res=await fetch('https://www.googleapis.com/oauth2/v3/certs',{redirect:'error'})
      check(res.ok)
      keys=(await res.json()).keys
      const seconds=Number(res.headers.get('cache-control')?.match(/max-age=(\d+)/)?.[1]??60)
      until=Date.now()+Math.min(seconds,3600)*1000
    }
    const jwk=keys.find(k=>k.kid===header.kid&&k.kty==='RSA'&&k.use==='sig'&&k.alg==='RS256')
    const key=await crypto.subtle.importKey('jwk',jwk,{name:'RSASSA-PKCS1-v1_5',hash:'SHA-256'},false,['verify'])
    check(await crypto.subtle.verify('RSASSA-PKCS1-v1_5',key,unpack(s),enc.encode(h+'.'+p)))
    const claims=parse(p),now=Date.now()/1000
    check(['accounts.google.com','https://accounts.google.com'].includes(claims.iss))
    check(claims.aud===aud && claims.nonce===nonce)
    check(Number.isSafeInteger(claims.exp)&&claims.exp>now && Number.isSafeInteger(claims.iat)&&claims.iat<=now+60&&claims.iat>now-600)
    check(typeof claims.sub==='string'&&/^[\x21-\x7e]{1,255}$/.test(claims.sub))
    return digest('google:'+claims.sub)
  } catch {check(false,401,'invalid_google_identity')}
}
