package blcimport;
import java.util.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;
public final class ControlsAndResolutionTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void close(double a,double b,String msg){check(Math.abs(a-b)<.01,msg+": "+a+" vs "+b);}
 static Map<String,Object> bind(String key){return Converter.map("class","org.polyfrost.oneconfig.api.ui.v1.keybind.BindNotInScreen","keyCodes",Arrays.asList(key));}
 static void noControls(Map<String,Object> m){for(Map.Entry<String,Object> e:m.entrySet()){check(!LocalControls.protectedKey(e.getKey(),e.getValue()),"Control in replay: "+e.getKey());if(e.getValue() instanceof Map&&!Converter.obj(e.getValue()).containsKey("class"))noControls(Converter.obj(e.getValue()));}}
 public static class NativeHud {
  float x=3,y=7,scale=1.2f; String section="TopRight",growth="TopRight";
  public float getRelativeX(){return x;}public float getRelativeY(){return y;}public float getCustomScale(){return scale;}public String getSection(){return section;}public String getGrowthAnchor(){return growth;}
 }
 static void controlTest(Path root,Converter.Profile p,String key)throws Exception{
  Files.createDirectories(root.resolve("huds"));Path fps=root.resolve("huds/local-fps.json");
  Converter.write(fps,Converter.map("hudClass",Converter.EH+"FpsHud","showKey",44,"toggleKey",42,"visibilityKeybind",bind(key),"toggleKeybind",bind(key)));
  Path hotbarFile=root.resolve("huds/vanillahud-hotbar.json");Converter.write(hotbarFile,Converter.map("hudClass",Converter.VH+"HotbarHud","showKey",17,"toggleKeybind",bind(key)));
  Map<String,Object> local=Converter.map("controls",Converter.map("key.attack","key.mouse.left","key.forward",key,"key.togglePerspective",key));
  Path controls=root.resolve("minecraft-keybinds.json");Converter.write(controls,local);byte[] original=Files.readAllBytes(controls);
  Path options=root.resolve("options.txt");Files.write(options,("mouseSensitivity:0.41\nkey_key.forward:"+key+"\n").getBytes(StandardCharsets.UTF_8));byte[] optionsBytes=Files.readAllBytes(options);
  Path zoom=root.resolve("zoomify.json");Converter.write(zoom,Converter.map("modEnabled",false,"zoomKeyBehaviour","hold","relativeSensitivity",41,"scrollZoom",false,"zoomKeybind",bind(key),"initialZoom",2));
  Path free=root.resolve("freelook.json");Converter.write(free,Converter.map("enabled",false,"togglePerspective",bind(key),"perspectiveKeybind",bind(key),"smoothCamera",false));
  Path name=root.resolve("nametag.json");Converter.write(name,Converter.map("isEnabled",true,"overrideTextColor",true,"showKey",72,"customKeybind",bind(key),"unrelated",1234));
  Map<String,Object> source=new LinkedHashMap<>(p.data);source.put("controls",Converter.map("key.forward","sender"));source.put("keybinds",Converter.map("togglePerspective","sender"));source.put("zoom",Converter.map("enabled",true,"defaultZoomFactor",4,"zoomKeybindToggle",true,"scrollToZoomIn",true,"adaptiveSensitivityRatio",.95));source.put("nameTags",Converter.map("enabled",true));source.put("showFPS",Converter.map("enabled",true));
  Converter c=new Converter(new Converter.Profile(source,"test"),root);c.repairLayout=true;c.convert();
  Map<String,Object> hud=Converter.read(fps),z=Converter.read(zoom),f=Converter.read(free);check(Converter.num(hud.get("showKey"),0)==44&&Converter.num(hud.get("toggleKey"),0)==42,"HUD key codes retained");check(bind(key).equals(hud.get("visibilityKeybind"))&&bind(key).equals(hud.get("toggleKeybind")),"HUD binds retained");check(Arrays.equals(original,Files.readAllBytes(controls)),"Minecraft control file changed");check(Arrays.equals(optionsBytes,Files.readAllBytes(options)),"Minecraft options changed");check(z.get("zoomKeyBehaviour").equals("hold")&&Converter.num(z.get("relativeSensitivity"),0)==41&&Boolean.FALSE.equals(z.get("scrollZoom"))&&bind(key).equals(z.get("zoomKeybind")),"Zoom controls changed");check(bind(key).equals(f.get("togglePerspective"))&&bind(key).equals(f.get("perspectiveKeybind")),"Perspective controls changed");check(Converter.num(z.get("initialZoom"),0)==4,"Zoom visual setting not transferred");check(Converter.num(Converter.read(hotbarFile).get("showKey"),0)==17&&bind(key).equals(Converter.read(hotbarFile).get("toggleKeybind")),"hotbar keys retained including disabled GUIMod");noControls(c.liveHuds);noControls(LocalControls.withoutControls(c.liveConfigs));check(!Converter.sub(c.liveConfigs,"nametag.json").containsKey("unrelated"),"Unrelated nametag replay");
 }
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("blc-controls-resize");try{
   for(String a:args){Converter.Profile p=Converter.load(Paths.get(a));for(String key:new String[]{"key.keyboard.f","key.keyboard.v"}){Path dir=Files.createTempDirectory(root,"recipient");controlTest(dir,p,key);}}
   // Use actual 1080p/1440p logical dimensions at each common GUI scale.
   int cases=0;for(int guiA:new int[]{2,3,4})for(int guiB:new int[]{2,3,4}){
    double h1080=1080.0/guiA,h1440=1440.0/guiB,scale=1.25;
    double adjusted=ResponsiveLayout.scaleAtViewport(scale,h1080,h1440);
    close(adjusted*guiB,scale*guiA*4/3,"normalized physical size");close(ResponsiveLayout.scaleAtViewport(adjusted,h1440,h1080),scale,"round-trip scale");cases++;
   }
   Map<String,Object> box=UniversalLayoutTest.box("TOP_RIGHT",1750,10,160,90);Map<String,Object> hud=Converter.map("__blcBox",box,"customScale",1.2,"hudClass","example.Hud","showKey",2,"textColor",123);
   NativeHud nativeHud=new NativeHud(),hotbar=new NativeHud(),heart=new NativeHud();Map<String,Object> expected=Converter.map("counter",hud,"hotbar",Converter.map("__hotbar",true,"customScale",1),"heart",Converter.map("__hotbar",true,"customScale",1));Map<String,Object> matched=Converter.map("counter",nativeHud,"hotbar",hotbar,"heart",heart);Map<String,Object> state=ResponsiveLayout.snapshot(expected,matched,960,540,2);check(ResponsiveLayout.sameViewport(state,960,540,2)&&!ResponsiveLayout.sameViewport(state,1280,720,2),"viewport detection");Map<String,Object> f=Converter.map("counter",ResponsiveLayout.fingerprint(nativeHud),"hotbar",ResponsiveLayout.fingerprint(hotbar),"heart",ResponsiveLayout.fingerprint(heart));Map<String,Object> selected=ResponsiveLayout.select(state,f);check(selected.size()==3,"all unchanged HUDs selected");check(!Converter.sub(selected,"counter").containsKey("textColor")&&!Converter.sub(selected,"counter").containsKey("showKey"),"non-geometry replay leaked");nativeHud.x=15;heart.scale=2;f.put("counter",ResponsiveLayout.fingerprint(nativeHud));f.put("heart",ResponsiveLayout.fingerprint(heart));check(ResponsiveLayout.select(state,f).isEmpty(),"edited counter or partial hotbar group would be overwritten");
   for(double[] vp:new double[][]{{960,540},{1280,720},{2560d/3,480}}){double factor=vp[1]/540;double[] pos=CounterLayout.place(box,vp[0],vp[1],80*factor,45*factor);close(pos[0]+80*factor,vp[0]*1910/1920,"right edge");close(pos[1],vp[1]*10/1080,"top edge");}
   System.out.println("Controls and resolution: "+(args.length*2)+" recipient/profile permutations, "+cases+" GUI scale transitions, native geometry-only reflow and manual edit protection passed.");
  }finally{try(java.util.stream.Stream<Path>s=Files.walk(root)){for(Path p:(Iterable<Path>)s.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);}}
 }
}
