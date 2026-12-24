const fs=require('fs'),http=require('http');
const src=fs.readFileSync('app/src/main/java/com/example/data/repository/DemoSeedData.kt','utf8');
const buildings=[...src.matchAll(/^ +SeedBuilding\(([\s\S]*?)\r?\n +\)/gm)].map(m=>Object.fromEntries([...m[1].matchAll(/(\w+) = (?:"([^"]*)"|([\d.]+))/g)].map(x=>[x[1],x[2]??x[3]])));

const {DatabaseSync}=require('node:sqlite'),crypto=require('node:crypto')
const db=new DatabaseSync(process.env.TEST_DB || __dirname+'/campus.sqlite')
db.exec('CREATE TABLE IF NOT EXISTS campuses(code TEXT PRIMARY KEY, data TEXT)')
const get=code=>JSON.parse(db.prepare('SELECT data FROM campuses WHERE code=?').get(code)?.data||'null')
const hosted=process.env.RENDER==='true'
const save=c=>{
 const data=JSON.stringify(c)
 if(hosted)check(Buffer.byteLength(data)<12000000,'Demo campus storage limit reached')
 db.prepare('INSERT OR REPLACE INTO campuses VALUES(?,?)').run(c.code,data)
}
const id=()=>crypto.randomUUID()
function check(ok,msg){if(!ok)throw Error(msg)}
function hash(password,salt=id()){return salt+':'+crypto.scryptSync(password,salt,32).toString('hex')}
const campus=require('./campus.cjs')
const staticFiles=new Map(Object.entries({
 '/install.js':'install.js','/sw.js':'sw.js','/manifest.webmanifest':'manifest.webmanifest',
 '/raahi-192.png':'../app/src/main/res/mipmap-xxxhdpi/ic_launcher.png',
 '/raahi-1024.jpg':'../app/src/main/res/drawable/img_raahi_icon_1797933736345.jpg',
 '/app.js':'app.js','/navigation.js':'navigation.js','/jsQR.js':'node_modules/jsqr/dist/jsQR.js',
 '/qr.js':'node_modules/qrcode-generator/qrcode.js','/three.js':'node_modules/three/build/three.module.min.js'
}))
const service=require('./service.js')({src,buildings,campus,get,save,id,hash,
 directory:()=>db.prepare("SELECT code,json_extract(data,'$.name') AS name FROM campuses ORDER BY name COLLATE NOCASE").all(),
 digest:value=>crypto.createHash('sha256').update(value).digest('hex')})
const port=Number(hosted?process.env.PORT||10000:process.env.RAAHI_PORT||5180)
const allowedHosts=hosted?[process.env.RENDER_EXTERNAL_HOSTNAME].filter(Boolean):['localhost:'+port,'127.0.0.1:'+port]
const requests=new Map()
const apkPath=__dirname+'/android/Raahi.apk'
const apkSize=fs.existsSync(apkPath)?fs.statSync(apkPath).size:0
if(hosted)setInterval(()=>requests.clear(),60000).unref()
const server=http.createServer(async(req,res)=>{
 res.setHeader('Cache-Control','no-store')
 res.setHeader('X-Frame-Options','DENY')
 res.setHeader('X-Content-Type-Options','nosniff')
 res.setHeader('Referrer-Policy','no-referrer')
 res.setHeader('X-Robots-Tag','noindex, nofollow')
 if(req.url==='/healthz'&&req.method==='GET')return res.end('ok')
 if(!allowedHosts.includes(req.headers.host)){res.writeHead(403);return res.end()}
 if(apkSize&&req.url==='/Raahi.apk'&&['GET','HEAD'].includes(req.method)){
  res.writeHead(200,{
   'Content-Type':'application/vnd.android.package-archive',
   'Content-Disposition':'attachment; filename="Raahi.apk"',
   'Content-Length':apkSize
  })
  if(req.method==='HEAD')return res.end()
  return fs.createReadStream(apkPath).on('error',()=>res.destroy()).pipe(res)
 }
 if(['GET','HEAD'].includes(req.method)&&staticFiles.has(req.url)){
  const file=staticFiles.get(req.url)
  const types={png:'image/png',jpg:'image/jpeg',webmanifest:'application/manifest+json'}
  res.setHeader('Content-Type',types[file.split('.').pop()]||'text/javascript; charset=utf-8')
  return fs.createReadStream(__dirname+'/'+file).on('error',()=>{res.statusCode=404;res.end()}).pipe(res)
 }
 if(req.url==='/'&&req.method==='GET'){
  res.setHeader('Content-Type','text/html; charset=utf-8')
  const html=fs.readFileSync(__dirname+'/index.html','utf8').replace('<!-- web-install -->',`
   <link rel="manifest" href="/manifest.webmanifest">
   <link rel="apple-touch-icon" href="/raahi-192.png">
   <link rel="icon" href="/raahi-192.png">
   <meta name="theme-color" content="#075646">
   <meta name="apple-mobile-web-app-capable" content="yes">
   <meta name="apple-mobile-web-app-title" content="Raahi">
   ${hosted&&apkSize?'<meta name="raahi-apk" content="/Raahi.apk">':''}
   <script defer src="/install.js"></script>`)
  return res.end(hosted?html.replace('</header>','</header><div style="padding:8px 16px;text-align:center;background:#fff2cc;color:#584214;font-size:14px">Public preview · Use fictional data only. Saved changes may reset.</div>').replace('Shared local demo','Shared online demo'):html)
 }
 res.setHeader('Content-Type','application/json')
 try{
  check(req.url==='/api'&&req.method==='POST'&&req.headers['content-type']==='application/json','Invalid request')
  if(hosted){
   check(!req.headers.origin||req.headers.origin==='https://'+req.headers.host,'Invalid origin')
   const ip=req.headers['x-forwarded-for']?.split(',').at(-1).trim()||req.socket.remoteAddress
   const count=(requests.get(ip)||0)+1
   requests.set(ip,count)
   if(count>180){res.statusCode=429;return res.end(JSON.stringify({error:'Please retry in a minute.'}))}
  }
  let body='';req.setEncoding('utf8')
  for await(const chunk of req){body+=chunk;check(body.length<1500000,'File too large')}
  const payload=JSON.parse(body)
  const setCookie=token=>res.setHeader('Set-Cookie','raahi='+token+'; HttpOnly; SameSite=Strict; Path=/; Max-Age='+(token?28800:0)+(hosted?'; Secure':''))
  const result=await service.request(payload,req.headers.cookie?.match(/(?:^|; )raahi=([^;]+)/)?.[1],setCookie)
  if(payload.action==='logout')setCookie('')
  res.end(JSON.stringify(result))
 }catch(err){res.statusCode=400;res.end(JSON.stringify({error:err.message}))}
})
service.initialize().then(()=>server.listen(port,hosted?'0.0.0.0':'127.0.0.1',()=>console.log('Raahi listening on '+port)))
