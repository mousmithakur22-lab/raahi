// This origin is served exclusively from APK assets.
;(function(){
 const database=new Promise((resolve,reject)=>{
  const open=indexedDB.open('raahi-campuses',1)
  open.onupgradeneeded=()=>open.result.createObjectStore('campuses',{keyPath:'code'})
  open.onerror=()=>reject(open.error)
  open.onsuccess=()=>resolve(open.result)
 })
 async function transaction(mode,work){
  const db=await database
  return new Promise((resolve,reject)=>{
   const tx=db.transaction('campuses',mode)
   const op=work(tx.objectStore('campuses'))
   tx.oncomplete=()=>resolve(op.result)
   tx.onabort=()=>reject(tx.error)
  })
 }
 const get=code=>transaction('readonly',s=>s.get(code))
 const save=campus=>transaction('readwrite',s=>s.put(campus))
 const bytes=value=>new TextEncoder().encode(value)
 const hex=buf=>Array.from(new Uint8Array(buf),x=>x.toString(16).padStart(2,'0')).join('')
 const digest=async value=>hex(await crypto.subtle.digest('SHA-256',bytes(value)))
 const id=()=>crypto.randomUUID()
 async function hash(password,salt=id()){
  const key=await crypto.subtle.importKey('raw',bytes(password),'PBKDF2',false,['deriveBits'])
  const bits=await crypto.subtle.deriveBits({name:'PBKDF2',salt:bytes(salt),iterations:600000,hash:'SHA-256'},key,256)
  return salt+':'+hex(bits)
 }
 const directory=async()=> (await transaction('readonly',s=>s.getAll())).map(({code,name})=>({code,name}))
 const service=createCampusService({...sampleCampus,campus:campusTools(crypto),get,save,id,hash,digest,directory})
 const ready=service.initialize()
 let token
 window.offlineRequest=async payload=>{
  document.body.classList.add('loading')
  try{
   await ready
   if(payload.action==='login')payload.code=payload.code||'IITD-DEMO'
   const result=await service.request(payload,token,next=>{token=next})
   if(payload.action==='logout')token=null
   if(result)localStorage.setItem('lastCollege',result.code)
   return result
  }catch(error){
   if(error instanceof DOMException)throw error
   return {error:error.message}
  }finally{document.body.classList.remove('loading')}
 }
 window.androidBack=()=>{
  if($('popup').open){$('popup').close();return true}
  if(!data&&reg){reg=false;login();return true}
  if(data&&page!=='Explore'){go('Explore');return true}
  if(data&&$('map3d')?.childElementCount){explore();return true}
  if(data&&document.querySelector('input[type=search]')?.value){explore();return true}
  return false
 }
})()

const icons={
 Explore:'M3 5l6-2 6 2 6-2v16l-6 2-6-2-6 2zm6-2v16m6-14v16',
 Directions:'M12 2l10 10-10 10L2 12zM8 15v-4h8m-3-3 3 3-3 3',
 Exams:'M5 4h14v17H5zM9 2v4m6-4v4M5 9h14m-10 6 2 2 4-5',
 'Ask Raahi':'M4 4h16v13H9l-5 4zM8 9h8m-8 4h4',
 Manage:'M3 3h7v7H3zm11 0h7v7h-7zM3 14h7v7H3zm11 0h7v7h-7z',
 Account:'M16 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0M4 21v-2a8 6 0 0 1 16 0v2'
}
document.addEventListener('DOMContentLoaded',()=>{
 const root=document.getElementById('root')
 new MutationObserver(()=>{
  for(const button of root.querySelectorAll('nav button[data-tab]')){
   if(button.querySelector('svg'))continue
   button.insertAdjacentHTML('afterbegin',`<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-linejoin="round" stroke-linecap="round" stroke-width="1.8" aria-hidden="true"><path d="${icons[button.dataset.tab]}"/></svg>`)
   if(button.classList.contains('on'))button.setAttribute('aria-current','page')
  }
 }).observe(root,{childList:true})
})
