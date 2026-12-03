package blcimport;
import java.util.*;

/** Detect source coordinates independently of target monitor or profile name.
 * Badlion exports can store anchor offsets on a smaller lattice than box sizes.
 * A canvas is supported by its per-box metadata, anchor lattice and sibling geometry. */
final class SourceViewport {
    final double width,height,logicalW,logicalH;
    final int scale,matched,samples;
    private SourceViewport(double w,double h,int s,int hit,int count){width=w;height=h;scale=s;logicalW=Math.ceil(w/s);logicalH=Math.ceil(h/s);matched=hit;samples=count;}
    private static boolean usable(Map<String,Object> b){return HudPositionGuard.hasCoordinates(b)&&Converter.num(b.get("width"),0)>0&&Converter.num(b.get("height"),0)>0;}
    private static boolean informative(double v){return v>0&&v<1&&Math.abs(v-.5)>1e-5;}
    private static double error(double v,double grid){return Math.abs(v*grid-Math.rint(v*grid));}
    private static boolean match(double a,double b){return Math.abs(a-b)<=3;}
    private static final class Canvas {
        final double w,h;int boxes;boolean display;
        Canvas(double w,double h){this.w=w;this.h=h;}
    }
    private static void add(List<Canvas> cs,double w,double h,boolean display){
        if(w<320||h<240||w>16384||h>16384)return;
        for(Canvas x:cs)if(match(x.w,w)&&match(x.h,h)){if(display)x.display=true;else x.boxes++;return;}
        Canvas x=new Canvas(w,h);x.display=display;x.boxes=display?0:1;cs.add(x);
    }
    // A source box's fractions are saved on the GUI lattice, not the framebuffer.
    // Width/height are physical pixels. Display metadata can be zero or describe
    // a later monitor, and stale screenWidth fields may describe an earlier one.
    // Ignore dimensionless placeholders and prefer actual visible, mapped boxes.
    private static List<Map<String,Object>> evidenceBoxes(Converter c,boolean active){
        List<Map<String,Object>> out=new ArrayList<>();
        Set<String> mapped=new HashSet<>();
        for(String[] pair:LayoutRepair.MAPPED){
            mapped.add(pair[0]);Map<String,Object> b=c.boxes.get(pair[0]);
            if(b!=null&&usable(b)&&(!active||c.enabled(c.m(pair[1]))))out.add(b);
        }
        if(c.enabled(c.m("keyStroke"))&&!c.boxes.containsKey("keystrokes")){
            Set<String> enabled=new HashSet<>();
            for(Object o:Converter.arr(c.m("keyStroke").get("childMods"))){
                Map<String,Object> child=Converter.obj(o);
                if(Converter.bool(child.get("enabled"),true))enabled.add("keystrokekey-"+Converter.str(child.get("keyName"),"").toLowerCase(Locale.ROOT)+"-"+(int)Converter.num(child.get("id"),-1));
            }
            for(String id:enabled){Map<String,Object>b=c.boxes.get(id);if(b!=null&&usable(b))out.add(b);}
        }
        if(out.isEmpty())for(Map<String,Object>b:c.boxes.values())if(usable(b))out.add(b);
        return out.size()>128?new ArrayList<>(out.subList(0,128)):out;
    }
    private static final class Fit {
        int n,hits;double error;
        void add(double v,double grid){if(!informative(v))return;n++;double e=SourceViewport.error(v,grid);error+=e;if(e<.025)hits++;}
        double ratio(){return n==0?0:hits/(double)n;}
    }
    private static Fit fit(List<Map<String,Object>> boxes,double gw,double gh){
        Fit f=new Fit();for(Map<String,Object>b:boxes){f.add(Converter.num(b.get("xPosition"),.5),gw);f.add(Converter.num(b.get("yPosition"),.5),gh);}return f;
    }
    private static boolean actualFormat(Converter c){return c.d.containsKey("defaultModMode")&&c.d.get("guiMod") instanceof Map;}
    private static double[] rawRect(Map<String,Object>b,Canvas c,int s){
        double x=Converter.num(b.get("xPosition"),.5),y=Converter.num(b.get("yPosition"),.5),bw=Converter.num(b.get("width"),0),bh=Converter.num(b.get("height"),0);
        String q=Converter.str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);
        double ax=Converter.axis(q,true,x)*.5,ay=Converter.axis(q,false,y)*.5;
        return new double[]{ax*c.w+(x-ax)*Math.ceil(c.w/s)-ax*bw,ay*c.h+(y-ay)*Math.ceil(c.h/s)-ay*bh,bw,bh};
    }
    private static double overlap(double[] a,double[] b){
        double area=Math.min(a[2]*a[3],b[2]*b[3]);if(area<=0)return 0;
        double hit=Math.max(0,Math.min(a[0]+a[2],b[0]+b[2])-Math.max(a[0],b[0]))*Math.max(0,Math.min(a[1]+a[3],b[1]+b[3])-Math.max(a[1],b[1]));
        return Math.max(0,hit/area-.12);
    }
    private static final class Evidence {
        final Canvas canvas;final int scale,key;final Fit active,all;
        final double collisions,clipped;final int sector;
        Evidence(Canvas c,int s,List<Map<String,Object>> visible,List<Map<String,Object>> boxes,Converter conv){
            canvas=c;scale=s;active=fit(visible,Math.ceil(c.w/s),Math.ceil(c.h/s));all=fit(boxes,Math.ceil(c.w/s),Math.ceil(c.h/s));key=keySpacingEvidence(conv,c.w,s);
            List<double[]> rects=new ArrayList<>();double bad=0,coll=0;int outside=0;
            for(Map<String,Object>b:visible){
                double[] r=rawRect(b,c,s);double area=r[2]*r[3];
                if(area>0)bad+=1-Math.max(0,Math.min(c.w,r[0]+r[2])-Math.max(0,r[0]))*Math.max(0,Math.min(c.h,r[1]+r[3])-Math.max(0,r[1]))/area;
                for(double[] p:rects)coll+=overlap(r,p);rects.add(r);
                String q=Converter.str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);
                if(!q.isEmpty())for(boolean x:new boolean[]{true,false}){
                    double v=Converter.num(b.get(x?"xPosition":"yPosition"),.5),a=Converter.axis(q,x,v)*.5;
                    if(Math.abs((v-a)*Math.ceil((x?c.w:c.h)/s)/(x?c.w:c.h))>.36)outside++;
                }
            }
            collisions=coll;clipped=bad;sector=outside;
        }
        double score(boolean format,int total){
            // Exact lattice votes dominate; do not reward a larger alias merely
            // for also containing the same integer samples. Source-format prior
            // is only used with supported lattice samples.
            double ratio=active.ratio(),metadata=Math.min(1,canvas.boxes/(double)Math.max(1,total));
            double local=scale==3&&active.n>=3&&ratio>=.78?(format?2.5:1.0):0;
            return ratio*12+all.ratio()*2+local+metadata*.65+(canvas.display?.15:0)
                +(key>0?5:key<0?-7:0)-Math.min(1.4,clipped*.7)-Math.min(2.0,collisions*.7)-Math.min(2,sector*.5)
                -(scale==1?0:Math.abs(scale-3)*.35);
        }
    }
    private static double canonicalAspect(double w,double h){
        double a=w/h;for(double standard:new double[]{16d/9,16d/10,4d/3,21d/9,32d/9})if(Math.abs(a-standard)<.003)return standard;return a;
    }
    static SourceViewport detect(Converter c){
        List<Canvas> canvases=new ArrayList<>();
        double dw=Converter.num(c.d.get("lastDisplayWidth"),0),dh=Converter.num(c.d.get("lastDisplayHeight"),0);
        add(canvases,dw,dh,true);
        int total=0;for(Map<String,Object>b:c.boxes.values()){
            double w=Converter.num(b.get("screenWidth"),0),h=Converter.num(b.get("screenHeight"),0);
            if(w>=320&&h>=240&&w<=16384&&h<=16384){add(canvases,w,h,false);total++;}
        }
        List<Map<String,Object>> visible=evidenceBoxes(c,true),all=evidenceBoxes(c,false);
        boolean format=actualFormat(c);
        // Recover a missing or stale framebuffer from the two-dimensional integer
        // lattice. Search plausible GUI heights for each observed aspect ratio;
        // only add candidates with independent X and Y support. This also handles
        // dimensions never present in any metadata field (e.g. exported offline).
        Set<Double> aspects=new LinkedHashSet<>();for(Canvas cv:canvases)aspects.add(canonicalAspect(cv.w,cv.h));if(aspects.isEmpty())aspects.add(16d/9);
        if(format||canvases.isEmpty()){
            for(double aspect:aspects){
                int added=0;
                for(int gh=240;gh<=1440&&added<32;gh++){
                    int physicalH=gh*3,physicalW=(int)Math.round(physicalH*aspect);
                    double gw=Math.ceil(physicalW/3d);
                    Fit f=fit(visible,gw,gh);if(f.n<5||f.ratio()<.88)continue;
                    Fit fx=new Fit(),fy=new Fit();
                    for(Map<String,Object>b:visible){fx.add(Converter.num(b.get("xPosition"),.5),gw);fy.add(Converter.num(b.get("yPosition"),.5),gh);}
                    if(fx.n<2||fy.n<2||fx.ratio()<.8||fy.ratio()<.8)continue;
                    boolean exists=false;for(Canvas cv:canvases)if(match(cv.w,physicalW)&&match(cv.h,physicalH)){exists=true;break;}
                    if(!exists){
                        // A GUI lattice equal to an already known physical canvas
                        // is an ambiguous alias, not evidence of a three-times larger monitor.
                        boolean alias=false;for(Canvas cv:canvases)if((cv.boxes>0||cv.display)&&match(cv.w,gw)&&match(cv.h,gh)){alias=true;break;}
                        if(!alias){canvases.add(new Canvas(physicalW,physicalH));added++;}
                    }
                }
            }
        }
        if(canvases.isEmpty())return null;
        Evidence best=null,runner=null;double bestScore=-1e9,runnerScore=-1e9;
        for(Canvas canvas:canvases){
            Evidence direct=new Evidence(canvas,1,visible,all,c);
            for(int s=1;s<=6;s++){
                Evidence ev=s==1?direct:new Evidence(canvas,s,visible,all,c);
                if(s>1){
                    if(ev.key<0||ev.active.n<3)continue;
                    boolean local=ev.active.ratio()>=.78&&(ev.key>0||s==3&&ev.active.ratio()>=direct.active.ratio()-.08||ev.sector<direct.sector||ev.active.ratio()>direct.active.ratio()+.08);
                    if(!local)continue;
                }
                // An inferred canvas has no reliable evidence for an unrelated
                // physical encoding; use it only for the lattice that discovered it.
                if(canvas.boxes==0&&!canvas.display&&s!=3)continue;
                double score=ev.score(format,total);
                // Prefer the smallest supported lattice when two canvases fit the
                // same samples. Do not choose a multiple simply because it is bigger.
                score-=Math.log(Math.max(1,Math.ceil(canvas.h/s)/360d))*.45;
                if(score>bestScore){runner=best;runnerScore=bestScore;best=ev;bestScore=score;}
                else if(score>runnerScore){runner=ev;runnerScore=score;}
            }
        }
        if(best==null)return null;
        // Explicit override is useful when a sparse export is truly ambiguous.
        int forced=0;try{forced=Integer.parseInt(System.getProperty("blcimport.sourceGrid","0"));}catch(RuntimeException ignored){}
        if(forced>=1&&forced<=6)best=new Evidence(best.canvas,forced,visible,all,c);
        c.report.add(String.format(Locale.ROOT,"Source lattice choice: %.0fx%.0f / %d; %d/%d active samples, %d/%d mapped samples; lastDisplay %.0fx%.0f; score %.3f%s",best.canvas.w,best.canvas.h,best.scale,best.active.hits,best.active.n,best.all.hits,best.all.n,dw,dh,bestScore,runner==null?"":String.format(Locale.ROOT,"; next %.0fx%.0f / %d %.3f",runner.canvas.w,runner.canvas.h,runner.scale,runnerScore)));
        if(runner!=null&&bestScore-runnerScore<.35)c.report.add("SOURCE GRID AMBIGUOUS: saved coordinates fit multiple source lattices; result inferred, not guaranteed.");
        return new SourceViewport(best.canvas.w,best.canvas.h,best.scale,best.active.hits,best.active.n);
    }
    // Standalone sibling geometry is an independent unit test: the stored delta
    // between adjacent keys should be close to their width in the same units.
    private static int keySpacingEvidence(Converter c,double w,int scale){
        List<Map<String,Object>> row=new ArrayList<>();
        if(c.m("keyStroke").containsKey("enabled")&&!c.enabled(c.m("keyStroke")))return 0;
        for(Map.Entry<String,Map<String,Object>> e:c.boxes.entrySet())if(e.getKey().matches("keystrokekey-[asd]-[0-9]+"))row.add(e.getValue());
        row.sort(Comparator.comparingDouble(b->Converter.num(b.get("xPosition"),0)));
        int local=0,physical=0;
        for(int i=1;i<row.size();i++){
            Map<String,Object> a=row.get(i-1),b=row.get(i);
            if(!Objects.equals(a.get("quadrant"),b.get("quadrant"))||Math.abs(Converter.num(a.get("yPosition"),0)-Converter.num(b.get("yPosition"),0))>.001)continue;
            double width=(Converter.num(a.get("width"),0)+Converter.num(b.get("width"),0))/2;
            if(width<=1)continue;
            double delta=Converter.num(b.get("xPosition"),0)-Converter.num(a.get("xPosition"),0),l=delta*Math.ceil(w/scale)/width,p=delta*w/width;
            if(scale==1){if(p>=.85&&p<=1.5)physical++;continue;}
            if(l>=.85&&l<=1.5&&p>=1.7)local++;
            if(p>=.85&&p<=1.5&&l<.8)physical++;
        }
        return scale==1?(physical>0?1:0):Integer.compare(local,physical);
    }
    Map<String,Object> normalize(Map<String,Object> original){
        Map<String,Object> b=new LinkedHashMap<>(original);
        if(!(Converter.value(b.get("xPosition")) instanceof Number)||!(Converter.value(b.get("yPosition")) instanceof Number)){b.remove("xPosition");b.remove("yPosition");return b;}
        double x=Converter.num(b.get("xPosition"),.5),y=Converter.num(b.get("yPosition"),.5);
        String q=Converter.str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);
        double ax=Converter.axis(q,true,x)*.5,ay=Converter.axis(q,false,y)*.5;
        // The same lattice is used for both axes. Individual stale metadata
        // cannot redefine the source framebuffer. Switch only if an entire
        // box demonstrably uses physical coordinates, not on a single rounding hit.
        int s=scale;
        if(scale>1&&informative(x)&&informative(y)&&error(x,width)<.025&&error(y,height)<.025
            &&error(x,logicalW)+error(y,logicalH)>.30)s=1;
        b.put("__rawX",x);b.put("__rawY",y);
        b.put("xPosition",ax+(x-ax)*Math.ceil(width/s)/width);b.put("yPosition",ay+(y-ay)*Math.ceil(height/s)/height);
        b.put("__sourceGridX",s);b.put("__sourceGridY",s);
        b.put("screenWidth",width);b.put("screenHeight",height);
        if(s>1)b.put("__sourceLogicalGrid",true);else b.remove("__sourceLogicalGrid");
        b.put("__sourceGridScale",s);
        return b;
    }
    void apply(Converter c){
        for(Map.Entry<String,Map<String,Object>> e:c.boxes.entrySet())e.setValue(normalize(e.getValue()));
        c.report.add("Source viewport: "+(int)width+"x"+(int)height+" framebuffer, "+(int)logicalW+"x"+(int)logicalH+" anchor grid (GUI "+scale+", "+matched+"/"+samples+" coordinate samples); active dimensioned HUD lattice recovered before scaling.");
        // BLC can store keystrokes as individual boxes instead of a grouped box.
        // Rebuild the group's bounds from enabled children in the normalized canvas.
        if(!HudPositionGuard.usable(c.boxes.getOrDefault("keystrokes",Converter.EMPTY))){
            Set<String> active=new LinkedHashSet<>();
            for(Object raw:Converter.arr(c.m("keyStroke").get("childMods"))){Map<String,Object> child=Converter.obj(raw);if(Converter.bool(child.get("enabled"),true))active.add("keystrokekey-"+Converter.str(child.get("keyName"),"").toLowerCase(Locale.ROOT)+"-"+(int)Converter.num(child.get("id"),-1));}
            Map<String,double[]> rects=new LinkedHashMap<>();double left=Double.POSITIVE_INFINITY,top=left,right=Double.NEGATIVE_INFINITY,bottom=right;String q="";
            for(String key:active){Map<String,Object> b=c.boxes.get(key);if(b==null||!HudPositionGuard.usable(b))continue;double[] r=Converter.sourceRect(b,width,height);if(r[2]<=0||r[3]<=0)continue;rects.put(key,r);left=Math.min(left,r[0]);top=Math.min(top,r[1]);right=Math.max(right,r[0]+r[2]);bottom=Math.max(bottom,r[1]+r[3]);if(q.isEmpty())q=Converter.str(b.get("quadrant"),"");}
            if(!rects.isEmpty()&&rects.size()==active.size()&&right>left&&bottom>top){
                double gw=right-left,gh=bottom-top;List<Object> children=new ArrayList<>();
                for(Map.Entry<String,double[]> e:rects.entrySet()){double[] r=e.getValue();children.add(Converter.map("identifier",e.getKey(),"xPos",(r[0]-left)/gw,"yPos",(r[1]-top)/gh,"widthPercent",r[2]/gw,"heightPercent",r[3]/gh));}
                if(q.isEmpty())q="TOP_LEFT";int ax=Converter.axis(q,true,left/width),ay=Converter.axis(q,false,top/height);
                c.boxes.put("keystrokes",Converter.map("identifier","keystrokes","quadrant",q,"xPosition",(left+ax*.5*gw)/width,"yPosition",(top+ay*.5*gh)/height,"screenWidth",width,"screenHeight",height,"width",gw,"height",gh,"boxes",children,"__sourceLogicalGrid",scale>1));
                c.report.add(String.format(Locale.ROOT,"Reconstructed keystrokes from %d individually positioned enabled keys: %.2fx%.2f px at (%.2f, %.2f).",rects.size(),gw,gh,left,top));
            }
        }
    }
}
