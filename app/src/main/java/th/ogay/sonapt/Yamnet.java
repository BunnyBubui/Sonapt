package th.ogay.sonapt;
import android.content.Context;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.DataType;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

final class Yamnet implements AutoCloseable {
 static final int WINDOW=15600,CLASSES=521;
 final String[] labels;
 private final Interpreter model;
 private final ByteBuffer input=ByteBuffer.allocateDirect(WINDOW*4).order(ByteOrder.nativeOrder());
 private final ByteBuffer output=ByteBuffer.allocateDirect(CLASSES*4).order(ByteOrder.nativeOrder());
 private final ByteBuffer weights;
 Yamnet(Context c)throws IOException{
  ArrayList<String> names=new ArrayList<>();
  try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("yamnet_label_list.txt"),StandardCharsets.UTF_8))){String s;while((s=r.readLine())!=null)names.add(s.trim());}
  labels=names.toArray(new String[0]);if(labels.length!=CLASSES)throw new IOException("Unexpected labels");
  try(InputStream in=c.getAssets().open("yamnet.tflite");ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
   byte[] chunk=new byte[16384];int n;while((n=in.read(chunk))!=-1)bytes.write(chunk,0,n);
   weights=ByteBuffer.allocateDirect(bytes.size()).order(ByteOrder.nativeOrder());weights.put(bytes.toByteArray());weights.rewind();
  }
  model=new Interpreter(weights,new Interpreter.Options().setNumThreads(2));
  if(model.getInputTensorCount()!=1||model.getOutputTensorCount()!=1||model.getInputTensor(0).numElements()!=WINDOW||model.getOutputTensor(0).numElements()!=CLASSES||model.getInputTensor(0).dataType()!=DataType.FLOAT32||model.getOutputTensor(0).dataType()!=DataType.FLOAT32){model.close();throw new IOException("Unexpected model tensor format");}
 }
 float[] classify(float[] samples){
  input.clear();input.asFloatBuffer().put(samples);output.clear();model.run(input,output);
  float[] scores=new float[CLASSES];output.rewind();output.asFloatBuffer().get(scores);return scores;
 }
 @Override public void close(){model.close();}
}
