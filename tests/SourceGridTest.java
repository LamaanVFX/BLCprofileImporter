package blcimport;
import java.nio.file.*;
import java.util.*;
public final class SourceGridTest {
 static void check(boolean a,String msg){if(!a)throw new AssertionError(msg);}
 static void close(double a,double b,String msg){check(Math.abs(a-b)<.06,msg+" "+a+" != "+b);}
 static final String[] X={"LEFT","CENTER","RIGHT"},Y={"TOP","MIDDLE","BOTTOM"};
 static Map<String,Object> box(String name,int w,int h,int grid,int ax,int ay,double offX,double offY,double bw,double bh,int metaW,int metaH){
  return Converter.map("identifier",name,"type","box","quadrant",Y[ay]+"_"+X[ax],
   "xPosition",ax*.5+offX/Math.ceil(w/(double)grid),"yPosition",ay*.5+offY/Math.ceil(h/(double)grid),
   "width",bw,"height",bh,"screenWidth",metaW,"screenHeight",metaH);
 }
 static int run(int w,int h,int grid,boolean stale,boolean keys,boolean last)throws Exception{
  List<Object> boxes=new ArrayList<>();Map<String,double[]> expected=new LinkedHashMap<>();
  for(int ay=0;ay<3;ay++)for(int ax=0;ax<3;ax++){
   // Deliberately different offsets and sizes; all nine anchors exercised.
   double ox=ax==0?29+ay*13:ax==2?-37-ay*11:17+ay*13;
   double oy=ay==0?23+ax*11:ay==2?-31-ax*13:-17-ax*9;
   double bw=56+ax*17, bh=18+ay*9;
   String name="widget-"+ax+"-"+ay;
   boxes.add(box(name,w,h,grid,ax,ay,ox,oy,bw,bh,stale?1920:w,stale?1080:h));
   expected.put(name,new double[]{ax*.5*w+ox-ax*.5*bw,ay*.5*h+oy-ay*.5*bh,bw,bh});
  }
  if(keys)for(int i=0;i<3;i++)boxes.add(box("keystrokekey-"+"asd".charAt(i)+"-"+i,w,h,grid,2,0,-135+45*i,40,43,42,stale?1920:w,stale?1080:h));
  Map<String,Object> d=Converter.map("boxes",boxes,"lastDisplayWidth",last?w:0,"lastDisplayHeight",last?h:0);
  Path dir=Files.createTempDirectory("grid-regression");int count=0;
  try{
   Converter c=new Converter(new Converter.Profile(d,"unseen "+w+" "+grid),dir);
   for(Map.Entry<String,double[]> e:expected.entrySet()){
    Map<String,Object> b=c.boxes.get(e.getKey());double[] want=e.getValue();
    for(int[] res:new int[][]{{1920,1080},{2560,1440},{3440,1440}})for(int gui:new int[]{1,2,3,4}){
     double tw=Math.ceil(res[0]/(double)gui),th=Math.ceil(res[1]/(double)gui),sx=tw/w,sy=th/h;
     double[] r=Converter.sourceRect(b,tw,th);
     for(int i=0;i<4;i++)close(r[i],want[i]*(i%2==0?sx:sy),w+" grid "+grid+" "+e.getKey()+" component "+i);
     double[] p=CounterLayout.place(b,tw,th,r[2],r[3]);close(p[0],r[0],"native X");close(p[1],r[1],"native Y");count++;
    }
   }
  }finally{UniversalLayoutTest.del(dir);}
  return count;
 }
 public static void main(String[] args)throws Exception{
  int n=0;
  for(int[] res:new int[][]{{1920,1080},{2560,1440}}){
   n+=run(res[0],res[1],3,false,true,true);
   n+=run(res[0],res[1],3,false,false,true);
   n+=run(res[0],res[1],3,false,true,false);
   n+=run(res[0],res[1],1,false,true,true);
   n+=run(res[0],res[1],1,false,false,true);
  }
  n+=run(2560,1440,3,true,true,true);
  n+=run(2560,1440,3,true,false,true);
  System.out.println("Source grid: "+n+" independent rectangle/viewport cases, 1080p/1440p, physical/local, stale metadata, missing display, with and without key siblings passed.");
 }
}
