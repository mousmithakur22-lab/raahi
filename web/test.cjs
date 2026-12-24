const assert=require('node:assert/strict')
const {spawn}=require('node:child_process')
const child=spawn(process.execPath,['web/server.cjs'],{env:{...process.env,TEST_DB:':memory:',RAAHI_PORT:'5181'}})
child.stderr.pipe(process.stderr)
function client(){
 let cookie=''
 return async(action,body={},status=200)=>{
  const r=await fetch('http://127.0.0.1:5181/api',{method:'POST',headers:{cookie,'Content-Type':'application/json'},body:JSON.stringify({action,...body})})
  cookie=r.headers.get('set-cookie')?.split(';')[0]||cookie
  const data=await r.json()
  assert.equal(r.status,status,data?.error)
  return data
 }
}
child.stdout.once('data',async()=>{
 try{
 const s=client(),a=client(),code='IITD-DEMO'
 const sample=await s('login',{code,user:'230101',password:'StudentDemo!'})
 assert.equal(sample.exams[0].seats.length,1)
 assert.equal(sample.exams[0].seats[0].seat,'A-12')
 assert.equal(sample.rooms.length,22)
 const route=require('./navigation.js')
 assert.equal(route(sample.edges,'p_main_gate','p_ba_105').at(-1).m,180)
 assert.ok(route(sample.edges,'p_main_gate','p_ba_105',true).some(x=>x.id.includes('elev')))
 assert.deepEqual(route(sample.edges,'p_main_gate','p_ba_201',true),[])
 assert.equal(sample.students,undefined)
 await s('editRoom',{id:'p_ba_105'},400)
 await s('publish',{},400)
 await a('register',{code:'TEST1',name:'College',password:'testing12345'})
 const b=await a('building',{name:'Main',shortCode:'M',x:50,y:40})
 const c=await a('rooms',{building:b.buildings[0].id,csv:'101,Physics,1,LAB,2'})
 await a('student',{roll:'22',password:'teststudent'})
 const t=client()
 assert.equal((await t('login',{code:'TEST1',user:'22',password:'teststudent'})).exams.length,0)
 const exam={subject:'Math',date:'2027-03-01T08:00',rooms:[c.rooms[0].id],rolls:'22,23'}
 await a('exam',{...exam,rolls:'22,22'},400)
 await a('exam',{...exam,rolls:'22,23,24'},400)
 const id=(await a('exam',exam)).exams[0].id
 assert.equal((await t('read')).exams.length,0)
 await a('swap',{id,first:'22',second:'23'})
 await a('publish',{id})
 const seats=(await t('read')).exams[0].seats
 assert.equal(seats.length,1);assert.equal(seats[0].seat,'A-02')
 assert.equal((await s('read')).exams.length,1)
 await a('deleteRoom',{id:c.rooms[0].id},400)
 await a('deleteBuilding',{id:b.buildings[0].id},400)
 const campus=await a('rooms',{building:b.buildings[0].id,csv:'102,Studio,1,LAB,8'})
 const second=campus.rooms[1].id
 const changed=await a('editRoom',{id:second,name:'New lab',no:'108',capacity:'16',floor:'1',type:'LAB'})
 assert.equal(changed.rooms[1].name,'New lab')
 await a('edge',{a:c.rooms[0].id,b:second,m:'15',accessible:'on'})
 assert.equal((await t('read')).edges.length,1)
 assert.equal((await a('deleteRoom',{id:second})).edges.length,0)
 const key=(await t('recoveryKey',{password:'teststudent'})).recoveryKey
 const reset={code:'TEST1',user:'22',key,password:'newpassword123'}
 await client()('recover',reset)
 await client()('recover',reset,400)
 assert.equal(await t('read'),null)
 await t('login',reset)
 await a('resetStudent',{roll:'22',password:'resetagain123'})
 assert.equal(await t('read'),null)
 await t('login',{...reset,password:'resetagain123'})
 await t('logout');assert.equal(await t('read'),null)
 console.log('Passed demo, isolation, capacity, duplicate, draft, swap, publish, logout')
 }finally{child.kill()}
})
