// Shared campus operations. Each runtime supplies its own storage and password hashing.
function createCampusService({src,buildings,campus,get,save,id,hash,digest,directory}){
function check(ok,msg){if(!ok)throw Error(msg)}
function field(v){check(typeof v==='string'&&v.trim()&&v.length<=160,'Check required fields');return v.trim()}
function allocate(c,subject,date,ids,rolls){
 check(/^\d{4}-\d\d-\d\dT\d\d:\d\d$/.test(date)&&Number.isFinite(Date.parse(date)),'Invalid date')
 const rooms=c.rooms.filter(r=>ids.includes(r.id)&&['CLASSROOM','LAB'].includes(r.type))
 const numbers=rolls.trim().split(/[\s,;]+/).filter(Boolean)
 check(numbers.length&&numbers.every(x=>/^[\w-]{1,32}$/.test(x))&&new Set(numbers).size===numbers.length,'Enter unique roll numbers')
 check(numbers.length<=rooms.reduce((n,r)=>n+r.capacity,0),'Select enough classroom seats')
 const seats=[]
 for(const r of rooms)for(let n=1;n<=r.capacity&&seats.length<numbers.length;n++)
   seats.push({roll:numbers[seats.length],room:r.id,seat:'A-'+String(n).padStart(2,'0')})
 return {id:id(),subject:field(subject),date,seats,published:false}
}
async function initialize(){
if(!await get('IITD-DEMO')){
 const rooms=[...src.matchAll(/SeedPlace\("([^"]+)", "([^"]+)", "[^"]*", "([^"]*)", "([^"]*)", PlaceType.(\w+), (\d+), (\d+), ([^)]+)\)/g)].map(([,id,building,name,no,type,floor,cap,tail])=>({id,building,name,no,type,floor,capacity:+cap,faculty:tail.split('"')[3]||''}))
 const c={code:'IITD-DEMO',name:'Indraprastha Institute of Technology',buildings,rooms,users:{admin:await hash('CampusDemo!'),230101:await hash('StudentDemo!')},exams:[]}
 const date=new Date(Date.now()+604800000).toISOString().slice(0,10)+'T10:00'
 c.exams.push({...allocate(c,'Java',date,['p_ba_105'],[...Array(11)].map((_,i)=>230090+i).concat(230101).join(',')),published:true})
 await save(c)
}
}
function revoke(code,user){
 for(const [key,s] of sessions)if(s.code===code&&s.user===user)sessions.delete(key)
}
const sessions=new Map(),attempts=new Map()
async function api(p,token,setToken){
 let session=sessions.get(token)
 if(p.action==='directory')return directory()
 if(p.action==='visit'){
  const code=field(p.code).toUpperCase()
  check(['visitor','exam'].includes(p.role)&&await get(code),'Select a college')
  sessions.delete(token);token=id()
  session={code,guest:p.role,until:Date.now()+28800000}
  sessions.set(token,session);setToken(token)
 }
 if(p.action==='recover'){
  const code=field(p.code).toUpperCase(),user=field(p.user),c=await get(code)
  const proof=await digest(field(p.key))
  check(c?.recovery?.[user]===proof&&field(p.password).length>=10,'Invalid recovery code or short password')
  c.users[user]=await hash(field(p.password));delete c.recovery[user];await save(c)
  revoke(code,user);attempts.delete(code+'/'+user);return null
 }
 if(p.action==='logout'){sessions.delete(token);return null}
 if(['login','register'].includes(p.action)){
  const registering=p.action==='register'
  const code=registering&&!p.code?id().replaceAll('-','').toUpperCase():field(p.code).toUpperCase(),user=registering?'admin':field(p.user)
  check(/^[A-Z0-9-]{3,32}$/.test(code),'Use a 3–32 character campus code')
  let c=await get(code)
  if(p.action==='register'){
   check(!c&&field(p.password).length>=10,'Choose a password of 10+ characters')
   const name=field(p.name).toLowerCase()
   check(!(await directory()).some(x=>x.name.toLowerCase()===name),'College already registered. Sign in or add the campus location to the name.')
   c={code,name:field(p.name),users:{admin:await hash(field(p.password))},rooms:[],buildings:[],exams:[]};await save(c)
  }else{
   const key=code+'/'+user
   const recent=(attempts.get(key)||[]).filter(t=>Date.now()-t<60000)
   check(recent.length<8,'Try again in a minute')
   attempts.set(key,[...recent,Date.now()])
   const h=c&&Object.hasOwn(c.users,user)&&c.users[user]
   check(h&&await hash(field(p.password),h.split(':')[0])===h,'Check your college, account and password')
   attempts.delete(key)
  }
  sessions.delete(token);token=id();session={code,user,until:Date.now()+28800000};sessions.set(token,session)
  setToken(token)
 }
 if(!session||session.until<Date.now())return null
 const {code,user}=session,c=await get(code),admin=user==='admin'
 campus.init(c,src)
 if(session.guest){
  check(['read','visit'].includes(p.action),'Sign in to make changes')
  return {campusMap:c.campusMap,guest:session.guest,name:c.name,code,buildings:c.buildings,rooms:c.rooms.map(({faculty,...room})=>room),edges:c.edges,plans:[],exams:[]}
 }
 let recoveryKey
 if(p.action==='recoveryKey'){
  check(code!=='IITD-DEMO','Demo credentials are fixed')
  check(await hash(field(p.password),c.users[user].split(':')[0])===c.users[user],'Check your current password')
  recoveryKey=id()
  c.recovery??={}
  c.recovery[user]=await digest(recoveryKey)
  await save(c)
 }else if(!['login','register','read'].includes(p.action)){
  check(admin,'Admin only')
  const e=c.exams.find(x=>x.id===p.id)
  switch(p.action){
   case 'campusMap':{
    check(typeof p.image==='string'&&p.image.length<1400000&&/^data:image\/jpeg;base64,\/9j\/[A-Za-z0-9+/=]+$/.test(p.image),'Select a smaller JPG or PNG')
    check(Array.isArray(p.pins)&&p.pins.length<=1000,'Check map pins')
    for(const pin of p.pins){
     check([pin.x,pin.y].every(n=>Number.isInteger(n)&&n>=0&&n<=1000),'Invalid map position')
     let b=c.buildings.find(item=>item.id===pin.id)
     if(!pin.id){
      b={id:id(),name:field(pin.name),shortCode:field(pin.label)}
      check(!c.buildings.some(item=>item.shortCode.toLowerCase()===b.shortCode.toLowerCase()),'Use different labels for each building')
      c.buildings.push(b)
     }
     check(b,'Building changed. Refresh the map.')
     b.mapX=pin.x;b.mapY=pin.y
    }
    c.campusMap=p.image
    break
   }
   case 'resetStudent':
    check(p.roll!=='admin'&&Object.hasOwn(c.users,p.roll)&&!(code==='IITD-DEMO'&&p.roll==='230101')&&field(p.password).length>=10,'Choose an existing non-demo student and 10+ character password')
    c.users[p.roll]=await hash(field(p.password));revoke(code,p.roll);attempts.delete(code+'/'+p.roll)
    if(c.recovery)delete c.recovery[p.roll]
    break
   case 'student':
    check(!['__proto__','constructor','prototype'].includes(p.roll),'Invalid roll')
    check(/^[\w-]{1,32}$/.test(p.roll)&&!Object.hasOwn(c.users,p.roll)&&field(p.password).length>=10,'Use a new roll and 10+ character password')
    c.users[p.roll]=await hash(field(p.password));break
   case 'building':
    check([p.x,p.y].every(x=>Number.isInteger(+x)&&+x>=5&&+x<=95),'Position must be within 5–95%')
    c.buildings.push({id:id(),name:field(p.name),shortCode:field(p.shortCode),mapX:p.x*10,mapY:p.y*10});break
   case 'rooms':
    check(c.buildings.some(b=>b.id===p.building),'Select a building')
    for(const line of p.csv.trim().split(/\r?\n/)){
     const [no,name,floor,type,capacity,faculty='']=line.split(',').map(v=>v.trim())
     check(/^\d{1,2}$/.test(floor)&&/^\d{1,4}$/.test(capacity)&&!c.rooms.some(r=>r.building===p.building&&r.no===no),'Check room number, floor, capacity or duplicates')
     c.rooms.push({id:id(),building:p.building,no:field(no),name:field(name),floor,type:field(type).toUpperCase(),capacity:+capacity,faculty})
    }break
   case 'exam':c.exams.unshift(allocate(c,p.subject,p.date,p.rooms,p.rolls));break
   case 'swap':
    check(e&&!e.published,'Only drafts can change')
    const a=e.seats.find(s=>s.roll===p.first),b=e.seats.find(s=>s.roll===p.second)
    check(a&&b&&a!==b,'Choose two different assigned rolls')
    ;[a.roll,b.roll]=[b.roll,a.roll];break
   case 'publish':check(e,'Exam missing');e.published=true;break
   default:campus.update(c,p)
  }
  await save(c)
 }
 return {campusMap:c.campusMap,code,user,admin,recoveryKey,edges:c.edges,plans:c.plans,students:admin?Object.keys(c.users).filter(x=>x!=='admin'):undefined,name:c.name,buildings:c.buildings,rooms:c.rooms,exams:admin?c.exams:c.exams.filter(e=>e.published).map(e=>({...e,seats:e.seats.filter(s=>s.roll===user)})).filter(e=>e.seats.length)}
}

let queue=Promise.resolve()
function request(payload,token,setToken){
 const current=queue.then(()=>api(payload,token,setToken))
 queue=current.catch(()=>{})
 return current
}
return {initialize,request}
}
if(typeof module!=='undefined')module.exports=createCampusService
