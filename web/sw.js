// Only handle navigation failures. Never cache account, map or exam data.
self.addEventListener('fetch',event=>{
 const request=event.request
 if(request.mode!=='navigate'||new URL(request.url).pathname!=='/')return
 event.respondWith(fetch(request).catch(()=>new Response(`<!doctype html>
 <html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
 <title>Raahi · Offline</title><style>
 body{margin:12vh auto;padding:24px;max-width:420px;font:17px/1.5 system-ui;color:#103b34;background:#f4f8f5}
 a{display:inline-block;background:#075646;color:white;padding:12px 18px;border-radius:12px;text-decoration:none}
 </style><h1>Raahi</h1><h2>You're offline</h2><p>Connect to the internet to load your campus map and directions.</p><a href="/">Try again</a></html>`,
 {headers:{'Content-Type':'text/html; charset=utf-8','Cache-Control':'no-store'}})))
})
