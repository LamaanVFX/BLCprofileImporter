package blcimport;
import java.util.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.io.*;import java.util.zip.*;
public final class Converter {
 static final String EH="org.polyfrost.evergreenhud.client.hud.",VH="org.polyfrost.vanillahud.hud.",OC="org.polyfrost.oneconfig.api.hud.v1.";
 static final Map<String,Object> EMPTY=Collections.emptyMap();
 @SuppressWarnings("unchecked") static Map<String,Object> obj(Object o){return o instanceof Map?(Map<String,Object>)o:EMPTY;}
 static Map<String,Object> sub(Map<String,Object> m,String k){return obj(m.get(k));} static List<?> arr(Object o){return o instanceof List?(List<?>)o:Collections.emptyList();}
 static Object value(Object o){return o instanceof Map?obj(o).get("value"):o;} static boolean bool(Object o,boolean def){o=value(o);return o instanceof Boolean?(Boolean)o:def;} static double num(Object o,double def){o=value(o);double n=o instanceof Number?((Number)o).doubleValue():def;return Double.isFinite(n)?n:def;} static String str(Object o,String def){o=value(o);return o instanceof String?(String)o:def;} static double clamp(double x,double l,double h){return Math.max(l,Math.min(h,x));}
 static Map<String,Object> map(Object... a){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<a.length;i+=2)m.put((String)a[i],a[i+1]);return m;} static Map<String,Object> typed(String c,String v){return map("class",OC+c,"value",v);} static void put(Map<String,Object> m,String k,Object v){m.put(k,v);} static void ifHas(Map<String,Object> m,String k,Object v){if(m.containsKey(k)&&v!=null)m.put(k,v);}
 static Map<String,Object> read(Path p)throws IOException{return obj(Json.parse(new String(Files.readAllBytes(p),StandardCharsets.UTF_8)));} static void write(Path p,Map<String,Object> m)throws IOException{Path t=Files.createTempFile(p.getParent(),".blc-",".tmp");try{Files.write(t,Json.write(m).getBytes(StandardCharsets.UTF_8));try{Files.move(t,p,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(t,p,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(t);}}
 static class Profile {final Map<String,Object> data;final String name;Profile(Map<String,Object>d,String n){data=d;name=n;}}
 static Profile load(Path zip)throws IOException {List<Profile> all=loadAll(zip);if(all.size()!=1)throw new IOException("Expected one Badlion profile");return all.get(0);}
 static List<Profile> loadAll(Path zip)throws IOException {try(ZipFile z=new ZipFile(zip.toFile())){List<Profile> all=new ArrayList<>();Enumeration<? extends ZipEntry> en=z.entries();int count=0;while(en.hasMoreElements()){ZipEntry e=en.nextElement();if(++count>10000)throw new IOException("Too many ZIP entries");if(e.isDirectory())continue;String n=e.getName();if(!n.equals("data.json")&&!n.endsWith("/data.json"))continue;int slash=n.lastIndexOf('/');ZipEntry info=z.getEntry((slash<0?"":n.substring(0,slash+1))+"info.json");Map<String,Object>d;try{d=obj(Json.parse(entry(z,e)));}catch(IllegalArgumentException ex){if(info!=null)throw new IOException("Malformed profile JSON",ex);continue;}if(!(d.get("boxes") instanceof List)||!(d.get("showFPS") instanceof Map)&&!(d.get("guiMod") instanceof Map))continue;String fallback=slash<0?zip.getFileName().toString().replaceFirst("(?i)\\.zip$",""):n.substring(0,slash).replaceFirst("^.*/","");String name=info==null?fallback:str(obj(Json.parse(entry(z,info))).get("name"),fallback);all.add(new Profile(d,name));if(all.size()>32)throw new IOException("Too many profiles (maximum 32)");}return all;}}
 static String entry(ZipFile z,ZipEntry e)throws IOException{try(InputStream in=z.getInputStream(e);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>16*1024*1024)throw new IOException("Profile JSON exceeds 16 MB");out.write(buf,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
 final Map<String,Object> d;final Path dir;final Map<String,Map<String,Object>> boxes=new LinkedHashMap<>();final Map<String,List<Path>> huds=new LinkedHashMap<>();final List<String> report=new ArrayList<>();final Set<String> handled=new HashSet<>();int changed=0;
 Converter(Profile p,Path dir)throws IOException{this.d=p.data;this.dir=dir;for(Object o:arr(d.get("boxes"))){Map<String,Object>b=obj(o);String id=str(b.get("identifier"),"").toLowerCase(Locale.ROOT);if(!id.isEmpty())boxes.put(id,b);}SourceViewport sourceViewport=SourceViewport.detect(this);if(sourceViewport!=null)sourceViewport.apply(this);else report.add("Source viewport: no usable dimensions; missing saved positions cannot be reconstructed.");Path hd=dir.resolve("huds");Files.createDirectories(hd);try(DirectoryStream<Path> ds=Files.newDirectoryStream(hd,"*.json")){for(Path f:ds){try{String c=str(read(f).get("hudClass"),"");if(!c.isEmpty())huds.computeIfAbsent(c,k->new ArrayList<>()).add(f);}catch(Exception e){report.add("Skipped invalid HUD: "+f.getFileName());}}}}
 Map<String,Object> m(String k){return sub(d,k);} boolean enabled(Map<String,Object> m){return bool(m.get("enabled"),false);}
 // BLC uses per-mod override flags. A false override inherits the global setting;
 // scalar local values and legacy objects without a flag are explicit values.
 Object setting(Map<String,Object> mod,String mode,String k){Object local=sub(mod,mode).get(k),global=sub(d,mode).get(k);Map<String,Object> l=obj(local);if(local!=null&&(!l.containsKey("set")||bool(l.get("set"),false)))return local;return global!=null?global:local;}
 int argb(Object o,int def){Map<String,Object> c=sub(obj(o),"color");if(c.isEmpty())return def;return ((int)num(c.get("alpha"),255)&255)<<24|((int)num(c.get("red"),255)&255)<<16|((int)num(c.get("green"),255)&255)<<8|((int)num(c.get("blue"),255)&255);}
 Object poly(int c){return map("class","org.polyfrost.compose.render.PolyColor","value",Arrays.asList((c>>>16)&255,(c>>>8)&255,c&255,(c>>>24)&255));} Object colorLike(Object old,int c){return old instanceof Map?poly(c):c;}
 void col(Map<String,Object> h,String k,Object src){if(src instanceof Map&&obj(src).containsKey("color"))h.put(k,colorLike(h.get(k),argb(src,-1)));} boolean colorOn(Object o,boolean def){return bool(obj(o).get("enabled"),def);}
 boolean textMode(Map<String,Object> mod){return "TEXT".equalsIgnoreCase(str(mod.get("selectedRenderMode"),str(d.get("defaultModMode"),"GRAPHICS")));}
 String mode(Map<String,Object> mod){return textMode(mod)?"textModeSettings":"graphicModeSettings";}
 void hudColor(Map<String,Object> h,String k,Object source,int fallback){h.put(k+"Color",argb(source,fallback));h.put(k+"Chroma","CHROMA".equalsIgnoreCase(str(obj(source).get("mode"),"")));h.put(k+"ChromaSpeed",clamp(num(obj(source).get("colorModeSpeed"),1),.01,10));}
 void style(Map<String,Object> h,Map<String,Object> mod){
  boolean text=textMode(mod);String md=mode(mod);Object bg=setting(mod,"graphicModeSettings","backgroundColor"),border=setting(mod,"graphicModeSettings","backgroundBorderColor"),fg=setting(mod,md,text?"valueColor":"textColor");
  h.put("showBackground",!text&&colorOn(bg,false));hudColor(h,"bg",bg,0x80000000);
  h.put("borderEnabled",!text&&colorOn(border,false));hudColor(h,"border",border,0xff000000);hudColor(h,"text",fg,-1);
  h.put("showShadow",bool(setting(mod,md,"textShadow"),!text));h.put("fullShadow",false);h.put("shadowColor",0x40000000);h.put("shadowChroma",false);h.put("shadowOffsetX",1.0);h.put("shadowOffsetY",1.0);
  h.put("showInF3",!bool(mod.get("disableInF3"),bool(d.get("hideModsInF3"),false)));h.put("showInScreens",true);h.put("showInChat",true);h.put("showInTab",true);h.put("locked",bool(mod.get("locked"),false));
  h.put("bgRadius",!text&&bool(setting(mod,"graphicModeSettings","roundedCorners"),false)?4.0:0.0);h.put("borderSize",clamp(num(setting(mod,"graphicModeSettings","borderWidth"),1),0,10));
  h.put("textScale",clamp(text?num(setting(mod,md,"guiScaling"),100)/100:num(setting(mod,md,"textSize"),1),.25,5));
  Object bracketSetting=setting(mod,md,text?"textBracketsColor":"brackets");if(text&&bracketSetting==null)bracketSetting=setting(mod,md,"bracketsColor");h.put("brackets",colorOn(bracketSetting,false));
  h.put("font",typed("Font",!bool(setting(mod,md,"vanillaFont"),false)&&bool(setting(mod,md,"fancyFont"),false)?"Poppins":"Minecraft"));
  h.put("textBold",false);h.put("textItalic",false);h.put("textUnderline",false);h.put("caseType",0);h.put("textWeight",typed("Weight","Regular"));h.put("textAlign",1);
  h.put("alignment",map("class","org.polyfrost.compose.layout.PolyAlign","value","Center"));
  h.put("mergeBackground",false);h.put("mergeDiagonally",false);h.put("mergeAcrossColours",false);h.put("keepBgWhenHidden",false);h.put("groupBackground","");h.put("groupPath","");
  h.put("staticWidth",false);h.put("staticW",-1.0);h.put("staticH",-1.0);
  double pad=text?2:3;for(String k:new String[]{"padTop","padBottom","padLeft","padRight"})h.put(k,pad);
  h.put("useGuiScale",true);h.put("fixedGuiScale",1.0);h.put("customScale",1.0);
  // Retain the recipient's existing HUD keybinds, including custom toggle/show keys.
  h.put("prefix","");h.put("suffix","");h.put("spacingMigrated",true);
  ifHas(h,"colorByValue",false);ifHas(h,"hideAboveNumber",0);ifHas(h,"showRange",Arrays.asList(0.0,100.0));ifHas(h,"hideAfter",0.0);
 }
 double targetW=0,targetH=0;
 boolean repairLayout=false;
 int unpositionedNewHuds=0;
 final Map<String,Object> liveHuds=new LinkedHashMap<>();
 final Map<String,Object> liveConfigs=new LinkedHashMap<>();
 // Store raw source geometry separately from native config. It is resolved against the actual
 // measured HUD size and viewport on a completed native HUD frame, not the profile-load frame.
 void stageHud(String id,Map<String,Object> h,Map<String,Object> box){stageHud(id,h,box,false);}
 void stageHud(String id,Map<String,Object> h,Map<String,Object> box,boolean hotbar){
  Map<String,Object> copy=new LinkedHashMap<>(h);
  if(!bool(h.get("hidden"),false)&&HudPositionGuard.usable(box))copy.put("__blcBox",box);
  else if(!hotbar)copy=HudPositionGuard.styleOnly(copy);
  liveHuds.put(id,LocalControls.withoutControls(copy));
 }
 static int axis(String q,boolean horizontal,double n){return horizontal?(q.endsWith("LEFT")?0:q.endsWith("RIGHT")?2:q.endsWith("CENTER")?1:n<1d/3?0:n>2d/3?2:1):(q.startsWith("TOP")?0:q.startsWith("BOTTOM")?2:q.startsWith("MIDDLE")||q.startsWith("CENTER")?1:n<1d/3?0:n>2d/3?2:1);}
 static double[] absolute(Map<String,Object> box,double screenW,double screenH,double hudW,double hudH){
  double x=clamp(num(box.get("xPosition"),.5),0,1),y=clamp(num(box.get("yPosition"),.5),0,1);String q=str(box.get("quadrant"),"").toUpperCase(Locale.ROOT);
  return new double[]{clamp(x*screenW-axis(q,true,x)*.5*hudW,0,Math.max(0,screenW-hudW)),clamp(y*screenH-axis(q,false,y)*.5*hudH,0,Math.max(0,screenH-hudH))};
 }

 static double[] sourceRect(Map<String,Object> box,double w,double h){
  double bw=num(box.get("width"),0)*w/Math.max(1,num(box.get("screenWidth"),1920)),bh=num(box.get("height"),0)*h/Math.max(1,num(box.get("screenHeight"),1080));
  double[] p=absolute(box,w,h,bw,bh);return new double[]{p[0],p[1],bw,bh};
 }
 static double[] placeSource(Map<String,Object> box,double w,double h,double actualW,double actualH){return CounterLayout.place(box,w,h,actualW,actualH);}
 void position(Map<String,Object> h,Map<String,Object> b,boolean size){
  if(!HudPositionGuard.usable(b))return;
  double x=clamp(num(b.get("xPosition"),.5),0,1),y=clamp(num(b.get("yPosition"),.5),0,1);
  double sw=num(b.get("screenWidth"),num(d.get("lastDisplayWidth"),1920)),sh=num(b.get("screenHeight"),num(d.get("lastDisplayHeight"),1080));
  if(sw<=0)sw=1920;if(sh<=0)sh=1080;
  double w=targetW>0?targetW:sw/hostGuiScale,ht=targetH>0?targetH:sh/hostGuiScale;
  h.put("layoutRefW",w);h.put("layoutRefH",ht);
  String q=str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);int ax=q.endsWith("LEFT")?0:q.endsWith("RIGHT")?2:q.endsWith("CENTER")?1:x<.333?0:x>.667?2:1,ay=q.startsWith("TOP")?0:q.startsWith("BOTTOM")?2:q.startsWith("MIDDLE")||q.startsWith("CENTER")?1:y<.333?0:y>.667?2:1;
  String[][] sections={{"TopLeft","TopCenter","TopRight"},{"CenterLeft","Center","CenterRight"},{"BottomLeft","BottomCenter","BottomRight"}};
  String[][] anchors={{"TopLeft","Top","TopRight"},{"Left","Center","Right"},{"BottomLeft","Bottom","BottomRight"}};
  double bw=num(b.get("width"),0)*w/sw,bh=num(b.get("height"),0)*ht/sh;
  // The BLC coordinates are the selected edge/centre, not the upper left corner.
  // Preserve that edge and clamp only when the imported box would be off screen.
  double[] rect=sourceRect(b,w,ht);ax=CounterLayout.pinned(b,rect,w,ht,true);ay=CounterLayout.pinned(b,rect,w,ht,false);
  if(bw>0&&bw<=w)x=(rect[0]+ax*.5*bw)/w;
  if(bh>0&&bh<=ht)y=(rect[1]+ay*.5*bh)/ht;
  h.put("section",typed("Section",sections[ay][ax]));h.put("growthAnchor",typed("HudAnchor",anchors[ay][ax]));
  h.put("relativeX",ax==0?x*w:ax==2?(1-x)*w:(x-.5)*w);h.put("relativeY",ay==0?y*ht:ay==2?(1-y)*ht:(y-.5)*ht);
  h.put("anchorTargetId","");h.put("anchorOffsetX",0.0);h.put("anchorOffsetY",0.0);h.put("anchorPoint",typed("HudAnchor","TopLeft"));h.put("selfAnchorPoint",typed("HudAnchor","Auto"));
  h.put("snapEdgeX",typed("HudSnapEdge","None"));h.put("snapEdgeY",typed("HudSnapEdge","None"));h.put("movedByPlayer",true);h.put("posSchema",1);h.remove("x");h.remove("y");
  h.put("ignoreModPosition",true);h.put("ignoreModScale",true);
  if(size&&bw>0&&bh>0){double natural=9*num(h.get("textScale"),1)+num(h.get("padTop"),3)+num(h.get("padBottom"),3);double scale=clamp(bh/natural,.25,5);h.put("customScale",scale);h.put("staticWidth",true);h.put("staticW",bw/scale);h.put("staticH",bh/scale);}
  else if(b.containsKey("scale"))h.put("customScale",clamp(num(b.get("scale"),2)/hostGuiScale,.25,5));
 }
 Map<String,Object> newHud(String c){Map<String,Object> h=map("hudClass",c,"layoutRefW",960,"layoutRefH",540,"posSchema",1,"customScale",1,"useGuiScale",true,"fixedGuiScale",1,"hidden",false,"showBackground",false,"showShadow",true,"textColor",-1,"bgColor",-2147483648,"borderColor",-16777216,"font",typed("Font","Minecraft"),"section",typed("Section","TopLeft"),"relativeX",0,"relativeY",0,"groupPath","","padTop",4,"padBottom",4,"padLeft",4,"padRight",4);return h;}
 interface Edit{void apply(Map<String,Object> h,Map<String,Object> mod);}
 void hud(String key,String box,String c,boolean create,boolean size,Edit edit)throws IOException{
  Map<String,Object> mod=m(key);handled.add(key);if(key.equals("scoreboard")&&!enabled(mod)){report.add("Preserved vanilla scoreboard for disabled Badlion scoreboard customization");return;}
  List<Path> fs=new ArrayList<>(huds.getOrDefault(c,Collections.emptyList()));Collections.sort(fs);if(!enabled(mod)){hideHudClass(key,c,fs);return;}if(fs.isEmpty()&&!create){report.add("Unavailable HUD: "+key);return;}
  if(fs.isEmpty())fs=Collections.singletonList(dir.resolve("huds").resolve("blc-"+key.toLowerCase(Locale.ROOT)+".json"));
  for(int i=0;i<fs.size();i++){Path f=fs.get(i);boolean exists=Files.exists(f);Map<String,Object> h=exists?read(f):newHud(c);Map<String,Object> original=new LinkedHashMap<>(h);h.put("hidden",!enabled(mod)||i>0);
   if(i==0){style(h,mod);if(edit!=null)edit.apply(h,mod);Map<String,Object> b=boxes.getOrDefault(box,EMPTY);boolean valid=HudPositionGuard.usable(b);if(valid){position(h,b,size);if(key.equals("potionStatus"))potionPosition(h,b);}if(key.equals("keyStroke")&&valid){double sw=num(b.get("screenWidth"),1920),w=targetW>0?targetW:sw/hostGuiScale;double bw=num(b.get("width"),0)*w/sw;if(bw>0)h.put("customScale",clamp(bw/((48+2*num(h.get("keyGap"),2))*num(h.get("textScale"),1)),.1,8));}if(!valid){HudPositionGuard.restoreGeometry(h,original);if(!exists)HudPositionGuard.newFallback(h,unpositionedNewHuds++);report.add("POSITION SKIPPED "+key+": "+HudPositionGuard.reason(b)+(exists?"; retaining recipient layout and scale":"; new HUD staged at non-corner fallback"));}}write(f,h);stageHud(f.getFileName().toString(),h,i==0?boxes.getOrDefault(box,EMPTY):EMPTY);changed++;
   report.add("HUD "+key+" -> "+f.getFileName()+" ("+(bool(h.get("hidden"),false)?"off":"on")+"), "+value(h.get("section"))+" "+h.get("relativeX")+","+h.get("relativeY")+" prefix="+h.get("prefix")+" suffix="+h.get("suffix")+" brackets="+h.get("brackets")+" background="+h.get("showBackground"));
  }
 }

 // A disabled or absent source feature must never inherit a visible HUD from the clone.
 // Keep its existing style/layout for future manual re-enabling, but replay visibility even if unchanged.
 void hideHudClass(String key,String c,List<Path> fs)throws IOException{
  if(fs.isEmpty()){
   Map<String,Object> h=map("hudClass",c,"hidden",true);
   if(key.equals("bossBar"))bossVisibility(h,m(key));
   if(key.equals("potionStatus"))h.put("hideVanillaEffects",false);
   stageHud("__visibility-"+key,h,EMPTY);return;
  }
  for(Path f:fs){Map<String,Object> h=read(f);String before=Json.write(h);h.put("hidden",true);
   if(key.equals("bossBar"))bossVisibility(h,m(key));
   if(key.equals("potionStatus"))h.put("hideVanillaEffects",false);
   if(!before.equals(Json.write(h))){write(f,h);changed++;}
   Map<String,Object> state=map("hudClass",c,"hidden",true);if(key.equals("bossBar")){state.put("renderHealth",h.get("renderHealth"));state.put("renderText",h.get("renderText"));}if(key.equals("potionStatus"))state.put("hideVanillaEffects",false);
   stageHud(f.getFileName().toString(),state,EMPTY);report.add("HUD "+key+" -> "+f.getFileName()+" (off, previous layout retained)");
  }
 }
 void bossVisibility(Map<String,Object> h,Map<String,Object> m){
  boolean bar=bool(m.get("showBossBar"),true),text=bool(m.get("showBossText"),true);
  h.put("renderHealth",bar);h.put("renderText",text);
  h.put("hidden",!enabled(m)||bool(m.get("hidden"),false)||(!bar&&!text));
 }
 // A potion list changes height with active effects; anchor its source leading edge,
 // not the centre of the changing native preview rectangle. Use an explicit self anchor
 // to avoid EvergreenHUD's editor-only automatic section settling.
 void potionPosition(Map<String,Object> h,Map<String,Object> b){
  if(!HudPositionGuard.usable(b))return;
  double w=num(h.get("layoutRefW"),960),ht=num(h.get("layoutRefH"),540);double[] r=sourceRect(b,w,ht);
  int ax=CounterLayout.pinned(b,r,w,ht,true),ay=CounterLayout.pinned(b,r,w,ht,false)==2?2:0;
  String[][] a={{"TopLeft","Top","TopRight"},{"Left","Center","Right"},{"BottomLeft","Bottom","BottomRight"}};
  String anchor=a[ay][ax];h.put("growthAnchor",typed("HudAnchor",anchor));h.put("selfAnchorPoint",typed("HudAnchor",anchor));
  // Use the source row's screen section but the fixed leading edge as its offset.
  int row=CounterLayout.pinned(b,r,w,ht,false);double y=r[1]+(ay==2?r[3]:0);
  h.put("relativeY",row==0?y:row==2?ht-y:y-ht/2);
 }
 // Explicit master-state replay for supported independent mods. Shared utility modules
 // and unmapped/custom mods are deliberately not globally switched off.
 // BLC appearance enabled means a customization is active, not that vanilla particles are enabled.
 // Combat settings are always replayed, including false/1.0 values on profile transitions.
 void particleSettings(Map<String,Object> h,Map<String,Object> m){
  boolean on=enabled(m),sharp=bool(m.get("sharpnessParticles"),false),crits=bool(m.get("showCrits"),true);
  double multiplier=clamp(1+num(m.get("particleMulti"),0),0,10);
  Map<String,Object> staged=new LinkedHashMap<>();
  for(String k:new String[]{"modEnabled","alwaysSharp","alwaysCritical"})if(h.containsKey(k)){
   boolean v=k.equals("modEnabled")?on:k.equals("alwaysSharp")?sharp:false;h.put(k,v);staged.put(k,v);
  }
  for(String k:new String[]{"minecraft:crit","minecraft:crit_magic","minecraft:enchanted_hit"}){
   Map<String,Object> part=sub(h,k);if(part.isEmpty())continue;Map<String,Object> state=new LinkedHashMap<>();
   boolean crit=k.equals("minecraft:crit");if(part.containsKey("enabled")){boolean v=crit?crits:true;part.put("enabled",v);state.put("enabled",v);}
   if(part.containsKey("multiplier")){double v=bool(m.get(crit?"affectCrits":"affectSharpness"),false)?multiplier:1.0;part.put("multiplier",v);state.put("multiplier",v);}
   staged.put(k,state);
  }
  // Matching legacy particle types. BLC scales are absolute appearance units; .1 is the
  // ordinary nominal scale, so the native relative size is an approximation, not pixel parity.
  String[][] appearance={{"MELEE","crit","crit_magic","enchanted_hit"},{"PORTAL","portal"},{"REDSTONE","redstone","dust"},{"POTION","spell","spell_mob","spell_mob_ambient","spell_instant","spell_witch","entity_effect","effect","instant_effect","witch"},{"EXPLOSION","explosion","explosion_normal","explosion_large","explosion_emitter","poof"},{"FLAME","flame"},{"SMALL_SMOKE","smoke_normal"},{"SMOKE","smoke_large","large_smoke"},{"BUBBLE","bubble","water_bubble"},{"SPLASH","splash","water_splash"},{"CAUGHT_FISH","water_wake","fishing"},{"BONEMEAL","villager_happy","happy_villager"},{"HEART","heart"},{"ENCHANT","enchantment_table","enchant"},{"NOTE","note"},{"LAVA","lava"},{"DRIP","drip_water","drip_lava","dripping_water","dripping_lava"}};
  Map<String,Object> source=sub(m,"particleAppearanceSettings");
  for(String[] a:appearance){Map<String,Object> src=sub(source,a[0]);boolean custom=bool(src.get("enabled"),false);Object color=src.get("particleColor");int rgba=argb(color,-1);
   for(int i=1;i<a.length;i++){String id="minecraft:"+a[i];Map<String,Object> part=sub(h,id);if(part.isEmpty())continue;Map<String,Object> state=new LinkedHashMap<>(sub(staged,id));
    if(part.containsKey("size")){double v=custom?clamp(num(src.get("particleScale"),.1)/.1,0,5):1.0;part.put("size",v);state.put("size",v);}
    if(part.containsKey("customColor")){boolean v=custom&&colorOn(color,false)&&rgba!=-1;part.put("customColor",v);state.put("customColor",v);if(part.containsKey("color")){Object c=poly(v?rgba:-1);part.put("color",c);state.put("color",c);}if(part.containsKey("colorMode")){part.put("colorMode",0);state.put("colorMode",0);}}
    if(!state.isEmpty())staged.put(id,state);
   }
  }
  liveConfigs.put("overflowparticles.json",staged);
  report.add("Particles: enabled="+on+", alwaysSharp="+sharp+", showCrits="+crits+", crit multiplier="+(bool(m.get("affectCrits"),false)?multiplier:1)+", sharpness multiplier="+(bool(m.get("affectSharpness"),false)?multiplier:1)+". Appearance size/color approximated for matching native types; BLC-specific glow, blood, color filter and custom particle effects not mapped.");
 }
 void syncFeatureStates()throws IOException{
  String[][] states={{"fullbright","fullbright.json","enable","fullbright"},{"fovChanger","fovchanger.json","enabled","fovchanger"},{"perspective","freelook.json","enabled","freelook"},{"weatherChanger","polyweather.json","isEnabled","polyweather"},{"timeChanger","polytime.json","isEnabled","polytime"},{"enchantGlint","glintcolorizer.json","enabled","glintcolorizer"},{"hitColor","damagetint.json","enabled","damagetint"},{"particles","overflowparticles.json","modEnabled","overflowparticles"},{"nameTags","nametag.json","isEnabled","polynametag"},{"nickHider","nickhider.json","enabled","nickhider"},{"colorSaturation","colorsaturation.json","isEnabled","colorsaturation"},{"zoom","zoomify.json","modEnabled","zoomify"},{"inventoryBlur","blur.json","enabled","blur"},{"motionBlur","polyblur.json","isEnabled","polyblur"},{"hitboxes","polyhitbox.json","toggled","polyhitbox"},{"skinsMod","skinlayers.json","","legacy-skin-layers"},{"itemPhysic","oitemphysic.json","","itemphysiclite"}};
  Path disabled=dir.resolve("disabled-mods");Set<String> old=new LinkedHashSet<>();if(Files.isRegularFile(disabled))old.addAll(Files.readAllLines(disabled,StandardCharsets.UTF_8));Set<String> next=new LinkedHashSet<>(old);
  for(String[] rule:states){Path f=dir.resolve(rule[1]);if(!Files.isRegularFile(f))continue;Map<String,Object> h;try{h=read(f);}catch(RuntimeException ex){report.add("Skipped nonstandard config state: "+rule[1]);continue;}boolean on=enabled(m(rule[0]));String before=Json.write(h);Map<String,Object> replay=new LinkedHashMap<>(obj(liveConfigs.get(rule[1])));
   if(!rule[2].isEmpty()&&h.containsKey(rule[2])){boolean state=on;if(rule[0].equals("fullbright"))state=on&&bool(m(rule[0]).get("toggled"),true);if(rule[0].equals("hitColor"))state=on&&colorOn(m(rule[0]).get("damageColor"),true);h.put(rule[2],state);replay.put(rule[2],state);}
   if(rule[0].equals("itemPhysic")){Map<String,Object> opt=sub(sub(h,"options"),"ItemPhysicConfig");ifHas(opt,"Toggle mod",on);if(opt.containsKey("Toggle mod"))merge(replay,map("options",map("ItemPhysicConfig",map("Toggle mod",on))));}
   if(!before.equals(Json.write(h))){write(f,h);changed++;}if(!replay.isEmpty())liveConfigs.put(rule[1],replay);
   // Only explicitly independent, verified mod IDs; don't disable shared modules or the HUD providers.
   if(!rule[3].isEmpty()){if(on)next.remove(rule[3]);else next.add(rule[3]);}
  }
  if(enabled(m("guiMod")))next.remove("betterscreens");
  if(!next.equals(old)){Files.write(disabled,next,StandardCharsets.UTF_8);changed++;report.add("Synchronized independent mod toggles with source: "+next);}
  // Reapply native master properties even when cloned JSON already matched, including shared configs.
  for(String[] r:new String[][]{{"polysprint.json","isEnabled","toggleSprint","toggleSneak"},{"overflowanimations-1.8.9.json","modEnabled","animations","itemSize"}}){Path f=dir.resolve(r[0]);if(!Files.isRegularFile(f))continue;Map<String,Object> h=read(f);if(!h.containsKey(r[1]))continue;boolean on=enabled(m(r[2]))||enabled(m(r[3]));if(!Objects.equals(h.get(r[1]),on)){h.put(r[1],on);write(f,h);changed++;}Map<String,Object> stage=new LinkedHashMap<>(obj(liveConfigs.get(r[0])));stage.put(r[1],on);liveConfigs.put(r[0],stage);}
 }
 void label(Map<String,Object> h,Map<String,Object> mod,String label){
  boolean text=textMode(mod),rev=bool(mod.get("reversed"),false);boolean show=!text||bool(setting(mod,"textModeSettings","showPrefix"),true);boolean colon=bool(setting(mod,"graphicModeSettings","showColon"),true);
  if(text)colon=false;String name=show?label:"";h.put("prefix",name.isEmpty()||rev?"":name+(colon?": ":" "));h.put("suffix",name.isEmpty()||!rev?"":" "+name);h.put("spacingMigrated",true);
 }
 static Map<String,Object> delta(Map<String,Object> before,Map<String,Object> after){Map<String,Object> result=new LinkedHashMap<>();for(Map.Entry<String,Object> e:after.entrySet()){Object old=before.get(e.getKey()),v=e.getValue();if(Objects.equals(old,v))continue;if(old instanceof Map&&v instanceof Map&&!obj(v).containsKey("class")){Map<String,Object> child=delta(obj(old),obj(v));if(!child.isEmpty())result.put(e.getKey(),child);}else result.put(e.getKey(),v);}return result;}
 static void merge(Map<String,Object> dest,Map<String,Object> change){for(Map.Entry<String,Object> e:change.entrySet()){Object old=dest.get(e.getKey()),v=e.getValue();if(old instanceof Map&&v instanceof Map&&!obj(v).containsKey("class")){Map<String,Object> copy=new LinkedHashMap<>(obj(old));merge(copy,obj(v));dest.put(e.getKey(),copy);}else dest.put(e.getKey(),v);}}
 void file(String name,Edit edit,String key)throws IOException{Map<String,Object> mod=m(key);Path f=dir.resolve(name);if(!Files.isRegularFile(f))return;Map<String,Object> h;try{h=read(f);}catch(RuntimeException e){report.add("Skipped nonstandard config: "+name);return;}String before=Json.write(h);edit.apply(h,mod);handled.add(key);if(!before.equals(Json.write(h))){write(f,h);if(!name.startsWith("huds/")){if(name.equals("custom-block-highlight.json"))liveConfigs.put(name,new LinkedHashMap<>(h));else if(name.equals("nametag.json"))liveConfigs.put(name,nametagReplay(h));else{Map<String,Object> staged=new LinkedHashMap<>(obj(liveConfigs.get(name)));merge(staged,delta(obj(Json.parse(before)),h));if(!staged.isEmpty())liveConfigs.put(name,staged);}}else {Map<String,Object> staged=new LinkedHashMap<>(h);Map<String,Object> previous=obj(liveHuds.get(f.getFileName().toString()));stageHud(f.getFileName().toString(),staged,sub(previous,"__blcBox"),bool(previous.get("__hotbar"),false));}changed++;report.add("Settings "+key+" -> "+name);}else report.add("Settings "+key+" -> "+name+" (already matched or no applicable options)");}
 void convert()throws IOException {
 if(!m("keyStroke").isEmpty())boxes.put("keystrokes",keystrokeBox(m("keyStroke")));
 if(repairLayout)LayoutRepair.apply(this);
 hud("showFPS","fps",EH+"FpsHud",true,true,(h,m)->{label(h,m,str(m.get("textModPrefix"),"FPS"));h.put("formatString","#fps");h.put("accuracy",0);h.put("colorByValue",false);});
 hud("showCPS","cps",EH+"CpsHud",true,true,(h,m)->{label(h,m,str(m.get("customPrefix"),"CPS"));String b=str(m.get("button"),"COMBINED");h.put("mode",b.equalsIgnoreCase("COMBINED")?2:b.toUpperCase(Locale.ROOT).contains("RIGHT")||b.equalsIgnoreCase("RMB")?1:0);h.put("divider"," | ");h.put("hideAfter",0.0);if(bool(m.get("removeCpsText"),false)){h.put("prefix","");h.put("suffix","");}});
 hud("showPing","ping",EH+"PingHud",true,true,(h,m)->{label(h,m,bool(m.get("showPrefix"),false)?"Ping":"");h.put("formatString","#pingms");h.put("colorByValue",false);});
 hud("showTps","tps",EH+"TpsHud",true,true,(h,m)->{label(h,m,str(m.get("textModPrefix"),"TPS"));h.put("formatString","#tps");h.put("colorByValue",bool(m.get("colorOnLag"),false));h.put("accuracy",1);});
 hud("reachDisplay","reach display",EH+"ReachHud",true,true,(h,m)->{h.put("prefix","");h.put("suffix"," blocks");h.put("spacingMigrated",true);h.put("noHitMessage","0.00");h.put("accuracy",2);h.put("trailingZeros",true);h.put("hideAfter",0.0);});
 hud("coordinates","coordinates",EH+"PositionHud",true,true,(h,m)->{boolean text=textMode(m);boolean xz=bool(m.get("textModShowXZ"),true);h.put("showX",!text||xz);h.put("showZ",!text||xz);h.put("showY",!text||bool(m.get("textModShowY"),true));h.put("showDirection",bool(m.get(text?"textModShowDirection":"directionEnabled"),false));h.put("showAxis",!bool(m.get("hideXYZ"),false)&&(!text||bool(setting(m,"textModeSettings","showPrefix"),true)));h.put("accuracy",(int)clamp(num(m.get("textModDecimal"),bool(m.get("textModDecimal"),false)?1:0),0,6));h.put("perAxisColors",false);h.put("dimensionMode",0);h.put("showYaw",false);h.put("showPitch",false);h.put("displayMode",text?(!xz&&bool(m.get("textModShowY"),true)||bool(m.get("textModOneLine"),false)?0:1):("HORIZONTAL".equalsIgnoreCase(str(m.get("modOrientation"),"VERTICAL"))?0:1));h.put("alignDirection",false);});
 hud("toggleSprint","togglesprint","org.polyfrost.polysprint.client.PolySprintHud",false,true,(h,m)->{h.put("hidden",!enabled(m)||!bool(m.get("indicator"),true));String s=str(m.get("sprintingText"),"Sprinting");h.put("sprintToggle",s+" (toggled)");h.put("sprintHeld",s+" (key held)");h.put("flying",str(m.get("flyingText"),"Flying"));});
 hud("potionStatus","potion status",EH+"potion.PotionEffectsHud",true,false,this::potionSettings);
 hud("scoreboard","scoreboard",VH+"ScoreboardHud",false,false,(h,m)->{h.put("scoreboardPoints",bool(m.get("showNumbers"),true)?1:0);h.put("hideRepeatingScores",bool(m.get("removeNumberOffset"),false));Object bg=setting(m,"graphicModeSettings","backgroundColor");h.put("backgroundColor",poly(colorOn(bg,false)?argb(bg,0):0));Object top=m.get("topBackground");h.put("titleColor",poly(colorOn(top,false)?argb(top,0):0));});
 hud("bossBar","boss bar",VH+"BossBarHud",false,false,(h,m)->{bossVisibility(h,m);});
 mellow();
 hud("keyStroke","keystrokes",EH+"keystrokes.KeystrokesHud",true,false,this::keystrokes);
 String[][] extra={{"armorStatus","armor status","ArmorHud"},{"showDirection","direction","direction.DirectionHud"},{"saturation","saturation","SaturationHud"},{"comboCounter","combo counter","ComboHud"},{"memoryDisplay","memory","MemoryHud"},{"resourcePackDisplay","pack display","ResourcePackHud"},{"serverAddress","server address","ServerAddressHud"},{"clock","clock","clock.DigitalClockHud"},{"speedometer","speedometer","SpeedHud"},{"itemCounter","item counter","ItemCounterHud"},{"itemTracker","item tracker","ItemTrackerHud"},{"mouse","mousekey-tracker","mouse.MouseStrokesHud"},{"uptime","uptime","PlayTimeHud"}};for(String[] a:extra)hud(a[0],a[1],EH+a[2],true,!Arrays.asList("armorStatus","keyStroke","mouse","itemCounter","itemTracker").contains(a[0]),null);
 // Vanilla HUD is not disabled when Badlion's modification is disabled; preserve baseline vanilla rendering.
 file("huds/vanillahud-tab.json",(h,m)->{if(enabled(m)){h.put("showHead",!bool(m.get("disablePlayerHeads"),false));h.put("showHeader",!bool(m.get("disableHeader"),false));h.put("showFooter",!bool(m.get("disableFooter"),false));h.put("showPing",!bool(m.get("hidePing"),false));h.put("numberPing",bool(m.get("showPingNumbers"),false));ifHas(h,"dynamicPingColor",bool(m.get("dynamicPingColor"),true));h.put("selfAtTop",bool(m.get("moveSelfToTop"),false));h.put("showShadow",bool(m.get("namesTextShadow"),true));ifHas(h,"textType",bool(m.get("namesTextShadow"),true)?1:0);h.put("borderEnabled",colorOn(m.get("borderColor"),false));h.put("borderColor",argb(m.get("borderColor"),0xff000000));h.put("borderSize",clamp(num(m.get("borderWidth"),1),0,10));h.put("bgRadius",bool(m.get("roundedCorners"),false)?4.0:0.0);Object bg=m.get("backgroundColor");int c=colorOn(bg,false)?argb(bg,0):0;for(String k:new String[]{"bodyBgColor","headerBgColor","footerBgColor"})h.put(k,poly(c));Object row=m.get("rowColor");h.put("tabWidgetColor",poly(colorOn(row,true)?argb(row,0):0));}},"playerList");
 file("chatting.json",(h,m)->{if(enabled(m)){Object bg=m.get("chatBackgroundColor");h.put("chatBackgroundColor",poly(colorOn(bg,false)?argb(bg,0):0));ifHas(h,"smoothChat",bool(m.get("smoothChat"),true));ifHas(h,"smoothChatMs",(int)Math.round(clamp(num(m.get("smoothChatSpeed"),.25)*1000,0,2000)));ifHas(h,"textRenderType",bool(m.get("textBackgroundShadow"),true)?1:0);ifHas(h,"separateUnfocusedBackground",false);ifHas(h,"unfocusedChatBackgroundColor",poly(colorOn(bg,false)?argb(bg,0):0));}},"chat");
 file("huds/chat_window.json",(h,m)->{if(enabled(m)){Object bg=m.get("chatBackgroundColor");h.put("showBackground",colorOn(bg,false));col(h,"bgColor",bg);}},"chat");
 for(String n:new String[]{"title","subtitle"})file("huds/vanillahud-"+n+".json",(h,m)->{if(enabled(m)&&m.containsKey("removeTitles"))h.put("hidden",bool(m.get("removeTitles"),false));},"animations");
 for(String[] pair:new String[][]{{"title","movabletitle-0"},{"subtitle","movabletitle-1"}}){Path f=dir.resolve("huds/vanillahud-"+pair[0]+".json");if(Files.isRegularFile(f)&&bool(m("animations").get("movableTitles"),false)&&HudPositionGuard.usable(boxes.getOrDefault(pair[1],EMPTY))){Map<String,Object> h=read(f);position(h,boxes.get(pair[1]),false);h.put("groupPath","");write(f,h);stageHud(f.getFileName().toString(),h,boxes.get(pair[1]));changed++;}}
 guiScales();
 importBobbing();
 file("polysprint.json",(h,m)->{ifHas(h,"isEnabled",enabled(m)||enabled(m("toggleSneak")));ifHas(h,"toggleSprint",enabled(m));ifHas(h,"toggleSprintState",bool(m.get("sprintingToggle"),true));ifHas(h,"toggleSneak",enabled(m("toggleSneak")));},"toggleSprint");
 file("fullbright.json",(h,m)->ifHas(h,"enable",enabled(m)&&bool(m.get("toggled"),true)),"fullbright");
 file("fovchanger.json",(h,m)->ifHas(h,"enabled",enabled(m)),"fovChanger");
 file("freelook.json",(h,m)->{ifHas(h,"enabled",enabled(m));ifHas(h,"smoothCamera",bool(m.get("smoothCamera"),true));},"perspective");
 file("polyweather.json",(h,m)->ifHas(h,"isEnabled",enabled(m)),"weatherChanger");
 file("polytime.json",(h,m)->{ifHas(h,"isEnabled",enabled(m));if(enabled(m)&&bool(m.get("timeFrozen"),false)){int t=(int)clamp(num(m.get("time"),0),0,24000);ifHas(h,"time",t);ifHas(h,"exactTime",t);ifHas(h,"presets",-1);ifHas(h,"fastTime",false);ifHas(h,"isIrlTime",false);}},"timeChanger");
 file("glintcolorizer.json",(h,m)->{ifHas(h,"enabled",enabled(m));if(enabled(m)&&m.containsKey("glintColor")){int c=argb(m.get("glintColor"),-1);ifHas(h,"globalColor",poly(c));ifHas(h,"armorColor",poly(c));}},"enchantGlint");
 file("damagetint.json",(h,m)->{ifHas(h,"enabled",enabled(m)&&colorOn(m.get("damageColor"),true));if(enabled(m)){col(h,"colorV2",m.get("damageColor"));ifHas(sub(h,"DamageTypeColors"),"enabled",false);ifHas(h,"fade",false);ifHas(h,"fadeDeath",false);}},"hitColor");
 if(enabled(m("damageTint")))report.add("Unmapped damageTint: Badlion low-health screen effect is not entity HitColor.");
 file("custom-block-highlight.json",(h,m)->{blockOverlay(h,m);liveConfigs.put("custom-block-highlight.json",new LinkedHashMap<>(h));},"blockOverlay");
 file("oitemphysic.json",(h,m)->{Map<String,Object> opt=sub(sub(h,"options"),"ItemPhysicConfig");ifHas(opt,"Toggle mod",enabled(m));ifHas(opt,"Falling rotation speed",clamp(num(m.get("rotateSpeed"),1),0,20));},"itemPhysic");
 file("overflowparticles.json",this::particleSettings,"particles");
 file("nametag.json",(h,m)->{nametag(h,m);liveConfigs.put("nametag.json",nametagReplay(h));},"nameTags");
 file("nickhider.json",(h,m)->{ifHas(h,"enabled",enabled(m));if(enabled(m)){for(String k:new String[]{"hideNames","hideOtherNames","hideSkins","hideNpcSkins","useRealSkinForSelf"})ifHas(h,k,bool(m.get(k),false));ifHas(h,"hideYourName",bool(m.get("hideOwnName"),true));ifHas(h,"hideHypixelLobbyId",bool(m.get("hideLobbyID"),false));ifHas(h,"useOwnSkinForAll",bool(m.get("usePlayerSkinForAll"),false));String nick=str(m.get("selfName"),"");ifHas(h,"customName",nick.length()>16?nick.substring(0,16):nick);ifHas(h,"prefix",str(m.get("prefix"),""));ifHas(h,"suffix",str(m.get("suffix"),""));}},"nickHider");
 file("overflowanimations-1.8.9.json",(h,m)->{if(enabled(m)){ifHas(h,"alwaysUsageSwing",bool(m.get("alwaysSwing"),false));ifHas(h,"blockHitWhileMining",bool(m.get("blockHit"),false));}},"animations");
 file("polycrosshair.json",(h,m)->{if(!enabled(m)){ifHas(h,"vanilla_enabled",true);ifHas(h,"normal_enabled",false);Map<String,Object> stage=new LinkedHashMap<>(obj(liveConfigs.get("polycrosshair.json")));for(String k:new String[]{"vanilla_enabled","normal_enabled"})if(h.containsKey(k))stage.put(k,h.get(k));liveConfigs.put("polycrosshair.json",stage);return;}if(!"CUSTOM".equals(str(m.get("mode"),""))||!"CROSS".equals(str(m.get("selected"),""))){report.add("Crosshair shape unsupported; kept existing image");return;}try{crosshair(h,m);}catch(IOException e){report.add("Crosshair image conversion failed");}},"crosshair");
 extraSettings();
 syncFeatureStates();
 // Only the two explicit Old Animations compatibility defaults are forced.
 applyAnimationOverrides(map("sneakAnimation","V1_8","longerUnsneak","MATCH_SNEAK_ANIMATION"));
 importHurtCam();
 for(Map.Entry<String,Object> e:liveHuds.entrySet()){Map<String,Object> box=sub(obj(e.getValue()),"__blcBox");if(box.isEmpty())continue;double[] r=sourceRect(box,1,1);report.add(String.format(Locale.ROOT,"Target rect %s left=%.5f top=%.5f width=%.5f height=%.5f (normalized)",e.getKey(),r[0],r[1],r[2],r[3]));}
 reportOverlaps();
 report.add(repairLayout?"Layout mode: repair (geometry-only mixed-axis overlap disambiguation; inferred placements are listed above).":"Layout mode: exact (decoded positions with measured adjacent-rectangle spacing; original overlaps retained).");
 report.add("Limits: native fonts/metrics, multiple independently colored text runs, gradients and BLC-only layouts may differ. Native HUD properties are replayed once after OneConfig reload. Missing saved positions retain existing coordinates.");
 report.add("Only mapped options were changed; unsupported settings and custom rendering patches were retained. A mapped feature is not necessarily a complete mapping of every sub-option.");
 for(Map.Entry<String,Object> e:d.entrySet())if(obj(e.getValue()).get("enabled") instanceof Boolean&&!handled.contains(e.getKey()))report.add("Unmapped Badlion feature ("+(enabled(obj(e.getValue()))?"enabled":"disabled")+"): "+e.getKey());
 }

 // Apply all mapped saturation values even if the source effect is disabled.
 void importSaturation()throws IOException{
  file("colorsaturation.json",(h,m)->{
   boolean gray=bool(m.get("grayScale"),false);double strength=gray?0:clamp(num(m.get("saturation"),1),-1,5);
   Map<String,Object> stage=map("isEnabled",enabled(m),"strength",strength,"brightness",1.0,"contrast",1.0,"hue",0.0);
   h.putAll(stage);liveConfigs.put("colorsaturation.json",new LinkedHashMap<>(stage));
   report.add("ColorSaturation: enabled="+enabled(m)+", strength="+strength+", grayscale="+gray+"; neutral brightness/contrast/hue (no BLC equivalents).");
   if(bool(m.get("oldColorSaturation"),false))report.add("ColorSaturation: legacy BLC saturation algorithm has no native equivalent; using standard saturation.");
  },"colorSaturation");
 }
 // BLC noShake is under Animations. A disabled Animations mod has no active noShake effect.
 void importHurtCam()throws IOException{
  Map<String,Object> anim=m("animations");boolean active=enabled(anim);boolean noShake=active&&bool(anim.get("noShake"),false);
  double multiplier=active?clamp(num(anim.get("shakeIntensity"),100)/100.0,0,100):1.0;
  boolean hurtEnabled=!noShake;
  file("overflowanimations-1.8.9.json",(h,m)->{
   ifHas(h,"disableHurtCamera",noShake);Map<String,Object> stage=new LinkedHashMap<>(obj(liveConfigs.get("overflowanimations-1.8.9.json")));if(h.containsKey("disableHurtCamera"))stage.put("disableHurtCamera",noShake);liveConfigs.put("overflowanimations-1.8.9.json",stage);
  },"animations");
  file("shaketweaks.json",(h,m)->{
   Map<String,Object> stage=new LinkedHashMap<>(obj(liveConfigs.get("shaketweaks.json")));
   for(String k:new String[]{"disableScreenDamage","disableHandDamage"})if(h.containsKey(k)){h.put(k,noShake);stage.put(k,noShake);}
   liveConfigs.put("shaketweaks.json",stage);
  },"animations");
  Path f=dir.resolve("betterhurtcam.toml");
  if(Files.isRegularFile(f)){
   String raw=new String(Files.readAllBytes(f),StandardCharsets.UTF_8),updated=raw;
   updated=tomlRootValue(updated,"enabled",Boolean.toString(hurtEnabled));
   updated=tomlRootValue(updated,"multiplier",Double.toString(multiplier));
   if(!updated.equals(raw)){Files.write(f,updated.getBytes(StandardCharsets.UTF_8));changed++;}
   liveConfigs.put("betterhurtcam.toml",map("enabled",hurtEnabled,"multiplier",multiplier));
  }
  report.add("HurtCam: BLC animations enabled="+active+", noShake="+noShake+", BetterHurtCam enabled="+hurtEnabled+", multiplier="+multiplier+"; synchronized ShakeTweaks and Old Animations.");
 }
 // Preserve the rest of the simple BetterHurtCam TOML document, including comments.
 static String tomlRootValue(String text,String key,String value){
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?m)^(\\s*"+java.util.regex.Pattern.quote(key)+"[ \\t]*=[ \\t]*)[^#\\r\\n]*?(?=[ \\t]*(?:#|\\r?$))").matcher(text);
  if(m.find())return m.replaceFirst(java.util.regex.Matcher.quoteReplacement(m.group(1)+value));
  return key+" = "+value+(text.contains("\r\n")?"\r\n":"\n")+text;
 }
 void importBobbing()throws IOException{
  Map<String,Object> source=m("betterframesConfig");if(!source.containsKey("modelBobbingOnly"))return;
  Path f=dir.resolve("shaketweaks.json");if(!Files.isRegularFile(f)){report.add("Model bobbing only: ShakeTweaks configuration unavailable");return;}
  Map<String,Object> h=read(f);boolean disable=bool(source.get("modelBobbingOnly"),false);Map<String,Object> staged=map("disableScreenBobbing",disable);
  if(disable){staged.put("disableHandBobbing",false);staged.put("disableHorizontalBobbing",false);}
  String before=Json.write(h);h.putAll(staged);if(!before.equals(Json.write(h))){write(f,h);changed++;}
  liveConfigs.put("shaketweaks.json",staged);handled.add("betterframesConfig");report.add("ShakeTweaks: modelBobbingOnly="+disable+" -> disableScreenBobbing="+disable);
 }
 void applyAnimationOverrides(Map<String,Object> overrides)throws IOException{
  Path f=dir.resolve("overflowanimations-1.8.9.json");if(!Files.isRegularFile(f)){report.add("Old Animations overrides skipped: destination configuration missing");return;}
  Map<String,Object> h=read(f),accepted=new LinkedHashMap<>();
  for(Map.Entry<String,Object> e:overrides.entrySet()){
   String k=e.getKey();Object old=h.get(k),v=e.getValue(),out=null;if(LocalControls.protectedKey(k,old))continue;
   if(old instanceof Boolean&&v instanceof Boolean||old instanceof Number&&v instanceof Number||old instanceof String&&v instanceof String)out=v;
   else if(old instanceof Map&&str(obj(old).get("class"),"").startsWith("org.polyfrost.overflowanimations.util.enums.")&&v instanceof String&&((String)v).matches("[A-Z0-9_]+")){
    // Only the existing enum type is used, never a class name from the override file.
    String type=str(obj(old).get("class"),"");boolean valid=true;try{Class<?> c=Class.forName(type);Enum.valueOf(c.asSubclass(Enum.class),(String)v);}catch(ClassNotFoundException ex){/* CLI has no mod classes */}catch(IllegalArgumentException|LinkageError ex){valid=false;}
    if(valid)out=map("class",type,"value",v);
   }
   if(out==null){report.add("Ignored unsupported Old Animations override: "+k);continue;}accepted.put(k,out);
  }
  if(accepted.isEmpty())return;String before=Json.write(h);h.putAll(accepted);
  if(!before.equals(Json.write(h))){write(f,h);changed++;}
  Map<String,Object> staged=new LinkedHashMap<>(obj(liveConfigs.get("overflowanimations-1.8.9.json")));staged.putAll(accepted);liveConfigs.put("overflowanimations-1.8.9.json",staged);
  report.add("Mandatory user Old Animations overrides applied: "+accepted.keySet());
 }
 void reportOverlaps(){
  List<Map.Entry<String,Object>> all=new ArrayList<>(liveHuds.entrySet());
  for(int i=0;i<all.size();i++){Map<String,Object> a=sub(obj(all.get(i).getValue()),"__blcBox");if(a.isEmpty())continue;
   double aw=num(a.get("width"),0)/Math.max(1,num(a.get("screenWidth"),1920)),ah=num(a.get("height"),0)/Math.max(1,num(a.get("screenHeight"),1080));double[] ap=absolute(a,1,1,aw,ah);
   for(int j=i+1;j<all.size();j++){Map<String,Object> b=sub(obj(all.get(j).getValue()),"__blcBox");if(b.isEmpty())continue;
    double bw=num(b.get("width"),0)/Math.max(1,num(b.get("screenWidth"),1920)),bh=num(b.get("height"),0)/Math.max(1,num(b.get("screenHeight"),1080));double[] bp=absolute(b,1,1,bw,bh);
    double overlap=Math.max(0,Math.min(ap[0]+aw,bp[0]+bw)-Math.max(ap[0],bp[0]))*Math.max(0,Math.min(ap[1]+ah,bp[1]+bh)-Math.max(ap[1],bp[1]));
    if(overlap>0.25*Math.min(aw*ah,bw*bh))report.add("SOURCE OVERLAP: "+a.get("identifier")+" and "+b.get("identifier")+" overlap in the saved Badlion layout; original coordinates retained.");
   }
  }
 }
 // BLC stores a vanilla integer GUI scale plus a fractional bonus. FixedGuiScale cancels the host GUI factor.
 double guiBase(Map<String,Object> m,String k){return clamp(num(m.get(k),2),1,8);}
 double guiBonus(Map<String,Object> m,String k){return clamp(1+num(m.get(k),0),.25,5);}
 void guiScales()throws IOException{
 Map<String,Object> m=m("guiMod");if(m.isEmpty())return;
 boolean active=enabled(m);double base=active?guiBase(m,"hotbarScale"):hostGuiScale,bonus=active?guiBonus(m,"hotbarBonusScaling"):1;
 hotbarGroup(base,bonus);
 if(!active)for(Map.Entry<String,Object> e:liveHuds.entrySet())if(e.getKey().startsWith("vanillahud-")&&bool(obj(e.getValue()).get("__hotbar"),false)){Map<String,Object> h=obj(e.getValue());h.put("useGuiScale",true);h.put("customScale",1.0);Path local=dir.resolve("huds").resolve(e.getKey());Map<String,Object> persisted=read(local);persisted.put("useGuiScale",true);persisted.put("customScale",1.0);h.put("__vanillaScale",true);write(local,persisted);}
 file("betterscreens.json",(h,b)->{if(active)h.put("enabled",true);h.put("containerScale",active?(int)Math.round(guiBase(b,"inventoryScale")*guiBonus(b,"inventoryBonusScaling")):-1);if(active)h.put("useModernScaling",false);Map<String,Object> staged=new LinkedHashMap<>(obj(liveConfigs.get("betterscreens.json")));for(String k:new String[]{"enabled","containerScale","useModernScaling"})if(h.containsKey(k))staged.put(k,h.get(k));liveConfigs.put("betterscreens.json",staged);},"guiMod");
 report.add("GUI hotbar: BLC base "+base+" x "+bonus+" = "+(base*bonus)+" physical scale; native editor scale "+(base*bonus/hostGuiScale)+" at GUI "+hostGuiScale+". BetterScreens container scale is rounded to an integer; individual fractional container sizes are not supported by BetterScreens.");
 }
 // OneConfig anchor offsets are measured in the current GUI's logical pixels.
 // The CLI defaults to the supplied profile's 2x reference GUI; the client supplies the live scale.
 double hostGuiScale=2.0;
 private static final String[][] HOTBAR_GROUP={
  {"hotbar","HotbarHud","","TopLeft","Bottom","0","0","0"},
  {"experience","ExperienceBarHud","hotbar","Top","Bottom","-2","0","24"},
  {"health","HealthHud","experience","TopLeft","BottomLeft","-1","-91","30"},
  {"hunger","HungerHud","experience","TopRight","BottomRight","-1","91","30"},
  {"armor","ArmorHud","health","TopLeft","BottomLeft","-1","-91","40"},
  {"air","AirHud","hunger","TopRight","BottomRight","-1","91","40"},
  {"experience-level","ExperienceLevelHud","experience","Top","Bottom","3","0","26"}
 };
 void hotbarGroup(double base,double bonus)throws IOException{
  double scale=base*bonus/hostGuiScale;
  Set<String> customized=new LinkedHashSet<>();
  Path customizedFile=dir.resolve("vanillahud-customized");
  if(Files.isRegularFile(customizedFile))customized.addAll(Files.readAllLines(customizedFile,StandardCharsets.UTF_8));
  for(String[] part:HOTBAR_GROUP){
   String name=part[0],id="vanillahud-"+name+".json";
   Path path=dir.resolve("huds").resolve(id);
   boolean exists=Files.isRegularFile(path);
   Map<String,Object> h=exists?read(path):newHud(VH+part[1]);
   if(h.isEmpty())throw new IOException("Invalid hotbar HUD: "+id);
   String before=exists?Json.write(h):"";
   h.put("hudClass",VH+part[1]);h.put("id",id);
   h.put("groupPath","vanillahud-hotbar");h.put("layoutRefW",targetW>0?targetW:960.0);h.put("layoutRefH",targetH>0?targetH:540.0);
   h.put("section",typed("Section","BottomCenter"));
   h.put("useGuiScale",true);h.put("fixedGuiScale",base);h.put("customScale",scale);
   h.put("textScale",1.0);h.put("ignoreModScale",true);h.put("ignoreModPosition",true);
   h.put("anchorTargetId",part[2].isEmpty()?"":"huds/vanillahud-"+part[2]+".json");
   h.put("anchorPoint",typed("HudAnchor",part[3]));
   h.put("selfAnchorPoint",typed("HudAnchor",part[4]));
   h.put("growthAnchor",typed("HudAnchor",part[4]));
   h.put("anchorOffsetX",0.0);h.put("anchorOffsetY",Double.parseDouble(part[5])*scale);
   h.put("relativeX",Double.parseDouble(part[6])*scale);h.put("relativeY",Double.parseDouble(part[7])*scale);
   h.put("snapEdgeX",typed("HudSnapEdge","None"));h.put("snapEdgeY",typed("HudSnapEdge","None"));
   h.put("posSchema",1);h.put("movedByPlayer",true);h.put("hidden",false);
   h.put("side",0);h.put("reverseDirection",false);h.put("staticWidth",false);
   if(name.equals("health")||name.equals("armor"))h.put("fillSide",0);
   if(name.equals("hunger")||name.equals("air"))h.put("fillSide",1);
   // Remove inherited padding so the anchors track the actual vanilla sprite bounds.
   for(String pad:new String[]{"padTop","padBottom","padLeft","padRight"})h.put(pad,0.0);
   if(!exists){h.put("showBackground",false);h.put("borderEnabled",false);if(name.equals("experience-level"))h.put("textColor",-8323296);}
   if(!before.equals(Json.write(h))){write(path,h);changed++;}
   customized.add(id);
   stageHud(id,h,EMPTY,true);Map<String,Object> staged=obj(liveHuds.get(id));staged.put("__hotbar",true);staged.put("__physicalScale",base*bonus);staged.put("__sourceLogicalScale",scale);staged.put("__baseGuiScale",base);staged.put("__bonusScale",bonus);
  }
  // VanillaHUD uses this list to distinguish deliberately configured layouts from defaults.
  List<String> entries=new ArrayList<>(customized);
  if(!Files.isRegularFile(customizedFile)||!Files.readAllLines(customizedFile,StandardCharsets.UTF_8).equals(entries)){
   Files.write(customizedFile,entries,StandardCharsets.UTF_8);changed++;
  }
  handled.add("guiMod");
  report.add("Hotbar group: all 7 elements use native vanillahud-hotbar group, uniform physical scale "+base*bonus+", explicit vanilla anchors and scaled gaps (host GUI scale "+hostGuiScale+").");
 }
 Map<String,Object> keystrokeBox(Map<String,Object> m){
  Map<String,Object> group=boxes.getOrDefault("keystrokes",EMPTY);if(!HudPositionGuard.usable(group))return group;
  double sw=num(group.get("screenWidth"),1920),sh=num(group.get("screenHeight"),1080),gw=num(group.get("width"),0),gh=num(group.get("height"),0);
  if(sw<=0||sh<=0||gw<=0||gh<=0)return group;
  Set<String> active=new HashSet<>();for(Object o:arr(m.get("childMods"))){Map<String,Object> c=obj(o);if(!bool(c.get("enabled"),true))continue;active.add("keystrokekey-"+str(c.get("keyName"),"").toLowerCase(Locale.ROOT)+"-"+(int)num(c.get("id"),-1));}
  double l=Double.POSITIVE_INFINITY,t=l,r=Double.NEGATIVE_INFINITY,b=r; double keyW=0,keyH=0,spaceH=0,spaceW=0; List<Double> rowXs=new ArrayList<>();
  for(Object o:arr(group.get("boxes"))){Map<String,Object> child=obj(o);if(!active.contains(str(child.get("identifier"),"").toLowerCase(Locale.ROOT)))continue;
   double x=num(child.get("xPos"),0)*gw,y=num(child.get("yPos"),0)*gh,ww=num(child.get("widthPercent"),0)*gw,hh=num(child.get("heightPercent"),0)*gh;if(ww<=0||hh<=0)continue;
   l=Math.min(l,x);t=Math.min(t,y);r=Math.max(r,x+ww);b=Math.max(b,y+hh);
   String name=str(child.get("identifier"),"").toLowerCase(Locale.ROOT);
   if(name.contains("-space-")){spaceH=hh;spaceW=ww;}
   else if(name.matches("keystrokekey-[wasd]-.*")){keyW=Math.max(keyW,ww);keyH=Math.max(keyH,hh);if(!name.contains("-w-"))rowXs.add(x);}
  }
  if(!Double.isFinite(l))return group;
  double[] origin=absolute(group,sw,sh,gw,gh);double x=origin[0]+l,y=origin[1]+t,w=r-l,h=b-t;
  String q=str(group.get("quadrant"),"TOP_LEFT");int ax=axis(q,true,x/sw),ay=axis(q,false,y/sh);
  Map<String,Object> result=map("identifier","keystrokes","quadrant",q,"xPosition",(x+ax*.5*w)/sw,"yPosition",(y+ay*.5*h)/sh,"screenWidth",sw,"screenHeight",sh,"width",w,"height",h,"__fitWidth",true);
  if(bool(group.get("__sourceLogicalGrid"),false))result.put("__sourceLogicalGrid",true);
  if(keyW>0){Collections.sort(rowXs);double gap=0;if(rowXs.size()>1){double total=0;for(int i=1;i<rowXs.size();i++)total+=Math.max(0,rowXs.get(i)-rowXs.get(i-1)-keyW);gap=total/(rowXs.size()-1);}else gap=Math.max(0,(w-3*keyW)/2);result.put("__keyGap",clamp(16*gap/keyW,0,8));if(spaceH>0&&keyH>0){result.put("__spaceH",clamp(16*spaceH/keyH,2,32));result.put("__spaceLineW",clamp(16*(spaceW/keyW)*.32,2,48));result.put("__keyUnit",keyW/16);}}
  return result;
 }
 void keystrokes(Map<String,Object> h,Map<String,Object> m){
  h.put("mode",0);h.put("arrows","ARROWS".equalsIgnoreCase(str(m.get("selectedDirectionIndicator"),"WASD")));
  List<String> rows=new ArrayList<>();boolean movement=false,mouse=false,space=false,sprint=false,sneak=false;
  for(Object o:arr(m.get("childMods"))){Map<String,Object> child=obj(o);if(child.containsKey("enabled")&&!bool(child.get("enabled"),true))continue;String type=str(child.get("keyType"),""),name=str(child.get("keyName"),"").toUpperCase(Locale.ROOT);if(type.equals("MOUSE"))mouse=true;else if(type.equals("SPACEBAR")||name.equals("SPACE"))space=true;else if(name.contains("SPRINT"))sprint=true;else if(name.contains("SNEAK")||name.contains("SHIFT"))sneak=true;else if(type.equals("REGULAR"))movement=true;}
  if(movement||arr(m.get("childMods")).isEmpty())rows.add("Movement");if(mouse)rows.add("Mouse");if(space)rows.add("Spacebar");if(sprint)rows.add("Sprint");if(sneak)rows.add("Sneak");h.put("rows",rows);
  String cps=str(m.get("selectedCPSMode"),"NONE").toUpperCase(Locale.ROOT);h.put("cpsMode",cps.equals("SMALL")?1:cps.equals("LARGE")?2:cps.equals("ONLY")?3:0);
  String[][] cs={{"unpressedBg","keystrokeBackgroundColor"},{"pressedBg","keystrokeColorClicked"},{"unpressedText","fontColor"},{"pressedText","fontColorClicked"}};int[] defaults={0x80000000,-1,-1,0xff000000};
  for(int i=0;i<cs.length;i++){Object src=m.get(cs[i][1]);int c=argb(src,defaults[i]);if(!colorOn(src,true))c&=0xffffff;h.put(cs[i][0],poly(c));if(i==2){h.put("textColor",c);h.put("textChroma",false);h.put("textChromaSpeed",1.0);}}
  double fade=clamp(num(m.get("fadeTime"),75),0,1000);for(String k:new String[]{"bgFadeInMs","bgFadeOutMs","textFadeInMs","textFadeOutMs"})h.put(k,fade);
  Map<String,Object> geometry=boxes.getOrDefault("keystrokes",EMPTY);
  h.put("spaceLineH",clamp(num(m.get("spacebarThickness"),1)/Math.max(.1,num(geometry.get("__keyUnit"),1)),.5,10));h.put("spaceH",num(geometry.get("__spaceH"),11));h.put("spaceLineW",num(geometry.get("__spaceLineW"),16));h.put("keyGap",num(geometry.get("__keyGap"),2));h.put("jumpPulse",false);h.put("perTick",false);h.put("keyRadius",bool(setting(m,"graphicModeSettings","roundedCorners"),false)?4.0:0.0);
  h.put("showBackground",false);h.put("borderEnabled",false);h.put("staticWidth",false);for(String k:new String[]{"padTop","padBottom","padLeft","padRight"})h.put(k,0.0);
  report.add("Keystrokes: pressed/unpressed text and background RGBA, rows, CPS mode, fade, spacebar thickness imported. Individually placed keys, per-key colors, outlines and BLC ripple animations cannot be reproduced by Evergreen's grouped renderer.");
 }
 void blockOverlay(Map<String,Object> h,Map<String,Object> m){
  boolean on=enabled(m),outline=bool(m.get("outline"),true)&&colorOn(m.get("outlineColor"),true),fill=bool(m.get("fill"),false)&&colorOn(m.get("fillColor"),true),one=bool(m.get("oneSideOnly"),false);
  ifHas(h,"enableModRendering",on);ifHas(h,"drawVanillaOutline",!on);Map<String,Object> pri=sub(h,"primary");ifHas(pri,"enabled",on&&outline);ifHas(h,"fillEnabled",on&&fill);if(!on)return;
  ifHas(pri,"lineWidth",clamp(num(m.get("thickness"),1),.1,20));ifHas(pri,"shapeStyle",bool(m.get("useBlockModels"),false)?"MODEL_SHAPE":"CLASSIC_BOX");ifHas(pri,"outlineType",one?"LOOKAT":"ALL");ifHas(h,"fillType",one?"LOOKAT":"ALL");ifHas(pri,"lineDepthTest","NORMAL");ifHas(h,"fillDepthTest","NORMAL");
  setHighlightColor(sub(pri,"color"),m.get("outlineColor"));setHighlightColor(sub(h,"fillCol"),m.get("fillColor"));
  for(String k:new String[]{"secondary","tertiary"})ifHas(sub(h,k),"enabled",false);
  for(String k:new String[]{"doEasing","improvedEasing","fadeIn","fadeOut","scale","animateLineThickness","crystalHelper","rotations","connectedBlocks","allowEntities","allowLiquids","onlyWhenHoldingAppropriate","onlySourceBlocks","showWhenNoHud","showWhenNoInteraction"})ifHas(h,k,false);
  for(String k:new String[]{"lineExpandBlocks","cutFromCenter","cutFromCorner"})ifHas(pri,k,0.0);for(String k:new String[]{"lineExpandPercentage","innerThicknessMult","outerThicknessMult"})ifHas(pri,k,1.0);ifHas(h,"fillExpandBlocks",0.0);ifHas(h,"fillExpandPercent",1.0);
  report.add("BlockOverlay: outline/fill enable and RGBA, width, model shape, selected face, normal depth; stale extra layers and animations cleared. Mesh synchronization code untouched.");
 }
 static Map<String,Object> nametagReplay(Map<String,Object> h){Map<String,Object> v=new LinkedHashMap<>();for(String k:new String[]{"isEnabled","isRemoveNametags","background","backgroundColor","textType","overrideTextColor","textColor","rounded","cornerRadius","isShowOwnNametag","isHidePlayerNametagsInHiddenHud","isHideEntityNametagsInHiddenHud","isHideArmorStandNametagsInHiddenHud","heightOffset","scale","paddingX","paddingY"})if(h.containsKey(k))v.put(k,h.get(k));return v;}
 void nametag(Map<String,Object> h,Map<String,Object> m){
  ifHas(h,"isEnabled",enabled(m));if(!enabled(m))return;
  ifHas(h,"isRemoveNametags",false);ifHas(h,"background",colorOn(m.get("backgroundColor"),false));
  ifHas(h,"backgroundColor",poly(argb(m.get("backgroundColor"),0x40000000)));
  ifHas(h,"textType",bool(m.get("textShadow"),false)?1:0);
  ifHas(h,"overrideTextColor",colorOn(m.get("personalTextColor"),false));
  ifHas(h,"textColor",poly(colorOn(m.get("personalTextColor"),false)?argb(m.get("personalTextColor"),-1):-1));
  ifHas(h,"rounded",bool(m.get("roundedCorners"),false));ifHas(h,"cornerRadius",3.0);
  ifHas(h,"isShowOwnNametag",bool(m.get("showInF5"),true));
  boolean hide=!bool(m.get("showInF1"),true);for(String k:new String[]{"isHidePlayerNametagsInHiddenHud","isHideEntityNametagsInHiddenHud","isHideArmorStandNametagsInHiddenHud"})ifHas(h,k,hide);
  ifHas(h,"heightOffset",0.0);ifHas(h,"scale",1.0);ifHas(h,"paddingX",0.0);ifHas(h,"paddingY",0.0);
  report.add("Nametag: shadow, text color override (including disabled), RGBA, background, rounded corners, F1/F5 visibility imported. BLC icons, skill tiers, custom font and borders have no PolyNametag equivalent.");
 }
 static final String[] POTION_IDS={"","speed","slowness","haste","mining_fatigue","strength","instant_health","instant_damage","jump_boost","nausea","regeneration","resistance","fire_resistance","water_breathing","invisibility","blindness","night_vision","hunger","weakness","poison","wither","health_boost","absorption","saturation"};
 static final String[] POTION_TITLES={"","Speed","Slowness","Haste","Mining Fatigue","Strength","Instant Health","Instant Damage","Jump Boost","Nausea","Regeneration","Resistance","Fire Resistance","Water Breathing","Invisibility","Blindness","Night Vision","Hunger","Weakness","Poison","Wither","Health Boost","Absorption","Saturation"};
 static Map<String,Object> potionScope(Map<String,Object> h,String k){Map<String,Object> e=sub(h,k);if(e.isEmpty()){e=new LinkedHashMap<>();h.put(k,e);}return e;}
 static boolean potionScopeKey(String k,Map<String,Object> h){return Arrays.asList(POTION_IDS).contains(k)&&!k.isEmpty()||Arrays.asList("global","beneficial","harmful","neutral","ambient").contains(k)||sub(h,k).containsKey("iconEnabled");}
 void potionSettings(Map<String,Object> h,Map<String,Object> m){
  h.put("hideVanillaEffects",enabled(m));h.put("reversed",bool(m.get("reversedOrder"),false));
  int name=argb(m.get("potionTextColor"),-1),duration=argb(m.get("timeTextColor"),-1);
  potionScope(h,"global");
  for(int i=1;i<POTION_IDS.length;i++)potionScope(h,POTION_IDS[i]);
  // Create global even when the clone has no potion HUD yet. Clear inherited category/effect overrides.
  for(String k:new ArrayList<>(h.keySet()))if(potionScopeKey(k,h)){
   Map<String,Object> e=potionScope(h,k);e.put("iconEnabled",bool(m.get("showIcon"),true));e.put("durationEnabled",bool(m.get("showTimer"),true));e.put("nameEnabled",true);e.put("iconBlink",bool(m.get("blinkingEnabled"),false));e.put("durationBlink",bool(m.get("blinkingEnabled"),false));e.put("nameBlink",bool(m.get("blinkingEnabled"),false));e.put("blinkThreshold",num(m.get("startBlinkingAt"),10));e.put("nameColor",poly(name));e.put("durationColor",poly(duration));e.put("showEffects",true);e.put("customName","#effect");if(!k.equals("global"))e.put("overriddenOptions",new ArrayList<>());
  }
  // OverrideOptions uses leaf property IDs, while the root overrides array uses effect titles.
  List<String> active=new ArrayList<>();
  for(Object raw:arr(m.get("potionEffectSettingsList"))){Map<String,Object> src=obj(raw);int id=(int)num(src.get("effectId"),0);if(id<=0||id>=POTION_IDS.length)continue;
   List<String> fields=new ArrayList<>();Map<String,Object> effect=potionScope(h,POTION_IDS[id]);
   if(colorOn(src.get("nameColor"),false)){effect.put("nameColor",poly(argb(src.get("nameColor"),name)));fields.add("nameColor");}
   if(colorOn(src.get("timerColor"),false)){effect.put("durationColor",poly(argb(src.get("timerColor"),duration)));fields.add("durationColor");}
   if(!fields.isEmpty()){effect.put("overriddenOptions",fields);active.add(POTION_TITLES[id]);}
  }
  h.put("overrides",active);h.put("overrideOptionsVersion",2);
  report.add("Potion status: global name/timer RGBA "+String.format(Locale.ROOT,"#%08X/#%08X",name,duration)+", "+active.size()+" explicit per-effect color overrides; live nested properties queued. Custom order/animated color modes not mapped.");
 }
 void copyBool(Map<String,Object> h,String hk,Map<String,Object> m,String mk){if(m.containsKey(mk))ifHas(h,hk,bool(m.get(mk),false));}
 void copyNum(Map<String,Object> h,String hk,Map<String,Object> m,String mk,double min,double max){if(m.containsKey(mk))ifHas(h,hk,clamp(num(m.get(mk),num(h.get(hk),min)),min,max));}
 void extraSettings()throws IOException{
 file("hybedwars.json",(h,m)->ifHas(h,"heightOverlay",enabled(m)),"heightLimitBlockOverlay");
 file("skinlayers.json",(h,m)->{if(enabled(m)){copyBool(h,"enableHat",m,"showHead");copyBool(h,"enableJacket",m,"showBody");copyBool(h,"enableLeftSleeve",m,"showLeftArm");copyBool(h,"enableRightSleeve",m,"showRightArm");copyBool(h,"enableLeftPants",m,"showLeftLeg");copyBool(h,"enableRightPants",m,"showRightLeg");}},"skinsMod");

 importSaturation();
 file("zoomify.json",(h,m)->{ifHas(h,"modEnabled",enabled(m));if(enabled(m)){ifHas(h,"initialZoom",(int)Math.round(clamp(num(m.get("defaultZoomFactor"),4),1,50)));/* Preserve local input behavior, scroll controls and sensitivity. */}},"zoom");
 file("blur.json",(h,m)->{ifHas(h,"enabled",enabled(m));ifHas(h,"blurContainers",enabled(m));if(enabled(m))ifHas(h,"radius",(int)Math.round(clamp(num(m.get("blurAmount"),.4)*20,1,20)));},"inventoryBlur");
 file("polyblur.json",(h,m)->{ifHas(h,"isEnabled",enabled(m));if(enabled(m)){ifHas(h,"strength",clamp(num(m.get("blurS"),.5)*10,0,10));ifHas(h,"blurType",bool(m.get("oldBlur"),false)?0:2);}},"motionBlur");
 file("polyhitbox.json",(h,m)->{ifHas(h,"toggled",enabled(m));if(enabled(m)){ifHas(h,"enabled",true);String[][] types={{"DEFAULT","main",""},{"PLAYER","player","playerHitboxesEnabled"},{"MOB","animal","animalHitBoxesEnabled"},{"MONSTER","monster","monsterHitboxesEnabled"},{"ITEM","itemDrop","itemDropHitboxesEnabled"},{"FRAMES","itemFrame","itemFrameHitboxesEnabled"},{"PROJECTILE","projectile","projectileHitboxesEnabled"},{"FIREBALL","fireball","fireballHitboxesEnabled"},{"ARROW","arrow","arrowHitboxesEnabled"},{"WITHER_SKULL","witherskull","witherskullHitboxesEnabled"},{"XP","xporb","xporbHitboxesEnabled"}};for(String[] t:types){Map<String,Object> cat=sub(h,t[0]);String pre=t[0]+"_";ifHas(cat,pre+"override",true);ifHas(cat,pre+"showOutline",t[2].isEmpty()||bool(m.get(t[2]),true));ifHas(cat,pre+"showEyeHeight",false);ifHas(cat,pre+"showViewRay",false);Object c=m.get(t[1]+"HitboxColor");if(c!=null)ifHas(cat,pre+"outlineColor",poly(argb(c,-1)));copyNum(cat,pre+"outlineThickness",m,t[1]+"HitboxSize",.1,10);}}},"hitboxes");
 file("overflowanimations-1.8.9.json",(h,m)->{ifHas(h,"modEnabled",enabled(m)||enabled(m("itemSize")));if(enabled(m)){copyBool(h,"alwaysUsageSwing",m,"alwaysSwing");copyBool(h,"blockHitWhileMining",m,"blockHit");}},"animations");
 file("overflowanimations-1.8.9.json",(h,m)->{if(enabled(m)){ifHas(h,"modEnabled",true);for(String a:new String[]{"X","Y","Z"}){copyNum(h,"itemScale"+a,m,"itemSize",.1,5);if(m.containsKey("itemPos"+a))ifHas(h,"itemOffset"+a,clamp(num(m.get("itemPos"+a),1)-1,-5,5));}copyBool(h,"ignoreHasteSpeed",m,"ignoreHaste");copyBool(h,"scaleAnimationsWithItem",m,"scaleSwing");}},"itemSize");
 file("overlaytweaks.json",(h,m)->{if(enabled(m)){ifHas(h,"enabled",true);ifHas(h,"fireOverlayOpacity",bool(m.get("customFire"),false)?clamp(num(m.get("customFireOpacity"),1)*100,0,100):100.0); }},"packTweaks");
 file("betterscreens.json",(h,m)->{if(enabled(m)&&bool(m.get("transparentUI"),false))ifHas(h,"containerTextureOpacity",clamp(num(m.get("transparentUIOpacity"),1)*100,0,100));},"packTweaks");
 file("rendertweaksv2.json",(h,m)->{if(enabled(m))copyNum(h,"fishingLineWidthMultiplier",m,"fishingRodLineWidth",.1,10);},"packTweaks");
 file("chattweaks.json",(h,m)->{if(enabled(m)){copyBool(h,"compactChat",m,"antiSpam");copyBool(h,"imagePreview",m,"imagePreview");ifHas(h,"increaseChatHistoryLimit",bool(m.get("infiniteHistory"),false)?(int)clamp(num(m.get("historyLength"),1000),100,10000):100);ifHas(h,"timestamps",!"NONE".equalsIgnoreCase(str(m.get("timeStampType"),"NONE")));}},"chat");


 file("polycrosshair.json",(h,m)->{if(enabled(m)&&bool(m("crosshair").get("useGuiModScale"),true)){double base=guiBase(m,"crosshairScale"),bonus=guiBonus(m,"crosshairBonusScaling");Map<String,Object> scale=sub(h,"normal_scale");ifHas(scale,"enabled",true);ifHas(scale,"scale",base/2*bonus);report.add("Crosshair scale approximated relative to PolyCrosshair renderer.");}else if(enabled(m))report.add("Crosshair uses its own BLC scale rather than GUIMod scale.");},"guiMod");

 }
 void setHighlightColor(Map<String,Object> c,Object o){if(c.isEmpty()||obj(o).isEmpty())return;int v=argb(o,-1);ifHas(c,"col1",v|0xff000000);ifHas(c,"alpha",v>>>24);Map<String,Object> sec=sub(obj(o),"secondaryColor");boolean gradient="GRADIENT".equalsIgnoreCase(str(obj(o).get("mode"),"STATIC"));ifHas(c,"col2",gradient&&!sec.isEmpty()?(argb(map("color",sec),v)|0xff000000):(v|0xff000000));Map<String,Object> rainbow=sub(c,"rainbowSettings");ifHas(rainbow,"enabled","CHROMA".equals(str(obj(o).get("mode"),"")));ifHas(rainbow,"secondaryEnabled",false);}
 void crosshair(Map<String,Object> h,Map<String,Object> m)throws IOException{int w=(int)clamp(Math.round(num(m.get("width"),5)),1,64),height=(int)clamp(Math.round(num(m.get("height"),5)),1,64),gap=(int)clamp(Math.round(num(m.get("gap"),2)),0,32),th=(int)clamp(Math.round(num(m.get("thickness"),1)),1,16);int size=2*(Math.max(w,height)+gap+th+2)+1;int center=size/2;java.awt.image.BufferedImage im=new java.awt.image.BufferedImage(size,size,java.awt.image.BufferedImage.TYPE_INT_ARGB);int color=argb(m.get("crosshairColor"),-1);for(int i=0;i<th;i++){int v=center+i-th/2;for(int j=1;j<=w;j++){im.setRGB(center-gap-j,v,color);im.setRGB(center+gap+j,v,color);}for(int j=1;j<=height;j++){im.setRGB(v,center-gap-j,color);im.setRGB(v,center+gap+j,color);}}if(bool(m.get("dot"),false)){int dot=(int)clamp(num(m.get("dotSize"),1),1,16);for(int x=0;x<dot;x++)for(int y=0;y<dot;y++)im.setRGB(center+x-dot/2,center+y-dot/2,argb(m.get("dotColor"),color));}int minX=size,minY=size,maxX=0,maxY=0;for(int y=0;y<size;y++)for(int x=0;x<size;x++)if((im.getRGB(x,y)>>>24)!=0){minX=Math.min(minX,x);minY=Math.min(minY,y);maxX=Math.max(maxX,x);maxY=Math.max(maxY,y);}if(minX>maxX)return;int radius=Math.max(Math.max(center-minX,maxX-center),Math.max(center-minY,maxY-center));java.awt.image.BufferedImage crop=im.getSubimage(center-radius,center-radius,2*radius+1,2*radius+1);ByteArrayOutputStream out=new ByteArrayOutputStream();javax.imageio.ImageIO.write(crop,"png",out);ifHas(h,"normal_image",Base64.getEncoder().encodeToString(out.toByteArray()));ifHas(h,"normal_enabled",true);ifHas(h,"vanilla_enabled",false);ifHas(h,"normal_grid_size",1);ifHas(h,"normal_circles","");ifHas(h,"normal_rotation",0);ifHas(h,"normal_third_person",bool(m.get("visibleThirdPerson"),false));ifHas(h,"normal_spectator",bool(m.get("visibleSpectatorMode"),false));Map<String,Object> outline=sub(h,"normal_outline");if(!outline.isEmpty()){outline.put("enabled",bool(m.get("outline"),false));outline.put("color",poly(argb(m.get("outlineColor"),-16777216)));outline.put("thickness",num(m.get("outlineThickness"),1));}Map<String,Object> blending=sub(h,"normal_blending");if(!blending.isEmpty())blending.put("enabled",bool(m.get("vanillaBlendering"),false));Map<String,Object> scale=sub(h,"normal_scale");if(!scale.isEmpty()){scale.put("enabled",false);scale.put("scale",1);}}
 void mellow()throws IOException{Map<String,Object> m=m("bedwarsDisplayMod");Path f=dir.resolve("huds/mellow_bedwarsupgradestrapshud");if(!Files.isRegularFile(f)){hud("bedwarsDisplayMod","bedwars upgrade display","com.roxiun.mellow.hud.BedwarsUpgradesTrapsHUD",false,false,null);return;}String raw=new String(Files.readAllBytes(f),StandardCharsets.UTF_8);if(!enabled(m)){String updated=raw.replaceAll("(?m)^hidden: *[^\\r\\n]*","hidden: true");if(!updated.matches("(?s).*\\bhidden: true.*"))updated+="\n hidden: true\n".replace(" hidden","hidden");if(!updated.equals(raw)){Files.write(f,updated.getBytes(StandardCharsets.UTF_8));changed++;}stageHud(f.getFileName().toString(),map("hudClass","com.roxiun.mellow.hud.BedwarsUpgradesTrapsHUD","hidden",true),EMPTY);handled.add("bedwarsDisplayMod");return;}Map<String,Object> h=newHud("com.roxiun.mellow.hud.BedwarsUpgradesTrapsHUD");style(h,m);Map<String,Object> box=boxes.getOrDefault("bedwars upgrade display",EMPTY);boolean valid=HudPositionGuard.usable(box);if(valid)position(h,box,false);else report.add("POSITION SKIPPED bedwarsDisplayMod: "+HudPositionGuard.reason(box)+"; retaining recipient layout and scale");h.put("hidden",!enabled(m));h.put("romanNumerals",bool(m.get("romanNumerals"),false));stageHud(f.getFileName().toString(),h,boxes.getOrDefault("bedwars upgrade display",EMPTY));for(String key:new String[]{"relativeX","relativeY","hidden","showBackground","showShadow","bgColor","textColor","borderEnabled","borderColor","romanNumerals","movedByPlayer","locked","showInF3","bgRadius","customScale","textScale","borderSize","brackets","padTop","padBottom","padLeft","padRight","mergeBackground","layoutRefW","layoutRefH","posSchema"}){if(!h.containsKey(key)||!valid&&HudPositionGuard.GEOMETRY.contains(key))continue;String pattern="(?m)^"+key+": *[^\\r\\n]*";raw=raw.replaceAll(pattern,java.util.regex.Matcher.quoteReplacement(key+": "+h.get(key)));}if(valid)raw=raw.replaceFirst("(?s)(section: *\\{[^}]*?value: *)[A-Za-z]+", "$1"+sub(h,"section").get("value"));Files.write(f,raw.getBytes(StandardCharsets.UTF_8));changed++;handled.add("bedwarsDisplayMod");report.add("HUD bedwarsDisplayMod -> Mellow upgrades/traps");}
 public static void main(String[] a)throws Exception{if(a.length<2||a.length>3)throw new IllegalArgumentException("Usage: Converter BLC.zip cloned-profile-dir [repair|exact]");Profile p=load(Paths.get(a[0]));Converter c=new Converter(p,Paths.get(a[1]));c.repairLayout=a.length==3&&a[2].equalsIgnoreCase("repair");c.convert();System.out.println("Converted "+c.changed+" files\n"+String.join("\n",c.report));}
}
