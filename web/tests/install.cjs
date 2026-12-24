const {chromium}=require('playwright-core')
const assert=require('node:assert/strict')
const fs=require('node:fs')
const {spawn}=require('node:child_process')
const {once}=require('node:events')
const deployed=process.argv.includes('--live')
const url=deployed?'https://raahi-campus.onrender.com':'http://127.0.0.1:5186'
async function test(){
 let server,browser
 try{
  if(!deployed){
   server=spawn(process.execPath,['web/server.cjs'],{env:{...process.env,RAAHI_PORT:'5186',TEST_DB:':memory:',RENDER:'false'}})
   server.stderr.pipe(process.stderr)
   await Promise.race([once(server.stdout,'data'),once(server,'exit').then(()=>{throw Error('Server exited')})])
  }
  for(const [width,userAgent] of [[1366,undefined],[360,'Mozilla/5.0 (Linux; Android 14) Chrome/135 Mobile Safari/537.36'],[390,'Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) Mobile Safari/605.1.15']]){
   browser=await chromium.launchPersistentContext('',{channel:process.env.RAAHI_BROWSER||'msedge',headless:true,viewport:{width,height:800},userAgent,acceptDownloads:true})
   const page=await browser.newPage()
   page.setDefaultTimeout(15000)
   page.on('pageerror',error=>console.error(error.message))
   await page.goto(url,{timeout:100000})
   const button=page.getByRole('button',{name:'Install Raahi'})
   await button.click()
   const box=page.locator('#installBox')
   assert.equal(await box.isVisible(),true)
   assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false)
   const content=await box.innerText()
   console.log(width,content.replace(/\s+/g,' '))
   if(width===1366){
    const client=await page.context().newCDPSession(page)
    await page.evaluate(async()=>{await navigator.serviceWorker.ready})
    const manifest=await client.send('Page.getAppManifest')
    assert.deepEqual(manifest.errors,[])
    assert.equal(JSON.parse(manifest.data).display,'standalone')
    const {installabilityErrors}=await client.send('Page.getInstallabilityErrors')
    console.log('Installability',installabilityErrors)
    assert.deepEqual(installabilityErrors,[])
    await page.evaluate(()=>{
     const e=new Event('beforeinstallprompt',{cancelable:true})
     e.prompt=async()=>{window.prompted=true}
     e.userChoice=Promise.resolve({outcome:'accepted'})
     window.dispatchEvent(e)
    })
    await box.locator('.primary').click()
    await button.waitFor({state:'hidden'})
    assert.ok(await page.evaluate(()=>window.prompted))
    await page.reload()
    await page.waitForFunction(()=>navigator.serviceWorker.controller!==null)
    await page.context().setOffline(true)
    await page.reload()
    await page.getByText("You're offline").waitFor()
    await page.context().setOffline(false)
    await page.getByText('Try again').click()
    await page.getByRole('button',{name:'Visitor'}).waitFor()
   }else if(width===360){
    assert.match(content,/Install on this device|Add to Home screen/)
    if(deployed){
     const [download]=await Promise.all([page.waitForEvent('download'),box.getByRole('link',{name:'Download Android APK'}).click()])
     assert.ok(fs.readFileSync(await download.path()).equals(fs.readFileSync('web/android/Raahi.apk')))
    }
   }else{
    assert.match(content,/Add to Home Screen/)
    assert.equal(await box.locator('a').count(),0)
   }
   await browser.close()
   browser=null
  }
  console.log('Install checks passed',url)
 }finally{
  server?.kill()
  await browser?.close()
 }
}
test().catch(error=>{console.error(error);process.exitCode=1})
