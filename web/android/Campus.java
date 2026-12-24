package in.raahi.localdemo;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.*;
import android.content.Intent;
import android.net.Uri;
import android.Manifest;
import android.content.pm.PackageManager;
public class Campus extends Activity {
    protected WebView view;
    protected String home(){return "http://127.0.0.1:5180/";}
    protected WebResourceResponse asset(WebResourceRequest request){return null;}
    private ValueCallback<Uri[]> upload;
    private PermissionRequest camera;
    private GeolocationPermissions.Callback location;
    private String locationOrigin;
    private boolean local(String origin) {
        Uri u=Uri.parse(origin);
        Uri base=Uri.parse(home());
        return base.getScheme().equals(u.getScheme()) && base.getAuthority().equals(u.getAuthority());
    }
    private boolean granted(String permission){
        return checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED;
    }
    public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code==8 && camera!=null){
            if(granted(Manifest.permission.CAMERA))camera.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
            else camera.deny();
            camera=null;
        }
        if(code==9 && location!=null){
            location.invoke(locationOrigin,granted(Manifest.permission.ACCESS_COARSE_LOCATION),false);
            location=null;
        }
    }
    public void onCreate(Bundle state) {
        super.onCreate(state);
        view = new WebView(this);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        frame.setBackgroundColor(0xff075646);
        frame.addView(view);
        setContentView(frame);
        frame.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom());
            return i.consumeSystemWindowInsets();
        });
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setGeolocationEnabled(true);
        view.setWebViewClient(new WebViewClient(){
            public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest request){
                return asset(request);
            }
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request){
                Uri u=request.getUrl();
                if(request.hasGesture() && "https".equals(u.getScheme()) && "www.google.com".equals(u.getHost()) && "/maps/dir/".equals(u.getPath())){
                    try { startActivity(new Intent(Intent.ACTION_VIEW,u)); }
                    catch(android.content.ActivityNotFoundException ignored){}
                    return true;
                }
                return !request.getUrl().toString().equals(home());
            }
        });
        view.setWebChromeClient(new WebChromeClient(){
            public void onPermissionRequest(PermissionRequest req){
                if(!local(req.getOrigin().toString())||camera!=null||
                    !java.util.Arrays.asList(req.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)){
                    req.deny();return;
                }
                if(granted(Manifest.permission.CAMERA))req.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                else {camera=req;requestPermissions(new String[]{Manifest.permission.CAMERA},8);}
            }
            public void onPermissionRequestCanceled(PermissionRequest req){if(req==camera)camera=null;}
            public void onGeolocationPermissionsShowPrompt(String origin,GeolocationPermissions.Callback cb){
                if(!local(origin)||location!=null){cb.invoke(origin,false,false);return;}
                if(granted(Manifest.permission.ACCESS_COARSE_LOCATION)){cb.invoke(origin,true,false);return;}
                location=cb;locationOrigin=origin;
                requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION},9);
            }
            public void onGeolocationPermissionsHidePrompt(){location=null;}
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams options){
                if(upload!=null) upload.onReceiveValue(null);
                upload=cb;
                boolean image=java.util.Arrays.toString(options.getAcceptTypes()).contains("image");
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(image?"image/*":"*/*");
                try { startActivityForResult(pick,7); }
                catch(android.content.ActivityNotFoundException ex){upload=null;return false;}
                return true;
            }
        });
        view.loadUrl(home());
    }
    protected void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        if(code==7 && upload!=null){
            upload.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,intent));
            upload=null;
        }
    }
}
