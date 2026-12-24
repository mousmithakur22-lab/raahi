package in.raahi.offline;

import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;
import in.raahi.localdemo.RaahiActivity;

public final class Raahi extends RaahiActivity {
    private static final String ROOT="https://appassets.androidplatform.net/";
    @Override protected String home(){return ROOT;}

    @Override protected WebResourceResponse asset(WebResourceRequest request){
        String url=request.getUrl().toString();
        if(url.startsWith(ROOT) && "GET".equals(request.getMethod())){
            String path=url.substring(ROOT.length());
            if(path.isEmpty())path="index.html";
            if(path.matches("[A-Za-z0-9]+\\.(html|js|css)")){
                String type=path.endsWith(".html")?"text/html":path.endsWith(".js")?"text/javascript":"text/css";
                try{
                    return new WebResourceResponse(type,"UTF-8",getAssets().open(path));
                }catch(IOException ignored){}
            }
        }
        return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",
                Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
    }
}
