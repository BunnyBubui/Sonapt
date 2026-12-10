package th.ogay.sonapt;

import java.io.*;

/** Small offline MLP for 80 ms onset-centered clips. Scores are uncalibrated. */
public final class ImpactNet {
 public static final int SAMPLES=1280, INPUT=24, HIDDEN=24, MAGIC=0x53494e31;
 public enum Type { NONE, IMPACT, METAL, SWISH, ENERGY, EXPLOSION, SHOT }
 public static final int OUTPUT=Type.values().length;
 public record Prediction(Type type,float confidence){}
 private final float[][] w1,w2;
 private final float[] b1,b2;
 private final float[] scratchX=new float[INPUT],scratchH=new float[HIDDEN],scratchP=new float[OUTPUT];
 private final double[] scratchRms=new double[4];
 private static final Type[] TYPES=Type.values();
 public ImpactNet(float[][] w1,float[] b1,float[][] w2,float[] b2){
  this.w1=w1;this.b1=b1;this.w2=w2;this.b2=b2;
 }
 public static ImpactNet load(InputStream in)throws IOException{
  try(DataInputStream d=new DataInputStream(new BufferedInputStream(in))){
   if(d.readInt()!=MAGIC||d.readInt()!=INPUT||d.readInt()!=HIDDEN||d.readInt()!=OUTPUT)throw new IOException("ImpactNet model format");
   float[][] w1=new float[HIDDEN][INPUT],w2=new float[OUTPUT][HIDDEN];float[] b1=new float[HIDDEN],b2=new float[OUTPUT];
   read(d,w1,b1);read(d,w2,b2);
   if(d.read()!=-1)throw new IOException("Unexpected model data");
   return new ImpactNet(w1,b1,w2,b2);
  }
 }
 private static void read(DataInputStream d,float[][] w,float[] b)throws IOException{
  for(int i=0;i<w.length;i++){for(int j=0;j<w[i].length;j++)w[i][j]=finite(d.readFloat());b[i]=finite(d.readFloat());}
 }
 private static float finite(float f)throws IOException{if(!Float.isFinite(f)||Math.abs(f)>100)throw new IOException("Invalid model parameter");return f;}
 public void save(OutputStream out)throws IOException{
  try(DataOutputStream d=new DataOutputStream(new BufferedOutputStream(out))){
   d.writeInt(MAGIC);d.writeInt(INPUT);d.writeInt(HIDDEN);d.writeInt(OUTPUT);
   write(d,w1,b1);write(d,w2,b2);
  }
 }
 private static void write(DataOutputStream d,float[][] w,float[] b)throws IOException{
  for(int i=0;i<w.length;i++){for(float x:w[i])d.writeFloat(x);d.writeFloat(b[i]);}
 }
 private static float unit(double n){return (float)Math.max(0,Math.min(1,n));}
 /** Relative envelope, low/high energy, crest, periodicity in four 20 ms blocks.
  * Feature extractor is shared verbatim by the trainer and Android. */
 public static float[] features(short[] pcm){
  float[] x=new float[INPUT];extract(pcm,x,new double[4]);return x;
 }
 private static void extract(short[] pcm,float[] x,double[] rms){
  if(pcm.length!=SAMPLES)throw new IllegalArgumentException("Expected 80 ms at 16 kHz");
  double peak=0,total=0,low=0,prev=0;
  int zeros=0;
  for(int b=0;b<4;b++){
   int start=b*320;double en=0,lo=0,hi=0,p=0;
   for(int i=start;i<start+320;i++){
    double v=pcm[i]/32768.0;low+=.095*(v-low);double delta=v-prev;
    if((v>=0)!=(prev>=0))zeros++;prev=v;
    en+=v*v;lo+=low*low;hi+=delta*delta;p=Math.max(p,Math.abs(v));
   }
   rms[b]=Math.sqrt(en/320);total+=en;peak=Math.max(peak,p);
   double periodic=0;
   for(int lag=40;lag<=160;lag+=8){
    double dot=0,a=0,c=0;
    for(int i=start+lag;i<start+320;i+=2){double v=pcm[i],u=pcm[i-lag];dot+=v*u;a+=v*v;c+=u*u;}
    double corr=dot/(Math.sqrt(a*c)+1e-9);periodic=Math.max(periodic,corr);
   }
   x[b*5+1]=unit(lo/(en+1e-9));x[b*5+2]=unit(hi/(en+1e-9)/3);
   x[b*5+3]=unit(p/(rms[b]+1e-8)/6);x[b*5+4]=unit(periodic);
  }
  double max=Math.max(Math.max(rms[0],rms[1]),Math.max(rms[2],rms[3]));
  for(int b=0;b<4;b++)x[b*5]=unit(rms[b]/(max+1e-8));
  x[20]=unit(Math.sqrt(total/SAMPLES)*3);x[21]=unit(peak);x[22]=unit(zeros/(double)SAMPLES);
  x[23]=unit(peak/(Math.sqrt(total/SAMPLES)+1e-8)/8);
 }
 public float[] scores(float[] x){
  float[] p=new float[OUTPUT];infer(x,new float[HIDDEN],p);return p;
 }
 private void infer(float[] x,float[] h,float[] p){
  if(x.length!=INPUT)throw new IllegalArgumentException("ImpactNet features");
  float max=-Float.MAX_VALUE;
  for(int i=0;i<HIDDEN;i++){float v=b1[i];for(int j=0;j<INPUT;j++)v+=w1[i][j]*x[j];h[i]=Math.max(0,v);}
  for(int i=0;i<OUTPUT;i++){float v=b2[i];for(int j=0;j<HIDDEN;j++)v+=w2[i][j]*h[j];p[i]=v;max=Math.max(max,v);}
  float sum=0;for(int i=0;i<OUTPUT;i++){p[i]=(float)Math.exp(p[i]-max);sum+=p[i];}
  for(int i=0;i<OUTPUT;i++)p[i]/=sum;
 }
 public synchronized Prediction predict(short[] pcm){
  extract(pcm,scratchX,scratchRms);infer(scratchX,scratchH,scratchP);int best=0;
  for(int i=1;i<scratchP.length;i++)if(scratchP[i]>scratchP[best])best=i;
  return new Prediction(TYPES[best],scratchP[best]);
 }
}
