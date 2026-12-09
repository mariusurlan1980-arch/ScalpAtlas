import {readFileSync,writeFileSync} from "node:fs";
import {fileURLToPath} from "node:url";
import {Script} from "node:vm";
// Limited history recognition correction. No new entry strategy or live candle relaxation.
// Only well-separated, solid historical bodies within existing full-range cap.
export function tallHistorical593(groups,index,g,best,bestStart,h,y0,y1,anchorX,thinHistory,smallBounds583,color){
 if(thinHistory||!Number.isFinite(anchorX)||best<=h*.25||best>h*.30||index<=0||index>=groups.length-1||bestStart<=y0||bestStart+best>=y1)return false;
 const a=groups[index-1],b=groups[index+1],w=g.r-g.l+1,mid=q=>(q.l+q.r)/2,x=mid(g),d1=x-mid(a),d2=mid(b)-x;
 if(!(x<anchorX-2&&mid(b)<=anchorX+2&&d1>w&&d2>w&&Math.abs(d1-d2)<=Math.max(2,Math.min(d1,d2)*.15)))return false;
 if([a,b].some(q=>{const qw=q.r-q.l+1;return qw<3||qw<w*.65||qw>w*1.5;}))return false;
 if(smallBounds583&&g.r>=smallBounds583.left)return false;
 let fill=0;for(let yy=bestStart;yy<bestStart+best;yy++)for(let xx=g.l;xx<=g.r;xx++)if(color(xx,yy)===g.dir)fill++;
 return fill/(best*w)>=.90;
}
export function integrateHistorical593(html){
 const anchor="function readOpticalChannelPass568(p,w,h,anchorX,thinHistory,smallBounds583=null){",old="if(best<(small583?4:thinHistory&&gw===2?3:2)||best>h*.25)continue;";
 if(html.includes("HISTORICAL_TALL_593")||html.split(anchor).length!==2||html.split(old).length!==2)throw Error("unexpected analyzer source");
 const next=html.replace(anchor,()=> "// HISTORICAL_TALL_593\n"+tallHistorical593.toString()+"\n"+anchor).replace(old,()=> "if(best<(small583?4:thinHistory&&gw===2?3:2)||(best>h*.25&&!tallHistorical593(groups,groups.indexOf(g),g,best,bestStart,h,y0,y1,anchorX,thinHistory,smallBounds583,color)))continue;");
 return next;
}

if(process.argv[1]===fileURLToPath(import.meta.url)){
 const [input,output]=process.argv.slice(2);
 if(!input||!output||input===output)throw Error("Distinct input and output required");
 const result=integrateHistorical593(readFileSync(input,"utf8"));
 const scripts=[...result.matchAll(/<script>([\s\S]*?)<\/script>/g)];
 if(scripts.length!==1)throw Error("Expected one classic analyzer script");
 new Script(scripts[0][1]);
 writeFileSync(output,result);
}
