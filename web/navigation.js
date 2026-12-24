function shortestPath(edges,start,end,accessible=false){
 const graph=new Map(),dist=new Map([[start,0]]),prev=new Map()
 for(const {a,b,m,accessible:stepFree} of edges){
  if(accessible&&!stepFree)continue
  for(const [x,y] of [[a,b],[b,a]]){
   if(!graph.has(x))graph.set(x,[])
   graph.get(x).push([y,m])
  }
 }
 const pending=new Set([start])
 while(pending.size){
  let best
  for(const n of pending)if(best===undefined||dist.get(n)<dist.get(best))best=n
  if(best===end){
   const path=[]
   for(let x=end;x;x=prev.get(x))path.unshift({id:x,m:dist.get(x)})
   return path
  }
  pending.delete(best)
  for(const [n,m] of graph.get(best)||[]){
   const d=dist.get(best)+m
   if(d<(dist.get(n)??Infinity)){
    prev.set(n,best);dist.set(n,d);pending.add(n)
   }
  }
 }
 return []
}
if(typeof module!=='undefined')module.exports=shortestPath
