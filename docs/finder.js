const el=id=>document.getElementById(id),find=el('find'),result=el('result'),openLink=el('open');
function privateHost(name){
 if(name==='streamshelf.local')return true;
 const parts=name.split('.');
 if(parts.length!==4||parts.some(n=>! /^(0|[1-9][0-9]{0,2})$/.test(n)||+n>255))return false;
 const [a,b]=parts.map(Number);
 return a===10||(a===172&&b>=16&&b<=31)||(a===192&&b===168);
}
document.querySelector('form').onsubmit=e=>{
 e.preventDefault();
 const host=el('ip').value.trim().toLowerCase();
 if(!privateHost(host)){result.textContent='Enter a private IPv4 address or streamshelf.local.';return}
 location.assign((el('tls').checked?'https://':'http://')+host+':'+Number(el('port').value)+'/');
};
find.onclick=async()=>{
 const port=el('port');
 if(!port.checkValidity()){el('manual').open=true;port.reportValidity();return}
 const base='http://streamshelf.local:'+Number(port.value)+'/';
 openLink.hidden=true;find.disabled=true;result.textContent='Looking for Stream Shelf on this network…';
 const controller=new AbortController(),timer=setTimeout(()=>controller.abort(),15000);
 try{
  const response=await fetch(base+'.well-known/stream-shelf',{credentials:'omit',referrerPolicy:'no-referrer',redirect:'error',signal:controller.signal,cache:'no-store'});
  if(!response.ok||await response.text()!=='stream-shelf-v1')throw Error();
  openLink.href=base;openLink.hidden=false;result.textContent='Host found at '+base;
 }catch{
  result.textContent='Could not confirm Host. Allow local network access or use the address on your phone.';
  el('manual').open=true;
 }finally{clearTimeout(timer);find.disabled=false}
};
