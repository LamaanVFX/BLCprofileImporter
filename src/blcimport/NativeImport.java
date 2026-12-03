package blcimport;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.lang.reflect.*;

/** Bridges to the real OneConfig 1.10.4 profile lifecycle and native picker. */
public final class NativeImport {
    private static final String CM="org.polyfrost.oneconfig.api.config.v1.ConfigManager";
    private static Object call(String method,Class<?>[] types,Object... args)throws Exception {
        try{return Class.forName(CM).getMethod(method,types).invoke(null,args);}
        catch(InvocationTargetException e){Throwable cause=e.getCause();if(cause instanceof Exception)throw (Exception)cause;throw e;}
    }
    private static String safe(String s){s=s.replaceAll("[^A-Za-z0-9 _-]","_").trim();if(s.length()>40)s=s.substring(0,40);return s.isEmpty()?"Profile":s;}
    static double currentGuiScale(){
        try{
            Method compatibility=Class.forName("org.polyfrost.oneconfig.api.platform.v1.Platform").getMethod("compatibility");
            Object platform=compatibility.invoke(null);
            Method options=compatibility.getReturnType().getMethod("options");
            Object settings=options.invoke(platform);
            double scale=((Number)options.getReturnType().getMethod("getGuiScale").invoke(settings)).doubleValue();
            if(Double.isFinite(scale)&&scale>0)return scale;
        }catch(ReflectiveOperationException|LinkageError e){System.err.println("[BLC Importer] GUI scale unavailable: "+e);}
        return 2.0;
    }
    public static List<String> importZip(Path zip,boolean activate,boolean requireBLC)throws Exception {
        List<Converter.Profile> profiles=Converter.loadAll(zip);
        if(profiles.isEmpty()){if(requireBLC)throw new IllegalArgumentException("No Badlion profiles found in ZIP");return Collections.emptyList();}
        String source=(String)call("activeProfile",new Class<?>[0]);
        LocalControls.Snapshot controls=LocalControls.capture();
        Path root=(Path)Class.forName(CM).getField("PROFILES_DIR").get(null);
        List<String> names=new ArrayList<>();List<String> report=new ArrayList<>();
        for(Converter.Profile profile:profiles){String base="BLC - "+safe(profile.name),name=base;int suffix=2;
            while(Files.exists(root.resolve(name)))name=base+" - "+suffix++;
            boolean cloned=false;
            try{call("cloneProfile",new Class<?>[]{String.class,String.class},source,name);cloned=true;
                Path dir=(Path)call("profileDir",new Class<?>[]{String.class},name);
                Path original=(Path)call("profileDir",new Class<?>[]{String.class},source);
                if(!Files.isDirectory(dir)||dir.toRealPath().equals(original.toRealPath()))throw new IllegalStateException("Clone directory is invalid");
                Converter converter=new Converter(profile,dir);converter.hostGuiScale=currentGuiScale();LiveHudImport.dimensions(converter);converter.repairLayout=LayoutRepair.enabledAtRuntime();converter.convert();if(converter.changed==0&&converter.liveHuds.isEmpty()&&converter.liveConfigs.isEmpty())throw new IllegalStateException("No compatible configuration files found");
                controls.seed(name); // local recipient controls, never source-profile controls
                LiveHudImport.stage(name,converter.liveHuds,converter.liveConfigs);names.add(name);report.add("Imported: "+name+" from "+source+" ("+converter.changed+" conversion operations)");report.addAll(converter.report);report.add("");
            }catch(Exception e){LiveHudImport.discard(name);for(String created:names)LiveHudImport.discard(created);if(cloned)try{call("deleteProfile",new Class<?>[]{String.class},name);}catch(Exception cleanup){e.addSuppressed(cleanup);}for(String created:names)try{call("deleteProfile",new Class<?>[]{String.class},created);}catch(Exception cleanup){e.addSuppressed(cleanup);}throw e;}
        }
        Path folder=Paths.get("blc-import");Files.createDirectories(folder);Files.write(folder.resolve("last-import.txt"),report,StandardCharsets.UTF_8);
        // Multiple imported profiles are kept separate; select the first one only.
        if(activate&&!names.isEmpty())try{call("openProfile",new Class<?>[]{String.class},names.get(0));}catch(Exception e){Files.write(folder.resolve("last-import.txt"),Arrays.asList("Switch manually in OneConfig: "+e),StandardCharsets.UTF_8,StandardOpenOption.APPEND);}
        System.out.println("[BLC Importer] Created "+names+"; report: blc-import/last-import.txt");return names;
    }
    /** Add a dedicated action beside the existing import action. Reuse its native picker,
     * busy-state, coroutine and refresh logic rather than duplicating the UI. */
    public static List<?> addMenuAction(List<?> old){
        if(old==null||old.isEmpty())return old;
        try{
            Object original=old.get(0);Class<?> menu=Class.forName("org.polyfrost.oneconfig.api.ui.v1.components.MenuAction");
            if(!menu.isInstance(original))return old;
            Class<?> function=Class.forName("kotlin.jvm.functions.Function0");
            Object click=menu.getMethod("getOnClick").invoke(original);
            boolean enabled=(Boolean)menu.getMethod("getEnabled").invoke(original);
            // Six-argument public compatibility constructor in the exact installed OneConfig.
            Object entry=menu.getConstructor(String.class,String.class,String.class,boolean.class,boolean.class,function)
                .newInstance("Import Badlion profile...","down",null,true,enabled,click);
            ArrayList<Object> result=new ArrayList<>(old);result.add(1,entry);return result;
        }catch(ReflectiveOperationException|LinkageError e){System.err.println("[BLC Importer] Native menu extension unavailable: "+e);return old;}
    }
}
