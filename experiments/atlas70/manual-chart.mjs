// SA589: manually selected chart crop; relative pixels, not verified prices.
export function readManualChart(p,w,h){
  const reject=reason=>({reason,bars:[]});
  if(!Number.isInteger(w)||!Number.isInteger(h)||w<150||h<80||w*h>2000000||!p||p.length!==w*h*4)return reject("invalid_crop");
  const color=(x,y)=>{const i=(y*w+x)*4,r=p[i],g=p[i+1],b=p[i+2];return g>=78&&g>r*1.38&&g>b*1.15&&g-r>34?1:r>=95&&r>g*1.42&&r>b*1.25&&r-g>34?-1:0;};
  const groups=[];let run=null;
  for(let x=0;x<=w;x++){
    let green=0,red=0;
    if(x<w)for(let y=0;y<h;y++){const c=color(x,y);if(c===1)green++;else if(c===-1)red++;}
    const dir=green>=5&&green>2*red?1:red>=5&&red>2*green?-1:0;
    if(run&&dir!==run.dir){groups.push(run);run=null;}
    if(dir){if(!run)run={l:x,r:x,dir};else run.r=x;}
  }
  const found=[];
  for(const g of groups){
    const gw=g.r-g.l+1;
    if(gw<3||gw>Math.max(18,w*.055))continue;
    let best=0,bestStart=-1,start=-1,len=0;
    for(let y=0;y<h;y++){
      let k=0;for(let x=g.l;x<=g.r;x++)if(color(x,y)===g.dir)k++;
      if(k>=Math.ceil(gw*.75)){if(!len)start=y;len++;if(len>best){best=len;bestStart=start;}}else len=0;
    }
    if(best<3||best>h*.30)continue;
    const top=bestStart,bottom=top+best-1,cx=Math.round((g.l+g.r)/2);
    let hi=top,lo=bottom;
    const wick=y=>color(cx,y)===g.dir||color(cx-1,y)===g.dir||color(cx+1,y)===g.dir;
    while(hi>0&&wick(hi-1))hi--;
    while(lo<h-1&&wick(lo+1))lo++;
    if(hi===0||lo===h-1||lo-hi>h*.40)continue;
    found.push({x:(g.l+g.r)/2,open:g.dir===1?-bottom:-top,close:g.dir===1?-top:-bottom,high:-hi,low:-lo,group:g});
  }
  if(found.length<13)return reject("insufficient_bars");
  // Do not ignore a colored run beyond the last detected candle, or one clipped at the right edge.
  const last=found.at(-1);
  if(last.group!==groups.at(-1)||last.group.r>=w-1)return reject("rightmost_unconfirmed");
  const recent=found.slice(-36);
  const dx=recent.slice(1).map((b,i)=>b.x-recent[i].x);
  const spacing=dx.slice().sort((x,y)=>x-y)[Math.floor(dx.length/2)];
  if(spacing<=0||dx.some(d=>Math.abs(d-spacing)>Math.max(2,spacing*.18)))return reject("noncontiguous_pixels");
  return {reason:null,bars:recent.map(({group,...b})=>b)};
}
