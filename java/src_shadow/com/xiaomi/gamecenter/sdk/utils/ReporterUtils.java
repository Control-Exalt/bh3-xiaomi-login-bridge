package com.xiaomi.gamecenter.sdk.utils;
import android.content.Context;
public class ReporterUtils {
    private static ReporterUtils b = new ReporterUtils();
    public static void setFuid(String s) {}
    public static String getFuid() { return ""; }
    public static void init(Context c, String s) {}
    public static void init(Context c, String s, String a, String b, String d) {}
    public static ReporterUtils getInstance() { return b; }
    public static void ChangeIndex() {}
    public void report(int a) {}
    public void report(int a, String s) {}
    public void report(int a, String s, String s2) {}
    public void reportLive() {}
    public void xmsdkReport(int a) {}
    public void xmsdkReport(int a, Throwable t) {}
    public void xmsdkReportOpenId(String s) {}
    public void xmsdkReport(int a, String s) {}
    public void xmsdkReport(int a, String s, boolean z) {}
    public void xmsdkReportCp(String s) {}
    public void xmsdkReportForegroundTime(int a, String s) {}
    public void xmsdkReportBonus(String s, int a) {}
    public void xmsdkReportCrash(int a) {}
    public static void FastXmsdkReport(Context c, int a) {}
    public static void FastXmsdkReport(Context c, int a, String s) {}
    public static void FastXmsdkReport(Context c, int a, String s, boolean z) {}
    public void reportMilink(long a, int b, String s) {}
    static String a() { return ""; }
    static String b() { return ""; }
    static String c() { return ""; }
}
