(()=>{
const $=id=>document.getElementById(id);
const el=(parent,tag,text,cls)=>{let n=document.createElement(tag);if(text!=null)n.textContent=text;if(cls)n.className=cls;parent.appendChild(n);return n};
const btn=(p,text,fn)=>{const n=el(p,'button',text);n.onclick=fn;return n};
let observers=[];let mode='All files',rows=false,oldPath=null,timer;
const palette=['#ffe299','#dedefe','#ffdae3','#c8efd5','#e9dbff'];
function notice(s){$('notice').textContent=s;clearTimeout(timer);timer=setTimeout(()=>$('notice').textContent='',2600)}
function kind(f){if(f.directory)return 'Folders';let ext=f.name.split('.').pop().toLowerCase();return /^(mp4|avi|mov|mkv|webm|ts|3gp|m4v|wmv|mpg|mpeg|ogv|mts|m2ts|f4v|divx|rmvb|asf|mxf|vob|flv)$/.test(ext)?'Videos':/^(mp3|opus|wav|ogg|m4a|aac|flac|mka|wma|aiff|amr|oga|ac3|alac|m4b)$/.test(ext)?'Audio':/^(png|jpg|jpeg|webp|gif|bmp|heic|heif|avif)$/.test(ext)?'Images':'Documents'}
function path(f){return currentPath.replace(/\/$/,'')+'/'+(f.relativePath||'')+f.name}
function url(f){return location.origin+encodePath(path(f))}
async function copy(f){
 const s=url(f);try{await navigator.clipboard.writeText(s)}catch(e){
 let a=el($('viewer').open?$('viewer'):document.body,'textarea');a.value=s;a.style.cssText='position:fixed;top:0;left:0;opacity:.01';a.select();let ok=false;try{ok=document.execCommand('copy')}catch(e){}a.remove();if(!ok){prompt('Copy this file link',s);return}}
 notice('Link copied for '+f.name)
}
function download(parent,f){const a=el(parent,'a','Download');a.href=url(f);a.download=f.name}
let previewTask=null,trackURL=null;
function tracks(m){
 const actions=$('actions');
 const speed=el(actions,'select');speed.setAttribute('aria-label','Playback speed');
 for(let n of [.5,.75,1,1.25,1.5,1.75,2,2.5,3]){let option=el(speed,'option',n+'×');option.value=n;option.selected=n===1}
 speed.onchange=()=>m.playbackRate=Number(speed.value);
 btn(actions,'−10s',()=>m.currentTime=Math.max(0,m.currentTime-10));
 btn(actions,'+10s',()=>m.currentTime+=10);
 const loop=btn(actions,'Repeat off',()=>{m.loop=!m.loop;loop.textContent=m.loop?'Repeat on':'Repeat off'});
 if(m.tagName!=='VIDEO')return;
 const sub=el(actions,'input');sub.type='file';sub.accept='.srt,.vtt';sub.hidden=true;
 btn(actions,'Subtitles',()=>sub.click());
 sub.onchange=async()=>{const file=sub.files[0];if(!file||file.size>4194304)return;
 let s=await file.text();if(!s.startsWith('WEBVTT'))s='WEBVTT\n\n'+s.replace(/(\d\d:\d\d:\d\d),(\d{3})/g,'$1.$2');
 m.querySelectorAll('track').forEach(t=>t.remove());if(trackURL)URL.revokeObjectURL(trackURL);
 trackURL=URL.createObjectURL(new Blob([s],{type:'text/vtt'}));const t=el(m,'track');t.kind='subtitles';t.label=file.name;t.default=true;t.src=trackURL;t.track.mode='showing'};
 if(document.pictureInPictureEnabled)btn(actions,'Picture in picture',()=>m.requestPictureInPicture().catch(()=>{}));
}
async function contents(f,extension,signal){
 const plain=/^(txt|log|md|csv|tsv|srt|vtt|ass|ssa|json|xml|html?|css|js|jsx|py|java|c|cpp|kt|yaml|yml|ini|sql|sh|svg|toml|rs|php|go)$/.test(extension);
 const archive=/^(zip|cbz|jar|epub)$/.test(extension);
 if(!plain&&!archive&&!/^(docx|pptx|xlsx|odt|ods|odp)$/.test(extension))return 'No browser preview for this type. Download it or choose another app.';
 const r=await fetch(url(f),{signal,headers:plain?{Range:'bytes=0-524287'}:{}});
 if(!r.ok)throw Error();const limit=plain?524288:33554432;
 if(!plain&&Number(r.headers.get('content-length'))>limit)throw Error();
 const reader=r.body.getReader(),chunks=[];let length=0;
 while(true){let {value,done}=await reader.read();if(done)break;
 if(length+value.length>limit){reader.cancel();if(!plain)throw Error();chunks.push(value.subarray(0,limit-length));length=limit;break}
 chunks.push(value);length+=value.length}
 const bytes=new Uint8Array(length);let offset=0;for(let x of chunks){bytes.set(x,offset);offset+=x.length}
 const decoder=new TextDecoder();if(plain)return decoder.decode(bytes)+(length===limit?'\n[First 512 KB]':'');
 const lines=[];let budget=8388608;const parts=fflate.unzipSync(bytes,{filter:e=>{
 if(archive){if(lines.length<5000)lines.push(e.name+'    '+e.originalSize+' B');return false}
 if(!/^(word\/document\.xml|content\.xml|ppt\/slides\/slide\d+\.xml|xl\/sharedStrings\.xml|xl\/worksheets\/sheet\d+\.xml)$/.test(e.name)||e.originalSize>budget)return false;
 budget-=e.originalSize;return true}});
 if(!archive)lines.push('Text-only preview','');
 for(let data of Object.values(parts)){let xml=decoder.decode(data);if(xml.includes('<!DOCTYPE'))continue;
 let doc=new DOMParser().parseFromString(xml,'application/xml');
 for(let n of doc.getElementsByTagName('*'))if(['p','si','row'].includes(n.localName))lines.push(n.textContent)}
 return lines.join('\n').slice(0,500000)
}
function preview(f){
 const t=kind(f),ext=f.name.split('.').pop().toLowerCase();if(!$('viewer').showModal){window.open(url(f),'_blank','noopener');return}
 $('now').textContent=f.name;$('actions').replaceChildren();$('preview').replaceChildren();
 $('viewer').showModal();
 if(['Videos','Audio','Images'].includes(t)){
 const m=el($('preview'),t==='Images'?'img':t==='Videos'?'video':'audio');m.controls=true;m.autoplay=true;m.playsInline=true;
 if(t!=='Images'){
 tracks(m);let key='resume:'+path(f);
 m.onloadedmetadata=()=>{try{let position=Number(localStorage.getItem(key));if(position>5&&position<m.duration-6)m.currentTime=position}catch(e){}};
 m.onpause=()=>{try{localStorage.setItem(key,String(m.currentTime))}catch(e){}};
 m.onended=()=>{try{localStorage.removeItem(key)}catch(e){}}
 }else{m.onclick=()=>m.classList.toggle('large');m.title='Tap to zoom'}
 m.onerror=()=>{if(m.isConnected)el($('preview'),'p','This browser cannot decode the file. Try another app or copy the link.')};m.src=url(f)
 }else if(ext==='pdf'){
 let frame=el($('preview'),'iframe');frame.title=f.name;frame.src=url(f);frame.style.height='62vh'
 }else{
 let pre=el($('preview'),'pre','Preparing preview…');previewTask=new AbortController();
 contents(f,ext,previewTask.signal).then(s=>pre.textContent=s||'No text found').catch(()=>pre.textContent='Cannot preview this file. Archive limit is 32 MB.')
 }
 btn($('actions'),'Copy link',()=>copy(f));download($('actions'),f);
 if(/Android/.test(navigator.userAgent)){let a=el($('actions'),'a','Open with…');a.href='intent://'+url(f).split('://')[1]+'#Intent;scheme='+location.protocol.slice(0,-1)+';action=android.intent.action.VIEW;end'}
}
$('dismiss').onclick=()=>$('viewer').close();$('viewer').onclose=()=>{if(previewTask)previewTask.abort();if(trackURL)URL.revokeObjectURL(trackURL);$('preview').querySelectorAll('audio,video').forEach(m=>{m.pause();m.removeAttribute('src');m.load()});$('preview').replaceChildren()};
function choose(k){mode=k;for(const b of $('categories').children)b.classList.toggle('sel',b.dataset.k===k);draw()}
for(const [symbol,k] of [['▦','All files'],['▰','Folders'],['▶','Videos'],['♫','Audio'],['◩','Images'],['▤','Documents']]){
 const b=btn($('categories'),'',()=>choose(k));b.dataset.k=k;el(b,'i',symbol);el(b,'span',k);b.className=k===mode?'sel':''
}
$('server').textContent=location.host;
function group(title,data){
 if(!data.length)return;el($('collection'),'h2',title+'  ·  '+data.length);let g=el($('collection'),'div',null,rows?'sgrid rows':'sgrid');
 let index=0;
 function appendBatch(){
 const stop=Math.min(index+60,data.length),frag=document.createDocumentFragment();
 for(;index<stop;index++){const i=index,f=data[i];
  const a=el(frag,'article');a.style.setProperty('--t',palette[i%5]);let b=btn(a,'',()=>f.directory?loadPath(path(f)):preview(f));b.className='entry';b.title=f.name;
  const k=kind(f),ico=el(b,'i',f.directory?'':f.name.includes('.')?f.name.split('.').pop().slice(0,5).toUpperCase():'FILE');
  if(f.directory)ico.innerHTML='<svg viewBox="0 0 24 24"><path d="M2 6q0-2 2-2h6l3 3h7q2 0 2 2v9q0 2-2 2H4q-2 0-2-2z"/></svg>';
  else if(k==='Images'&&$('radioGrid')){const img=el(b,'img',null,'shot');img.loading='lazy';img.alt='';img.onload=()=>ico.remove();img.onerror=()=>img.remove();img.src='/api/file/thumbnail?path='+encodeURIComponent(path(f))}
  const info=el(b,'span');el(info,'b',f.name);let date=Number(f.modified)>0?new Date(+f.modified).toLocaleDateString():'';
  el(info,'small',[f.directory?'Folder':f.length,date].filter(Boolean).join(' · '));
  if(!f.directory){const q=el(a,'div',null,'quick');btn(q,'Copy link',()=>copy(f));download(q,f)}
 }
 g.appendChild(frag);
 }
 appendBatch();
 if(index<data.length){
 const more=btn($('collection'),'Show more',()=>{appendBatch();if(index>=data.length)more.remove()});
 if('IntersectionObserver' in window){
 let observer=new IntersectionObserver(entries=>{if(entries[0].isIntersecting){observer.unobserve(more);more.click();if(more.isConnected)observer.observe(more)}},{rootMargin:'500px'});
 observers.push(observer);observer.observe(more);
 }
 }
}
function draw(){
 if(!document.body.classList.contains('library'))return;
 const parts=currentPath.split('/').filter(Boolean);
 if(oldPath!==currentPath){oldPath=currentPath;$('find').value='';mode='All files';for(const n of $('categories').children)n.classList.toggle('sel',n.dataset.k===mode)}
 $('heading').textContent=parts[parts.length-1]||'Shared files';$('crumbs').replaceChildren();btn($('crumbs'),'Home',()=>loadPath('/'));
 parts.forEach((part,i)=>{el($('crumbs'),'span','›');btn($('crumbs'),part,()=>loadPath('/'+parts.slice(0,i+1).join('/')))});$('crumbs').scrollLeft=$('crumbs').scrollWidth;
 const q=$('find').value.toLowerCase(),order=$('order').value;
 const orderNames=window.Intl&&Intl.Collator?new Intl.Collator(undefined,{numeric:true,sensitivity:'base'}):{compare:(a,b)=>a.localeCompare(b)};const data=files.filter(f=>f.name!=='..'&&f.name!=='.'&&(mode==='All files'||kind(f)===mode)&&f.name.toLowerCase().includes(q));
 data.sort((a,b)=>order==='new'||order==='old'?(order==='new'?-1:1)*(a.modified-b.modified):(order==='z'?-1:1)*orderNames.compare(a.name,b.name));
 $('total').textContent=data.length+' '+(data.length===1?'item':'items')+'  ·  '+(allowEditing?($('uploadOnly')?'Uploads open':'Editing allowed'):'Read only');
 observers.forEach(o=>o.disconnect());observers=[];$('collection').replaceChildren();group('Folders',data.filter(f=>f.directory));group('Files',data.filter(f=>!f.directory));
 if(!data.length)el($('collection'),'p',q||mode!=='All files'?'No matches here. Try another filter.':'This folder is empty.')
}
let typing;$('find').oninput=()=>{clearTimeout(typing);typing=setTimeout(draw,115)};$('order').onchange=draw;$('layout').onclick=()=>{rows=!rows;$('layout').textContent=rows?'Grid':'List';draw()};
$('up').onclick=()=>loadPath('/'+currentPath.split('/').filter(Boolean).slice(0,-1).join('/'));$('reload').onclick=()=>loadPath(currentPath);
$('manage').onclick=()=>{document.body.classList.remove('library');renderFileList();scrollTo(0,0)};
$('backShelf').onclick=()=>{document.body.classList.add('library');loadPath(currentPath);scrollTo(0,0)};
const original=renderFileList;renderFileList=function(){if(document.body.classList.contains('library'))draw();else original()};
})();

