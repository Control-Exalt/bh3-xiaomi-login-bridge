package com.xiaomi.onetrack;
import android.content.Context;
import java.util.Map;
public class OneTrack {
    public enum Mode { APP, SDK, PLUGIN }
    public enum NetType { UNKNOWN, NOT_CONNECTED, WIFI, MOBILE_2G, MOBILE_3G, MOBILE_4G, ETHERNET }
    public static OneTrack createInstance(Context context, Configuration config) { return new OneTrack(); }
    public void track(String category, Map params) {}
    public void trackServiceQualityEvent(ServiceQualityEvent event) {}
}
