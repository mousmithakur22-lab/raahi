function campusTools(crypto){
const fail=msg=>{throw Error(msg)}
const need=(ok,msg)=>{if(!ok)fail(msg)}
function text(v){need(typeof v==='string'&&v.trim()&&v.length<=160,'Check required fields');return v.trim()}
function number(s,min,max){
 const n=Number(s)
 need(s!==null&&String(s).trim()&&Number.isFinite(n)&&n>=min&&n<=max,'Check the coordinates or distance')
 return n
}
function init(c,src){
 if(!c.edges){
  const valid=new Set(c.rooms.map(r=>r.id))
  c.edges=c.code==='IITD-DEMO'?[...src.matchAll(/SeedEdge\("([^"]+)", "([^"]+)", "([^"]+)", ([\d.]+), (true|false)/g)]
   .map(([,id,a,b,m,accessible])=>({id,a,b,m:+m,accessible:accessible==='true'}))
   .filter(e=>valid.has(e.a)&&valid.has(e.b)):[]
 }
 c.plans??=[]
}
function update(c,p){
 const r=c.rooms.find(x=>x.id===p.id)
 const b=c.buildings.find(x=>x.id===p.id)
 const assigned=id=>c.exams.some(e=>e.seats.some(s=>s.room===id))
 const valid=id=>c.rooms.some(x=>x.id===id)
 switch(p.action){
 case 'editBuilding':
  need(b,'Select a building')
  Object.assign(b,{name:text(p.name),shortCode:text(p.shortCode),mapX:number(p.x,0,100)*10,mapY:number(p.y,0,100)*10})
  if(p.lat||p.lon){
   b.osmLat=number(p.lat,-90,90);b.osmLon=number(p.lon,-180,180)
  }else{delete b.osmLat;delete b.osmLon}
  break
 case 'deleteBuilding':
  need(b&&!c.rooms.some(x=>x.building===b.id),'Remove or move the rooms first')
  c.buildings=c.buildings.filter(x=>x!==b)
  c.plans=c.plans.filter(x=>x.building!==b.id)
  break
 case 'editRoom':
  need(r&&!assigned(r.id),'Exam rooms are locked while assigned')
  need(/^\d{1,2}$/.test(p.floor)&&/^\d{1,4}$/.test(p.capacity),'Check floor and capacity')
  need(!c.rooms.some(x=>x!==r&&x.building===r.building&&x.no===text(p.no)),'Room number already exists')
  Object.assign(r,{name:text(p.name),no:text(p.no),floor:p.floor,type:text(p.type).toUpperCase(),capacity:+p.capacity,faculty:String(p.faculty||'').slice(0,160)})
  break
 case 'deleteRoom':
  need(r&&!assigned(r.id),'Cannot delete an assigned exam room')
  c.rooms=c.rooms.filter(x=>x!==r)
  c.edges=c.edges.filter(e=>e.a!==r.id&&e.b!==r.id)
  break
 case 'edge':
  need(valid(p.a)&&valid(p.b)&&p.a!==p.b,'Select two different locations')
  need(!c.edges.some(e=>[e.a,e.b].includes(p.a)&&[e.a,e.b].includes(p.b)),'Path already exists')
  c.edges.push({id:crypto.randomUUID(),a:p.a,b:p.b,m:number(p.m,1,100000),accessible:p.accessible==='on'})
  break
 case 'deleteEdge':c.edges=c.edges.filter(x=>x.id!==p.id);break
 case 'plan':
  need(c.buildings.some(x=>x.id===p.building)&&/^\d{1,2}$/.test(p.floor),'Select a building and floor')
  need(/^data:image\/jpeg;base64,[a-zA-Z0-9+/=]+$/.test(p.image)&&p.image.length<1400000,'Use a smaller image')
  c.plans=c.plans.filter(x=>x.building!==p.building||x.floor!==p.floor)
  c.plans.push({building:p.building,floor:p.floor,image:p.image})
  break
 case 'deleteDraft':
  need(c.exams.some(e=>e.id===p.id&&!e.published),'Only drafts can be removed')
  c.exams=c.exams.filter(e=>e.id!==p.id);break
 default:fail('Unknown action')
 }
}
return {init,update}
}
if(typeof module!=='undefined')module.exports=campusTools(require('node:crypto'))
