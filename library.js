(function(){
 const $=id=>document.getElementById(id),box=$('items'),rows=Array.from(box.querySelectorAll('article'));
 const path=$('title').textContent,parts=path.split('/').filter(Boolean);
 $('title').textContent=parts[parts.length-1]||'Shared files';
 parts.slice(0,-1).forEach((part,i)=>{
   const a=document.createElement('a');a.textContent='› '+part;
   a.href='/'+parts.slice(0,i+1).map(encodeURIComponent).join('/')+'?forceContents=1';
   $('trail').insertBefore(a,$('trail').lastElementChild);
 });
 const send=$('send'),status=$('status');
 if(send){
   send.hidden=false;
   const picker=send.querySelector('input');
   function upload(files){
     if(!files.length||picker.disabled)return;
     const form=new FormData();
     for(const f of files){
       if(rows.some(r=>r.querySelector('b').textContent===f.name)&&!confirm('An item named '+f.name+' exists. Continue with this upload?'))return;
       form.append('files[]',f,f.name);
     }
     picker.disabled=true;status.textContent='Sending files…';
     const x=new XMLHttpRequest();
     x.open('PUT','/api/file/upload?path='+encodeURIComponent(path));
     x.upload.onprogress=e=>{if(e.lengthComputable)status.textContent='Uploading '+Math.round(e.loaded*100/e.total)+'%'};
     x.onloadend=()=>{
       picker.disabled=false;picker.value='';
       if(x.status===204){location.reload();return}
       status.textContent='Upload failed '+(x.status?'(HTTP '+x.status+')':'— connection lost')+'. Check write access and duplicate names.';
     };
     x.send(form);
   }
   picker.onchange=()=>upload(picker.files);
   document.ondragover=e=>e.preventDefault();
   document.ondrop=e=>{
     e.preventDefault();
     if(Array.from(e.dataTransfer.items||[]).some(i=>{const entry=i.webkitGetAsEntry&&i.webkitGetAsEntry();return entry&&entry.isDirectory})){
       status.textContent='Open File manager to drop complete folders.';return;
     }
     upload(e.dataTransfer.files);
   };
 }
 if($('logout'))$('logout').onclick=()=>fetch('/api/user/logout',{method:'POST'}).then(()=>location.assign('/'));
 window.addEventListener('DOMContentLoaded',()=>{
   const media=window.shelfMedia;
   let type='All files';
   for(const row of rows){
     const name=row.querySelector('b').textContent,folder=row.classList.contains('folder'),file={name,directory:folder};
     row.key=name.toLowerCase();row.kind=folder?'Folders':media?media.kind(file):'Files';
     if(folder)continue;
     const link=row.querySelector('.entry'),icon=link.querySelector('i');
     icon.textContent=name.includes('.')?name.split('.').pop().slice(0,7).toUpperCase():'FILE';
     if(!media)continue;
     const copy=row.querySelector('button');copy.hidden=false;copy.onclick=()=>media.copy(file);
     link.onclick=e=>{
       if(e.ctrlKey||e.shiftKey||e.metaKey||e.altKey)return;
       media.preview(file);e.preventDefault();
     };
     if(row.kind==='Images'&&box.dataset.thumbs==='yes'&&'loading' in HTMLImageElement.prototype){
       const img=new Image();img.loading='lazy';img.alt='';img.onload=()=>icon.hidden=true;img.onerror=()=>img.remove();
       link.insertBefore(img,icon);img.src='/api/file/thumbnail?path='+encodeURIComponent(path.replace(/\/$/,'')+'/'+name);
     }
   }
   function filter(){
     const q=$('query').value.toLowerCase();let n=0;
     for(const row of rows){row.hidden=(type!=='All files'&&row.kind!==type)||!row.key.includes(q);if(!row.hidden)n++}
     $('empty').hidden=n!==0||!rows.length;
     $('count').textContent=n+(n===1?' item':' items')+' · '+location.host;
   }
   for(const label of media?['All files','Folders','Videos','Audio','Images','Documents']:['All files','Folders','Files']){
     const b=document.createElement('button');b.textContent=label;if(label===type)b.className='active';
     b.onclick=()=>{$('types').querySelector('.active').className='';b.className='active';type=label;filter()};
     $('types').appendChild(b);
   }
   $('query').oninput=filter;
   $('view').onclick=()=>{$('view').textContent=box.classList.toggle('list')?'Grid':'List'};
   $('sort').onchange=()=>{
     const mode=$('sort').value;
     rows.sort((a,b)=>Number(b.kind==='Folders')-Number(a.kind==='Folders')||
       (mode==='new'||mode==='old'?(mode==='new'?-1:1)*(a.dataset.time-b.dataset.time):(mode==='z'?-1:1)*a.key.localeCompare(b.key,undefined,{numeric:true})));
     const fragment=document.createDocumentFragment();for(const row of rows)fragment.appendChild(row);box.appendChild(fragment);
   };
   $('tools').hidden=false;filter();
 });
})();
