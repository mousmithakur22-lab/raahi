// Served only by the web server. The Android clients already have a launcher.
;(()=>{
 const ua=navigator.userAgent
 const standalone=matchMedia('(display-mode: standalone)')
 if(/; wv\)/i.test(ua))return
 if('serviceWorker' in navigator)navigator.serviceWorker.register('/sw.js').catch(error=>console.warn('Offline page unavailable',error))
 if(standalone.matches||navigator.standalone)return
 const ios=/iPhone|iPad|iPod/i.test(ua)||(navigator.platform==='MacIntel'&&navigator.maxTouchPoints>1)
 const android=/Android/i.test(ua)
 const apk=document.querySelector('meta[name=raahi-apk]')
 const box=document.createElement('dialog')
 box.id='installBox'
 box.setAttribute('aria-labelledby','installTitle')
 document.body.append(box)
 let pending=null,installed=false

 function instructions(){
  if(ios)return '<li>Open this page in Safari and tap <b>Share</b>.</li><li>Choose <b>Add to Home Screen</b>, enable <b>Open as Web App</b> if shown, and tap <b>Add</b>.</li>'
  if(android)return '<li>Open this page in Chrome and tap the <b>⋮</b> menu.</li><li>Choose <b>Add to Home screen</b> or <b>Install app</b> and confirm.</li>'
  if(/Safari/.test(ua)&&!/Chrome|Chromium|Edg/.test(ua))return '<li>In Safari, choose <b>File → Add to Dock</b>.</li><li>Confirm the name and select <b>Add</b>.</li>'
  if(/Edg\//.test(ua))return '<li>In Edge, select the install icon in the address bar or open <b>… → Apps</b>.</li><li>Choose <b>Install this site as an app</b> and confirm.</li>'
  return '<li>Open this page in Chrome on your computer.</li><li>Click the install icon in the address bar or choose <b>⋮ → Cast, save, and share → Install page as app</b>.</li><li>Confirm to install Raahi.</li>'
 }
 function renderOptions(){
  box.innerHTML=`<button class="closeInstall" aria-label="Close">×</button>
   <img src="/raahi-192.png" alt=""><h2 id="installTitle">Install Raahi</h2>
   <p>Open Raahi from your ${ios||android?'home screen':'desktop'} in its own window. Internet required.</p>
   <div id="installAction">${pending?'<button class="primary">Install on this device</button>':'<ol>'+instructions()+'</ol>'}</div>
   ${apk&&!ios?'<a href="/Raahi.apk" download="Raahi.apk">Download Android APK</a><small>For Android phones and tablets running Android 8 or later.</small>':''}`
  box.querySelector('.closeInstall').onclick=()=>box.close()
  const install=box.querySelector('.primary')
  if(install)install.onclick=async()=>{
   const prompt=pending
   pending=null
   box.close()
   try{
    await prompt.prompt()
    if((await prompt.userChoice).outcome==='accepted')finish()
   }catch{open()}
  }
 }
 function open(){
  renderOptions()
  if(!box.open)box.showModal()
 }
 function finish(){
  installed=true
  pending=null
  box.close()
  const tools=document.querySelector('.downloadTools')
  if(tools)tools.replaceWith('Your Campus Companion')
 }
 window.raahiInstall={available:()=>!installed&&!standalone.matches,open}
 window.addEventListener('beforeinstallprompt',event=>{
  if(ios||installed)return
  event.preventDefault()
  pending=event
  if(box.open)renderOptions()
 })
 window.addEventListener('appinstalled',finish)
})()
