package android.util;
public class Base64 {
    public static final int DEFAULT = 0;
    public static final int NO_WRAP = 2;
    public static final int NO_PADDING = 1;
    public static final int URL_SAFE = 8;
    public static String encodeToString(byte[] input, int flags) {
        return (flags & URL_SAFE) != 0 ? java.util.Base64.getUrlEncoder().encodeToString(input)
            : ((flags & NO_WRAP) != 0 ? java.util.Base64.getEncoder().encodeToString(input) : java.util.Base64.getMimeEncoder().encodeToString(input));
    }
    public static byte[] encode(byte[] input, int flags) { return encodeToString(input, flags).getBytes(); }
    public static byte[] decode(String str, int flags) {
        if (str == null) return new byte[0];
        try {
            return (flags & URL_SAFE) != 0 ? java.util.Base64.getUrlDecoder().decode(str.trim()) : java.util.Base64.getMimeDecoder().decode(str.trim());
        } catch (Exception e) { return java.util.Base64.getDecoder().decode(str.replaceAll("\\s", "")); }
    }
    public static byte[] decode(byte[] input, int flags) { return decode(new String(input), flags); }
}
