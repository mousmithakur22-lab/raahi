package in.raahi.localdemo;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public abstract class RaahiActivity extends Campus {
    private byte[] qr;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
            android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::back);
        view.setDownloadListener((url,agent,disposition,type,size)->{
            String prefix="data:image/svg+xml;charset=utf-8,";
            if(!url.startsWith(prefix)||qr!=null)return;
            qr=Uri.decode(url.substring(prefix.length())).getBytes(StandardCharsets.UTF_8);
            Intent dest=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/svg+xml").putExtra(Intent.EXTRA_TITLE,"raahi-room.svg");
            try{startActivityForResult(dest,10);}catch(android.content.ActivityNotFoundException ex){qr=null;}
        });
    }
    @Override protected void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        if(code==10 && qr!=null){
            if(result==RESULT_OK && intent!=null && intent.getData()!=null){
                try(OutputStream out=getContentResolver().openOutputStream(intent.getData())){
                    if(out==null)throw new IOException();
                    out.write(qr);
                }catch(IOException e){
                    android.widget.Toast.makeText(this,"Could not save QR code",android.widget.Toast.LENGTH_SHORT).show();
                }
            }
            qr=null;
        }
    }
    @Override public void onBackPressed(){back();}
    private void back(){
        view.evaluateJavascript("window.androidBack && window.androidBack()",result->{
            if(!"true".equals(result))moveTaskToBack(true);
        });
    }
}
