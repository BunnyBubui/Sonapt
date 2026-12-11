import com.app.sonapt.ImpactNet;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.sound.sampled.*;

/** Deterministic synthetic bootstrap. Optional train/validation WAV directories
 * must be source-disjoint; real-data evaluation is reported separately. */
public final class ImpactNetTrainer {
 static final int I=ImpactNet.INPUT,H=ImpactNet.HIDDEN,O=ImpactNet.OUTPUT,N=ImpactNet.SAMPLES;
 record Example(float[] x,int y){}
 static double between(Random r,double a,double b){return a+(b-a)*r.nextDouble();}
 static short[] synth(Random r,int k){
  short[] pcm=new short[N];double onset=between(r,460,660),gain=between(r,.28,.95),f=between(r,75,230),phase=between(r,0,6.28);
  double decay=between(r,.005,.027),background=between(r,.001,.026),low=0,prior=0;
  int variant=r.nextInt(5);double tone=between(r,400,2100),freq2=between(r,1800,4000),mix=between(r,0,.20);
  for(int i=0;i<N;i++){
   double t=(i-onset)/16000.,s=0,noise=r.nextGaussian()*.34;low+=.10*(noise-low);
   double voiced=Math.sin(2*Math.PI*f*i/16000+phase)+.45*Math.sin(2*Math.PI*f*2*i/16000+phase)+.20*Math.sin(2*Math.PI*f*3*i/16000);
   if(k==0){
    if(variant==0)s=.42*voiced*(.25+.75*Math.exp(-Math.pow((t-.006)/.022,2)));
    else if(variant==1)s=noise*.65*(.25+.75*Math.exp(-Math.pow((t-.005)/.020,2)));
    else if(variant==2)s=.35*Math.sin(2*Math.PI*tone*i/16000)+.23*Math.sin(2*Math.PI*freq2*i/16000);
    else if(variant==3)s=.30*voiced+.15*noise;
    else s=.32*voiced*(.5+.5*Math.sin(2*Math.PI*8*i/16000))+.08*noise;
   }else if(t>=0){
    double env=Math.exp(-t/decay);
    switch(k){
     case 1:s=env*(.68*Math.sin(2*Math.PI*f*1.6*t)+.42*noise+.22*Math.sin(2*Math.PI*tone*t));break;
     case 2:s=Math.exp(-t/(decay*1.2))*(.52*Math.sin(2*Math.PI*tone*t)+.34*Math.sin(2*Math.PI*freq2*t)+.16*noise);break;
     case 3:s=Math.min(1,t/.009)*Math.exp(-t/(decay+.009))*(noise-prior)*1.8;break;
     case 4:s=Math.min(1,t/.012)*Math.exp(-t/.055)*(.46*Math.sin(2*Math.PI*(f*t+6500*t*t))+.27*Math.sin(2*Math.PI*(tone*.4*t+9000*t*t))+.25*noise);break;
     case 5:s=Math.exp(-t/(decay+.024))*(1.25*low+.54*Math.sin(2*Math.PI*f*.65*t)+.32*noise);break;
     case 6:s=Math.exp(-t/(decay*.25+.001))*(noise*2.8+.3*Math.sin(2*Math.PI*tone*t));break;
    }
   }
   prior=noise;
   double value=gain*s+background*r.nextGaussian()+mix*.13*voiced;
   pcm[i]=(short)Math.round(Math.max(-.999,Math.min(.999,value))*32767);
  }
  return pcm;
 }
 static List<Example> generated(long seed,int count){
  Random r=new Random(seed);List<Example> data=new ArrayList<>();
  for(int k=0;k<O;k++)for(int n=0;n<count;n++)data.add(new Example(ImpactNet.features(synth(r,k)),k));
  return data;
 }
 static List<Example> wavs(Path root)throws Exception{
  List<Example> data=new ArrayList<>();
  for(ImpactNet.Type type:ImpactNet.Type.values()){
   Path dir=root.resolve(type.name());if(!Files.isDirectory(dir))continue;
   try(var stream=Files.list(dir)){
    for(Path file:stream.filter(p->p.toString().toLowerCase(Locale.ROOT).endsWith(".wav")).sorted().toList()){
     try(AudioInputStream in=AudioSystem.getAudioInputStream(file.toFile())){
      AudioFormat a=in.getFormat();
      if(a.getSampleRate()!=16000||a.getSampleSizeInBits()!=16||a.getChannels()!=1||a.isBigEndian()||!a.getEncoding().equals(AudioFormat.Encoding.PCM_SIGNED))throw new IOException("Use 16kHz mono signed PCM WAV: "+file);
      byte[] raw=in.readNBytes(N*2+1);if(raw.length!=N*2)throw new IOException("Exactly 1280 samples, onset at sample 480–640: "+file);
      short[] clip=new short[N];for(int i=0;i<N;i++)clip[i]=(short)((raw[2*i]&255)|(raw[2*i+1]<<8));
      data.add(new Example(ImpactNet.features(clip),type.ordinal()));
     }
    }
   }
  }
  return data;
 }
 static double evaluate(ImpactNet m,List<Example> set,String title){
  int[] correct=new int[O],total=new int[O];int all=0;
  for(Example e:set){float[] s=m.scores(e.x);int k=0;for(int i=1;i<O;i++)if(s[i]>s[k])k=i;total[e.y]++;if(k==e.y){correct[k]++;all++;}}
  System.out.printf(Locale.ROOT,"%s: %d/%d (%.2f%%)%n",title,all,set.size(),100.*all/Math.max(1,set.size()));
  for(int k=0;k<O;k++)System.out.printf(Locale.ROOT,"  %s %d/%d%n",ImpactNet.Type.values()[k],correct[k],total[k]);
  return (double)all/Math.max(1,set.size());
 }
 public static void main(String[] args)throws Exception{
  if(args.length!=1&&args.length!=3)throw new IllegalArgumentException("output.bin [train-dir validation-dir]");
  List<Example> train=generated(8081,450),validation=generated(19081,130);
  List<Example> realValidation=List.of();
  if(args.length==3){
   List<Example> realTrain=wavs(Path.of(args[1]));realValidation=wavs(Path.of(args[2]));
   if(realTrain.isEmpty()||realValidation.isEmpty())throw new IOException("Both real splits must contain labeled WAV files");
   for(int i=0;i<3;i++)train.addAll(realTrain);
  }
  Random r=new Random(806);float[][] w1=new float[H][I],w2=new float[O][H];float[] b1=new float[H],b2=new float[O];
  for(float[] row:w1)for(int j=0;j<I;j++)row[j]=(float)(r.nextGaussian()*.20);
  for(float[] row:w2)for(int j=0;j<H;j++)row[j]=(float)(r.nextGaussian()*.16);
  ImpactNet model=new ImpactNet(w1,b1,w2,b2);
  float[] h=new float[H],p=new float[O],grad=new float[H];
  for(int epoch=0;epoch<75;epoch++){
   Collections.shuffle(train,r);float lr=.017f/(1+epoch*.025f);
   for(Example e:train){
    for(int i=0;i<H;i++){float v=b1[i];for(int j=0;j<I;j++)v+=w1[i][j]*e.x[j];h[i]=Math.max(0,v);}
    float max=-Float.MAX_VALUE;
    for(int k=0;k<O;k++){float v=b2[k];for(int i=0;i<H;i++)v+=w2[k][i]*h[i];p[k]=v;max=Math.max(max,v);}
    float sum=0;for(int k=0;k<O;k++){p[k]=(float)Math.exp(p[k]-max);sum+=p[k];}
    Arrays.fill(grad,0);
    for(int k=0;k<O;k++){float d=p[k]/sum-(k==e.y?1:0);for(int i=0;i<H;i++){grad[i]+=d*w2[k][i];w2[k][i]-=lr*d*h[i];}b2[k]-=lr*d;}
    for(int i=0;i<H;i++){float d=h[i]>0?grad[i]:0;for(int j=0;j<I;j++)w1[i][j]-=lr*d*e.x[j];b1[i]-=lr*d;}
   }
  }
  double acc=evaluate(model,validation,"Synthetic holdout (NOT real film accuracy)");
  if(!realValidation.isEmpty())evaluate(model,realValidation,"User-supplied real validation");
  if(!Double.isFinite(acc)||acc<.55)throw new AssertionError("Synthetic model quality gate");
  Path target=Path.of(args[0]);Files.createDirectories(target.toAbsolutePath().getParent());
  model.save(Files.newOutputStream(target));System.out.println("ImpactNet asset: "+Files.size(target)+" bytes");
 }
}
