let destination,origin,disposeScene=()=>{},stream
const options=(items,label,value)=>items.map(o=>`<option value="${esc(o.id)}" ${value===o.id?'selected':''}>${esc(label(o))}</option>`).join('')
const pick=(key,title,list)=>`<label>${title}<select name="${key}" required>${list}</select></label>`
const roomLabel=r=>building(r.building).shortCode+' · '+r.no+' · '+r.name
const roomsList=value=>options(data.rooms,roomLabel,value)
const buildingsList=()=>options(data.buildings,b=>b.name,selected)
const hidden=id=>`<input type=hidden name=id value="${esc(id)}">`
function modal(title,content){
 const d=$('popup')
 d.innerHTML=`<button style="float:right" onclick="$('popup').close()">Close</button><h2>${esc(title)}</h2><p id=popupError role=alert></p>${content}`
 if(!d.open)d.showModal()
}
$('popup').onclose=()=>{stream?.getTracks().forEach(t=>t.stop());stream=null;$('popup').replaceChildren()}
function recover(){
 if(!$('college').value)return tell('Select your college first')
 modal('Reset password',form('recover','<label>College name<select name=code required>'+ $('college').innerHTML+'</select></label>'+identity()+input('key','One-time recovery code')+input('password','New password · 10+ characters','password'),'Reset password')+'<p>Lost your recovery code? Contact your college administrator.</p>')
 $('popup').querySelector('[name=code]').value=$('college').value
}
function accountPage(){
 $('body').innerHTML=`<article><h2>${esc(data.name)}</h2><p>${esc(data.user)}</p>${data.code==='IITD-DEMO'?'<p>Shared demo accounts have fixed credentials.</p>':form('recoveryKey','<h3>Password recovery</h3><p>Keep this code separate from your password.</p>'+input('password','Current password','password'),'Generate recovery code')}</article>`
}
function removeItem(action,id){
 if(confirm('Remove this item? This cannot be undone.'))send(action,{id})
}
function tools(){
 $('body').insertAdjacentHTML('afterbegin',`<article><h2>Campus directory</h2><button class=primary onclick="mapEditor()">${data.campusMap?'Edit campus map':'Upload campus map'}</button>
 <div class=toolbox><button onclick="editBuilding()">Edit buildings</button><button class=primary onclick="newRoom()">Add room</button><button onclick="editRoom()">Edit rooms</button>
 <button onclick="paths()">Walking paths</button><button onclick="uploadPlan()">Floor plans</button>
 <button onclick="roomQR()">Room QR</button><button onclick="resetStudent()">Students (${data.students.length})</button></div>
 <small>${data.buildings.length} buildings · ${data.rooms.length} locations · ${data.edges.length} paths · ${data.plans.length} floor plans</small></article>`)
}
function mapEditor(){
 const pins=data.buildings.map(b=>({id:b.id,name:b.name,label:b.shortCode,x:+b.mapX,y:+b.mapY}))
 modal('Campus map',`<form id=mapForm>
 <label>Upload a campus map (JPG or PNG, up to 12 MB)<input type=file accept="image/jpeg,image/png" id=mapFile></label>
 <input type=hidden name=image>
 <p>Choose a building or enter a new name, then tap its location on the map. Repeat for each building.</p>
 <label>Building<select id=pinSelect></select></label>
 <div id=newPin class=row><label>Building name<input id=pinName maxlength=160></label><label>Map label (optional)<input id=pinLabel maxlength=14></label></div>
 <div id=board class=mapSheet><img alt="Campus map preview" id=mapPreview><div id=markers></div></div>
 <p id=mapStatus role=status></p>
 <small>All visitors can see this image. Add rooms and verified walking paths separately in Manage.</small>
 <div class=toolbox><button type=button id=undoPin>Undo last pin</button><button class=primary id=publishMap>Publish campus map</button></div></form>`)
 const f=$('mapForm'),select=$('pinSelect'),img=$('mapPreview'),history=[]
 const error=msg=>$('popupError').textContent=msg
 function draw(index=select.value){
  select.innerHTML='<option value="">+ New building</option>'+pins.map((p,i)=>`<option value="${i}">${esc(p.name)}</option>`).join('')
  select.value=index
  $('newPin').hidden=index!==''
  $('markers').innerHTML=pins.map((p,i)=>`<span class="pin ${String(i)===index?'active':''}" style="left:${p.x/10}%;top:${p.y/10}%">${esc(p.label)}</span>`).join('')
  $('undoPin').disabled=!history.length
  $('board').hidden=!f.image.value
  $('publishMap').disabled=!f.image.value
  $('mapStatus').textContent=f.image.value?pins.length+' buildings · Check all positions before publishing.':'Choose an image to start.'
 }
 f.image.value=data.campusMap||''
 if(data.campusMap)img.src=data.campusMap
 select.onchange=()=>draw()
 $('mapFile').onchange=async e=>{
  if(!e.target.files.length)return
  error('');$('publishMap').disabled=true
  e.target.disabled=true
  await compress(e.target)
  e.target.disabled=false
  if(f.isConnected)draw()
 }
 img.onclick=e=>{
  const rect=img.getBoundingClientRect()
  const x=Math.round(1000*(e.clientX-rect.left)/rect.width),y=Math.round(1000*(e.clientY-rect.top)/rect.height)
  error('')
  if(select.value===''){
   const name=$('pinName').value.trim()
   if(!name){$('pinName').focus();return error('Enter a building name before placing its pin.')}
   const label=$('pinLabel').value.trim()||name.slice(0,14)
   if(pins.some(p=>p.label.toLowerCase()===label.toLowerCase()))return error('Choose a different map label.')
   history.push(null);pins.push({name,label,x,y})
   $('pinName').value=$('pinLabel').value=''
  }else{
   const i=+select.value
   history.push({i,previous:pins[i]});pins[i]={...pins[i],x,y}
  }
  draw('')
 }
 $('undoPin').onclick=()=>{
  const last=history.pop()
  if(last)pins[last.i]=last.previous
  else pins.pop()
  draw('')
 }
 f.onsubmit=async e=>{
  e.preventDefault();e.stopPropagation()
  if(select.value===''&&$('pinName').value.trim())return error('Tap the map to place this building first.')
  $('publishMap').disabled=true
  await send('campusMap',{image:f.image.value,pins})
  if(f.isConnected)$('publishMap').disabled=false
 }
 draw('')
}
function newRoom(){
 if(!data.buildings.length)return tell('Add a building first')
 const fields=pick('building','Building',buildingsList())+
  input('no','Room number')+input('name','Room name')+input('floor','Floor (ground = 0)','number','0')+
  pick('type','Room type',['CLASSROOM','LAB','LIBRARY','OFFICE','WASHROOM','GATE','CAFETERIA','STAIRS','ELEVATOR','CORRIDOR','PARKING','OTHER'].map(t=>'<option>'+t+'</option>').join(''))+
  input('capacity','Seat capacity','number','0')+'<label>Faculty (optional)<input name=faculty></label>'
 modal('Add room',form('singleRoom',fields,'Publish room'))
 $('popup').querySelector('form').onsubmit=e=>{
  e.preventDefault();e.stopPropagation()
  const v=Object.fromEntries(new FormData(e.target))
  const fields=[v.no,v.name,v.floor,v.type,v.capacity,v.faculty]
  if(fields.some(s=>s.includes(','))){$('popupError').textContent='Remove commas from the room details.';return}
  send('rooms',{building:v.building,csv:fields.join(',')})
 }
}
function resetStudent(){
 modal('Reset student access',form('resetStudent',pick('roll','Student roll',options(data.students.map(id=>({id})),x=>x.id))+input('password','New password · 10+ characters','password'),'Reset and sign out student'))
}
function editBuilding(id=building(selected)?.id||data.buildings[0]?.id){
 const b=building(id)
 if(!b)return tell('Add a building first')
 modal('Building details',`<select onchange="editBuilding(this.value)">${options(data.buildings,x=>x.name,id)}</select>`+
 form('editBuilding',hidden(id)+input('name','Name','text',b.name)+input('shortCode','Map label','text',b.shortCode)+input('x','Horizontal %','number',b.mapX/10)+input('y','Vertical %','number',b.mapY/10)+
 `<label>Latitude<input name=lat type=number step=any value="${esc(b.osmLat)}"></label><label>Longitude<input name=lon type=number step=any value="${esc(b.osmLon)}"></label>`,'Save building')+`<button onclick="removeItem('deleteBuilding','${id}')">Delete building</button>`)
 for(const el of $("popup").querySelectorAll("[name=x],[name=y]"))el.step="any"
}
function editRoom(id=data.rooms[0]?.id){
 const r=room(id)
 if(!r)return tell('Add a room first')
 modal('Room details',`<select onchange="editRoom(this.value)">${roomsList(id)}</select>`+
 form('editRoom',hidden(id)+input('name','Room name','text',r.name)+input('no','Number','text',r.no)+input('floor','Floor','number',r.floor)+input('capacity','Capacity','number',r.capacity)+input('type','Type','text',r.type)+`<label>Faculty<input name=faculty value="${esc(r.faculty)}"></label>`,'Save room')+`<button onclick="removeItem('deleteRoom','${id}')">Delete room</button>`)
}
function paths(){
 modal('Walking paths',form('edge',pick('a','From',roomsList())+pick('b','To',roomsList())+input('m','Distance in metres','number')+'<label><input type=checkbox name=accessible> Step-free</label>','Add verified path')+
 data.edges.map(e=>`<p>${esc(room(e.a).name)} ↔ ${esc(room(e.b).name)} · ${e.m} m <button onclick="removeItem('deleteEdge','${e.id}')">Remove</button></p>`).join(''))
}
function uploadPlan(){
 modal('Floor plan',form('plan',pick('building','Building',buildingsList())+input('floor','Floor','number')+`<input type=file required accept="image/png,image/jpeg" onchange="compress(this)"><input name=image type=hidden><img alt="" id=preview>`,'Publish floor plan'))
}
async function compress(el){
 const f=el.form
 f.image.value=''
 try{
  const file=el.files[0]
  if(!file||file.size>12000000)throw Error()
  const img=await createImageBitmap(file)
  const canvas=document.createElement('canvas'),k=Math.min(1,1500/Math.max(img.width,img.height))
  canvas.width=img.width*k;canvas.height=img.height*k
  const ctx=canvas.getContext('2d')
  ctx.fillStyle='white';ctx.fillRect(0,0,canvas.width,canvas.height);ctx.drawImage(img,0,0,canvas.width,canvas.height);img.close()
  for(const quality of [.82,.68,.5,.35]){
   f.image.value=canvas.toDataURL('image/jpeg',quality)
   if(f.image.value.length<1400000)break
  }
  if(f.image.value.length>=1400000){f.image.value='';throw Error()}
  f.querySelector('img').src=f.image.value
 }catch{$('popupError').textContent='Select a JPG or PNG under 12 MB.'}
}
const libs={}
function script(url){
 return libs[url]??=new Promise((resolve,reject)=>{
  const el=document.createElement('script');el.src=url;el.onload=resolve;el.onerror=reject;document.head.append(el)
 })
}
async function roomQR(id=data.rooms[0]?.id){
 if(!room(id))return tell('Add rooms first')
 await script('/qr.js')
 const qr=qrcode(0,'M')
 qr.addData('raahi:'+data.code+':'+id);qr.make()
 modal('Check-in QR',`<select onchange="roomQR(this.value)">${roomsList(id)}</select>${qr.createSvgTag(6,4)}<p>${esc(roomLabel(room(id)))}</p><a download="raahi-room.svg" href="data:image/svg+xml;charset=utf-8,${encodeURIComponent(qr.createSvgTag(8,4))}">Download QR</a>`)
}
function enhanceMap(){
 const area=document.querySelector('aside')
 area.insertAdjacentHTML('beforebegin',`<div class=toolbox><button onclick="explore()">2D map</button><button onclick="show3D()">3D map</button><button onclick="go('Directions')">Get directions</button></div><div id=map3d></div>`)
 const b=building(selected)
 if(!b)return
 const plans=data.plans.filter(x=>x.building===selected)
 area.parentElement.insertAdjacentHTML('beforeend',plans.map(p=>`<details><summary>${esc(b.shortCode)} · Floor ${p.floor} plan</summary><img class=plan alt="Campus floor plan" src="${esc(p.image)}"></details>`).join(''))
 if(b.osmLat!=null)area.parentElement.insertAdjacentHTML('beforeend',`<p><a href="https://www.google.com/maps/dir/?api=1&destination=${Number(b.osmLat)},${Number(b.osmLon)}&travelmode=walking" target="_blank" rel="noopener">Open walking directions in Maps ↗</a></p>`)
}
function directions(){
 if(!data.rooms.length){$('body').innerHTML='<article>No locations published yet.</article>';return}
 $('body').innerHTML=`<div class=grid><article><h2>Plan a walk</h2><div class=toolbox><button onclick="gps()">Use GPS</button><button onclick="scan()">Scan QR</button></div>
 <label>Start<select id=from onchange="route()">${roomsList(origin)}</select></label>
 <label>Destination<select id=to onchange="route()">${roomsList(room(destination)?.id||data.rooms.find(r=>r.no==='105')?.id||data.rooms.at(-1).id)}</select></label>
 <label><input id=step type=checkbox onchange="route()"> Step-free paths only</label>
 <button onclick="reverseTrip()">Swap stops</button><p id=hint></p>
 ${data.code==='IITD-DEMO'?'<small>Sample campus coordinates and distances. Use only for testing.</small>':''}</article><article id=steps></article></div>`
 route()
}
function reverseTrip(){
 const tmp=$('to').value;$('to').value=$('from').value;$('from').value=tmp;route()
}
function routeDiagram(list){
 const stops=[]
 for(const s of list){
  const b=building(room(s.id).building)
  if(stops.at(-1)!==b)stops.push(b)
 }
 if(stops.length<2)return ''
 if(data.campusMap)return `<div class=mapSheet><img src="${data.campusMap}" alt="Campus map">${stops.map((b,i)=>`<span class=pin style="left:${b.mapX/10}%;top:${b.mapY/10}%">${i+1}</span>`).join('')}</div><small>Building order · ${stops.map((b,i)=>(i+1)+' '+esc(b.shortCode)).join(' → ')}</small>`
 const points=stops.map(b=>b.mapX+','+b.mapY).join(' ')
 const dots=stops.map((b,i)=>`<circle cx="${b.mapX}" cy="${b.mapY}" r="44" stroke="white" stroke-width="9" fill="${i===stops.length-1?'#ba4c27':'#075646'}"/>
 <text x="${b.mapX}" y="${+b.mapY+18}" fill="white" text-anchor="middle" font-size="52" font-weight="700">${i+1}</text>`).join('')
 return `<svg viewBox="-40 -40 1080 1080" style="display:block;width:100%;max-height:245px;background:#e3f1e5;border-radius:16px" role="img" aria-label="Building sequence">
 <polyline points="${points}" stroke="#075646" fill="none" stroke-width="15" stroke-dasharray="30 12"/>${dots}</svg>
 <small>Building order · ${stops.map((b,i)=>(i+1)+' '+esc(b.shortCode)).join(' → ')}</small>`
}
function route(){
 origin=$('from').value;destination=$('to').value
 const list=shortestPath(data.edges,origin,destination,$('step').checked)
 const total=list.at(-1)?.m
 $('steps').innerHTML=list.length?`<span class=tag>${total} m · ${Math.ceil(total/70)} min walk</span><h2>${esc(room(destination).name)}</h2>
 ${routeDiagram(list)}
 <ol>${list.map((s,i)=>{
 const r=room(s.id),last=room(list[i-1]?.id)
 return `<li><b>${esc(r.name)}</b><small>${last?+(s.m-list[i-1].m).toFixed(1)+' m · ':''}${esc(building(r.building).name)} · Floor ${r.floor} · ${esc(r.no)}</small></li>`
 }).join('')}</ol><button onclick="locate(destination)">Show destination on map</button>`:'No verified path for this selection. Try a different start or ask the college to add paths.'
}
function gps(){
 if(!navigator.geolocation)return tell('Location unavailable on this device')
 const hint=$('hint');hint.textContent='Finding the nearest mapped building…'
 navigator.geolocation.getCurrentPosition(({coords:c})=>{
  if(!hint.isConnected)return
  const near=data.buildings.filter(b=>b.osmLat!=null&&data.rooms.some(r=>r.building===b.id)).map(b=>({b,m:111320*Math.hypot(b.osmLat-c.latitude,(b.osmLon-c.longitude)*Math.cos(c.latitude*Math.PI/180))})).sort((a,b)=>a.m-b.m)[0]
  if(!near||near.m>1000){hint.textContent='No mapped building within 1 km. Select a start manually.';return}
  const rooms=data.rooms.filter(r=>r.building===near.b.id)
  $('from').value=(rooms.find(r=>/lobby|gate/i.test(r.name))||rooms[0]).id
  hint.textContent='Nearest building about '+Math.round(near.m)+' m away. Confirm the starting room before walking.'
  route()
 },()=>hint.textContent='Location unavailable. Select a starting room.',{enableHighAccuracy:true,timeout:10000})
}
async function scan(){
 modal('Scan starting point','<video autoplay muted playsinline></video><label>Or choose a QR photo<input type=file accept="image/*" capture="environment" onchange="scanPhoto(this)"></label>')
 const video=document.querySelector('video')
 try{
  await script('/jsQR.js')
  const camera=await navigator.mediaDevices.getUserMedia({video:{facingMode:'environment'}})
  if(!video.isConnected){camera.getTracks().forEach(t=>t.stop());return}
  stream=camera;video.srcObject=stream
  const tick=()=>{if(video.isConnected&&stream&&!(video.videoWidth&&decode(video,video.videoWidth,video.videoHeight)))setTimeout(tick,250)}
  tick()
 }catch{if(video.isConnected)$('popupError').textContent='Camera unavailable. Select a QR photo.'}
}
async function scanPhoto(el){
 try{
  await script('/jsQR.js')
  const img=await createImageBitmap(el.files[0])
  if(!decode(img,img.width,img.height))throw Error()
 }catch{$('popupError').textContent='No matching campus QR found.'}
}
function decode(image,w,h){
 const canvas=document.createElement('canvas'),ctx=canvas.getContext('2d'),scale=Math.min(1,900/Math.max(w,h))
 canvas.width=w*scale;canvas.height=h*scale;ctx.drawImage(image,0,0,canvas.width,canvas.height)
 const result=jsQR(ctx.getImageData(0,0,canvas.width,canvas.height).data,canvas.width,canvas.height)
 if(!result)return false
 const r=data.rooms.find(r=>'raahi:'+data.code+':'+r.id===result.data)
 if(!r){$('popupError').textContent='This QR is not linked to this campus.';return false}
 $('popup').close();$('from').value=r.id;route();return true
}

