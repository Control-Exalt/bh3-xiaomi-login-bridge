package android.os;
public class Build {
    public static String BOARD = "alioth", BRAND = "Xiaomi", DEVICE = "alioth", DISPLAY = "RKQ1.200826.002", FINGERPRINT = "Xiaomi/alioth/alioth:11/RKQ1.200826.002/V12.5.6.0.RKHCNXM:user/release-keys",
        HARDWARE = "qcom", HOST = "builder", ID = "RKQ1.200826.002", MANUFACTURER = "Xiaomi", MODEL = "M2012K11AG", PRODUCT = "alioth", SERIAL = "a1b2c3d4e5f6", TAGS = "release-keys", TYPE = "user";
    public static String getSerial() { return SERIAL; }
    public static class VERSION {
        public static String CODENAME = "REL", INCREMENTAL = "V12.5.6.0.RKHCNXM", RELEASE = "11", SDK = "30", SECURITY_PATCH = "2021-10-01";
        public static int SDK_INT = 30;
    }
    public static class VERSION_CODES { public static final int M=23, N=24, O=26, P=28, Q=29, R=30, S=31; }
}
