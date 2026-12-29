package local.stream.shelf;
import android.app.*;
import android.os.*;
import android.widget.*;
import android.view.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.*;
import android.content.res.*;
import java.util.*;
public abstract class Frame extends Activity {
 final int ink=0xff191c3c,sub=0xff545878,accent=0xff4656c0,paper=0xfffcfbff,white=-1,soft=0xffeeeff9;
 final int[] colors={0xfffee090,0xffdcdfff,0xffffdbe4,0xffc9efd2,0xffe9d9ff};
 int port,page;boolean wide;LinearLayout body,root,nav;SharedPreferences prefs;
 int dp(int i){return Math.round(i*getResources().getDisplayMetrics().density);}
 GradientDrawable box(int c,int radius){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(radius));return g;}
 void pad(View t,int h,int v){t.setPadding(dp(h),dp(v),dp(h),dp(v));}
 void click(View t,Runnable f){t.setOnClickListener(v->f.run());t.setFocusable(true);t.setForeground(new RippleDrawable(ColorStateList.valueOf(0x221c225a),null,box(white,20)));}
 LinearLayout layout(boolean row){LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);if(row)l.setGravity(16);return l;}
 LinearLayout line(LinearLayout p,boolean row){LinearLayout l=layout(row);p.addView(l,-1,-2);return l;}
 LinearLayout row(LinearLayout p){return line(p,true);}
 void flex(View t){LinearLayout.LayoutParams a=(LinearLayout.LayoutParams)t.getLayoutParams();a.width=0;a.weight=1;}
 void gap(LinearLayout l,int d){l.addView(new Space(this),dp(d),dp(d));}
 TextView txt(LinearLayout l,String s,int size,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);t.setIncludeFontPadding(false);t.setTypeface(Typeface.create("sans-serif",bold?1:0));t.setPadding(0,dp(3),0,dp(3));l.addView(t,-2,-2);return t;}
 void trim(TextView t,int n){t.setMaxLines(n);t.setEllipsize(TextUtils.TruncateAt.END);}
 TextView pill(LinearLayout l,String s,int bg,int fg,Runnable f){TextView t=txt(l,s,14,fg,true);t.setGravity(17);t.setMinHeight(dp(44));pad(t,15,7);t.setBackground(box(bg,25));click(t,f);return t;}
 void section(LinearLayout p,String s){gap(p,15);txt(p,s,19,ink,true);gap(p,6);}
 LinearLayout card(LinearLayout p,int c){LinearLayout a=line(p,false);a.setBackground(box(c,24));pad(a,18,16);return a;}
 class Art extends Drawable {
  Paint b=new Paint(1);int color;Art(int c){color=c;}
  public void draw(Canvas a){float w=getBounds().width(),h=getBounds().height(),r=Math.min(w*.24f,h*.63f);
   Path clip=new Path();clip.addRoundRect(new RectF(0,0,w,h),dp(26),dp(26),Path.Direction.CW);a.save();a.clipPath(clip);a.drawColor(color);
   b.setColor(0x80ffffff);a.drawRoundRect(w-r*1.4f,h*.61f,w+r,h*.94f,r,r,b);
   b.setColor(color==colors[3]?0xff8fdbba:0xffadb7ff);a.save();a.translate(w-r*.75f,h*.33f);
   for(int i=0;i<10;i++){a.rotate(36);a.drawCircle(0,r*.48f,r*.37f,b);}a.drawCircle(0,0,r*.54f,b);a.restore();
   b.setColor(0xffffd461);a.drawCircle(w-r*1.5f,h*.74f,r*.32f,b);b.setColor(white);a.drawCircle(w-r*.71f,h*.34f,r*.21f,b);a.restore();}
  public void setAlpha(int a){}public void setColorFilter(ColorFilter c){}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
 class Symbol extends View {
  String key;int color;Symbol(String k,int c){super(Frame.this);key=k;color=c;}
  protected void onDraw(Canvas a){float u=Math.min(getWidth(),getHeight())/24f;a.scale(u,u);Paint p=new Paint(1);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.9f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);Path z=new Path();
   switch(key){
    case "Nearby":case "Share":for(int i=0;i<3;i++){int r=5+i*5;a.drawArc(12-r,19-r,12+r,19+r,228,84,false,p);}a.drawPoint(12,19,p);break;
    case "Saved":z.moveTo(5,21);z.lineTo(5,4);z.lineTo(19,4);z.lineTo(19,21);z.lineTo(12,16);z.close();a.drawPath(z,p);break;
    case "Recent":a.drawCircle(12,12,9,p);a.drawLine(12,7,12,12,p);a.drawLine(12,12,16,14,p);break;
    case "Analytics":for(int i=0;i<4;i++){float xx=4+i*5;a.drawLine(xx,19,xx,new float[]{13,7,11,4}[i],p);}break;
    case "Settings":for(int i=0;i<2;i++){int y=7+i*10,x=8+i*8;a.drawLine(3,y,x-3,y,p);a.drawCircle(x,y,3,p);a.drawLine(x+3,y,21,y,p);}break;
    case "Folders":z.moveTo(2,6);z.lineTo(10,6);z.lineTo(12,9);z.lineTo(22,9);z.lineTo(21,19);z.lineTo(3,19);z.close();p.setStyle(Paint.Style.FILL);a.drawPath(z,p);break;
    case "Videos":z.moveTo(7,4);z.lineTo(20,12);z.lineTo(7,20);z.close();p.setStyle(Paint.Style.FILL);a.drawPath(z,p);break;
    case "Audio":a.drawCircle(8,17,4,p);a.drawLine(12,17,12,4,p);a.drawLine(12,4,18,6,p);break;
    case "Images":a.drawRoundRect(2,3,22,21,4,4,p);a.drawCircle(8,9,1.5f,p);a.drawLine(5,18,15,10,p);a.drawLine(15,10,21,16,p);break;
    case "Grid":for(int j=0;j<4;j++){int x=3+j%2*10,y=3+j/2*10;a.drawRoundRect(x,y,x+7,y+7,1,1,p);}break;
    case "List":for(int j=0;j<3;j++)a.drawLine(4,5+j*7,20,5+j*7,p);break;
    case "More":p.setStrokeWidth(3);for(int j=0;j<3;j++)a.drawPoint(12,6+j*6,p);break;
    case "Back":a.drawLine(4,12,20,12,p);a.drawLine(4,12,11,5,p);a.drawLine(4,12,11,19,p);break;
    default:a.drawRoundRect(5,2,19,22,2,2,p);a.drawLine(9,9,15,9,p);a.drawLine(9,14,13,14,p);
   }}
 }
 View icon(LinearLayout l,String k,int c,int bg,int n){FrameLayout f=new FrameLayout(this);f.setBackground(box(bg,n));f.addView(new Symbol(k,c),new FrameLayout.LayoutParams(dp(23),dp(23),17));l.addView(f,dp(n),dp(n));f.setContentDescription(k);return f;}
 public void onCreate(Bundle s){super.onCreate(s);prefs=getPreferences(0);port=prefs.getInt("port",8080);wide=getResources().getConfiguration().screenWidthDp>=720;
  getWindow().setStatusBarColor(0xffecebff);getWindow().setNavigationBarColor(0xff191c3c);getWindow().getDecorView().setSystemUiVisibility(8192);
  LinearLayout shell=layout(wide);shell.setFitsSystemWindows(true);shell.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xffdcdeff,0xfff8f5ff,0xffffe4ed}));
  nav=layout(!wide);body=layout(false);body.setBackground(box(paper,wide?30:0));
  if(wide){pad(shell,12,12);shell.addView(nav,dp(174),-1);shell.addView(body,new LinearLayout.LayoutParams(0,-1,1));pad(nav,7,17);}
  else{shell.addView(body,new LinearLayout.LayoutParams(-1,0,1));nav.setBackground(box(ink,38));pad(nav,6,5);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(68));lp.setMargins(dp(14),dp(6),dp(14),dp(8));shell.addView(nav,lp);}
  if(Build.VERSION.SDK_INT>=35){shell.setOnApplyWindowInsetsListener((v,i)->{int margin=wide?dp(12):0;v.setPadding(margin+i.getSystemWindowInsetLeft(),margin+i.getSystemWindowInsetTop(),margin+i.getSystemWindowInsetRight(),margin+i.getSystemWindowInsetBottom());return i.consumeSystemWindowInsets();});}setContentView(shell);
 }
 abstract void go(int i);abstract String[] tabs();
 void screen(int active,String title,boolean scroll){page=active;body.removeAllViews();nav.removeAllViews();String[] items=tabs();
  if(wide){LinearLayout logo=row(nav);icon(logo,"Videos",white,accent,35);gap(logo,7);txt(logo,"Shelf",22,ink,true);gap(nav,24);}
  for(int j=0;j<items.length;j++){int i=j;boolean on=j==active;LinearLayout b=layout(wide);b.setGravity(wide?19:17);int c=on?(wide?accent:ink):(wide?sub:white);
   if(wide){nav.addView(b,-1,dp(50));gap(nav,5);}else nav.addView(b,new LinearLayout.LayoutParams(0,-1,1));
   if(on)b.setBackground(box(wide?0xbbffffff:white,26));icon(b,items[i],c,0,wide?40:26);txt(b,items[i],wide?15:11,c,on);click(b,()->go(i));}
  if(wide){nav.addView(new Space(this),new LinearLayout.LayoutParams(-1,0,1));txt(nav,items[0].equals("Share")?"Stream Shelf Host":"Stream Shelf",13,sub,true);txt(nav,items[0].equals("Share")?"Version 5.0.8":"Version 5.0.1",12,sub,false);}
  root=layout(false);pad(root,wide?24:16,wide?18:12);
  if(scroll){ScrollView sc=new ScrollView(this);body.addView(sc,-1,-1);sc.addView(root);}else body.addView(root,-1,-1);
  if(title!=null){txt(root,title,wide?31:26,ink,true);gap(root,12);}
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void copy(String s){getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Link",s));toast("Link copied");}
 void portDialog(){EditText e=new EditText(this);e.setInputType(2);e.setText(""+port);e.selectAll();new AlertDialog.Builder(this).setTitle("HTTP port").setView(e).setPositiveButton("Save",(d,w)->{try{int p=Integer.parseInt(e.getText().toString());if(p>=1&&p<=65535){port=p;prefs.edit().putInt("port",p).apply();go(0);return;}}catch(Exception ignored){}toast("Enter a valid port");}).setNegativeButton("Cancel",null).show();}
}