async function show3D(){
 if(!data.buildings.length)return tell('Add buildings first')
 const host=$('map3d')
 if(host.childElementCount)return
 host.textContent='Loading 3D map…'
 try{
 const T=await import('/three.js')
 if(!host.isConnected||host.childElementCount)return
 const view=new T.WebGLRenderer({antialias:true})
 const scene=new T.Scene(),camera=new T.OrthographicCamera(-8,8,7,-7,.1,100)
 scene.background=new T.Color(0xe2efe4)
 const canvas=view.domElement
 document.querySelector('aside').hidden=true
 host.replaceChildren(canvas)
 const sun=new T.DirectionalLight(0xfff4dd,2.1)
 sun.position.set(-6,10,5)
 scene.add(sun,new T.HemisphereLight(0xffffff,0xabc8c3,1.9))
 function block(x,y,z,w,h,d,color){
  const obj=new T.Mesh(new T.BoxGeometry(w,h,d),new T.MeshStandardMaterial({color}))
  obj.position.set(x,y,z);scene.add(obj)
 }
 block(0,-.1,0,10,.2,10,0xb1d4b9)
 const labels=data.buildings.map(b=>{
  const x=b.mapX/100-5,z=b.mapY/100-5
  const n=Math.min(12,Math.max(+b.floors||1,...data.rooms.filter(r=>r.building===b.id).map(r=>+r.floor+1)))
  for(let i=0;i<n;i++){
   block(x,i*.36+.17,z,1.24,.34,.95,b.id===selected?0xe78a48:0x338879)
   block(x,i*.36+.35,z,1.32,.05,1,0xfaf7df)
  }
  const el=document.createElement('button');el.textContent=b.shortCode;el.title=b.name
  el.onclick=()=>{selected=b.id;explore();show3D()};host.append(el)
  return {el,pos:new T.Vector3(x,n*.36+.35,z)}
 })
 let angle=.38,last
 function draw(){
  const w=host.clientWidth,h=Math.round(w*.84)
  view.setSize(w,h,false);camera.position.set(12*Math.sin(angle),13,12*Math.cos(angle));camera.lookAt(0,0,0)
  view.render(scene,camera)
  for(const {el,pos} of labels){
   const point=pos.clone().project(camera)
   el.style.left=(1+point.x)*50+'%';el.style.top=(1-point.y)*50+'%'
  }
 }
 canvas.onpointerdown=e=>{canvas.setPointerCapture(e.pointerId);last=e.clientX}
 canvas.onpointermove=e=>{if(canvas.hasPointerCapture(e.pointerId)){angle+=(e.clientX-last)*.01;last=e.clientX;draw()}}
 const observer=new ResizeObserver(draw);observer.observe(host);draw()
 host.insertAdjacentHTML('afterend','<small>Drag to rotate · Schematic building heights</small>')
 disposeScene=()=>{
  observer.disconnect();scene.traverse(o=>{o.geometry?.dispose();o.material?.dispose()});view.dispose();view.forceContextLoss();disposeScene=()=>{}
 }
 }catch{host.textContent='3D unavailable. Enable WebGL or use the 2D map.';document.querySelector('aside').hidden=false}
}
// Small local multinomial Naive Bayes model. Only directory records supply facts.
const examples={
 exams:['mera exam kab hai','my exam date and seat','paper ka room','meri seat number','which classroom for exam','show my seating arrangement','exam schedule','pariksha kab hai'],
 hours:['opening hours','library kab khulti hai','when does it close','kitne baje band hota hai','what time open','closing time','timings'],
 route:['how do i get to','kaise jau','rasta batao','directions from to','route to','navigate to','walk to','how far is','kaise jaaun'],
 capacity:['how many seats in classroom','room capacity','how many students fit','kitni seats hai','kitne students baith sakte hain'],
 faculty:['who teaches in','faculty of','professor name','teacher kaun hai','sir ka naam','which faculty'],
 location:['where is','kahan hai','room kidhar hai','which floor','which block','find location','show me','kaha milega','locate']
}
const tokens=s=>s.toLowerCase().match(/[\p{L}\d-]+/gu)||[]
const vocabulary=new Set()
const model=Object.entries(examples).map(([name,phrases])=>{
 const words=tokens(phrases.join(' ')),counts=new Map()
 words.forEach(w=>{vocabulary.add(w);counts.set(w,(counts.get(w)||0)+1)})
 return {name,counts,n:words.length}
})
function intent(q){
 const known=tokens(q).filter(w=>vocabulary.has(w))
 if(!known.length)return 'location'
 const score=c=>known.reduce((sum,w)=>sum+Math.log(((c.counts.get(w)||0)+1)/(c.n+vocabulary.size)),0)
 return model.reduce((a,b)=>score(a)>score(b)?a:b).name
}
function assistant(){
 $('body').innerHTML=`<article><h2>Ask Raahi</h2><p>Ask in English or Hinglish. Answers use your college directory and published seats.</p>
 <input id=question type=search placeholder="Room 105 kahan hai?" aria-label="Campus question">
 <div class=toolbox><button onclick="ask('Room 105 kahan hai?')">Room 105</button><button onclick="ask('Library timings')">Library hours</button><button onclick="ask('my exam seat')">My exams</button></div>
 <p id=answer role=status></p><div id=results></div></article>`
 $('question').oninput=e=>ask(e.target.value)
}
function ask(q){
 $('question').value=q;$('results').replaceChildren();$('answer').textContent=''
 if(!q.trim())return
 const kind=/\b(exams?|pariksha|paper)\b/i.test(q)?'exams':intent(q)
 if(kind==='exams'&&/\b(exam|exams|paper|seat|seating|pariksha|schedule)\b/i.test(q)){
  $('answer').textContent=data.admin?'Open Exams to manage seating.':data.exams.map(e=>{
   const s=e.seats[0],r=room(s.room)
   return e.subject+' · '+e.date.replace('T',' ')+'\n'+roomLabel(r)+' · Floor '+r.floor+' · Seat '+s.seat
  }).join('\n\n')||'No published seat for your account.'
  return
 }
 const alias={restroom:'washroom',toilet:'washroom',canteen:'cafeteria',cafe:'cafeteria',labs:'lab',books:'library'}
 const words=tokens(q).filter(w=>!vocabulary.has(w)||['room','block','classroom','library'].includes(w)).filter(w=>!['please','raahi','dr','prof','no','room','college','campus'].includes(w)).map(w=>Object.hasOwn(alias,w)?alias[w]:w)
 const matches=(s)=>words.length&&words.every(w=>s.toLowerCase().includes(w))
 const exact=data.rooms.filter(r=>words.includes(r.no.toLowerCase()))
 const list=exact.length?exact:data.rooms.filter(r=>matches([roomLabel(r),r.faculty,r.type,building(r.building).name].join(' ')))
 const blocks=data.buildings.filter(b=>matches(b.name+' '+b.shortCode))
 const r=list[0],b=blocks[0]||(r&&building(r.building))
 if(!b){$('answer').textContent='No matching campus record. Try a room number or a building name.';return}
 let answer=b.name
 if(kind==='hours')answer+=' · '+(b.openHours||'Hours not published')
 else if(r&&list.length===1){
  answer+=' · Floor '+r.floor+' · '+r.name+' ('+r.no+')'
  if(kind==='capacity')answer+='\n'+(r.capacity?r.capacity+' seats':'Capacity not published')
  if(kind==='faculty'||r.faculty)answer+='\n'+(r.faculty||'Faculty not listed')
 }else if(list.length>1)answer=list.length+' matching locations. Choose one for directions.'
 $('answer').textContent=answer
 $('results').innerHTML=list.map(x=>`<div class=card><b>${esc(roomLabel(x))}</b><p>Floor ${x.floor} · ${esc(x.faculty||x.type)}</p><div class=toolbox><button class="${kind==='route'?'primary':''}" onclick="destination='${x.id}';go('Directions')">Directions</button><button onclick="locate('${x.id}')">Map</button></div></div>`).join('')
}
send('read')
