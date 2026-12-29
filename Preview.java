package local.stream.shelf;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.util.Xml;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.xmlpull.v1.XmlPullParser;
class Preview{
 Viewer a;String ext;int page,count;File tmp;ImageView image;TextView nums;boolean busy;float zoom=1;
 Preview(Viewer v){a=v;ext=Formats.ext(a.name);}
 static void transfer(InputStream in,OutputStream out,int max)throws IOException{byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){if((max-=n)<0)throw new IOException("Preview size limit");out.write(b,0,n);}}
 void show(){new Thread(()->{
  try(InputStream in=Formats.input(a,a.uri)){
   if(a.kind.equals("Text")){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;while(out.size()<524288&&(n=in.read(b))>0)out.write(b,0,n);text(out.toString("UTF-8")+(out.size()>=524288?"\n\n[First 512 KB]":""));return;}
   tmp=File.createTempFile("preview","."+ext,a.getCacheDir());try(OutputStream out=new FileOutputStream(tmp)){transfer(in,out,64*1024*1024);}
   if(a.closed)return;
   if(a.kind.equals("Images")||ext.equals("pdf")){a.ui.post(()->{if(!a.closed)canvas();else tmp.delete();});return;}
   text(archive());
  }catch(Exception|OutOfMemoryError e){fail();}finally{if(tmp!=null&&(a.closed||(!a.kind.equals("Images")&&!ext.equals("pdf"))))tmp.delete();}
 }).start();}
 void fail(){a.ui.post(()->{if(!a.closed){busy=false;a.state.setText("Preview unavailable or over 64 MB. Try Open with…");a.state.bringToFront();}});}
 void text(String body){a.ui.post(()->{if(a.closed)return;a.stage.removeAllViews();ScrollView scroll=new ScrollView(a);TextView t=new TextView(a);t.setTextIsSelectable(true);t.setTextColor(0xffe4e6ff);t.setTypeface(Typeface.MONOSPACE);t.setTextSize(15);t.setPadding(30,16,30,25);t.setText(body.isEmpty()?"No text to preview":body);scroll.addView(t);a.stage.addView(scroll,-1,-1);LinearLayout tools=a.toolRow();a.label(tools,a.kind.equals("Archives")?"Archive contents":a.kind.equals("Documents")?"Extracted text":"Text",13);a.button(tools,"A−",()->t.setTextSize(Math.max(10,t.getTextSize()/a.getResources().getDisplayMetrics().scaledDensity-2)));a.button(tools,"A+",()->t.setTextSize(Math.min(36,t.getTextSize()/a.getResources().getDisplayMetrics().scaledDensity+2)));});}
 String archive()throws Exception{
  StringBuilder b=new StringBuilder();int budget=8388608;
  try(ZipFile z=new ZipFile(tmp)){Enumeration<? extends ZipEntry> es=z.entries();int entries=0;while(es.hasMoreElements()&&++entries<=5000&&b.length()<400000){
   ZipEntry e=es.nextElement();String path=e.getName();if(a.kind.equals("Archives")){b.append(path).append(e.isDirectory()?"":"    "+e.getSize()+" B").append('\n');continue;}
   if(!path.matches("word/document.xml|content.xml|ppt/slides/slide[0-9]+.xml|xl/sharedStrings.xml|xl/worksheets/sheet[0-9]+.xml"))continue;
   if(e.getSize()<0||e.getSize()>budget)continue;budget-=(int)e.getSize();
   try(InputStream input=z.getInputStream(e)){ByteArrayOutputStream bytes=new ByteArrayOutputStream();transfer(input,bytes,(int)e.getSize());XmlPullParser xp=Xml.newPullParser();xp.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);xp.setInput(new ByteArrayInputStream(bytes.toByteArray()),"UTF-8");
    while(xp.next()!=XmlPullParser.END_DOCUMENT&&b.length()<400000){if(xp.getEventType()==XmlPullParser.TEXT&&!xp.isWhitespace())b.append(xp.getText()).append(' ');else if(xp.getEventType()==XmlPullParser.END_TAG&&xp.getName().matches("p|row|table-row|h"))b.append('\n');}b.append("\n\n");
   }
  }}return b.toString();
 }
 void canvas(){
  a.stage.removeAllViews();a.stage.addView(a.state,-1,-1);image=new ImageView(a);a.stage.addView(image,-1,-1);LinearLayout tools=a.toolRow();
  if(ext.equals("pdf")){a.button(tools,"Previous",()->{if(page>0&&!busy){page--;load();}});nums=a.label(tools,"…",13);a.button(tools,"Next",()->{if(page+1<count&&!busy){page++;load();}});}
  a.button(tools,"−",()->scale(zoom/1.5f));a.button(tools,"Fit",()->scale(1));a.button(tools,"+",()->scale(zoom*1.5f));a.button(tools,"Rotate",()->image.setRotation((image.getRotation()+90)%360));
  ScaleGestureDetector pinch=new ScaleGestureDetector(a,new ScaleGestureDetector.SimpleOnScaleGestureListener(){public boolean onScale(ScaleGestureDetector s){scale(zoom*s.getScaleFactor());return true;}});
  a.stage.setOnTouchListener(new View.OnTouchListener(){float x,y;public boolean onTouch(View v,MotionEvent e){pinch.onTouchEvent(e);if(e.getActionMasked()==2&&!pinch.isInProgress()&&zoom>1){image.setTranslationX(image.getTranslationX()+e.getX()-x);image.setTranslationY(image.getTranslationY()+e.getY()-y);}x=e.getX();y=e.getY();return true;}});
  load();
 }
 void scale(float z){zoom=Math.max(1,Math.min(7,z));image.setScaleX(zoom);image.setScaleY(zoom);if(zoom==1){image.setTranslationX(0);image.setTranslationY(0);}}
 void load(){busy=true;new Thread(()->{try{
  Bitmap bmp;if(ext.equals("pdf")){try(PdfRenderer pdf=new PdfRenderer(ParcelFileDescriptor.open(tmp,ParcelFileDescriptor.MODE_READ_ONLY));PdfRenderer.Page p=pdf.openPage(page)){count=pdf.getPageCount();float k=2400f/Math.max(p.getWidth(),p.getHeight());bmp=Bitmap.createBitmap(Math.max(1,(int)(p.getWidth()*k)),Math.max(1,(int)(p.getHeight()*k)),Bitmap.Config.ARGB_8888);bmp.eraseColor(-1);p.render(bmp,null,null,1);}}
  else{BitmapFactory.Options op=new BitmapFactory.Options();op.inJustDecodeBounds=true;BitmapFactory.decodeFile(tmp.getPath(),op);op.inSampleSize=1;while(Math.max(op.outWidth,op.outHeight)/op.inSampleSize>3000)op.inSampleSize*=2;op.inJustDecodeBounds=false;bmp=BitmapFactory.decodeFile(tmp.getPath(),op);if(bmp==null)throw new IOException();}
  a.ui.post(()->{if(a.closed)return;busy=false;a.state.setText("");image.setImageBitmap(bmp);if(nums!=null)nums.setText((page+1)+" / "+count);scale(1);});
 }catch(Exception|OutOfMemoryError e){fail();}}).start();}
}
