import fs from 'node:fs';
import {pathToFileURL} from 'node:url';
import path from 'node:path';
const src=fs.readFileSync('../../scalp-atlas-new/shockNativeEngine.ts','utf8');
fs.mkdirSync('app/src/main/assets',{recursive:true});
fs.writeFileSync('legacy-temp.mjs',src);
const {SHOCK_NATIVE_HTML:html}=await import(pathToFileURL(path.resolve('legacy-temp.mjs')).href);
const anchor='  window.ScalpAtlasAnalyze=function';
if(!html.includes(anchor)||!html.includes('scaritaV1')) throw Error('Optical source missing');
const engine=html.slice(0,html.indexOf(anchor))+`
 window.observeV1=function(url){
   const im=new Image();
   im.onerror=()=>send({type:'OBS',status:'UNREADABLE'});
   im.onload=()=>{
     try{
       canvas.width=im.width;canvas.height=im.height;
       ctx.drawImage(im,0,0);
       const w=canvas.width,h=canvas.height,p=ctx.getImageData(0,0,w,h).data;
       const normal=findCandle(p,w,h),small=findCandle(p,w,h,true);
       let c=normal,bounds=null;
       if(small&&small.bodyHeight>=3&&small.bodyHeight<=4&&small.opticalQuality>=80&&
          (!normal||small.x>normal.x+2||(Math.abs(small.x-normal.x)<=2&&small.dir===normal.dir))){
         c=small;bounds={left:small.left583,right:small.right583};
       }
       if(!c) return send({type:'OBS',status:'UNREADABLE'});
       const o=readOpticalChannel(p,w,h,c.x,bounds);
       send({type:'OBS',status:o.status,evidence:o.scaritaV1||null});
     }catch(e){send({type:'OBS',status:'UNREADABLE'});}
   };
   im.src=url;
 };
 send({type:'READY'});
})();
</script></body></html>`;
fs.writeFileSync('app/src/main/assets/observer.html',engine);
fs.unlinkSync('legacy-temp.mjs');
