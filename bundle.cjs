const fs=require('fs'),read=f=>fs.readFileSync(f,'utf8'),resource=f=>read('assets/shttps-static-public/'+f);
const css=['common.css','file-browser/file-browser.css','shelf.css'].map(resource).join('\n');
const scripts=['common.js','file-browser/file-browser.js','fflate.js','shelf.js'].map(f=>'<script>\n'+resource(f)+'\n</script>').join('\n');
const compat=`<script>if(!Element.prototype.replaceChildren)Element.prototype.replaceChildren=function(){while(this.firstChild)this.removeChild(this.firstChild);for(var i=0;i<arguments.length;i++)this.appendChild(arguments[i])}</script>`;
const startup=`<script>
(function(){
 var fallback=document.getElementById('basic');
 function recover(){fallback.textContent="Basic file list · advanced controls unavailable"}
 try{
  if(typeof onPageLoad!=='function'||!document.getElementById('categories').children.length){recover();return}
  document.body.classList.remove('library');
  onPageLoad();
  document.getElementById('backShelf').onclick=function(){location.assign(encodePath(currentPath)+'?forceContents=1')};
 }catch(err){recover()}
})();
</script>`;
fs.writeFileSync('assets/file-browser.html',read('browser-shell.html').replace('</head>',()=>'<style>'+css+'</style></head>').replace('</body>',()=>compat+scripts+startup+'</body>'));

const player=resource('shelf.js').split('function choose(k)')[0];
const media=player+'\nwindow.shelfMedia={preview,copy,kind};})();';
fs.writeFileSync('assets/library.html',read('library-shell.html')
 .replace('<!--controls-->',()=>'<script>'+read('library.js')+'</script>')
 .replace('<!--player-->',()=>compat+'<script>var currentPath=decodeURIComponent(location.pathname);function encodePath(p){return p.split("/").map(encodeURIComponent).join("/")}</script><script>'+media+'</script><script>'+resource('fflate.js')+'</script>'));
