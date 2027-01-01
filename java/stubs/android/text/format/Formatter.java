package android.text.format;
public class Formatter { public static String formatIpAddress(int addr) { return (addr & 0xFF) + "." + ((addr >> 8) & 0xFF) + "." + ((addr >> 16) & 0xFF) + "." + ((addr >> 24) & 0xFF); } }
