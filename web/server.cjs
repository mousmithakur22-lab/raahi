const fs=require('fs'),http=require('http');
const src=fs.readFileSync('app/src/main/java/com/example/data/repository/DemoSeedData.kt','utf8');
const buildings=[...src.matchAll(/^ +SeedBuilding\(([\s\S]*?)\r?\n +\)/gm)].map(m=>Object.fromEntries([...m[1].matchAll(/(\w+) = (?:"([^"]*)"|([\d.]+))/g)].map(x=>[x[1],x[2]??x[3]])));

const {DatabaseSync}=require('node:sqlite'),crypto=require('node:crypto')
const db=new DatabaseSync(process.env.TEST_DB || __dirname+'/campus.sqlite')
db.exec('CREATE TABLE IF NOT EXISTS campuses(code TEXT PRIMARY KEY, data TEXT)')
const get=code=>JSON.parse(db.prepare('SELECT data FROM campuses WHERE code=?').get(code)?.data||'null')
const save=c=>db.prepare('INSERT OR REPLACE INTO campuses VALUES(?,?)').run(c.code,JSON.stringify(c))
const id=()=>crypto.randomUUID()
function check(ok,msg){if(!ok)throw Error(msg)}
function hash(password,salt=id()){return salt+':'+crypto.scryptSync(password,salt,32).toString('hex')}
const campus=require('./campus.cjs')
const staticFiles=new Map(Object.entries({
 '/app.js':'app.js','/navigation.js':'navigation.js','/jsQR.js':'node_modules/jsqr/dist/jsQR.js',
 '/qr.js':'node_modules/qrcode-generator/qrcode.js','/three.js':'node_modules/three/build/three.module.min.js'
}))
const service=require('./service.js')({src,buildings,campus,get,save,id,hash,
 directory:()=>db.prepare("SELECT code,json_extract(data,'$.name') AS name FROM campuses ORDER BY name COLLATE NOCASE").all(),
 digest:value=>crypto.createHash('sha256').update(value).digest('hex')})
const port=Number(process.env.RAAHI_PORT||5180)
const server=http.createServer(async(req,res)=>{
 res.setHeader('Cache-Control','no-store')
 res.setHeader('X-Frame-Options','DENY')
 if(!['localhost:'+port,'127.0.0.1:'+port].includes(req.headers.host)){res.writeHead(403);return res.end()}
 if(req.method==='GET'&&staticFiles.has(req.url)){
  res.setHeader('Content-Type','text/javascript; charset=utf-8')
  return fs.createReadStream(__dirname+'/'+staticFiles.get(req.url)).on('error',()=>{res.statusCode=404;res.end()}).pipe(res)
 }
 if(req.url==='/'&&req.method==='GET'){res.setHeader('Content-Type','text/html; charset=utf-8');return res.end(fs.readFileSync(__dirname+'/index.html'))}
 res.setHeader('Content-Type','application/json')
 try{
  check(req.url==='/api'&&req.method==='POST'&&req.headers['content-type']==='application/json','Invalid request')
  let body='';req.setEncoding('utf8')
  for await(const chunk of req){body+=chunk;check(body.length<1500000,'File too large')}
  res.end(JSON.stringify(await service.request(JSON.parse(body),req.headers.cookie?.match(/(?:^|; )raahi=([^;]+)/)?.[1],token=>res.setHeader('Set-Cookie','raahi='+token+'; HttpOnly; SameSite=Strict; Path=/; Max-Age=28800'))))
 }catch(err){res.statusCode=400;res.end(JSON.stringify({error:err.message}))}
})
service.initialize().then(()=>server.listen(port,'127.0.0.1',()=>console.log('Raahi listening on '+port)))
