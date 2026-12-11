package com.app.sonapt;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.DataType;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

final class Yamnet implements AutoCloseable {
 static final int WINDOW=15600,CLASSES=521;
 final String[] labels;
 private final Interpreter model;
 private final ByteBuffer input=ByteBuffer.allocateDirect(WINDOW*4).order(ByteOrder.nativeOrder());
 private final ByteBuffer output=ByteBuffer.allocateDirect(CLASSES*4).order(ByteOrder.nativeOrder());
 private final FloatBuffer inputFloats=input.asFloatBuffer(),outputFloats=output.asFloatBuffer();
 private final float[] scores=new float[CLASSES];
 private final ByteBuffer weights;
 final String storage;
 Yamnet(Context c)throws IOException{
  ArrayList<String> names=new ArrayList<>();
  try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("yamnet_label_list.txt"),StandardCharsets.UTF_8))){String s;while((s=r.readLine())!=null)names.add(s.trim());}
  labels=names.toArray(new String[0]);if(labels.length!=CLASSES)throw new IOException("Unexpected labels");
  ByteBuffer mapped;String source;
  try(AssetFileDescriptor afd=c.getAssets().openFd("yamnet.tflite");FileInputStream in=afd.createInputStream()){
   mapped=in.getChannel().map(FileChannel.MapMode.READ_ONLY,afd.getStartOffset(),afd.getLength());source="Memory mapped";
  }catch(IOException e){
   try(InputStream in=c.getAssets().open("yamnet.tflite");ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
    byte[] chunk=new byte[16384];int n;while((n=in.read(chunk))!=-1)bytes.write(chunk,0,n);
    mapped=ByteBuffer.allocateDirect(bytes.size());mapped.put(bytes.toByteArray());mapped.rewind();
   }
   source="Direct-buffer fallback";
  }
  weights=mapped.order(ByteOrder.nativeOrder());storage=source;
  model=new Interpreter(weights,new Interpreter.Options().setNumThreads(2));
  if(model.getInputTensorCount()!=1||model.getOutputTensorCount()!=1||model.getInputTensor(0).numElements()!=WINDOW||model.getOutputTensor(0).numElements()!=CLASSES||model.getInputTensor(0).dataType()!=DataType.FLOAT32||model.getOutputTensor(0).dataType()!=DataType.FLOAT32){model.close();throw new IOException("Unexpected model tensor format");}
 }
 /** Borrowed result: consumed by the same inference thread before its next call. */
 float[] classify(float[] samples){
  input.clear();inputFloats.clear();inputFloats.put(samples);output.clear();model.run(input,output);
  outputFloats.clear();outputFloats.get(scores);return scores;
 }
 @Override public void close(){model.close();}
}
