package local.stream.shelf;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import org.videolan.libvlc.*;
import org.videolan.libvlc.util.VLCVideoLayout;

public class Viewer extends Activity {
 Uri uri;String name,kind,key;volatile boolean closed;Preview preview;boolean media,audio,drag,ended,loop,hidden,focused,wasPlaying;
 FrameLayout stage;LinearLayout buttons,top,bottom;TextView play,time,state;SeekBar seek;
 LibVLC lib;MediaPlayer player;ParcelFileDescriptor fd;File sidecar;
 Handler ui=new Handler(Looper.getMainLooper());long resume,markA=-1,markB=-1;long saved;
 android.media.AudioManager sound;final int white=0xfff6f6ff,blue=0xff5363db;
 int px(int d){return Math.round(d*getResources().getDisplayMetrics().density);}
 TextView label(LinearLayout p,String s,int size){TextView t=new TextView(this);t.setTextColor(white);t.setTextSize(size);t.setText(s);t.setGravity(17);t.setPadding(px(9),px(8),px(9),px(8));p.addView(t,-2,-2);return t;}
 TextView button(LinearLayout p,String s,Runnable f){TextView t=label(p,s,14);t.setTypeface(null,1);t.setMinHeight(px(44));t.setMinWidth(px(44));android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setCornerRadius(px(26));bg.setColor(s.equals("Play")?blue:0xee2e314a);t.setBackground(bg);((LinearLayout.LayoutParams)t.getLayoutParams()).setMargins(px(3),0,px(3),0);t.setOnClickListener(v->{show();f.run();});return t;}
 LinearLayout line(){LinearLayout r=new LinearLayout(this);r.setGravity(17);return r;}
 void note(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
 public void onCreate(Bundle b){
  super.onCreate(b);uri=getIntent().getData();name=getIntent().getStringExtra("name");kind=Formats.group(name);audio=kind.equals("Audio");media=audio||kind.equals("Videos");key="resume:"+uri;resume=getPreferences(0).getLong(key,0);
  getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);
  FrameLayout root=new FrameLayout(this);root.setBackgroundColor(0xff101222);root.setFitsSystemWindows(true);setContentView(root);
  stage=new FrameLayout(this);FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(-1,-1);if(!media){sp.topMargin=px(62);sp.bottomMargin=px(55);}root.addView(stage,sp);
  top=line();top.setBackgroundColor(0xce101222);top.setPadding(px(5),px(7),px(5),px(7));root.addView(top,new FrameLayout.LayoutParams(-1,-2,48));
  button(top,"←",this::finish);TextView title=label(top,name,16);title.setSingleLine();title.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));button(top,"Open with…",()->Formats.choose(this,uri,name));
  bottom=new LinearLayout(this);bottom.setOrientation(1);bottom.setPadding(px(5),px(6),px(5),px(7));bottom.setBackgroundColor(0xd0101222);root.addView(bottom,new FrameLayout.LayoutParams(-1,-2,80));
  state=new TextView(this);state.setGravity(17);state.setTextColor(white);state.setTextSize(17);state.setText("Opening…");stage.addView(state,-1,-1);
  if(media)startPlayer();else {preview=new Preview(this);preview.show();}
 }
 LinearLayout toolRow(){HorizontalScrollView sc=new HorizontalScrollView(this);sc.setFillViewport(true);sc.setHorizontalScrollBarEnabled(false);buttons=line();sc.addView(buttons);bottom.addView(sc,-1,-2);return buttons;}
 long swipe=-1;boolean mini;
 Runnable clearHint=()->state.setText(audio?"♫\n"+name:"");
 void hint(String s){state.setText(s);ui.removeCallbacks(clearHint);ui.postDelayed(clearHint,900);}
 void pip(){if(Build.VERSION.SDK_INT>=26)try{mini=true;hide();if(!enterPictureInPictureMode(new PictureInPictureParams.Builder().build())){mini=false;show();}}catch(Exception e){mini=false;show();note("Mini player unavailable");}}
 public void onPictureInPictureModeChanged(boolean b,android.content.res.Configuration c){super.onPictureInPictureModeChanged(b,c);mini=b;if(b)hide();else show();}
 protected void onStop(){if(player!=null&&player.isPlaying())player.pause();super.onStop();}
 void startPlayer(){
  setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);sound=getSystemService(android.media.AudioManager.class);
  try{
   VLCVideoLayout surface=new VLCVideoLayout(this);stage.addView(surface,0,new FrameLayout.LayoutParams(-1,-1));
   lib=new LibVLC(this,new ArrayList<>(Arrays.asList("--network-caching=1100","--no-video-title-show")));
   player=new MediaPlayer(lib);player.attachViews(surface,null,true,false);
   Media m;if("content".equals(uri.getScheme())){fd=getContentResolver().openFileDescriptor(uri,"r");m=new Media(lib,fd.getFileDescriptor());}else m=new Media(lib,uri);
   m.setHWDecoderEnabled(true,false);m.addOption(":no-video-title-show");player.setMedia(m);m.release();String sub=getIntent().getStringExtra("subtitle");if(sub!=null)player.addSlave(0,Uri.parse(sub),true);
   LinearLayout bar=line();bottom.addView(bar,-1,-2);time=label(bar,"0:00",12);seek=new SeekBar(this);seek.setMax(10000);seek.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffaeb6ff));bar.addView(seek,new LinearLayout.LayoutParams(0,px(41),1));
   seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onStartTrackingTouch(SeekBar s){drag=true;show();}
    public void onProgressChanged(SeekBar s,int i,boolean user){if(user)time.setText(clock(player.getLength()*i/10000));}
    public void onStopTrackingTouch(SeekBar s){drag=false;player.setPosition(s.getProgress()/10000f);show();}
   });
   play=button(bar,"Play",this::toggle);toolRow();
   button(buttons,"−10 s",()->jump(-10000));button(buttons,"+10 s",()->jump(10000));button(buttons,"Speed",this::speed);button(buttons,"Audio",()->tracks(false));button(buttons,"Subtitles",()->tracks(true));button(buttons,"Fit",this::fit);if(!audio&&Build.VERSION.SDK_INT>=26&&getPackageManager().hasSystemFeature("android.software.picture_in_picture"))button(buttons,"Mini player",this::pip);button(buttons,"More",this::more);
   stage.setOnTouchListener(new View.OnTouchListener(){GestureDetector gestures=new GestureDetector(Viewer.this,new GestureDetector.SimpleOnGestureListener(){
    int mode,volume;float light;long startPos;
    public boolean onDown(MotionEvent e){mode=0;volume=sound.getStreamVolume(3);light=getWindow().getAttributes().screenBrightness;if(light<0)light=android.provider.Settings.System.getInt(getContentResolver(),"screen_brightness",128)/255f;startPos=Math.max(0,player.getTime());return true;}
    public boolean onScroll(MotionEvent from,MotionEvent to,float dx,float dy){
     if(from==null||stage.getWidth()==0||stage.getHeight()==0)return false;
     float x=(to.getX()-from.getX())/stage.getWidth(),y=(from.getY()-to.getY())/stage.getHeight();
     if(mode==0)mode=Math.abs(x)>Math.abs(y)?1:from.getX()<stage.getWidth()/2?2:3;
     if(mode==1){if(player.getLength()<=0)return true;swipe=Math.min(player.getLength(),Math.max(0,startPos+(long)(x*120000)));hint(clock(swipe));}
     else if(mode==2){WindowManager.LayoutParams attr=getWindow().getAttributes();attr.screenBrightness=Math.max(.03f,Math.min(1,light+y));getWindow().setAttributes(attr);hint("Brightness  "+Math.round(attr.screenBrightness*100)+"%");}
     else{int max=sound.getStreamMaxVolume(3);int value=Math.max(0,Math.min(max,volume+Math.round(y*max)));try{sound.setStreamVolume(3,value,0);}catch(SecurityException ignored){}hint("Volume  "+value+" / "+max);}
     return true;
    }
    public boolean onSingleTapConfirmed(MotionEvent e){if(hidden)show();else hide();return true;}
    public boolean onDoubleTap(MotionEvent e){float x=e.getX()/stage.getWidth();if(x<.36f)jump(-10000);else if(x>.64f)jump(10000);else toggle();show();return true;}
   });public boolean onTouch(View v,MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_UP&&swipe>=0){player.setTime(swipe);swipe=-1;}if(e.getActionMasked()==MotionEvent.ACTION_CANCEL)swipe=-1;return gestures.onTouchEvent(e);}});
   player.setEventListener(e->{if(closed)return;switch(e.type){
    case MediaPlayer.Event.Playing:
     ended=false;state.setText(audio?"♫\n"+name:"");if(resume>0){long r=resume;resume=0;player.setTime(r);note("Resumed at "+clock(r));}stage.setKeepScreenOn(true);show();break;
    case MediaPlayer.Event.Paused:stage.setKeepScreenOn(false);show();break;
    case MediaPlayer.Event.EndReached:stage.setKeepScreenOn(false);ended=true;getPreferences(0).edit().remove(key).apply();show();if(loop)ui.post(()->{if(!closed)toggle();});break;
    case MediaPlayer.Event.EncounteredError:state.setText("Unable to play this file. Try Open with…");stage.setKeepScreenOn(false);show();break;
   }});
   ui.post(tick);requestSound();player.play();
  }catch(Exception|LinkageError e){state.setText("Player unavailable. Try Open with…");}
 }
 android.media.AudioManager.OnAudioFocusChangeListener focus=change->{if(player!=null&&!closed&&change<0&&player.isPlaying())player.pause();};
 void requestSound(){focused=sound.requestAudioFocus(focus,3,1)==1;}
 void jump(long n){long p=Math.max(0,player.getTime()+n);player.setTime(p);note(clock(p));}
 void toggle(){if(player.isPlaying())player.pause();else{requestSound();if(ended){player.stop();ended=false;}player.play();}}
 String clock(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.US,"%d:%02d",s/60,s%60);}
 void save(){if(player==null||ended)return;long p=player.getTime(),l=player.getLength();if(p>5000&&l-p>7000)getPreferences(0).edit().putLong(key,p).apply();else if(l>0)getPreferences(0).edit().remove(key).apply();}
 Runnable tick=new Runnable(){public void run(){if(closed||player==null)return;long p=player.getTime(),l=player.getLength();if(!drag){time.setText(clock(p)+" / "+clock(l));seek.setProgress(l>0?(int)(p*10000/l):0);}if(markB>0&&p>=markB)player.setTime(markA);play.setText(player.isPlaying()?"Pause":ended?"Replay":"Play");if(SystemClock.elapsedRealtime()-saved>7000){saved=SystemClock.elapsedRealtime();save();}ui.postDelayed(this,500);}};
 Runnable fade=()->{if(player!=null&&player.isPlaying()&&!drag&&!audio)hide();};
 void hide(){top.setVisibility(8);bottom.setVisibility(8);hidden=true;getWindow().getDecorView().setSystemUiVisibility(5894);}
 void show(){if(mini)return;hidden=false;getWindow().getDecorView().setSystemUiVisibility(0);top.setVisibility(0);bottom.setVisibility(0);ui.removeCallbacks(fade);ui.postDelayed(fade,3800);}
 interface Choice{void select(int i);}
 void options(String title,String[] items,Choice c){new AlertDialog.Builder(this).setTitle(title).setItems(items,(d,i)->c.select(i)).show();}
 void speed(){float[] rates={.25f,.5f,.75f,1f,1.15f,1.25f,1.5f,1.75f,2f,2.5f,3f};String[] names=new String[rates.length];for(int i=0;i<names.length;i++)names[i]=rates[i]+"×";options("Speed  ·  "+player.getRate()+"×",names,i->player.setRate(rates[i]));}
 void fit(){MediaPlayer.ScaleType[] scales=MediaPlayer.ScaleType.values();String[] names=new String[scales.length];for(int i=0;i<names.length;i++)names[i]=scales[i].name().replace("SURFACE_","").replace('_',' ');options("Video size",names,i->player.setVideoScale(scales[i]));}
 void tracks(boolean sub){
  MediaPlayer.TrackDescription[] list=sub?player.getSpuTracks():player.getAudioTracks();int n=list==null?0:list.length;
  String[] names=new String[n+2];for(int i=0;i<n;i++)names[i]=(list[i].id==(sub?player.getSpuTrack():player.getAudioTrack())?"✓  ":"")+list[i].name;
  names[n]=sub?"Load subtitle file…":"Equalizer";names[n+1]="Timing adjustment";
  options(sub?"Subtitles":"Audio tracks",names,i->{if(i<n){if(sub)player.setSpuTrack(list[i].id);else player.setAudioTrack(list[i].id);}
   else if(i==n){if(sub){wasPlaying=player.isPlaying();startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),42);}else equalizer();}
   else delay(sub);});
 }
 void delay(boolean sub){long now=(sub?player.getSpuDelay():player.getAudioDelay())/1000;EditText edit=new EditText(this);edit.setInputType(4098);edit.setText(""+now);edit.selectAll();new AlertDialog.Builder(this).setTitle("Delay in milliseconds").setView(edit).setPositiveButton("Apply",(d,w)->{try{long v=Long.parseLong(edit.getText().toString())*1000;if(sub)player.setSpuDelay(v);else player.setAudioDelay(v);}catch(Exception ignored){}}).show();}
 void equalizer(){String[] names=new String[MediaPlayer.Equalizer.getPresetCount()+1];names[0]="Off";for(int i=1;i<names.length;i++)names[i]=MediaPlayer.Equalizer.getPresetName(i-1);options("Equalizer",names,i->player.setEqualizer(i==0?null:MediaPlayer.Equalizer.createFromPreset(i-1)));}
 void more(){options("Playback",new String[]{"Start over",loop?"Disable repeat":"Repeat file",markA<0?"Set loop start":markB<0?"Set loop end":"Clear A–B loop","Previous chapter","Next chapter","Sleep timer","Player credits"},i->{switch(i){
 case 0:player.setTime(0);break;case 1:loop=!loop;break;case 2:if(markA<0)markA=Math.max(0,player.getTime());else if(markB<0){if(player.getTime()>markA)markB=player.getTime();else note("Choose a later time");}else markA=markB=-1;break;
 case 3:player.previousChapter();break;case 4:player.nextChapter();break;case 5:options("Pause after",new String[]{"Off","15 minutes","30 minutes","60 minutes"},j->{ui.removeCallbacks(sleep);if(j>0)ui.postDelayed(sleep,new int[]{0,15,30,60}[j]*60000L);});break;
 case 6:new AlertDialog.Builder(this).setTitle("LibVLC 3.7.8").setMessage("Playback powered by VideoLAN LibVLC, LGPL 2.1. See credits.txt and lgpl.txt in the APK assets for source locations and licensing.").setPositiveButton("OK",null).show();}});}
 Runnable sleep=()->{if(player!=null&&player.isPlaying())player.pause();};
 protected void onActivityResult(int req,int result,Intent intent){if(req!=42)return;if(result==RESULT_OK&&intent!=null){Uri u=intent.getData();String ext=Formats.ext(Formats.name(this,u));if(ext.matches("srt|vtt|ass|ssa|sub|smi"))new Thread(()->{try{
  File file=File.createTempFile("subtitle","."+ext,getCacheDir());try(InputStream in=Formats.input(this,u);OutputStream out=new FileOutputStream(file)){Preview.transfer(in,out,8*1024*1024);}
  ui.post(()->{if(closed){file.delete();return;}if(sidecar!=null)sidecar.delete();sidecar=file;if(!player.addSlave(0,Uri.fromFile(file),true))note("Cannot load subtitles");});
 }catch(Exception e){ui.post(()->note("Could not read subtitles"));}}).start();else note("Choose an SRT, VTT, SUB, SMI, ASS or SSA file");}
 if(wasPlaying&&player!=null)player.play();wasPlaying=false;}
 protected void onPause(){if(player!=null){save();if(!mini&&player.isPlaying())player.pause();}super.onPause();}
 protected void onDestroy(){closed=true;if(preview!=null&&preview.tmp!=null)preview.tmp.delete();ui.removeCallbacksAndMessages(null);if(focused)sound.abandonAudioFocus(focus);if(player!=null){player.setEventListener(null);player.detachViews();}new Thread(()->{try{if(player!=null){player.stop();player.release();}if(lib!=null)lib.release();if(fd!=null)fd.close();if(sidecar!=null)sidecar.delete();}catch(Exception ignored){}}).start();super.onDestroy();}
}

